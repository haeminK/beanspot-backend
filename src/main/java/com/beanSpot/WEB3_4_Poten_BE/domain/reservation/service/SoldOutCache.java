package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;


@Slf4j
@Service
@RequiredArgsConstructor
public class SoldOutCache {
    private final StringRedisTemplate redisTemplate;

    private String key(Long slotId) {
        return "slot:" + slotId + ":soldout";
    }

    public boolean exists(Long slotId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key(slotId)));
        } catch (DataAccessException ex) {
            log.warn("Sold-out cache unavailable, checking the database slot={}", slotId);
            return false;
        }
    }

    public void mark(Long slotId, Duration ttl) {
        if (ttl.toMillis() <= 0) return;
        try {
            redisTemplate.opsForValue().set(key(slotId), "1", ttl);
        } catch (DataAccessException ex) {
            log.warn("Failed to cache sold-out status slot={}", slotId);
        }
    }

    public void evict(Long slotId) {
        try {
            redisTemplate.delete(key(slotId));
        } catch (DataAccessException ex) {
            log.warn("Failed to clear sold-out status slot={}", slotId);
        }
    }
}
