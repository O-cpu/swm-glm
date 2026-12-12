package com.muster.mieterstrom.billing.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TariffRepository extends JpaRepository<TariffEntity, UUID> {

    List<TariffEntity> findAllByOrderByValidFromAsc();
}
