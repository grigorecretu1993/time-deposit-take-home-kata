package org.ikigaidigital.integration;

import org.ikigaidigital.application.TimeDepositService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class TimeDepositConcurrencyIT extends AbstractPostgresIT {

    @Autowired
    private TimeDepositService service;

    @Autowired
    private DataSource dataSource;

    @Test
    void simultaneousRequestsApplyTwoSerializedInterestCycles() throws Exception {
        fixture.givenDeposit(1, "basic", 31, "1000.00");
        ExecutorService requests = Executors.newFixedThreadPool(2);

        try (Connection lockingConnection = dataSource.getConnection();
             Statement lockingStatement = lockingConnection.createStatement()) {
            lockingConnection.setAutoCommit(false);
            try (ResultSet locked = lockingStatement.executeQuery(
                    "SELECT id FROM time_deposits WHERE id = 1 FOR UPDATE")) {
                assertThat(locked.next()).isTrue();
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

        assertThat(fixture.balanceOf(1)).isEqualByComparingTo("1001.66");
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
