package org.ikigaidigital.application;

import java.math.BigDecimal;

public record TimeDepositBalance(
        int id,
        String planType,
        BigDecimal balance,
        int days) {
}
