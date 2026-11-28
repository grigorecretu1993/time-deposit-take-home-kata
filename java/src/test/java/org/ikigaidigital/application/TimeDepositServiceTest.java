package org.ikigaidigital.application;

import org.ikigaidigital.TimeDepositCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TimeDepositServiceTest {

    @Test
    void retrievesThePersistenceReadModelUnchanged() {
        TimeDepositView expected = new TimeDepositView(
                1, "basic", new BigDecimal("1000.00"), 31, List.of());
        InMemoryPersistence persistence = new InMemoryPersistence(List.of(), List.of(expected));
        TimeDepositService service = new TimeDepositService(
                persistence, new TimeDepositCalculator());

        List<TimeDepositView> result = service.getAll();

        assertThat(result).containsExactly(expected);
    }

    @Test
    void calculatesAndPersistsAllLockedDepositsAsOneUseCase() {
        TimeDepositBalance basic = new TimeDepositBalance(
                1, "basic", new BigDecimal("1000.00"), 31);
        TimeDepositBalance ineligiblePremium = new TimeDepositBalance(
                2, "premium", new BigDecimal("2000.00"), 45);
        InMemoryPersistence persistence = new InMemoryPersistence(
                List.of(basic, ineligiblePremium), List.of());
        TimeDepositService service = new TimeDepositService(
                persistence, new TimeDepositCalculator());

        service.updateAllBalances();

        assertThat(persistence.persisted).extracting(TimeDepositBalance::balance)
                .containsExactly(new BigDecimal("1000.83"), new BigDecimal("2000.00"));
        assertThat(persistence.findForUpdateCalls).isOne();
        assertThat(persistence.updateCalls).isOne();
    }

    @Test
    void addsLegacyRoundedInterestToTheExactDecimalPrincipal() {
        TimeDepositBalance basic = new TimeDepositBalance(
                1, "basic", new BigDecimal("1000000000000000.01"), 31);
        TimeDepositBalance ineligible = new TimeDepositBalance(
                2, "basic", new BigDecimal("1000000000000000.01"), 30);
        InMemoryPersistence persistence = new InMemoryPersistence(
                List.of(basic, ineligible), List.of());
        TimeDepositService service = new TimeDepositService(
                persistence, new TimeDepositCalculator());

        service.updateAllBalances();

        assertThat(persistence.persisted).extracting(TimeDepositBalance::balance)
                .containsExactly(
                        new BigDecimal("1000833333333333.34"),
                        new BigDecimal("1000000000000000.01"));
    }

    private static final class InMemoryPersistence implements TimeDepositPersistence {
        private final List<TimeDepositBalance> deposits;
        private final List<TimeDepositView> views;
        private List<TimeDepositBalance> persisted = List.of();
        private int findForUpdateCalls;
        private int updateCalls;

        private InMemoryPersistence(
                List<TimeDepositBalance> deposits, List<TimeDepositView> views) {
            this.deposits = new ArrayList<>(deposits);
            this.views = views;
        }

        @Override
        public List<TimeDepositView> findAll() {
            return views;
        }

        @Override
        public List<TimeDepositBalance> findAllForUpdate() {
            findForUpdateCalls++;
            return deposits;
        }

        @Override
        public void updateBalances(List<TimeDepositBalance> updatedDeposits) {
            updateCalls++;
            persisted = List.copyOf(updatedDeposits);
        }
    }
}
