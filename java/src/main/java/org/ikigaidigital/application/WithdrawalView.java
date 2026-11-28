package org.ikigaidigital.application;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WithdrawalView(int id, int timeDepositId, BigDecimal amount, LocalDate date) {
}
