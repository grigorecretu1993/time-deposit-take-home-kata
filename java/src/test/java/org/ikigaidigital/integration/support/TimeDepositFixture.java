package org.ikigaidigital.integration.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class TimeDepositFixture {

    private final JdbcTemplate jdbc;

    public TimeDepositFixture(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void clear() {
        jdbc.update("DELETE FROM withdrawals");
        jdbc.update("DELETE FROM time_deposits");
    }

    public void givenDeposit(int id, String planType, int days, String balance) {
        jdbc.update("""
                INSERT INTO time_deposits (id, plan_type, days, balance)
                VALUES (?, ?, ?, ?)
                """, id, planType, days, new BigDecimal(balance));
    }

    public void givenWithdrawal(
            int id, int timeDepositId, String amount, LocalDate date) {
        jdbc.update("""
                INSERT INTO withdrawals (id, time_deposit_id, amount, date)
                VALUES (?, ?, ?, ?)
                """, id, timeDepositId, new BigDecimal(amount), date);
    }

    public BigDecimal balanceOf(int id) {
        return jdbc.queryForObject(
                "SELECT balance FROM time_deposits WHERE id = ?", BigDecimal.class, id);
    }

    public int depositCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM time_deposits", Integer.class);
    }

    public StoredDeposit storedDeposit(int id) {
        return jdbc.queryForObject("""
                SELECT id, plan_type, days, balance
                FROM time_deposits
                WHERE id = ?
                """, (result, row) -> new StoredDeposit(
                result.getInt("id"),
                result.getString("plan_type"),
                result.getInt("days"),
                result.getBigDecimal("balance")), id);
    }

    public List<StoredWithdrawal> withdrawalsFor(int timeDepositId) {
        return jdbc.query("""
                SELECT id, time_deposit_id, amount, date
                FROM withdrawals
                WHERE time_deposit_id = ?
                ORDER BY id
                """, (result, row) -> new StoredWithdrawal(
                result.getInt("id"),
                result.getInt("time_deposit_id"),
                result.getBigDecimal("amount"),
                result.getObject("date", LocalDate.class)), timeDepositId);
    }

    public record StoredDeposit(int id, String planType, int days, BigDecimal balance) {
    }

    public record StoredWithdrawal(
            int id, int timeDepositId, BigDecimal amount, LocalDate date) {
    }
}
