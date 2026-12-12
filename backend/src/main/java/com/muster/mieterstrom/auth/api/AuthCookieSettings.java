package com.muster.mieterstrom.auth.api;

public record AuthCookieSettings(boolean secure, long refreshTokenTtlSeconds) {}
