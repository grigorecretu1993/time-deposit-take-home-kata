package org.ikigaidigital.integration;

import org.ikigaidigital.application.TimeDepositService;
import org.ikigaidigital.application.TimeDepositView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersistenceIntegrationIT extends AbstractPostgresIT {

    @Autowired
    private TimeDepositService service;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void flywayCreatesTheRequiredSchemaAndForeignKey() {
        Integer appliedMigration = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success", Integer.class);
        List<String> columns = jdbc.queryForList("""
                SELECT table_name || '.' || column_name || ':' || data_type
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name IN ('time_deposits', 'withdrawals')
                ORDER BY table_name, ordinal_position
                """, String.class);
        Integer foreignKeys = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.table_constraints
                WHERE table_schema = 'public'
                  AND table_name = 'withdrawals'
                  AND constraint_type = 'FOREIGN KEY'
                """, Integer.class);
        Integer primaryKeys = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.table_constraints
                WHERE table_schema = 'public'
                  AND table_name IN ('time_deposits', 'withdrawals')
                  AND constraint_type = 'PRIMARY KEY'
                """, Integer.class);
        Integer balancePrecision = jdbc.queryForObject("""
                SELECT numeric_precision
                FROM information_schema.columns
                WHERE table_name = 'time_deposits' AND column_name = 'balance'
                """, Integer.class);
        Integer balanceScale = jdbc.queryForObject("""
                SELECT numeric_scale
                FROM information_schema.columns
                WHERE table_name = 'time_deposits' AND column_name = 'balance'
                """, Integer.class);
        Integer nullableBusinessColumns = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name IN ('time_deposits', 'withdrawals')
                  AND is_nullable = 'YES'
                """, Integer.class);
        List<String> financialColumns = jdbc.queryForList("""
                SELECT table_name || '.' || column_name || ':'
                    || numeric_precision || ',' || numeric_scale
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND data_type = 'numeric'
                ORDER BY table_name, column_name
                """, String.class);

        assertThat(appliedMigration).isEqualTo(1);
        assertThat(columns).containsExactly(
                "time_deposits.id:integer",
                "time_deposits.plan_type:character varying",
                "time_deposits.days:integer",
                "time_deposits.balance:numeric",
                "withdrawals.id:integer",
                "withdrawals.time_deposit_id:integer",
                "withdrawals.amount:numeric",
                "withdrawals.date:date");
        assertThat(foreignKeys).isOne();
        assertThat(primaryKeys).isEqualTo(2);
        assertThat(balancePrecision).isEqualTo(19);
        assertThat(balanceScale).isEqualTo(2);
        assertThat(nullableBusinessColumns).isZero();
        assertThat(financialColumns).containsExactly(
                "time_deposits.balance:19,2", "withdrawals.amount:19,2");
        assertThatThrownBy(() -> insertWithdrawal(
                99, 999, "1.00", LocalDate.of(2026, 11, 28)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void retrievesDepositsWithNoOrMultipleWithdrawalsWithoutDuplicates() {
        insertDeposit(2, "student", 365, "2000.10");
        insertDeposit(1, "basic", 31, "1000.00");
        insertWithdrawal(2, 1, "25.50", LocalDate.of(2026, 11, 15));
        insertWithdrawal(1, 1, "100.00", LocalDate.of(2026, 11, 1));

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
        insertDeposit(1, "basic", 31, "1000.00");
        insertDeposit(2, "student", 366, "2000.00");
        insertDeposit(3, "premium", 46, "3000.00");
        insertWithdrawal(1, 1, "100.00", LocalDate.of(2026, 11, 1));

        service.updateAllBalances();

        assertThat(balance(1)).isEqualByComparingTo("1000.83");
        assertThat(balance(2)).isEqualByComparingTo("2000.00");
        assertThat(balance(3)).isEqualByComparingTo("3012.50");
        assertThat(jdbc.queryForObject(
                "SELECT plan_type FROM time_deposits WHERE id = 1", String.class))
                .isEqualTo("basic");
        assertThat(jdbc.queryForObject(
                "SELECT days FROM time_deposits WHERE id = 1", Integer.class)).isEqualTo(31);
        assertThat(jdbc.queryForObject(
                "SELECT amount FROM withdrawals WHERE id = 1", BigDecimal.class))
                .isEqualByComparingTo("100.00");

        service.updateAllBalances();

        assertThat(balance(1)).isEqualByComparingTo("1001.66");
        assertThat(balance(2)).isEqualByComparingTo("2000.00");
        assertThat(balance(3)).isEqualByComparingTo("3025.05");
    }

    @Test
    void updatingAnEmptyDatabaseIsASuccessfulNoOp() {
        service.updateAllBalances();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM time_deposits", Integer.class))
                .isZero();
    }

    @Test
    void preservesExactLargePrincipalWhenDepositIsIneligible() {
        insertDeposit(1, "basic", 30, "1000000000000000.01");

        service.updateAllBalances();

        assertThat(balance(1)).isEqualByComparingTo("1000000000000000.01");
    }

    @Test
    void preservesMaximumDatabasePrincipalWhenDepositIsIneligible() {
        insertDeposit(1, "basic", 30, "99999999999999999.99");

        service.updateAllBalances();

        assertThat(balance(1)).isEqualByComparingTo("99999999999999999.99");
    }

    @Test
    void addsLegacyRoundedInterestToExactLargePrincipal() {
        insertDeposit(1, "basic", 31, "1000000000000000.01");

        service.updateAllBalances();

        assertThat(balance(1)).isEqualByComparingTo("1000833333333333.34");
    }

    @Test
    void rollsBackEveryBalanceWhenOneUpdatedValueExceedsDatabasePrecision() {
        insertDeposit(1, "basic", 31, "1000.00");
        insertDeposit(2, "basic", 31, "99999999999999999.99");

        assertThatThrownBy(service::updateAllBalances).isInstanceOf(DataAccessException.class);

        assertThat(balance(1)).isEqualByComparingTo("1000.00");
        assertThat(balance(2)).isEqualByComparingTo("99999999999999999.99");
    }

    @Test
    void updateSelectionUsesADatabaseWriteLock() throws Exception {
        insertDeposit(1, "basic", 31, "1000.00");
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        try (Connection lockingConnection = dataSource.getConnection();
             Statement lockingStatement = lockingConnection.createStatement()) {
            lockingConnection.setAutoCommit(false);
            try (ResultSet ignored = lockingStatement.executeQuery(
                    "SELECT id FROM time_deposits WHERE id = 1 FOR UPDATE")) {
                assertThat(ignored.next()).isTrue();
            }

            assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                jdbc.execute("SET LOCAL lock_timeout = '250ms'");
                service.updateAllBalances();
            })).isInstanceOf(DataAccessException.class);

            lockingConnection.rollback();
        }

        assertThat(balance(1)).isEqualByComparingTo("1000.00");
    }

    @Test
    void simultaneousSuccessfulRequestsApplyTwoSerializedInterestCycles() throws Exception {
        insertDeposit(1, "basic", 31, "1000.00");
        ExecutorService requests = Executors.newFixedThreadPool(2);

        try (Connection lockingConnection = dataSource.getConnection();
             Statement lockingStatement = lockingConnection.createStatement()) {
            lockingConnection.setAutoCommit(false);
            try (ResultSet ignored = lockingStatement.executeQuery(
                    "SELECT id FROM time_deposits WHERE id = 1 FOR UPDATE")) {
                assertThat(ignored.next()).isTrue();
            }

            Future<?> first = requests.submit(service::updateAllBalances);
            Future<?> second = requests.submit(service::updateAllBalances);
            awaitBlockedUpdateRequests(2);
            lockingConnection.rollback();

            first.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);
        } finally {
            requests.shutdownNow();
            assertThat(requests.awaitTermination(10, TimeUnit.SECONDS))
                    .as("concurrent update executor terminated")
                    .isTrue();
        }

        assertThat(balance(1)).isEqualByComparingTo("1001.66");
    }

    @Test
    void zeroInterestDoesNotRewriteStoredRows() {
        insertDeposit(1, "basic", 30, "100000000000000.01");
        insertDeposit(2, "unknown", 100, "100.00");
        insertDeposit(3, "basic", 31, "0.00");
        insertDeposit(4, "basic", 31, "0.01");
        List<String> before = jdbc.queryForList(
                "SELECT xmin::text || ':' || balance FROM time_deposits ORDER BY id", String.class);

        service.updateAllBalances();

        assertThat(jdbc.queryForList(
                "SELECT xmin::text || ':' || balance FROM time_deposits ORDER BY id", String.class))
                .containsExactlyElementsOf(before);
    }

    private void insertDeposit(int id, String planType, int days, String balance) {
        jdbc.update("""
                INSERT INTO time_deposits (id, plan_type, days, balance)
                VALUES (?, ?, ?, ?)
                """, id, planType, days, new BigDecimal(balance));
    }

    private void insertWithdrawal(int id, int depositId, String amount, LocalDate date) {
        jdbc.update("""
                INSERT INTO withdrawals (id, time_deposit_id, amount, date)
                VALUES (?, ?, ?, ?)
                """, id, depositId, new BigDecimal(amount), date);
    }

    private BigDecimal balance(int id) {
        return jdbc.queryForObject(
                "SELECT balance FROM time_deposits WHERE id = ?", BigDecimal.class, id);
    }

    private void awaitBlockedUpdateRequests(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < deadline) {
            Integer waiting = jdbc.queryForObject("""
                    SELECT COUNT(*)
                    FROM pg_stat_activity
                    WHERE datname = current_database()
                      AND pid <> pg_backend_pid()
                      AND wait_event_type = 'Lock'
                      AND query LIKE '%time_deposits%'
                    """, Integer.class);
            if (waiting != null && waiting >= expected) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("Concurrent update requests did not reach the database lock");
    }
}
