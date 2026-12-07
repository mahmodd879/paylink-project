package com.paylink.paylink.api;

import com.paylink.paylink.account.AccountService;
import com.paylink.paylink.account.PasswordHasher;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Accounts")
public class AccountController {

    private final AccountService accountService;
    private final WalletService walletService;
    private final PasswordHasher passwordHasher;

    public AccountController(
            AccountService accountService,
            WalletService walletService,
            PasswordHasher passwordHasher
    ) {
        this.accountService = accountService;
        this.walletService = walletService;
        this.passwordHasher = passwordHasher;
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a customer (FR-1)")
    public RegisterCustomerResponse register(
            @Valid @RequestBody RegisterCustomerRequest request
    ) {
        // The raw password never leaves this method; only the hash is stored.
        UUID customerId = accountService.registerCustomer(
                request.fullName(),
                request.phone(),
                request.email(),
                passwordHasher.hash(request.password())
        );

        return new RegisterCustomerResponse(
                customerId,
                walletService.findWalletId(customerId)
        );
    }

    @PostMapping("/customers/{customerId}/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Upgrade a customer to VERIFIED (FR-2, staff)")
    public void verify(
            @PathVariable UUID customerId,
            @Valid @RequestBody StaffActionRequest request
    ) {
        accountService.upgradeToVerified(customerId, request.staffUserId());
    }

    @PostMapping("/accounts/{accountHolderId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Block an account (FR-21, staff)")
    public void block(
            @PathVariable UUID accountHolderId,
            @Valid @RequestBody BlockRequest request
    ) {
        accountService.blockAccount(
                accountHolderId,
                request.staffUserId(),
                request.reason()
        );
    }

    @PostMapping("/accounts/{accountHolderId}/unblock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unblock an account (FR-21, staff)")
    public void unblock(
            @PathVariable UUID accountHolderId,
            @Valid @RequestBody BlockRequest request
    ) {
        accountService.unblockAccount(
                accountHolderId,
                request.staffUserId(),
                request.reason()
        );
    }

    @GetMapping("/accounts/{accountHolderId}/status")
    @Operation(summary = "Is the account currently blocked?")
    public AccountStatusResponse status(
            @PathVariable UUID accountHolderId
    ) {
        return new AccountStatusResponse(
                accountService.isBlocked(accountHolderId)
        );
    }

    @GetMapping("/customers/{customerId}/verification-level")
    @Operation(summary = "BASIC or VERIFIED (drives payment limits)")
    public VerificationLevelResponse verificationLevel(
            @PathVariable UUID customerId
    ) {
        return new VerificationLevelResponse(
                accountService.getVerificationLevel(customerId)
        );
    }
}
