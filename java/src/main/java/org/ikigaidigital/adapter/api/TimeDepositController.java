package org.ikigaidigital.adapter.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.ikigaidigital.application.TimeDepositService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/time-deposits")
@Tag(name = "Time deposits")
public class TimeDepositController {

    private final TimeDepositService service;

    public TimeDepositController(TimeDepositService service) {
        this.service = service;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Retrieve all time deposits",
            description = "Returns deposits ordered by id and each deposit's withdrawals ordered by id.")
    @ApiResponse(
            responseCode = "200",
            description = "All time deposits, or an empty array when none exist",
            content = @Content(
                    array = @ArraySchema(schema = @Schema(implementation = TimeDepositResponse.class)),
                    examples = @ExampleObject(value = """
                            [{
                              "id": 10,
                              "planType": "basic",
                              "balance": 1000.83,
                              "days": 31,
                              "withdrawals": [{
                                "id": 1,
                                "timeDepositId": 10,
                                "amount": 25.50,
                                "date": "2026-11-15"
                              }]
                            }]
                            """)))
    public List<TimeDepositResponse> getAll() {
        return service.getAll().stream().map(TimeDepositResponse::from).toList();
    }

    @PostMapping("/update-balances")
    @Operation(
            summary = "Apply one interest cycle to all balances",
            description = "Locks all existing deposits and applies the legacy monthly interest rules in one "
                    + "transaction. Each successful invocation is a separate cycle and compounds from the "
                    + "persisted balance; it does not advance days or change withdrawals.")
    @ApiResponse(responseCode = "204", description = "All balances were updated successfully")
    public ResponseEntity<Void> updateBalances() {
        service.updateAllBalances();
        return ResponseEntity.noContent().build();
    }
}
