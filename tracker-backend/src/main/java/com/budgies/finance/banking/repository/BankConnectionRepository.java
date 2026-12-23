package com.budgies.finance.banking.repository;

import com.budgies.finance.banking.model.BankConnection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BankConnectionRepository extends JpaRepository<BankConnection, UUID> {

    Optional<BankConnection> findByUser_IdAndProvider(UUID userId, String provider);

    Optional<BankConnection> findByIdAndUser_Id(UUID connectionId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select bankConnection from BankConnection bankConnection "
            + "where bankConnection.id = :connectionId and bankConnection.user.id = :userId")
    Optional<BankConnection> findForUpdate(
            @Param("connectionId") UUID connectionId,
            @Param("userId") UUID userId
    );

    List<BankConnection> findAllByUser_IdOrderByCreatedAtAsc(UUID userId);
}
