package org.ikigaidigital;

import java.util.function.IntPredicate;

enum InterestPlanPolicy {
    BASIC("basic", 0.01, days -> days > 30),
    STUDENT("student", 0.03, days -> days > 30 && days < 366),
    PREMIUM("premium", 0.05, days -> days > 45);

    private final String planType;
    private final double annualRate;
    private final IntPredicate eligibleDays;

    InterestPlanPolicy(String planType, double annualRate, IntPredicate eligibleDays) {
        this.planType = planType;
        this.annualRate = annualRate;
        this.eligibleDays = eligibleDays;
    }

    private boolean appliesTo(String candidatePlanType, int days) {
        return candidatePlanType.equals(planType) && eligibleDays.test(days);
    }

    static double annualRateFor(String planType, int days) {
        if (days <= 30) {
            return 0;
        }
        for (InterestPlanPolicy policy : values()) {
            if (policy.appliesTo(planType, days)) {
                return policy.annualRate;
            }
        }
        return 0;
    }
}
