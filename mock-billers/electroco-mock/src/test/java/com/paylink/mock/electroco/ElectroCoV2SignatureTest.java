package com.paylink.mock.electroco;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ElectroCoV2SignatureTest {

  private static final String SECRET = "test-v2-secret";

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders
        .standaloneSetup(new ElectroCoController(SECRET))
        .build();
  }

  @Test
  void shouldRejectMissingSignature() throws Exception {
    mockMvc.perform(get("/api/v2/accounts/MTR-101/bill"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.txState").value("REJECTED"))
        .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"))
        .andExpect(jsonPath("$.detail")
            .value("Invalid or missing HMAC signature"));
  }

  @Test
  void shouldRejectWrongSignature() throws Exception {
    mockMvc.perform(get("/api/v2/accounts/MTR-101/bill")
            .header("X-Signature", "wrong"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));
  }

  @Test
  void shouldAcceptValidGetSignature() throws Exception {
    String path = "/api/v2/accounts/MTR-101/bill";
    mockMvc.perform(get(path)
            .header("X-Signature", sign("GET:" + path)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.balanceDuePiasters").value(35000));
  }

  @Test
  void shouldAcceptValidPostSignature() throws Exception {
    String path = "/api/v2/transactions";
    String rawBody =
        "{\"clientRef\":\"PAY-1\",\"accountId\":\"MTR-101\",\"amountPiasters\":35000}";
    mockMvc.perform(post(path)
            .contentType(MediaType.APPLICATION_JSON)
            .content(rawBody)
            .header("X-Signature",
                sign("POST:" + path + ":" + rawBody)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.txState").value("COMPLETED"));
  }

  private static String sign(String canonicalPayload) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(
        SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    byte[] digest =
        mac.doFinal(canonicalPayload.getBytes(StandardCharsets.UTF_8));
    StringBuilder hex = new StringBuilder(digest.length * 2);
    for (byte value : digest) {
      hex.append(String.format("%02x", value));
    }
    return hex.toString();
  }
}
