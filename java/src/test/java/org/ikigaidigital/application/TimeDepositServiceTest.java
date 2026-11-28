package org.ikigaidigital.application;

import org.ikigaidigital.TimeDeposit;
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
        TimeDeposit basic = new TimeDeposit(1, "basic", 1_000.00, 31);
        TimeDeposit ineligiblePremium = new TimeDeposit(2, "premium", 2_000.00, 45);
        InMemoryPersistence persistence = new InMemoryPersistence(
                List.of(basic, ineligiblePremium), List.of());
        TimeDepositService service = new TimeDepositService(
                persistence, new TimeDepositCalculator());

        service.updateAllBalances();

        assertThat(persistence.persisted).containsExactly(basic, ineligiblePremium);
        assertThat(persistence.persisted).extracting(TimeDeposit::getBalance)
                .containsExactly(1_000.83, 2_000.00);
        assertThat(persistence.findForUpdateCalls).isOne();
        assertThat(persistence.updateCalls).isOne();
    }

    private static final class InMemoryPersistence implements TimeDepositPersistence {
        private final List<TimeDeposit> deposits;
        private final List<TimeDepositView> views;
        private List<TimeDeposit> persisted = List.of();
        private int findForUpdateCalls;
        private int updateCalls;

        private InMemoryPersistence(List<TimeDeposit> deposits, List<TimeDepositView> views) {
            this.deposits = new ArrayList<>(deposits);
            this.views = views;
        }

        @Override
        public List<TimeDepositView> findAll() {
            return views;
        }

        @Override
        public List<TimeDeposit> findAllForUpdate() {
            findForUpdateCalls++;
            return deposits;
        }

        @Override
        public void updateBalances(List<TimeDeposit> updatedDeposits) {
            updateCalls++;
            persisted = List.copyOf(updatedDeposits);
        }
    }
}
