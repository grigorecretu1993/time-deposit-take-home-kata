package org.ikigaidigital.application;

import org.ikigaidigital.TimeDeposit;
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
        List<TimeDeposit> deposits = persistence.findAllForUpdate();
        calculator.updateBalance(deposits);
        persistence.updateBalances(deposits);
    }
}
