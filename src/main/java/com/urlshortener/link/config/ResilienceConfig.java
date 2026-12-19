package com.urlshortener.link.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.SlidingWindowType;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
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

    // Shows the breaker in Prometheus: its state (0 closed, 1 half open, 2 open), its failure rate,
    // and how many Redis calls it skipped. An open breaker means rate limiting is being bypassed.
    @Bean
    public MeterBinder redisCircuitBreakerMetrics(CircuitBreaker redisCircuitBreaker) {
        return registry -> {
            Gauge.builder("circuitbreaker.state", redisCircuitBreaker, breaker -> stateNumber(breaker.getState()))
                    .tag("name", redisCircuitBreaker.getName()).register(registry);
            Gauge.builder("circuitbreaker.failure.rate", redisCircuitBreaker, breaker -> breaker.getMetrics().getFailureRate())
                    .tag("name", redisCircuitBreaker.getName()).register(registry);
            Counter skipped = Counter.builder("circuitbreaker.calls.skipped")
                    .tag("name", redisCircuitBreaker.getName()).register(registry);
            redisCircuitBreaker.getEventPublisher().onCallNotPermitted(event -> skipped.increment());
        };
    }

    private static int stateNumber(CircuitBreaker.State state) {
        return switch (state) {
            case CLOSED -> 0;
            case HALF_OPEN -> 1;
            case OPEN -> 2;
            default -> 3;   // disabled or forced open, which we never use
        };
    }
}
