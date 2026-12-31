package com.habitarena.habit.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheWriter;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RedisCache nhớ những key chưa xoá được vì Redis đang lỗi và xoá lại trước lần đọc kế tiếp.
 * Nếu không, dữ liệu sửa trong lúc Redis tắt sẽ bị bản cũ trong Redis che mất tới hết TTL khi Redis chạy lại.
 * Danh sách chỉ nằm trong bộ nhớ: nếu service cũng khởi động lại lúc đó thì bản cũ còn tối đa một TTL.
 */
class ReliableEvictRedisCache extends RedisCache {

    private static final Logger log = LoggerFactory.getLogger(ReliableEvictRedisCache.class);

    private final Set<Object> pendingEvictions = ConcurrentHashMap.newKeySet();

    ReliableEvictRedisCache(String name, RedisCacheWriter writer, RedisCacheConfiguration config) {
        super(name, writer, config);
    }

    @Override
    protected Object lookup(Object key) {
        if (pendingEvictions.contains(key)) {
            evict(key); // Redis vẫn lỗi thì ném ngoại lệ, CacheErrorHandler coi như cache miss
        }
        Object value = super.lookup(key);
        log.debug("Cache {} {}:{}", value != null ? "hit" : "miss", getName(), key);
        return value;
    }

    @Override
    public void evict(Object key) {
        pendingEvictions.add(key);
        super.evict(key);
        pendingEvictions.remove(key);
    }
}
