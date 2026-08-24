package com.example.DynamicPricingEngine.service;

import com.example.DynamicPricingEngine.dto.PricingResponseDTO;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class PriceCacheService {

    private final RedisTemplate<String, PricingResponseDTO> redisTemplate;

    public PriceCacheService(
            RedisTemplate<String, PricingResponseDTO> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public PricingResponseDTO getPrice(
            Long flightId,
            Long fareClassId) {

        String key = "price:" + flightId + ":" + fareClassId;

        return redisTemplate.opsForValue().get(key);
    }

    public void invalidatePrice(
            Long flightId,
            Long fareClassId) {

        String key = "price:" + flightId + ":" + fareClassId;

        redisTemplate.delete(key);
    }

    public void cachePrice(
            Long flightId,
            Long fareClassId,
            PricingResponseDTO pricingResponse) {

        String key = "price:" + flightId + ":" + fareClassId;

        redisTemplate.opsForValue().set(
                key,
                pricingResponse,
                Duration.ofSeconds(60)
        );
    }
}