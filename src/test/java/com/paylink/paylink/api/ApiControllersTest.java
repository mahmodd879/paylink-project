package com.paylink.paylink.api;

import com.paylink.paylink.account.AccountService;
import com.paylink.paylink.account.DuplicateAccountException;
import com.paylink.paylink.account.PasswordHasher;
import com.paylink.paylink.account.PermissionDeniedException;
import com.paylink.paylink.wallet.InsufficientFundsException;
import com.paylink.paylink.wallet.WalletBalances;
import com.paylink.paylink.wallet.WalletService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Standalone MockMvc: no database, only the HTTP layer. */
class ApiControllersTest {

    private final AccountService accountService =
            mock(AccountService.class);

    private final WalletService walletService =
            mock(WalletService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(
                        new AccountController(
                                accountService,
                                walletService,
                                new PasswordHasher()
                        ),
                        new WalletController(walletService)
                )
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static String registerJson(String password) {
        return """
               {"fullName":"Test User","phone":"01012345678",
                "email":"test@example.com","password":"%s"}
               """.formatted(password);
    }

    @Test
    void register_shouldReturn201AndStoreOnlyTheHash() throws Exception {

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();

        when(accountService.registerCustomer(
                eq("Test User"), eq("01012345678"),
                eq("test@example.com"), anyString()))
                .thenReturn(customerId);

        when(walletService.findWalletId(customerId)).thenReturn(walletId);

        mvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("S3cret-pass")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId")
                        .value(customerId.toString()))
                .andExpect(jsonPath("$.walletId")
                        .value(walletId.toString()));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);

        verify(accountService).registerCustomer(
                anyString(), anyString(), anyString(), hash.capture());

        assertTrue(hash.getValue().startsWith("pbkdf2_sha256$"));
        assertFalse(hash.getValue().contains("S3cret-pass"));
    }

    @Test
    void register_shortPassword_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString(
                                "password")));

        verifyNoInteractions(accountService);
    }

    @Test
    void register_duplicate_shouldReturn409() throws Exception {

        when(accountService.registerCustomer(
                anyString(), anyString(), anyString(), anyString()))
                .thenThrow(DuplicateAccountException.class);

        mvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("S3cret-pass")))
                .andExpect(status().isConflict());
    }

    @Test
    void block_withoutPermission_shouldReturn403() throws Exception {

        doThrow(PermissionDeniedException.class)
                .when(accountService)
                .blockAccount(any(), any(), any());

        mvc.perform(post("/api/v1/accounts/" + UUID.randomUUID()
                        + "/block")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"staffUserId":"%s","reason":"Fraud"}
                                 """.formatted(UUID.randomUUID())))
                .andExpect(status().isForbidden());
    }

    @Test
    void block_missingReason_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/accounts/" + UUID.randomUUID()
                        + "/block")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"staffUserId":"%s"}
                                 """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(accountService);
    }

    @Test
    void status_shouldReturnBlockedFlag() throws Exception {

        UUID id = UUID.randomUUID();
        when(accountService.isBlocked(id)).thenReturn(true);

        mvc.perform(get("/api/v1/accounts/" + id + "/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked").value(true));
    }

    @Test
    void balances_shouldReturnAvailableAndHeld() throws Exception {

        UUID walletId = UUID.randomUUID();

        when(walletService.getBalances(walletId)).thenReturn(
                new WalletBalances(
                        new BigDecimal("70.00"),
                        new BigDecimal("30.00"),
                        "EGP"
                ));

        mvc.perform(get("/api/v1/wallets/" + walletId + "/balances"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableBalance").value(70.0))
                .andExpect(jsonPath("$.heldBalance").value(30.0))
                .andExpect(jsonPath("$.currency").value("EGP"));
    }

    @Test
    void balances_unknownWallet_shouldReturn404() throws Exception {

        UUID walletId = UUID.randomUUID();

        when(walletService.getBalances(walletId)).thenThrow(
                new IllegalArgumentException("Wallet not found: " + walletId));

        mvc.perform(get("/api/v1/wallets/" + walletId + "/balances"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void balances_badUuid_shouldReturn400() throws Exception {

        mvc.perform(get("/api/v1/wallets/not-a-uuid/balances"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adjust_wouldGoNegative_shouldReturn422() throws Exception {

        doThrow(new InsufficientFundsException("would be negative"))
                .when(walletService)
                .adjust(any(), any(), any(), any());

        mvc.perform(post("/api/v1/ledger-entries/" + UUID.randomUUID()
                        + "/adjustments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"amount":-150.00,"reason":"Fix",
                                  "actor":"staff-1"}
                                 """))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void adjust_valid_shouldReturn204() throws Exception {

        mvc.perform(post("/api/v1/ledger-entries/" + UUID.randomUUID()
                        + "/adjustments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"amount":-5.00,"reason":"Fix",
                                  "actor":"staff-1"}
                                 """))
                .andExpect(status().isNoContent());
    }
}
