package com.muster.mieterstrom.metering.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GenerationStateRepository extends JpaRepository<GenerationStateEntity, Short> {}
