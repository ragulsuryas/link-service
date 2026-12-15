package com.urlshortener.link.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.config.RateLimitProperties.Rule;
import com.urlshortener.link.config.ResilienceConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

// The token bucket, tested against a real Redis
class RateLimiterTest extends AbstractIntegrationTest {

    @Autowired
    RateLimiter rateLimiter;

    @Test
    void allowsRequestsUpToTheCapacityThenRejects() {
        String client = newClient();
        Rule rule = new Rule(3, Duration.ofHours(1));

        assertThat(rateLimiter.tryAcquire(client, rule).allowed()).isTrue();
        assertThat(rateLimiter.tryAcquire(client, rule).allowed()).isTrue();
        assertThat(rateLimiter.tryAcquire(client, rule).allowed()).isTrue();

        RateLimitResult fourth = rateLimiter.tryAcquire(client, rule);
        assertThat(fourth.allowed()).isFalse();
        assertThat(fourth.retryAfterSeconds()).isPositive();
    }

    @Test
    void tellsTheClientHowLongToWait() {
        String client = newClient();
        Rule rule = new Rule(1, Duration.ofSeconds(60));   // one request per minute
        rateLimiter.tryAcquire(client, rule);

        RateLimitResult rejected = rateLimiter.tryAcquire(client, rule);

        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfterSeconds()).isBetween(55L, 60L);
    }

    @Test
    void clientsDoNotAffectEachOther() {
        Rule rule = new Rule(1, Duration.ofHours(1));
        rateLimiter.tryAcquire(newClient(), rule);

        assertThat(rateLimiter.tryAcquire(newClient(), rule).allowed()).isTrue();
    }

    @Test
    void tokensComeBackOverTime() throws InterruptedException {
        String client = newClient();
        Rule rule = new Rule(2, Duration.ofSeconds(2));   // refills one token per second
        rateLimiter.tryAcquire(client, rule);
        rateLimiter.tryAcquire(client, rule);
        assertThat(rateLimiter.tryAcquire(client, rule).allowed()).isFalse();

        Thread.sleep(1100);

        assertThat(rateLimiter.tryAcquire(client, rule).allowed()).isTrue();
    }

    @Test
    void allowsTheRequestWhenRedisIsDown() {
        // Nothing listens on port 1, so every Redis call fails
        LettuceConnectionFactory brokenConnection = new LettuceConnectionFactory("localhost", 1);
        brokenConnection.afterPropertiesSet();
        brokenConnection.start();
        try {
            RateLimiter limiterWithoutRedis = new RateLimiter(
                    new StringRedisTemplate(brokenConnection), new ResilienceConfig().redisCircuitBreaker());

            RateLimitResult result = limiterWithoutRedis.tryAcquire("any-client", new Rule(1, Duration.ofHours(1)));

            assertThat(result.allowed()).isTrue();
        } finally {
            brokenConnection.destroy();
        }
    }

    @Test
    void stopsCallingRedisOnceTheCircuitBreakerOpens() {
        CircuitBreaker breaker = new ResilienceConfig().redisCircuitBreaker();
        LettuceConnectionFactory brokenConnection = new LettuceConnectionFactory("localhost", 1);
        brokenConnection.afterPropertiesSet();
        brokenConnection.start();
        try {
            RateLimiter limiter = new RateLimiter(new StringRedisTemplate(brokenConnection), breaker);
            Rule rule = new Rule(1, Duration.ofHours(1));

            for (int i = 0; i < 5; i++) {
                limiter.tryAcquire("any-client", rule);   // five failures open the breaker
            }
            assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

            RateLimitResult result = limiter.tryAcquire("any-client", rule);

            assertThat(result.allowed()).isTrue();
            assertThat(breaker.getMetrics().getNumberOfNotPermittedCalls()).isEqualTo(1);   // Redis was skipped
        } finally {
            brokenConnection.destroy();
        }
    }

    private String newClient() {
        return "test-" + UUID.randomUUID();
    }
}
