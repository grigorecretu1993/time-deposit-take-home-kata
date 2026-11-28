package org.ikigaidigital.adapter.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.ikigaidigital.application.TimeDepositView;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "A time deposit and its recorded withdrawals")
public record TimeDepositResponse(
        @Schema(example = "10") int id,
        @Schema(description = "Case-sensitive interest plan name", example = "basic") String planType,
        @Schema(description = "Persisted balance with two decimal places", example = "1000.83")
        BigDecimal balance,
        @Schema(description = "Deposit age in days; balance updates do not increment it", example = "31")
        int days,
        List<WithdrawalResponse> withdrawals) {

    static TimeDepositResponse from(TimeDepositView view) {
        return new TimeDepositResponse(
                view.id(),
                view.planType(),
                view.balance(),
                view.days(),
                view.withdrawals().stream().map(WithdrawalResponse::from).toList());
    }
}
