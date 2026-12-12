package com.muster.mieterstrom.auth.internal;

import com.muster.mieterstrom.auth.domain.InMemoryRateLimiter;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.shared.ProblemResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> AUTH_LIMITED_PATHS = Set.of("/api/v1/auth/login", "/api/v1/auth/refresh");
    private static final Set<String> WRITE_LIMITED_PATHS =
            Set.of("/api/v1/auth/password", "/api/v1/account/payment-details", "/api/v1/account/termination");

    private final InMemoryRateLimiter rateLimiter;
    private final AuthProperties authProperties;
    private final ProblemResponseWriter problemResponseWriter;

    public RateLimitFilter(
            InMemoryRateLimiter rateLimiter,
            AuthProperties authProperties,
            ProblemResponseWriter problemResponseWriter) {
        this.rateLimiter = rateLimiter;
        this.authProperties = authProperties;
        this.problemResponseWriter = problemResponseWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        Duration window = Duration.ofSeconds(authProperties.rateLimit().windowSeconds());
        String clientIp = request.getRemoteAddr();

        InMemoryRateLimiter.Decision decision = null;
        if (AUTH_LIMITED_PATHS.contains(path)) {
            decision = rateLimiter.tryAcquire(
                    "auth:" + clientIp, authProperties.rateLimit().authMaxRequests(), window);
        } else if (WRITE_LIMITED_PATHS.contains(path)) {
            decision = rateLimiter.tryAcquire(
                    "write:" + clientIp, authProperties.rateLimit().writeMaxRequests(), window);
        }

        if (decision != null && !decision.allowed()) {
            problemResponseWriter.write(
                    request, response, ApiProblemException.rateLimited(decision.retryAfterSeconds()));
            return;
        }

        filterChain.doFilter(request, response);
    }
}
