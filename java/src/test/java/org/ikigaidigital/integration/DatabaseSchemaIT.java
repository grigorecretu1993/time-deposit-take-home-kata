package org.ikigaidigital.integration;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseSchemaIT extends AbstractPostgresIT {

    @Test
    void flywayCreatesTheRequiredSchemaAndForeignKey() {
        List<String> columns = jdbc.queryForList("""
                SELECT table_name || '.' || column_name || ':' || data_type
                    || ':' || is_nullable
                    || CASE WHEN data_type = 'numeric'
                         THEN ':' || numeric_precision || ',' || numeric_scale ELSE '' END
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name IN ('time_deposits', 'withdrawals')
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

        assertThat(columns).contains(
                "time_deposits.id:integer:NO",
                "time_deposits.plan_type:character varying:NO",
                "time_deposits.days:integer:NO",
                "time_deposits.balance:numeric:NO:19,2",
                "withdrawals.id:integer:NO",
                "withdrawals.time_deposit_id:integer:NO",
                "withdrawals.amount:numeric:NO:19,2",
                "withdrawals.date:date:NO");
        assertThat(foreignKeys).isOne();
        assertThat(primaryKeys).isEqualTo(2);
        assertThatThrownBy(() -> fixture.givenWithdrawal(
                99, 999, "1.00", LocalDate.of(2026, 11, 28)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
