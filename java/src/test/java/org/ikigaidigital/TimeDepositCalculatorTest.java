package org.ikigaidigital;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class TimeDepositCalculatorTest {

    private final TimeDepositCalculator calculator = new TimeDepositCalculator();

    @ParameterizedTest
    @CsvSource({
            "basic,31,0.01,0.01", "basic,31,-1000.00,-1000.83",
            "basic,31,123.45,123.55", "Basic,31,1000.00,1000.00",
            "basic,-2147483648,1000.00,1000.00", "basic,2147483647,1000.00,1000.83",
            "student,2147483647,1000.00,1000.00",
            "basic,30,99999999999999999.99,99999999999999999.99",
            "basic,31,1000000000000000.01,1000833333333333.34"
    })
    void calculatesDecimalBalancesWithoutLosingPrincipal(
            String plan, int days, BigDecimal principal, BigDecimal expected) {
        assertThat(calculator.calculateBalance(principal, plan, days))
                .isEqualByComparingTo(expected);
    }

    @Test
    void ineligibleNonFiniteBalancesRetainLegacyBehaviour() {
        TimeDeposit infinite = new TimeDeposit(1, "basic", Double.POSITIVE_INFINITY, 30);
        TimeDeposit nan = new TimeDeposit(2, "unknown", Double.NaN, 100);
        calculator.updateBalance(List.of(infinite, nan));
        assertThat(infinite.getBalance()).isEqualTo(Double.POSITIVE_INFINITY);
        assertThat(nan.getBalance()).isNaN();
    }

    @ParameterizedTest(name = "{0} plan at day {1} changes 1000.00 to {2}")
    @MethodSource("planBoundaries")
    void appliesInterestOnlyAtTheCharacterizedPlanBoundaries(
            String planType, int days, double expectedBalance) {
        TimeDeposit deposit = new TimeDeposit(1, planType, 1_000.00, days);

        calculator.updateBalance(List.of(deposit));

        assertThat(deposit.getBalance()).isEqualTo(expectedBalance);
    }

    private static Stream<Arguments> planBoundaries() {
        return Stream.of(
                Arguments.of("basic", 29, 1_000.00),
                Arguments.of("basic", 30, 1_000.00),
                Arguments.of("basic", 31, 1_000.83),
                Arguments.of("student", 30, 1_000.00),
                Arguments.of("student", 31, 1_002.50),
                Arguments.of("student", 364, 1_002.50),
                Arguments.of("student", 365, 1_002.50),
                Arguments.of("student", 366, 1_000.00),
                Arguments.of("premium", 30, 1_000.00),
                Arguments.of("premium", 44, 1_000.00),
                Arguments.of("premium", 45, 1_000.00),
                Arguments.of("premium", 46, 1_004.17)
        );
    }

    @Test
    void calculatesTheOriginalBasicPlanExample() {
        TimeDeposit deposit = new TimeDeposit(1, "basic", 1_234_567.00, 45);

        calculator.updateBalance(List.of(deposit));

        assertThat(deposit.getBalance()).isEqualTo(1_235_595.81);
    }

    @ParameterizedTest(name = "basic balance {0} becomes {1}")
    @MethodSource("halfCentRoundingCases")
    void roundsInterestFromTheExactDoubleBeforeAddingItToTheBalance(
            double startingBalance, double expectedBalance) {
        TimeDeposit deposit = new TimeDeposit(1, "basic", startingBalance, 31);

        calculator.updateBalance(List.of(deposit));

        assertThat(deposit.getBalance()).isEqualTo(expectedBalance);
    }

    private static Stream<Arguments> halfCentRoundingCases() {
        // These values distinguish new BigDecimal(double) from BigDecimal.valueOf(double).
        return Stream.of(
                Arguments.of(6.00, 6.01),
                Arguments.of(18.00, 18.01),
                Arguments.of(30.00, 30.02)
        );
    }

    @Test
    void supportsZeroAndLargeValidBalances() {
        TimeDeposit zero = new TimeDeposit(1, "student", 0.00, 31);
        TimeDeposit large = new TimeDeposit(2, "premium", 999_999_999_999.99, 46);

        calculator.updateBalance(List.of(zero, large));

        assertThat(zero.getBalance()).isZero();
        assertThat(large.getBalance()).isEqualTo(1_004_166_666_666.66);
    }

    @Test
    void leavesUnknownPlanTypesWithoutInterest() {
        TimeDeposit deposit = new TimeDeposit(1, "gold", 1_000.00, 400);

        calculator.updateBalance(List.of(deposit));

        assertThat(deposit.getBalance()).isEqualTo(1_000.00);
    }

    @Test
    void acceptsAnEmptyList() {
        List<TimeDeposit> deposits = new ArrayList<>();

        calculator.updateBalance(deposits);

        assertThat(deposits).isEmpty();
    }

    @Test
    void updatesMixedPlansIndependentlyAndMutatesTheExistingObjectsOnly() {
        TimeDeposit basic = new TimeDeposit(10, "basic", 1_000.00, 31);
        TimeDeposit student = new TimeDeposit(11, "student", 2_000.00, 366);
        TimeDeposit premium = new TimeDeposit(12, "premium", 3_000.00, 46);
        List<TimeDeposit> deposits = new ArrayList<>(List.of(basic, student, premium));

        calculator.updateBalance(deposits);

        assertThat(deposits).containsExactly(basic, student, premium);
        assertThat(deposits).extracting(TimeDeposit::getBalance)
                .containsExactly(1_000.83, 2_000.00, 3_012.50);
        assertThat(deposits).extracting(TimeDeposit::getId).containsExactly(10, 11, 12);
        assertThat(deposits).extracting(TimeDeposit::getPlanType)
                .containsExactly("basic", "student", "premium");
        assertThat(deposits).extracting(TimeDeposit::getDays).containsExactly(31, 366, 46);
    }

    @Test
    void repeatedCallsUseThePreviouslyUpdatedBalance() {
        TimeDeposit basic = new TimeDeposit(1, "basic", 1_000.00, 31);
        TimeDeposit student = new TimeDeposit(2, "student", 1_000.00, 31);

        calculator.updateBalance(List.of(basic, student));
        calculator.updateBalance(List.of(basic, student));

        assertThat(basic.getBalance()).isEqualTo(1_001.6600000000001);
        assertThat(student.getBalance()).isEqualTo(1_005.01);
    }

    @Test
    void matchesTheIsolatedLegacyReferenceAcrossRepresentativeInputs() {
        List<TimeDeposit> actual = new ArrayList<>();
        List<TimeDeposit> expected = new ArrayList<>();
        String[] plans = {"basic", "student", "premium", "unknown", "Basic"};
        int[] days = {Integer.MIN_VALUE, 0, 29, 30, 31, 45, 46, 365, 366, Integer.MAX_VALUE};
        double[] balances = {-1000.00, 0.00, 0.01, 6.00, 18.00, 123.45, 1_234_567.00};
        int id = 1;

        for (String plan : plans) {
            for (int day : days) {
                for (double balance : balances) {
                    actual.add(new TimeDeposit(id, plan, balance, day));
                    expected.add(new TimeDeposit(id, plan, balance, day));
                    id++;
                }
            }
        }

        calculator.updateBalance(actual);
        LegacyReferenceCalculator.updateBalance(expected);

        assertThat(actual).extracting(TimeDeposit::getBalance)
                .containsExactlyElementsOf(expected.stream().map(TimeDeposit::getBalance).toList());
    }

    /**
     * Test-only snapshot of the original implementation. Explicit examples above prevent this
     * differential check from merely repeating a production mistake.
     */
    private static final class LegacyReferenceCalculator {
        private LegacyReferenceCalculator() {
        }

        private static void updateBalance(List<TimeDeposit> deposits) {
            for (TimeDeposit deposit : deposits) {
                double interest = 0;
                if (deposit.getDays() > 30) {
                    if (deposit.getPlanType().equals("student")) {
                        if (deposit.getDays() < 366) {
                            interest += deposit.getBalance() * 0.03 / 12;
                        }
                    } else if (deposit.getPlanType().equals("premium")) {
                        if (deposit.getDays() > 45) {
                            interest += deposit.getBalance() * 0.05 / 12;
                        }
                    } else if (deposit.getPlanType().equals("basic")) {
                        interest += deposit.getBalance() * 0.01 / 12;
                    }
                }
                double roundedInterest = new BigDecimal(interest)
                        .setScale(2, RoundingMode.HALF_UP)
                        .doubleValue();
                deposit.setBalance(deposit.getBalance() + roundedInterest);
            }
        }
    }
}
