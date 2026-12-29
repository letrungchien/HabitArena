package com.habitarena.challenge.service;

import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import com.habitarena.challenge.client.HabitClient;
import com.habitarena.challenge.dto.request.CreateChallengeRequest;
import com.habitarena.challenge.dto.request.UpdateChallengeRequest;
import com.habitarena.challenge.dto.response.ChallengeResponse;
import com.habitarena.challenge.dto.response.ErrorResponse.ErrorDetail;
import com.habitarena.challenge.entity.Challenge;
import com.habitarena.challenge.entity.ChallengeStatus;
import com.habitarena.challenge.entity.ParticipantRole;
import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import com.habitarena.challenge.exception.ResourceNotFoundException;
import com.habitarena.challenge.repository.ChallengeRepository;
import com.habitarena.challenge.repository.ChallengeRepository.ChallengeView;
import com.habitarena.challenge.repository.ChallengeRepository.Scope;
import com.habitarena.challenge.repository.ParticipantRepository;
import com.habitarena.challenge.security.AccessGuard;
import com.habitarena.challenge.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Tạo, sửa, hủy, xem thử thách và đổi mã mời (US-07.1, US-07.2, US-07.5). Transaction mở bằng TransactionTemplate
 * để lời gọi sang service khác luôn nằm ngoài, không giữ khoá trong lúc chờ mạng.
 */
@Service
public class ChallengeService {

    /** ADR-0002: chống spam. */
    static final int MAX_OPEN_CHALLENGES = 3;
    private static final int MAX_ATTEMPTS = 5;
    /** Bỏ I, O, 0, 1 vì dễ đọc nhầm. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger log = LoggerFactory.getLogger(ChallengeService.class);

    private final ChallengeRepository challengeRepository;
    private final ParticipantRepository participantRepository;
    private final HabitClient habitClient;
    private final UserSummaryService userSummaryService;
    private final AccessGuard accessGuard;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public ChallengeService(ChallengeRepository challengeRepository, ParticipantRepository participantRepository,
                            HabitClient habitClient, UserSummaryService userSummaryService, AccessGuard accessGuard,
                            PlatformTransactionManager transactionManager, Clock clock) {
        this.challengeRepository = challengeRepository;
        this.participantRepository = participantRepository;
        this.habitClient = habitClient;
        this.userSummaryService = userSummaryService;
        this.accessGuard = accessGuard;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    // ---------------------------------------------------------------- Tạo, sửa, hủy

    /** Mọi người dùng đều tạo được (ADR-0002) và tự động là thành viên với vai trò HOST. */
    public ChallengeResponse create(CreateChallengeRequest request) {
        AuthenticatedUser host = accessGuard.currentUser();
        LocalDate today = LocalDate.ofInstant(clock.instant(), host.timezone());
        requireNotPast("startDate", request.startDate(), today);
        requireEndNotBeforeStart(request.startDate(), request.endDate());
        if (request.linkedHabitId() != null) {
            requireActiveHabit(request.linkedHabitId(), host.userId());
        }
        long id = createWithRetry(host, request, today);
        log.info("User {} created challenge {}", host.userId(), id);
        return get(id);
    }

    private long createWithRetry(AuthenticatedUser host, CreateChallengeRequest request, LocalDate today) {
        for (int attempt = 1; ; attempt++) {
            try {
                return transaction.execute(status -> insert(host, request, today));
            } catch (DuplicateKeyException | ConcurrencyFailureException ex) {
                // Trùng mã mời, hoặc cùng người dùng gửi nhiều yêu cầu tạo một lúc: làm lại từ đầu
                if (attempt == MAX_ATTEMPTS) {
                    throw ex;
                }
            }
        }
    }

    private long insert(AuthenticatedUser host, CreateChallengeRequest request, LocalDate today) {
        if (challengeRepository.countOpenForUpdate(host.userId()) >= MAX_OPEN_CHALLENGES) {
            throw new BusinessException(ErrorCode.ACTIVE_CHALLENGE_LIMIT_REACHED);
        }
        Instant now = clock.instant();
        long id = challengeRepository.insert(host.userId(), request.title().trim(), trimToNull(request.description()),
                newInviteCode(), request.targetRule().trim(), request.startDate(), request.endDate(), host.timezone(),
                Challenge.statusOn(request.startDate(), request.endDate(), today), now);
        participantRepository.insert(id, host.userId(), request.linkedHabitId(), ParticipantRole.HOST, now);
        return id;
    }

    /** Ngày được xét theo múi giờ của thử thách. Đã bắt đầu thì không đổi được ngày bắt đầu. */
    public ChallengeResponse update(long challengeId, UpdateChallengeRequest request) {
        changeOwnOpen(challengeId, challenge -> {
            Instant now = clock.instant();
            LocalDate today = LocalDate.ofInstant(now, challenge.timezone());
            if (!request.startDate().equals(challenge.startDate())) {
                if (challenge.statusAt(now) != ChallengeStatus.UPCOMING) {
                    throw invalid("startDate", "không đổi được khi thử thách đã bắt đầu");
                }
                requireNotPast("startDate", request.startDate(), today);
            }
            requireEndNotBeforeStart(request.startDate(), request.endDate());
            requireNotPast("endDate", request.endDate(), today);
            challengeRepository.update(challengeId, request.title().trim(), trimToNull(request.description()),
                    request.targetRule().trim(), request.startDate(), request.endDate(),
                    Challenge.statusOn(request.startDate(), request.endDate(), today));
        });
        return get(challengeId);
    }

