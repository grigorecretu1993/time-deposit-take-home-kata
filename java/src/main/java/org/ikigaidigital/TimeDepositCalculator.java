package org.ikigaidigital;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public class TimeDepositCalculator {
    public void updateBalance(List<TimeDeposit> xs) {
        for (TimeDeposit deposit : xs) {
            BigDecimal roundedInterest = calculateRoundedInterest(
                    deposit.getBalance(), deposit.getPlanType(), deposit.getDays());
            deposit.setBalance(deposit.getBalance() + roundedInterest.doubleValue());
        }
    }

    public BigDecimal calculateRoundedInterest(double balance, String planType, int days) {
        double annualRate = InterestPlanPolicy.annualRateFor(planType, days);
        double interest = balance * annualRate / 12;
        return new BigDecimal(interest).setScale(2, RoundingMode.HALF_UP);
    }
}
