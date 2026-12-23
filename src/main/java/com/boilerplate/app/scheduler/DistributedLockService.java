package com.boilerplate.app.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class DistributedLockService {

    private static final String RELEASE_LOCK_LUA = """
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            else
                return 0
            end
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> releaseScript;
    private final Set<String> localLocks = ConcurrentHashMap.newKeySet();

    public DistributedLockService(@Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.releaseScript = new DefaultRedisScript<>(RELEASE_LOCK_LUA, Long.class);
    }

    public boolean executeWithLock(String lockName, Duration ttl, Runnable task) {
        String lockKey = "lock:" + lockName;
        String lockToken = UUID.randomUUID().toString();

        if (!acquire(lockKey, lockToken, ttl)) {
            log.debug("Could not acquire lock '{}'; skipping execution", lockName);
            return false;
        }

        try {
            task.run();
            return true;
        } finally {
            release(lockKey, lockToken);
        }
    }

    private boolean acquire(String lockKey, String token, Duration ttl) {
        if (redisTemplate != null) {
            try {
                Boolean acquired = redisTemplate.opsForValue().setIfAbsent(lockKey, token, ttl);
                return Boolean.TRUE.equals(acquired);
            } catch (Exception ex) {
                log.debug("Redis unavailable for lock '{}', using local lock: {}", lockKey, ex.getMessage());
            }
        }
        return localLocks.add(lockKey);
    }

    private void release(String lockKey, String token) {
        if (redisTemplate != null) {
            try {
                redisTemplate.execute(releaseScript, Collections.singletonList(lockKey), token);
                return;
            } catch (Exception ex) {
                log.debug("Redis unavailable while releasing lock '{}': {}", lockKey, ex.getMessage());
            }
        }
        localLocks.remove(lockKey);
    }
}
