package org.ikigaidigital.adapter.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

interface SpringDataTimeDepositRepository extends JpaRepository<TimeDepositEntity, Integer> {

    @Query("""
            select distinct deposit
            from TimeDepositEntity deposit
            left join fetch deposit.withdrawals
            order by deposit.id
            """)
    List<TimeDepositEntity> findAllWithWithdrawals();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select deposit from TimeDepositEntity deposit order by deposit.id")
    List<TimeDepositEntity> findAllForUpdate();

    @Modifying
    @Query("update TimeDepositEntity deposit set deposit.balance = :balance where deposit.id = :id")
    void updateBalance(@Param("id") int id, @Param("balance") BigDecimal balance);
}
