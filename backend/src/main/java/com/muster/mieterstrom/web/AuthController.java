package com.muster.mieterstrom.web;

import com.muster.mieterstrom.auth.api.AuthCookieSettings;
import com.muster.mieterstrom.auth.api.AuthService;
import com.muster.mieterstrom.auth.api.AuthTokens;
import com.muster.mieterstrom.auth.api.AuthenticatedUser;
import com.muster.mieterstrom.auth.api.ChangePasswordCommand;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.web.api.AuthApi;
import com.muster.mieterstrom.web.dto.ChangePasswordRequest;
import com.muster.mieterstrom.web.dto.LoginRequest;
import com.muster.mieterstrom.web.dto.MeResponse;
import com.muster.mieterstrom.web.dto.RefreshRequest;
import com.muster.mieterstrom.web.dto.TokenResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@RestController
public class AuthController implements AuthApi {

    public static final String REFRESH_COOKIE_NAME = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/v1/auth";
    private static final String BODY_DELIVERY = "body";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public ResponseEntity<TokenResponse> login(LoginRequest loginRequest, @Nullable String xTokenDelivery) {
        boolean bodyDelivery = resolveBodyDelivery(xTokenDelivery);
        String remoteAddress = currentRequest().getRemoteAddr();
        AuthTokens tokens = authService.login(loginRequest.getUsername(), loginRequest.getPassword(), remoteAddress);
        return buildTokenResponse(tokens, bodyDelivery);
    }

    @Override
    @PostMapping(
            value = "/api/v1/auth/refresh",
            produces = {"application/json", "application/problem+json"})
    public ResponseEntity<TokenResponse> refresh(
            @RequestHeader(value = "X-Token-Delivery", required = false) @Nullable String xTokenDelivery,
            // No bean validation on purpose: spec 11.2 answers any bad refresh token with 401, not 400.
            @RequestBody(required = false) @Nullable RefreshRequest refreshRequest) {
        boolean bodyDelivery = resolveBodyDelivery(xTokenDelivery);
        String rawRefreshToken = bodyDelivery
                ? (refreshRequest != null ? refreshRequest.getRefreshToken() : null)
                : extractRefreshCookie(currentRequest());
        AuthTokens tokens = authService.refresh(rawRefreshToken);
        return buildTokenResponse(tokens, bodyDelivery);
    }

    @Override
    @PostMapping(
            value = "/api/v1/auth/logout",
            produces = {"application/problem+json"})
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "X-Token-Delivery", required = false) @Nullable String xTokenDelivery,
            @RequestBody(required = false) @Nullable RefreshRequest refreshRequest) {
        boolean bodyDelivery = resolveBodyDelivery(xTokenDelivery);
        String rawRefreshToken = bodyDelivery
                ? (refreshRequest != null ? refreshRequest.getRefreshToken() : null)
                : extractRefreshCookie(currentRequest());
        authService.logout(rawRefreshToken);

        ResponseCookie cleared = buildRefreshCookie("", Duration.ZERO);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .build();
    }

    @Override
    public ResponseEntity<Void> changePassword(ChangePasswordRequest changePasswordRequest) {
        AuthenticatedUser user = authService.getCurrentUser();
        authService.changePassword(
                user,
                new ChangePasswordCommand(
                        changePasswordRequest.getCurrentPassword(),
                        changePasswordRequest.getNewPassword(),
                        changePasswordRequest.getConfirmPassword()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<MeResponse> getMe() {
        AuthenticatedUser user = authService.getCurrentUser();
        MeResponse body = new MeResponse(user.username(), MeResponse.RoleEnum.fromValue(user.role()));
        return ResponseEntity.ok(body);
    }

    private ResponseEntity<TokenResponse> buildTokenResponse(AuthTokens tokens, boolean bodyDelivery) {
        TokenResponse response =
                new TokenResponse(tokens.accessToken(), TokenResponse.TokenTypeEnum.BEARER, tokens.expiresInSeconds());
        if (bodyDelivery) {
            response.setRefreshToken(tokens.refreshToken());
            return ResponseEntity.ok(response);
        }
        ResponseCookie cookie =
                buildRefreshCookie(tokens.refreshToken(), Duration.ofSeconds(tokens.refreshTokenMaxAgeSeconds()));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    private ResponseCookie buildRefreshCookie(String value, Duration maxAge) {
        AuthCookieSettings settings = authService.cookieSettings();
        return ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(settings.secure())
                .sameSite("Lax")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }

    private static boolean resolveBodyDelivery(@Nullable String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return false;
        }
        if (BODY_DELIVERY.equals(headerValue)) {
            return true;
        }
        throw ApiProblemException.badRequest("Unsupported X-Token-Delivery value.");
    }

    @Nullable private static String extractRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (REFRESH_COOKIE_NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private static HttpServletRequest currentRequest() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        return attributes.getRequest();
    }
}
