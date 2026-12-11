package com.paylink.fraud.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountBlockRepository extends JpaRepository<AccountBlockEntity, UUID> {}
