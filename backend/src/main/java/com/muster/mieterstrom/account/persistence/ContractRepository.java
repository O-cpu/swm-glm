package com.muster.mieterstrom.account.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContractRepository extends JpaRepository<ContractEntity, UUID> {}
