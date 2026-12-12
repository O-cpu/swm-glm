package com.muster.mieterstrom.catchup;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("catchUp")
public class CatchUpReadinessHealthIndicator implements HealthIndicator {

    private final CatchUpCoordinator catchUpCoordinator;

    public CatchUpReadinessHealthIndicator(CatchUpCoordinator catchUpCoordinator) {
        this.catchUpCoordinator = catchUpCoordinator;
    }

    @Override
    public Health health() {
        if (catchUpCoordinator.hasCompletedOnce()) {
            return Health.up().build();
        }
        return Health.down()
                .withDetail("reason", "Initial catchUp has not completed yet")
                .build();
    }
}
