package com.budgies.finance.account.repository;

import com.budgies.finance.account.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findFirstByUser_IdAndNameIgnoreCaseOrderById(UUID userId, String name);

    List<Account> findAllByUser_IdOrderByNameAsc(UUID userId);

    List<Account> findAllByUser_IdAndExternalProvider(UUID userId, String externalProvider);

    long countByUser_IdAndExternalProvider(UUID userId, String externalProvider);

    Optional<Account> findByIdAndUser_Id(UUID accountId, UUID userId);

    boolean existsByUser_IdAndNameIgnoreCase(UUID userId, String name);

    boolean existsByUser_IdAndNameIgnoreCaseAndIdNot(UUID userId, String name, UUID accountId);
}
