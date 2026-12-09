package com.payment.ledger_api.repository;

import com.payment.ledger_api.domain.Account;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByAccountReference(String accountReference);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from Account account where account.accountReference = :reference")
    Optional<Account> findByReferenceForUpdate(@Param("reference") String reference);
}
