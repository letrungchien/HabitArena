package com.habitarena.challenge.service;

import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import com.habitarena.challenge.dto.request.JoinChallengeRequest;
import com.habitarena.challenge.dto.response.ChallengeResponse;
import com.habitarena.challenge.dto.response.ParticipantResponse;
import com.habitarena.challenge.entity.Challenge;
import com.habitarena.challenge.entity.ParticipantRole;
import com.habitarena.challenge.entity.ParticipantStatus;
import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import com.habitarena.challenge.repository.ChallengeRepository;
import com.habitarena.challenge.repository.ParticipantRepository;
import com.habitarena.challenge.repository.ParticipantRepository.Progress;
import com.habitarena.challenge.security.AccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Tham gia, rời, đổi thói quen gắn kèm và xem thành viên (US-07.3 → US-07.5). Mỗi thay đổi khoá dòng thử thách nên
 * các request trùng phải xếp hàng; bảng xếp hạng được dựng lại sau khi đã commit.
 */
@Service
public class ParticipationService {

    private final ChallengeRepository challengeRepository;
    private final ParticipantRepository participantRepository;
    private final ChallengeService challengeService;
    private final LeaderboardService leaderboardService;
    private final RealtimePublisher realtimePublisher;
    private final UserSummaryService userSummaryService;
    private final AccessGuard accessGuard;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public ParticipationService(ChallengeRepository challengeRepository, ParticipantRepository participantRepository,
                                ChallengeService challengeService, LeaderboardService leaderboardService,
                                RealtimePublisher realtimePublisher, UserSummaryService userSummaryService,
                                AccessGuard accessGuard,
                                PlatformTransactionManager transactionManager, Clock clock) {
        this.challengeRepository = challengeRepository;
        this.participantRepository = participantRepository;
        this.challengeService = challengeService;
        this.leaderboardService = leaderboardService;
        this.realtimePublisher = realtimePublisher;
        this.userSummaryService = userSummaryService;
        this.accessGuard = accessGuard;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /** Người đã rời tham gia lại thì dùng lại dòng cũ nên XP được giữ. */
    public ChallengeResponse join(JoinChallengeRequest request) {
        long userId = accessGuard.currentUserId();
        String inviteCode = request.inviteCode().trim().toUpperCase(Locale.ROOT);
        Challenge found = findByInviteCode(inviteCode);
        requireCanJoin(found, participantRepository.findStatus(found.id(), userId));
        challengeService.requireActiveHabit(request.linkedHabitId(), userId);

        transaction.executeWithoutResult(status -> {
            // Kiểm tra lại sau khi khoá: trong lúc hỏi habit-service, host có thể đã hủy hoặc đổi mã mời
            Challenge challenge = challengeRepository.findByIdForUpdate(found.id())
                    .filter(locked -> locked.inviteCode().equals(found.inviteCode()))
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVITE_CODE_NOT_FOUND));
            Optional<ParticipantStatus> current = participantRepository.findStatus(challenge.id(), userId);
            requireCanJoin(challenge, current);
            if (current.isPresent()) {
                participantRepository.reactivate(challenge.id(), userId, request.linkedHabitId());
            } else {
                participantRepository.insert(challenge.id(), userId, request.linkedHabitId(), ParticipantRole.MEMBER,
                        clock.instant());
            }
        });
        leaderboardService.refreshMembers(found.id());
        return challengeService.get(found.id());
    }

    private Challenge findByInviteCode(String inviteCode) {
        return challengeRepository.findByInviteCode(inviteCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVITE_CODE_NOT_FOUND));
    }

    private void requireCanJoin(Challenge challenge, Optional<ParticipantStatus> current) {
        requireOpen(challenge);
        if (current.filter(ParticipantStatus.ACTIVE::equals).isPresent()) {
            throw new BusinessException(ErrorCode.ALREADY_JOINED_CHALLENGE);
        }
    }

    /** Host không rời được. Rời được cả khi thử thách đã kết thúc. */
    public void leave(long challengeId) {
        long userId = accessGuard.currentUserId();
        transaction.executeWithoutResult(status -> {
            Challenge challenge = lock(challengeId);
            if (challenge.hostUserId() == userId) {
                throw new BusinessException(ErrorCode.HOST_CANNOT_LEAVE);
            }
            requireActiveParticipant(challengeId, userId);
            participantRepository.leave(challengeId, userId, clock.instant());
        });
        realtimePublisher.removeMember(challengeId, userId);
        leaderboardService.refreshMembers(challengeId);
    }

    /** XP đã có được giữ, các check-in sau tính theo thói quen mới. */
    public ParticipantResponse changeLinkedHabit(long challengeId, long habitId) {
        long userId = accessGuard.currentUserId();
        challengeService.requireVisible(challengeId);
        challengeService.requireActiveHabit(habitId, userId);
        transaction.executeWithoutResult(status -> {
            Challenge challenge = lock(challengeId);
            requireActiveParticipant(challengeId, userId);
            requireOpen(challenge);
            participantRepository.changeLinkedHabit(challengeId, userId, habitId);
        });
        Progress mine = participantRepository.findProgressOf(challengeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_CHALLENGE_MEMBER));
        return toResponses(List.of(mine), true).get(0);
    }

    /** @param status null = cả người đã rời */
    public List<ParticipantResponse> list(long challengeId, ParticipantStatus status) {
        boolean host = challengeService.requireVisible(challengeId).challenge().hostUserId()
                .equals(accessGuard.currentUserId());
        return toResponses(participantRepository.findProgress(challengeId, status), host);
    }

    private List<ParticipantResponse> toResponses(List<Progress> participants, boolean seesEveryHabit) {
        long viewer = accessGuard.currentUserId();
        Map<Long, UserSummary> users = userSummaryService.findAll(
                participants.stream().map(Progress::userId).toList());
        return participants.stream().map(participant -> {
            UserSummary user = users.get(participant.userId());
            return new ParticipantResponse(participant.userId(), user.displayName(), user.avatarUrl(),
                    participant.role(), participant.status(),
                    seesEveryHabit || participant.userId() == viewer ? participant.linkedHabitId() : null,
                    participant.joinedAt(), participant.leftAt(), participant.totalXp(), participant.checkInDays());
        }).toList();
    }

    private Challenge lock(long challengeId) {
        return challengeRepository.findByIdForUpdate(challengeId).orElseThrow(ChallengeService::challengeNotFound);
    }

    private void requireOpen(Challenge challenge) {
        if (challenge.statusAt(clock.instant()).isClosed()) {
            throw new BusinessException(ErrorCode.CHALLENGE_CLOSED);
        }
    }

    private void requireActiveParticipant(long challengeId, long userId) {
        if (participantRepository.findStatus(challengeId, userId).orElse(null) != ParticipantStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.NOT_CHALLENGE_MEMBER);
        }
    }
}