    /** Bảng xếp hạng vẫn xem được nhưng không cộng XP mới. */
    public ChallengeResponse cancel(long challengeId) {
        changeOwnOpen(challengeId, challenge -> challengeRepository.cancel(challengeId));
        log.info("Challenge {} was cancelled by its host", challengeId);
        return get(challengeId);
    }

    /** Mã cũ hết hiệu lực ngay. */
    public ChallengeResponse regenerateInviteCode(long challengeId) {
        for (int attempt = 1; ; attempt++) {
            try {
                changeOwnOpen(challengeId, challenge ->
                        challengeRepository.updateInviteCode(challengeId, newInviteCode()));
                return get(challengeId);
            } catch (DuplicateKeyException ex) {
                if (attempt == MAX_ATTEMPTS) {
                    throw ex;
                }
            }
        }
    }

    /** Chỉ host, và chỉ khi thử thách chưa kết thúc hoặc bị hủy. */
    private void changeOwnOpen(long challengeId, Consumer<Challenge> change) {
        transaction.executeWithoutResult(status -> {
            Challenge challenge = challengeRepository.findByIdForUpdate(challengeId)
                    .orElseThrow(ChallengeService::challengeNotFound);
            accessGuard.requireHost(challenge.hostUserId());
            if (challenge.statusAt(clock.instant()).isClosed()) {
                throw new BusinessException(ErrorCode.CHALLENGE_CLOSED);
            }
            change.accept(challenge);
        });
    }

    // ---------------------------------------------------------------- Xem

    /** Host và thành viên ACTIVE xem được. */
    public ChallengeResponse get(long challengeId) {
        ChallengeView view = requireVisible(challengeId);
        return toResponses(List.of(view)).get(0);
    }

    public Page<ChallengeResponse> list(Scope scope, ChallengeStatus status, int page, int size) {
        long userId = accessGuard.currentUserId();
        PageRequest pageable = PageRequest.of(page, size);
        List<ChallengeView> views = challengeRepository.findViews(userId, scope, status, size, pageable.getOffset());
        return new PageImpl<>(toResponses(views), pageable, challengeRepository.countViews(userId, scope, status));
    }

    /** Thử thách mà người đang đăng nhập được xem, ngược lại 404 hoặc 403 NOT_CHALLENGE_MEMBER. */
    ChallengeView requireVisible(long challengeId) {
        long userId = accessGuard.currentUserId();
        ChallengeView view = challengeRepository.findView(challengeId, userId)
                .orElseThrow(ChallengeService::challengeNotFound);
        if (view.participantRole() == null && view.challenge().hostUserId() != userId) {
            throw new BusinessException(ErrorCode.NOT_CHALLENGE_MEMBER);
        }
        return view;
    }

    private List<ChallengeResponse> toResponses(List<ChallengeView> views) {
        long userId = accessGuard.currentUserId();
        Instant now = clock.instant();
        Map<Long, UserSummary> hosts = userSummaryService.findAll(
                views.stream().map(view -> view.challenge().hostUserId()).toList());
        return views.stream().map(view -> {
            Challenge challenge = view.challenge();
            boolean host = challenge.hostUserId() == userId;
            return new ChallengeResponse(challenge.id(), challenge.hostUserId(),
                    hosts.get(challenge.hostUserId()).displayName(), challenge.title(), challenge.description(),
                    host ? challenge.inviteCode() : null, challenge.targetRule(), challenge.startDate(),
                    challenge.endDate(), challenge.statusAt(now), view.participantCount(),
                    host ? ParticipantRole.HOST : view.participantRole(), view.linkedHabitId(),
                    challenge.createdAt());
        }).toList();
    }

    // ---------------------------------------------------------------- Đổi trạng thái theo ngày

    /** Job gọi định kỳ. Chạy lặp hoặc chạy bù sau khi service tắt đều cho cùng kết quả. */
    public void updateStatuses() {
        Instant now = clock.instant();
        LocalDate latestDateOnEarth = LocalDate.ofInstant(now, ZoneOffset.ofHours(14));
        for (Challenge challenge : challengeRepository.findDueForStatusChange(latestDateOnEarth)) {
            ChallengeStatus newStatus = challenge.statusAt(now);
            if (newStatus != challenge.status() && challengeRepository.changeStatus(challenge, newStatus)) {
                log.info("Challenge {} changed from {} to {}", challenge.id(), challenge.status(), newStatus);
            }
        }
    }

    // ---------------------------------------------------------------- Hỗ trợ

    /** Phải là thói quen ACTIVE của chính người dùng, hỏi habit-service. Không hỏi được → 503. */
    void requireActiveHabit(long habitId, long userId) {
        boolean valid;
        try {
            valid = habitClient.isActiveHabitOf(habitId, userId);
        } catch (RestClientException ex) {
            log.warn("Could not check habit {} with habit-service: {}", habitId, ex.getMessage());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_LINKED_HABIT,
                    "Hãy chọn một thói quen đang hoạt động của bạn.");
        }
    }

    static ResourceNotFoundException challengeNotFound() {
        return new ResourceNotFoundException("Không tìm thấy thử thách.");
    }

    private static void requireNotPast(String field, LocalDate date, LocalDate today) {
        if (date.isBefore(today)) {
            throw invalid(field, "không được ở quá khứ");
        }
    }

    private static void requireEndNotBeforeStart(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw invalid("endDate", "phải từ ngày bắt đầu trở đi");
        }
    }

    private static BusinessException invalid(String field, String message) {
        return new BusinessException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getDefaultMessage(),
                List.of(new ErrorDetail(field, message)));
    }

    private static String trimToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    /** Ví dụ K7QM-X2PD: 32^8 khả năng nên không đoán mò được. */
    private static String newInviteCode() {
        StringBuilder code = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) {
                code.append('-');
            }
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }
}
