package com.urlshortener.link.service;

import com.urlshortener.link.config.RateLimitProperties.Rule;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class RateLimiter {

    private static final String KEY_PREFIX = "ratelimit:";

    private static final RedisScript<List> TOKEN_BUCKET_SCRIPT =
            RedisScript.of(new ClassPathResource("scripts/token-bucket.lua"), List.class);

    private final StringRedisTemplate redis;
    private final CircuitBreaker circuitBreaker;

    public RateLimiter(StringRedisTemplate redis, CircuitBreaker redisCircuitBreaker) {
        this.redis = redis;
        this.circuitBreaker = redisCircuitBreaker;
    }

    // Takes one token from the client's bucket. If Redis is not working, the request is allowed:
    // a broken rate limiter must not stop people from using the service.
    public RateLimitResult tryAcquire(String clientKey, Rule rule) {
        try {
            return circuitBreaker.executeSupplier(() -> runScript(clientKey, rule));
        } catch (CallNotPermittedException e) {
            // The circuit breaker is open: Redis is known to be failing, so do not even try it
            return RateLimitResult.permit();
        } catch (DataAccessException e) {
            log.warn("Rate limiter could not reach Redis, allowing the request: {}", e.getMessage());
            return RateLimitResult.permit();
        }
    }

    private RateLimitResult runScript(String clientKey, Rule rule) {
        double refillPerSecond = (double) rule.capacity() / rule.period().toSeconds();

        List<?> result = redis.execute(TOKEN_BUCKET_SCRIPT,
                List.of(KEY_PREFIX + clientKey),
                String.valueOf(rule.capacity()),
                String.valueOf(refillPerSecond));

        boolean allowed = ((Long) result.get(0)) == 1L;
        long retryAfterSeconds = (Long) result.get(1);
        return new RateLimitResult(allowed, retryAfterSeconds);
    }
}
