package org.ikigaidigital;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public class TimeDepositCalculator {
    public void updateBalance(List<TimeDeposit> xs) {
        for (TimeDeposit deposit : xs) {
            double annualRate = InterestPlanPolicy.annualRateFor(
                    deposit.getPlanType(), deposit.getDays());
            double interest = deposit.getBalance() * annualRate / 12;
            double roundedInterest = new BigDecimal(interest)
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
            deposit.setBalance(deposit.getBalance() + roundedInterest);
        }
    }
}
