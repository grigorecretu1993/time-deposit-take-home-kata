package org.ikigaidigital.application;

import java.math.BigDecimal;

public record TimeDepositBalance(
        int id,
        String planType,
        BigDecimal balance,
        int days) {

    public TimeDepositBalance withBalance(BigDecimal updatedBalance) {
        return new TimeDepositBalance(id, planType, updatedBalance, days);
    }
}
