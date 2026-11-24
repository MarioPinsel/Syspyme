package com.syspyme.security;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private record Bucket(int count, long resetAt) {
    }

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final int max;

    public RateLimitFilter(ObjectMapper objectMapper, @Value("${app.rate-limit.max:30}") int max) {
        this.objectMapper = objectMapper;
        this.max = max;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !("POST".equalsIgnoreCase(request.getMethod())
                && (path.equals("/auth/login")
                        || path.equals("/auth/verify")
                        || path.equals("/auth/verify-login")
                        || path.equals("/auth/registerEmpresa")));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getRequestURI() + ":" + request.getRemoteAddr();
        long now = System.currentTimeMillis();

        Bucket bucket = buckets.compute(key, (ignored, current) -> {
            if (current == null || current.resetAt() <= now) {
                return new Bucket(1, now + 15 * 60 * 1000);
            }
            return new Bucket(current.count() + 1, current.resetAt());
        });

        if (bucket.count() > max) {
            long retryAfter = Math.max(1, (bucket.resetAt() - now) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(),
                    Map.of("error", "Demasiados intentos. Intenta de nuevo más tarde."));
            return;
        }

        chain.doFilter(request, response);
    }
}
