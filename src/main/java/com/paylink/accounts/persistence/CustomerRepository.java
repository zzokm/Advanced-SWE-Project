package com.paylink.accounts.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<CustomerEntity, UUID> {

    boolean existsByPhone(String phone);

    Optional<CustomerEntity> findByPhone(String phone);

    Optional<CustomerEntity> findFirstByEmailIgnoreCase(String email);
}
