package com.paylink.paylink.api;

import com.paylink.paylink.wallet.TopUpService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Top-up")
public class TopUpController {

    private final TopUpService topUpService;

    public TopUpController(TopUpService topUpService) {
        this.topUpService = topUpService;
    }

    @PostMapping("/wallets/{walletId}/top-ups/card")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Top up by card (simulated gateway)")
    public TopUpResponse topUpByCard(
            @PathVariable UUID walletId,
            @Valid @RequestBody CardTopUpRequest request
    ) {
        return new TopUpResponse(
                topUpService.topUpByCard(walletId, request.amount())
        );
    }

    @PostMapping("/wallets/{walletId}/top-ups/agent")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Request a cash top-up through an agent",
            description = "No money moves until the agent confirms (Q-05).")
    public TopUpResponse requestAgentTopUp(
            @PathVariable UUID walletId,
            @Valid @RequestBody AgentTopUpRequest request
    ) {
        return new TopUpResponse(
                topUpService.requestAgentTopUp(
                        walletId,
                        request.agentId(),
                        request.amount()
                )
        );
    }

    @PostMapping("/top-ups/{topUpId}/confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Agent confirms the cash was received (Q-05)",
            description = "Credits the customer's wallet.")
    public void confirmAgentTopUp(
            @PathVariable UUID topUpId,
            @Valid @RequestBody ConfirmTopUpRequest request
    ) {
        topUpService.confirmAgentTopUp(topUpId, request.agentId());
    }
}
