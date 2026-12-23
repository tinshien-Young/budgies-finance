package com.budgies.finance.transaction.repository;

import com.budgies.finance.transaction.model.FinancialTransaction;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.LocalDate;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, UUID> {

    List<FinancialTransaction> findAllByAccountUserIdOrderByTransactionDateDescCreatedAtDesc(UUID userId);

    @EntityGraph(attributePaths = {"account", "category"})
    List<FinancialTransaction> findAllByAccountUserIdAndExternalProvider(UUID userId, String externalProvider);

    @EntityGraph(attributePaths = {"account", "category"})
    Optional<FinancialTransaction> findByIdAndAccountUserId(UUID transactionId, UUID userId);

    boolean existsByCategory_Id(UUID categoryId);

    @Query("""
            select coalesce(sum(-t.amount), 0)
            from FinancialTransaction t
            where t.account.user.id = :userId
              and t.category.id = :categoryId
              and t.amount < 0
              and t.transactionDate between :startDate and :endDate
            """)
    BigDecimal sumExpenseForCategoryAndPeriod(
            @Param("userId") UUID userId,
            @Param("categoryId") UUID categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            select coalesce(sum(-t.amount), 0)
            from FinancialTransaction t
            where t.account.user.id = :userId
              and t.account.currency = :currency
              and t.category.id = :categoryId
              and t.amount < 0
              and t.transactionDate between :startDate and :endDate
            """)
    BigDecimal sumExpenseForCategoryPeriodAndCurrency(
            @Param("userId") UUID userId, @Param("currency") String currency,
            @Param("categoryId") UUID categoryId,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    interface PlanningTotal {
        String getCategoryName();
        BigDecimal getIncome();
        BigDecimal getExpenses();
        Long getTransactionCount();
    }

    @Query("""
            select c.name as categoryName,
                   sum(case when t.amount > 0 then t.amount else 0 end) as income,
                   sum(case when t.amount < 0 then -t.amount else 0 end) as expenses,
                   count(t) as transactionCount
            from FinancialTransaction t left join t.category c
            where t.account.user.id = :userId
              and t.account.currency = :currency
              and t.transactionDate between :startDate and :endDate
            group by c.name
            """)
    List<PlanningTotal> summarizeForGoalPlan(
            @Param("userId") UUID userId, @Param("currency") String currency,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    @Modifying(flushAutomatically = true)
    @Query("update FinancialTransaction t set t.category = null where t.category.id = :categoryId")
    int clearCategory(@Param("categoryId") UUID categoryId);

    @Modifying(flushAutomatically = true)
    @Query("delete from FinancialTransaction t where t.account.id = :accountId")
    int deleteAllByAccountId(@Param("accountId") UUID accountId);
}
