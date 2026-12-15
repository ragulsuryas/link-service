package com.urlshortener.link.config;

import com.urlshortener.link.config.RateLimitProperties.Rule;
import com.urlshortener.link.exception.RateLimitExceededException;
import com.urlshortener.link.service.RateLimitResult;
import com.urlshortener.link.service.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// Runs before the controller. Decides which limit applies to a request and rejects it when the client is over it.
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final String CREATE_LINK_PATH = "/api/v1/links";
    private static final String AUTH_PATH_PREFIX = "/api/v1/auth/";

    private final RateLimiter rateLimiter;
    private final RateLimitProperties properties;

    public RateLimitInterceptor(RateLimiter rateLimiter, RateLimitProperties properties) {
        this.rateLimiter = rateLimiter;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!properties.enabled()) {
            return true;
        }

        Optional<Limit> limit = limitFor(request);
        if (limit.isPresent()) {
            check(limit.get());
        }
        return true;
    }

    private void check(Limit limit) {
        RateLimitResult result = rateLimiter.tryAcquire(limit.clientKey(), limit.rule());
        if (!result.allowed()) {
            throw new RateLimitExceededException(result.retryAfterSeconds());
        }
    }

    // Which limit, if any, applies to this request
    private Optional<Limit> limitFor(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return Optional.empty();
        }

        String path = request.getRequestURI();
        if (path.startsWith(AUTH_PATH_PREFIX)) {
            return Optional.of(new Limit("auth:" + clientIp(request), properties.auth()));
        }
        if (path.equals(CREATE_LINK_PATH)) {
            return Optional.of(createLinkLimit(request));
        }
        return Optional.empty();
    }

    // Logged-in users are counted by user, everyone else by IP address
    private Limit createLinkLimit(HttpServletRequest request) {
        Optional<String> userId = loggedInUserId();
        if (userId.isPresent()) {
            return new Limit("user-create:" + userId.get(), properties.userCreate());
        }
        return new Limit("anonymous-create:" + clientIp(request), properties.anonymousCreate());
    }

    private Optional<String> loggedInUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            return Optional.of(jwtAuthentication.getToken().getSubject());
        }
        return Optional.empty();
    }

    // TODO: behind a proxy or load balancer this is the proxy's address. When we deploy, read the
    //  forwarded address, and only trust it from our own proxy, or clients could fake it.
    private String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    private record Limit(String clientKey, Rule rule) {
    }
}
