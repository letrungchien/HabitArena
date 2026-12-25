package com.habitarena.auth.config;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.auth.dto.response.ProfileResponse;
import io.lettuce.core.ClientOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientOptionsBuilderCustomizer;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;
import java.util.Map;

/**
 * Cache Redis (US-08.4, T003 mục 9.4). MySQL luôn là nguồn chuẩn, Redis chỉ là bản sao có TTL.
 * - order = 0: cache nằm ngoài @Transactional. Cache hit không mở kết nối MySQL, và key chỉ bị xoá
 *   sau khi transaction đã commit.
 * - Redis lỗi: ghi log WARN rồi đọc MySQL, không trả lỗi cho người dùng.
 * - Đặt spring.cache.type=none để tắt cache (dùng trong test).
 */
@Configuration
@EnableCaching(order = 0)
public class CacheConfig implements CachingConfigurer {

    /** profile:{userId} → hồ sơ của GET /profile/me. */
    public static final String PROFILE = "profile";
    static final Duration PROFILE_TTL = Duration.ofMinutes(30);

    @Bean
    @ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, ObjectMapper objectMapper) {
        Map<String, RedisCacheConfiguration> caches = Map.of(PROFILE, jsonCache(objectMapper, objectMapper.constructType(ProfileResponse.class), PROFILE_TTL));
        return new RedisCacheManager(RedisCacheWriter.nonLockingRedisCacheWriter(connectionFactory),
                RedisCacheConfiguration.defaultCacheConfig(), false, caches) {
            @Override
            protected RedisCache createRedisCache(String name, RedisCacheConfiguration config) {
                return new ReliableEvictRedisCache(name, getCacheWriter(), config);
            }
        };
    }

    /** Mất kết nối Redis thì báo lỗi ngay để đọc MySQL, thay vì xếp hàng lệnh chờ tới hết timeout. */
    @Bean
    LettuceClientOptionsBuilderCustomizer rejectCommandsWhileDisconnected() {
        return options -> options.disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

    /** Key dạng "tên-cache:khoá", giá trị JSON theo đúng một kiểu (không lưu tên class Java trong Redis). */
    private static RedisCacheConfiguration jsonCache(ObjectMapper objectMapper, JavaType type, Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .computePrefixWith(name -> name + ":")
                .entryTtl(ttl)
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new Jackson2JsonRedisSerializer<>(objectMapper, type)));
    }
}
