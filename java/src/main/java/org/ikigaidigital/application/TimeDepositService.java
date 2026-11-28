package org.ikigaidigital.application;

import org.ikigaidigital.TimeDepositCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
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
        List<TimeDepositBalance> updatedBalances = new ArrayList<>();
        for (TimeDepositBalance deposit : deposits) {
            BigDecimal interest = calculator.calculateRoundedInterest(
                    deposit.balance().doubleValue(), deposit.planType(), deposit.days());
            if (interest.signum() != 0) {
                updatedBalances.add(deposit.withBalance(deposit.balance().add(interest)));
            }
        }
        persistence.updateBalances(updatedBalances);
    }
}
