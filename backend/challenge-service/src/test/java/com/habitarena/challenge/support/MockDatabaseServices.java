package com.habitarena.challenge.support;

import com.habitarena.challenge.repository.ChallengeRepository;
import com.habitarena.challenge.repository.LeaderboardRepository;
import com.habitarena.challenge.repository.LeaderboardStore;
import com.habitarena.challenge.repository.NotificationRepository;
import com.habitarena.challenge.repository.ParticipantRepository;
import com.habitarena.challenge.repository.ProcessedEventRepository;
import com.habitarena.challenge.repository.XpLedgerRepository;
import com.habitarena.challenge.service.ChallengeService;
import com.habitarena.challenge.service.LeaderboardService;
import com.habitarena.challenge.service.NotificationService;
import com.habitarena.challenge.service.ParticipationService;
import com.habitarena.challenge.service.UserSummaryService;
import com.habitarena.challenge.service.XpService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Profile test không có database và Redis: thay các bean cần chúng bằng mock.
 * Thêm bean mới có dùng database hoặc Redis thì khai báo ở đây, không phải sửa từng lớp test.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@MockitoBean(types = {XpService.class, ProcessedEventRepository.class, XpLedgerRepository.class,
        LeaderboardService.class, LeaderboardRepository.class, LeaderboardStore.class, UserSummaryService.class,
        ChallengeService.class, ParticipationService.class, ChallengeRepository.class, ParticipantRepository.class,
        NotificationService.class, NotificationRepository.class})
public @interface MockDatabaseServices {
}
