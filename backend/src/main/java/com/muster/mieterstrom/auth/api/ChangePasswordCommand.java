package com.muster.mieterstrom.auth.api;

public record ChangePasswordCommand(String currentPassword, String newPassword, String confirmPassword) {}
