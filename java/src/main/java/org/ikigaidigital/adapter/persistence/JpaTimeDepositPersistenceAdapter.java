package org.ikigaidigital.adapter.persistence;

import org.ikigaidigital.application.TimeDepositBalance;
import org.ikigaidigital.application.TimeDepositPersistence;
import org.ikigaidigital.application.TimeDepositView;
import org.ikigaidigital.application.WithdrawalView;
import org.springframework.stereotype.Component;

import java.util.List;
import java.math.BigDecimal;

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
    public List<TimeDepositBalance> findAllForUpdate() {
        return repository.findAllForUpdate().stream()
                .map(entity -> new TimeDepositBalance(
                        entity.getId(),
                        entity.getPlanType(),
                        entity.getBalance(),
                        entity.getDays()))
                .toList();
    }

    @Override
    public void updateBalance(int id, BigDecimal balance) {
        repository.getReferenceById(id).setBalance(balance);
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
