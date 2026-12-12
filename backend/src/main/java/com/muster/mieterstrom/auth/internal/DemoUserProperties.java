package com.muster.mieterstrom.auth.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "demo.user")
public record DemoUserProperties(String username, String password) {}
