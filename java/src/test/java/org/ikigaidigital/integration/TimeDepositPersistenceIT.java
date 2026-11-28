package org.ikigaidigital.integration;

import org.ikigaidigital.application.TimeDepositService;
import org.ikigaidigital.application.TimeDepositView;
import org.ikigaidigital.integration.support.TimeDepositFixture.StoredDeposit;
import org.ikigaidigital.integration.support.TimeDepositFixture.StoredWithdrawal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimeDepositPersistenceIT extends AbstractPostgresIT {

    @Autowired
    private TimeDepositService service;

    @Test
    void retrievesDepositsWithNoOrMultipleWithdrawalsWithoutDuplicates() {
        fixture.givenDeposit(2, "student", 365, "2000.10");
        fixture.givenDeposit(1, "basic", 31, "1000.00");
        fixture.givenWithdrawal(2, 1, "25.50", LocalDate.of(2026, 11, 15));
        fixture.givenWithdrawal(1, 1, "100.00", LocalDate.of(2026, 11, 1));

        List<TimeDepositView> deposits = service.getAll();

        assertThat(deposits).extracting(TimeDepositView::id).containsExactly(1, 2);
        assertThat(deposits.get(0).balance()).isEqualByComparingTo("1000.00");
        assertThat(deposits.get(0).withdrawals()).hasSize(2);
        assertThat(deposits.get(0).withdrawals()).extracting(withdrawal -> withdrawal.id())
                .containsExactly(1, 2);
        assertThat(deposits.get(0).withdrawals().get(1).amount())
                .isEqualByComparingTo("25.50");
        assertThat(deposits.get(0).withdrawals().get(1).date())
                .isEqualTo(LocalDate.of(2026, 11, 15));
        assertThat(deposits.get(1).withdrawals()).isEmpty();
    }

    @Test
    void updatesMixedPlansRepeatedlyWithoutChangingOtherData() {
        fixture.givenDeposit(1, "basic", 31, "1000.00");
        fixture.givenDeposit(2, "student", 366, "2000.00");
        fixture.givenDeposit(3, "premium", 46, "3000.00");
        fixture.givenWithdrawal(1, 1, "100.00", LocalDate.of(2026, 11, 1));
        StoredDeposit original = fixture.storedDeposit(1);
        List<StoredWithdrawal> withdrawals = fixture.withdrawalsFor(1);

        service.updateAllBalances();

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("1000.83");
        assertThat(fixture.balanceOf(2)).isEqualByComparingTo("2000.00");
        assertThat(fixture.balanceOf(3)).isEqualByComparingTo("3012.50");
        assertThat(fixture.storedDeposit(1))
                .usingRecursiveComparison()
                .ignoringFields("balance")
                .isEqualTo(original);
        assertThat(fixture.withdrawalsFor(1)).isEqualTo(withdrawals);

        service.updateAllBalances();

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("1001.66");
        assertThat(fixture.balanceOf(2)).isEqualByComparingTo("2000.00");
        assertThat(fixture.balanceOf(3)).isEqualByComparingTo("3025.05");
    }

    @Test
    void updatingAnEmptyDatabaseIsASuccessfulNoOp() {
        service.updateAllBalances();

        assertThat(fixture.depositCount()).isZero();
    }

    @Test
    void preservesExactLargePrincipalWhenDepositIsIneligible() {
        fixture.givenDeposit(1, "basic", 30, "1000000000000000.01");

        service.updateAllBalances();

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("1000000000000000.01");
    }

    @Test
    void preservesMaximumDatabasePrincipalWhenDepositIsIneligible() {
        fixture.givenDeposit(1, "basic", 30, "99999999999999999.99");

        service.updateAllBalances();

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("99999999999999999.99");
    }

    @Test
    void addsLegacyRoundedInterestToExactLargePrincipal() {
        fixture.givenDeposit(1, "basic", 31, "1000000000000000.01");

        service.updateAllBalances();

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("1000833333333333.34");
    }

    @Test
    void rollsBackEveryBalanceWhenOneUpdatedValueExceedsDatabasePrecision() {
        fixture.givenDeposit(1, "basic", 31, "1000.00");
        fixture.givenDeposit(2, "basic", 31, "99999999999999999.99");

        assertThatThrownBy(service::updateAllBalances).isInstanceOf(DataAccessException.class);

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("1000.00");
        assertThat(fixture.balanceOf(2)).isEqualByComparingTo("99999999999999999.99");
    }
}
