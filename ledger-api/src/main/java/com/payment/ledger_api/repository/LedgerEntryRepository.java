package com.payment.ledger_api.repository;

import com.payment.ledger_api.domain.LedgerEntry;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByAccountIdOrderByCreatedAtDesc(UUID accountId);

    @Query("select entry from LedgerEntry entry where entry.transaction.id = :transactionId order by entry.createdAt asc")
    List<LedgerEntry> findByTransactionIdOrderByCreatedAtAsc(@Param("transactionId") UUID transactionId);

    @Query(value = """
            select coalesce(sum(case when entry_type = 'CREDIT' then amount else -amount end), 0)
            from ledger_entries where account_id = :accountId
            """, nativeQuery = true)
    BigDecimal balanceForAccount(@Param("accountId") UUID accountId);
}
