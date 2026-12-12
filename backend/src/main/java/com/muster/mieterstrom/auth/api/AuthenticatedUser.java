package com.muster.mieterstrom.auth.api;

import java.util.UUID;

public record AuthenticatedUser(UUID userId, String username, String role) {}
