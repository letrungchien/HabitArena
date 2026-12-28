package com.habitarena.auth.service;

import com.habitarena.auth.dto.response.ReminderCandidate;
import com.habitarena.auth.repository.UserProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Tìm người dùng đang ở đúng giờ nhắc của họ (US-09.2, ADR-0006). */
@Service
public class ReminderCandidateService {

    private final UserProfileRepository profileRepository;

    public ReminderCandidateService(UserProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    /** Giờ địa phương tính theo từng múi giờ tại đúng thời điểm này nên đúng cả với giờ mùa hè và múi giờ lệch 30 phút. */
    @Transactional(readOnly = true)
    public List<ReminderCandidate> findAt(Instant at) {
        Map<Integer, List<String>> zonesByLocalHour = profileRepository.findTimezonesWithReminder().stream()
                .collect(Collectors.groupingBy(zone -> at.atZone(ZoneId.of(zone)).getHour()));
        List<ReminderCandidate> candidates = new ArrayList<>();
        zonesByLocalHour.forEach((hour, zones) ->
                candidates.addAll(profileRepository.findReminderCandidates(zones, hour)));
        return candidates;
    }
}
