package com.muster.mieterstrom.account.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeterRepository extends JpaRepository<MeterEntity, UUID> {}
