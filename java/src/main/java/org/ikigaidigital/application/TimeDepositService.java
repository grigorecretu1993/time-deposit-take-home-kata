package org.ikigaidigital.application;

import org.ikigaidigital.TimeDepositCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TimeDepositService {

    private final TimeDepositPersistence persistence;
    private final TimeDepositCalculator calculator;

    public TimeDepositService(
            TimeDepositPersistence persistence,
            TimeDepositCalculator calculator) {
        this.persistence = persistence;
        this.calculator = calculator;
    }

    @Transactional(readOnly = true)
    public List<TimeDepositView> getAll() {
        return persistence.findAll();
    }

    @Transactional
    public void updateAllBalances() {
        List<TimeDepositBalance> deposits = persistence.findAllForUpdate();
        List<TimeDepositBalance> updatedBalances = deposits.stream()
                .map(deposit -> deposit.withBalance(deposit.balance().add(
                        calculator.calculateRoundedInterest(
                                deposit.balance().doubleValue(),
                                deposit.planType(),
                                deposit.days()))))
                .toList();
        persistence.updateBalances(updatedBalances);
    }
}
