package org.ikigaidigital.adapter.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.ikigaidigital.application.WithdrawalView;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "A withdrawal recorded against a time deposit")
public record WithdrawalResponse(
        @Schema(example = "1") int id,
        @Schema(example = "10") int timeDepositId,
        @Schema(description = "Amount stored with two decimal places", example = "25.50")
        BigDecimal amount,
        @Schema(type = "string", format = "date", example = "2026-11-15") LocalDate date) {

    static WithdrawalResponse from(WithdrawalView view) {
        return new WithdrawalResponse(
                view.id(), view.timeDepositId(), view.amount(), view.date());
    }
}
