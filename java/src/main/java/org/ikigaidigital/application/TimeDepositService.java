package org.ikigaidigital.application;

import org.ikigaidigital.TimeDepositCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
        // Each request is one interest cycle; days and withdrawals deliberately remain unchanged.
        List<TimeDepositBalance> deposits = persistence.findAllForUpdate();
        for (TimeDepositBalance deposit : deposits) {
            BigDecimal balance = calculator.calculateBalance(
                    deposit.balance(), deposit.planType(), deposit.days());
            if (balance.compareTo(deposit.balance()) != 0) {
                persistence.updateBalance(deposit.id(), balance);
            }
        }
    }
}
