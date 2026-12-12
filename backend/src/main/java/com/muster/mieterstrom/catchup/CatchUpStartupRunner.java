package com.muster.mieterstrom.catchup;

import java.time.Clock;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(200)
public class CatchUpStartupRunner implements ApplicationRunner {

    private final CatchUpCoordinator catchUpCoordinator;
    private final Clock clock;

    public CatchUpStartupRunner(CatchUpCoordinator catchUpCoordinator, Clock clock) {
        this.catchUpCoordinator = catchUpCoordinator;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        catchUpCoordinator.catchUp(clock);
    }
}
