package com.muster.mieterstrom.billing.internal;

import com.muster.mieterstrom.billing.domain.TariffRate;
import com.muster.mieterstrom.billing.domain.TariffValidator;
import com.muster.mieterstrom.billing.persistence.TariffEntity;
import com.muster.mieterstrom.billing.persistence.TariffRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(50)
public class TariffStartupValidator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TariffStartupValidator.class);

    private final TariffRepository tariffRepository;

    public TariffStartupValidator(TariffRepository tariffRepository) {
        this.tariffRepository = tariffRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<TariffRate> tariffs = tariffRepository.findAllByOrderByValidFromAsc().stream()
                .map(TariffEntity::toDomain)
                .toList();
        TariffValidator.validate(tariffs);
        log.info("Validated {} tariff rows against Mieterstrom 90% cap and contiguity invariants", tariffs.size());
    }
}
