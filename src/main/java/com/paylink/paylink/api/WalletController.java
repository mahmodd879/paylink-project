package com.paylink.paylink.api;

import com.paylink.paylink.wallet.TransactionView;
import com.paylink.paylink.wallet.WalletBalances;
import com.paylink.paylink.wallet.WalletService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Wallet")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/wallets")
    @Operation(summary = "Find the wallet of an account holder")
    public WalletLookupResponse findWallet(
            @RequestParam UUID accountHolderId
    ) {
        return new WalletLookupResponse(
                walletService.findWalletId(accountHolderId)
        );
    }

    @GetMapping("/wallets/{walletId}/balances")
    @Operation(summary = "Available and held balance (FR-3)")
    public WalletBalances balances(@PathVariable UUID walletId) {
        return walletService.getBalances(walletId);
    }

    @GetMapping("/wallets/{walletId}/transactions")
    @Operation(summary = "Transaction history, oldest first")
    public List<TransactionView> transactions(
            @PathVariable UUID walletId
    ) {
        return walletService.getTransactionHistory(walletId);
    }

    @PostMapping("/ledger-entries/{entryId}/adjustments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Financial correction linked to an entry (Q-17)")
    public void adjust(
            @PathVariable UUID entryId,
            @Valid @RequestBody AdjustmentRequest request
    ) {
        walletService.adjust(
                entryId,
                request.amount(),
                request.reason(),
                request.actor()
        );
    }
}
