package com.muster.mieterstrom.auth.api;

public interface AuthService {

    AuthTokens login(String username, String password, String remoteAddress);

    AuthTokens refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);

    void changePassword(AuthenticatedUser user, ChangePasswordCommand command);

    AuthenticatedUser getCurrentUser();

    AuthCookieSettings cookieSettings();
}
