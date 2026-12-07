package com.paylink.paylink.api;

import com.paylink.paylink.wallet.TopUpService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Standalone MockMvc: no database, only the HTTP layer. */
class TopUpControllerTest {

    private final TopUpService topUpService = mock(TopUpService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new TopUpController(topUpService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void cardTopUp_shouldReturn201WithTheTopUpId() throws Exception {

        UUID walletId = UUID.randomUUID();
        UUID topUpId = UUID.randomUUID();

        when(topUpService.topUpByCard(
                walletId, new BigDecimal("50.00")))
                .thenReturn(topUpId);

        mvc.perform(post("/api/v1/wallets/" + walletId
                        + "/top-ups/card")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.topUpId")
                        .value(topUpId.toString()));
    }

    @Test
    void cardTopUp_negativeAmount_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/wallets/" + UUID.randomUUID()
                        + "/top-ups/card")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":-5.00}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(topUpService);
    }

    @Test
    void cardTopUp_amountOutsideLimits_shouldReturn400()
            throws Exception {

        when(topUpService.topUpByCard(any(), any())).thenThrow(
                new IllegalArgumentException(
                        "Amount is above the maximum top-up"));

        mvc.perform(post("/api/v1/wallets/" + UUID.randomUUID()
                        + "/top-ups/card")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":999999.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Amount is above the maximum top-up"));
    }

    @Test
    void cardTopUp_unknownWallet_shouldReturn404() throws Exception {

        when(topUpService.topUpByCard(any(), any())).thenThrow(
                new IllegalArgumentException("Wallet not found: x"));

        mvc.perform(post("/api/v1/wallets/" + UUID.randomUUID()
                        + "/top-ups/card")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":50.00}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void agentTopUp_shouldReturn201() throws Exception {

        UUID walletId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();
        UUID topUpId = UUID.randomUUID();

        when(topUpService.requestAgentTopUp(
                walletId, agentId, new BigDecimal("200.00")))
                .thenReturn(topUpId);

        mvc.perform(post("/api/v1/wallets/" + walletId
                        + "/top-ups/agent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\":\"" + agentId
                                + "\",\"amount\":200.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.topUpId")
                        .value(topUpId.toString()));
    }

    @Test
    void agentTopUp_missingAgent_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/wallets/" + UUID.randomUUID()
                        + "/top-ups/agent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":200.00}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(topUpService);
    }

    @Test
    void confirm_shouldReturn204() throws Exception {

        UUID topUpId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();

        mvc.perform(post("/api/v1/top-ups/" + topUpId + "/confirmation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\":\"" + agentId + "\"}"))
                .andExpect(status().isNoContent());

        verify(topUpService).confirmAgentTopUp(topUpId, agentId);
    }

    @Test
    void confirm_alreadyConfirmed_shouldReturn409() throws Exception {

        doThrow(new IllegalStateException("Top-up is not pending"))
                .when(topUpService)
                .confirmAgentTopUp(any(), eq(
                        UUID.fromString(
                                "11111111-1111-1111-1111-111111111111")));

        mvc.perform(post("/api/v1/top-ups/" + UUID.randomUUID()
                        + "/confirmation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\":"
                                + "\"11111111-1111-1111-1111-111111111111\"}"))
                .andExpect(status().isConflict());
    }
}
