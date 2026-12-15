package com.urlshortener.link.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.SlidingWindowType;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ResilienceConfig {

    // Protects calls to Redis. When Redis keeps failing, the breaker "opens" and calls skip Redis
    // completely for a while, instead of each one waiting for a timeout.
    //   CLOSED    normal, calls go to Redis
    //   OPEN      Redis looks broken, calls are skipped
    //   HALF_OPEN after the wait, a few test calls decide: Redis is back (CLOSED) or still broken (OPEN)
    @Bean
    public CircuitBreaker redisCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)                           // look at the last 10 calls
                .minimumNumberOfCalls(5)                         // but not before 5 calls have happened
                .failureRateThreshold(50)                        // open when half or more of them failed
                .waitDurationInOpenState(Duration.ofSeconds(10)) // stay open for 10 seconds
                .permittedNumberOfCallsInHalfOpenState(3)        // then try 3 calls
                .build();
        return CircuitBreaker.of("redis", config);
    }
}
