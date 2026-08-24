package com.example.DynamicPricingEngine.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class PriceCacheService {

    private final RedisTemplate<String, Double> redisTemplate;

    public PriceCacheService(RedisTemplate<String, Double> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public Double getPrice(Long flightId, Long fareClassId) {

        String key = "price:" + flightId + ":" + fareClassId;

        return redisTemplate.opsForValue().get(key);
    }

    public void invalidatePrice(Long flightId, Long fareClassId) {

        String key = "price:" + flightId + ":" + fareClassId;

        redisTemplate.delete(key);
    }

    public void cachePrice(
            Long flightId,
            Long fareClassId,
            Double price) {

        String key = "price:" + flightId + ":" + fareClassId;

        redisTemplate.opsForValue().set(
                key,
                price,
                Duration.ofSeconds(60)
        );
    }
}
