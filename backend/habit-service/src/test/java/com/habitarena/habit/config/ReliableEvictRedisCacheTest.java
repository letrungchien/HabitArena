package com.habitarena.habit.config;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** T033: key không xoá được lúc Redis lỗi phải được xoá lại trước lần đọc kế tiếp. */
class ReliableEvictRedisCacheTest {

    private final RedisCacheWriter redis = mock(RedisCacheWriter.class);
    private final ReliableEvictRedisCache cache =
            new ReliableEvictRedisCache("demo", redis, RedisCacheConfiguration.defaultCacheConfig());

    @Test
    void failedEvictionIsRetriedBeforeNextRead() {
        doThrow(new RedisConnectionFailureException("down")).when(redis).remove(any(), any());
        assertThatThrownBy(() -> cache.evict(1L)).isInstanceOf(RedisConnectionFailureException.class);

        // Redis vẫn lỗi: không được đọc bản cũ
        assertThatThrownBy(() -> cache.get(1L)).isInstanceOf(RedisConnectionFailureException.class);
        verify(redis, never()).get(any(), any());

        // Redis chạy lại: xoá bản cũ trước rồi mới đọc, và chỉ xoá lại một lần
        doNothing().when(redis).remove(any(), any());
        assertThat(cache.get(1L)).isNull();
        cache.get(1L);
        verify(redis, times(3)).remove(any(), any());
        verify(redis, times(2)).get(any(), any());
    }
}
