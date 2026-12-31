package com.habitarena.challenge.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.challenge.client.AuthUserClient;
import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tên hiển thị và avatar lấy từ auth-service, cache ở Redis key user-summary:{userId}. TTL ngắn vì auth-service
 * không báo khi người dùng đổi tên. Không lấy được tên thì dùng tên thay thế, không làm hỏng bảng xếp hạng.
 */
@Service
public class UserSummaryService {

    static final String UNKNOWN_NAME = "Thành viên";
    /** Giới hạn của auth-service. */
    private static final int MAX_IDS_PER_CALL = 200;
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final Logger log = LoggerFactory.getLogger(UserSummaryService.class);

    private final AuthUserClient authUserClient;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public UserSummaryService(AuthUserClient authUserClient, StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.authUserClient = authUserClient;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    /** Luôn có đủ mọi userId được hỏi. */
    public Map<Long, UserSummary> findAll(Collection<Long> userIds) {
        List<Long> ids = userIds.stream().distinct().toList();
        Map<Long, UserSummary> found = new HashMap<>();
        if (ids.isEmpty()) {
            return found;
        }
        boolean cacheAvailable = readCache(ids, found);
        List<Long> missing = ids.stream().filter(id -> !found.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            try {
                for (int from = 0; from < missing.size(); from += MAX_IDS_PER_CALL) {
                    List<UserSummary> loaded = authUserClient.findSummaries(
                            missing.subList(from, Math.min(from + MAX_IDS_PER_CALL, missing.size())));
                    loaded.forEach(user -> found.put(user.userId(), user));
                    if (cacheAvailable) {
                        writeCache(loaded);
                    }
                }
            } catch (RestClientException ex) {
                log.warn("Could not load user names from auth-service: {}", ex.getMessage());
            }
        }
        ids.forEach(id -> found.computeIfAbsent(id, unknown -> new UserSummary(unknown, UNKNOWN_NAME, null)));
        return found;
    }

    private boolean readCache(List<Long> ids, Map<Long, UserSummary> found) {
        try {
            List<String> values = redis.opsForValue().multiGet(ids.stream().map(UserSummaryService::key).toList());
            for (String value : values) {
                if (value != null) {
                    UserSummary user = objectMapper.readValue(value, UserSummary.class);
                    found.put(user.userId(), user);
                }
            }
            return true;
        } catch (DataAccessException ex) {
            log.warn("Could not read user names from Redis: {}", ex.getMessage());
            return false;
        } catch (JsonProcessingException ex) {
            log.warn("Unreadable user name in Redis, loading from auth-service");
            return true;
        }
    }

    private void writeCache(List<UserSummary> users) {
        try {
            for (UserSummary user : users) {
                redis.opsForValue().set(key(user.userId()), objectMapper.writeValueAsString(user), TTL);
            }
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("Could not cache user names in Redis: {}", ex.getMessage());
        }
    }

    private static String key(Long userId) {
        return "user-summary:" + userId;
    }
}
