package org.ikigaidigital.adapter.persistence;

import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.application.TimeDepositPersistence;
import org.ikigaidigital.application.TimeDepositView;
import org.ikigaidigital.application.WithdrawalView;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
class JpaTimeDepositPersistenceAdapter implements TimeDepositPersistence {

    private final SpringDataTimeDepositRepository repository;

    JpaTimeDepositPersistenceAdapter(SpringDataTimeDepositRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<TimeDepositView> findAll() {
        return repository.findAllWithWithdrawals().stream()
                .map(JpaTimeDepositPersistenceAdapter::toView)
                .toList();
    }

    @Override
    public List<TimeDeposit> findAllForUpdate() {
        return repository.findAllForUpdate().stream()
                .map(entity -> new TimeDeposit(
                        entity.getId(),
                        entity.getPlanType(),
                        entity.getBalance().doubleValue(),
                        entity.getDays()))
                .toList();
    }

    @Override
    public void updateBalances(List<TimeDeposit> deposits) {
        for (TimeDeposit deposit : deposits) {
            BigDecimal storedBalance = BigDecimal.valueOf(deposit.getBalance())
                    .setScale(2, RoundingMode.HALF_UP);
            repository.updateBalance(deposit.getId(), storedBalance);
        }
    }

    private static TimeDepositView toView(TimeDepositEntity entity) {
        List<WithdrawalView> withdrawals = entity.getWithdrawals().stream()
                .map(withdrawal -> new WithdrawalView(
                        withdrawal.getId(),
                        entity.getId(),
                        withdrawal.getAmount(),
                        withdrawal.getDate()))
                .toList();
        return new TimeDepositView(
                entity.getId(),
                entity.getPlanType(),
                entity.getBalance(),
                entity.getDays(),
                withdrawals);
    }
}
