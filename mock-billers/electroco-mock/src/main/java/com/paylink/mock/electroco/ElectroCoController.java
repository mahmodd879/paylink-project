package com.paylink.mock.electroco;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@RestController
public class ElectroCoController {

    private volatile String mode = "ok";
    private volatile long delayMs = 200;
    private volatile String errorCode = "BILLER_ERROR";
    private final Map<String, Map<String, Object>> transactions = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> v2Transactions =
            new ConcurrentHashMap<>();
    private final String v2Secret;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ElectroCoController(
            @Value("${ELECTROCO_V2_SECRET:}") String v2Secret) {
        this.v2Secret = v2Secret;
    }

    @PostMapping("/admin/behavior")
    public ResponseEntity<Map<String, Object>> setBehavior(@RequestBody Map<String, Object> body) {
        if (body.containsKey("mode")) {
            this.mode = String.valueOf(body.get("mode")).toLowerCase();
        }
        if (body.containsKey("delayMs")) {
            this.delayMs = Long.parseLong(String.valueOf(body.get("delayMs")));
        }
        if (body.containsKey("errorCode")) {
            this.errorCode = String.valueOf(body.get("errorCode"));
        }
        return ResponseEntity.ok(Map.of(
                "biller", "ElectroCo",
                "mode", mode,
                "delayMs", delayMs,
                "errorCode", errorCode
        ));
    }
    @GetMapping("/api/v1/bills/{meterNumber}")
    public ResponseEntity<?> inquire(@PathVariable String meterNumber) throws InterruptedException {
        applyDelay();
        if ("fail".equals(mode)) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("status", "ERROR", "errorCode", errorCode, "message", "ElectroCo service failure"));
        }
        if ("0000".equals(meterNumber)) {
            return ResponseEntity.ok(Map.of(
                    "meterNumber", meterNumber,
                    "customerName", "Ahmed Hassan",
                    "amountDue", BigDecimal.ZERO,
                    "dueDate", "2026-12-31",
                    "status", "NO_BILL_DUE"
            ));
        }
        return ResponseEntity.ok(Map.of(
                "meterNumber", meterNumber,
                "customerName", "Ahmed Hassan",
                "amountDue", new BigDecimal("350.00"),
                "dueDate", "2026-12-31",
                "status", "DUE"
        ));
    }
    @PostMapping("/api/v1/payments")
    public ResponseEntity<?> pay(@RequestBody Map<String, Object> request) throws InterruptedException {
        applyDelay();
        if ("fail".equals(mode)) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("status", "FAILED", "errorCode", errorCode, "message", "ElectroCo payment rejected"));
        }
        String paymentRef = String.valueOf(request.get("paymentReference"));
        if (v2Transactions.containsKey(paymentRef)) {
            return ResponseEntity.ok(v2Transactions.get(paymentRef));
        }
        Map<String, Object> receipt = Map.of(
                "paymentReference", paymentRef,
                "billerTransactionId", "ELC-" + UUID.randomUUID().toString().substring(0, 8),
                "meterNumber", String.valueOf(request.getOrDefault("meterNumber", "")),
                "amount", request.get("amount"),
                "status", "SUCCESS"
        );
        v2Transactions.put(paymentRef, receipt);
        return ResponseEntity.ok(receipt);
    }
    @GetMapping("/api/v1/payments/{paymentReference}")
    public ResponseEntity<?> queryStatus(@PathVariable String paymentReference) throws InterruptedException {
        applyDelay();
        Map<String, Object> tx = v2Transactions.get(paymentReference);
        if (tx == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("paymentReference", paymentReference, "status", "NOT_FOUND"));
        }
        return ResponseEntity.ok(tx);
    }

    @GetMapping("/api/v2/accounts/{accountId}/bill")
    public ResponseEntity<?> inquireV2(
            @PathVariable String accountId,
            @RequestHeader(value = "X-Signature", required = false) String signature)
            throws InterruptedException {
        String path = "/api/v2/accounts/" + accountId + "/bill";
        if (!hasValidSignature("GET:" + path, signature)) {
            return invalidSignature();
        }
        applyDelay();
        if ("fail".equals(mode)) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "txState", "REJECTED",
                            "code", errorCode,
                            "detail", "ElectroCo service failure"));
        }
        if ("0000".equals(accountId)) {
            return ResponseEntity.ok(Map.of(
                    "accountId", accountId,
                    "subscriberFullName", "Ahmed Hassan",
                    "balanceDuePiasters", 0L,
                    "billState", "SETTLED"));
        }
        return ResponseEntity.ok(Map.of(
                "accountId", accountId,
                "subscriberFullName", "Ahmed Hassan",
                "balanceDuePiasters", 35000L,
                "billState", "UNPAID"));
    }

    @PostMapping("/api/v2/transactions")
    public ResponseEntity<?> payV2(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Signature", required = false) String signature)
            throws Exception {
        String path = "/api/v2/transactions";
        if (!hasValidSignature("POST:" + path + ":" + rawBody, signature)) {
            return invalidSignature();
        }
        applyDelay();
        if ("fail".equals(mode)) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "txState", "REJECTED",
                            "code", errorCode,
                            "detail", "ElectroCo payment rejected"));
        }
        Map<String, Object> request =
                objectMapper.readValue(rawBody,
                        objectMapper.getTypeFactory().constructMapType(
                                Map.class, String.class, Object.class));
        String paymentRef = String.valueOf(request.get("clientRef"));
        if (transactions.containsKey(paymentRef)) {
            return ResponseEntity.ok(transactions.get(paymentRef));
        }
        Map<String, Object> receipt = Map.of(
                "clientRef", paymentRef,
                "providerTxId", "ELC2-" + UUID.randomUUID().toString().substring(0, 8),
                "txState", "COMPLETED");
        transactions.put(paymentRef, receipt);
        return ResponseEntity.ok(receipt);
    }

    @GetMapping("/api/v2/transactions/{paymentReference}")
    public ResponseEntity<?> queryStatusV2(
            @PathVariable String paymentReference,
            @RequestHeader(value = "X-Signature", required = false) String signature)
            throws InterruptedException {
        String path = "/api/v2/transactions/" + paymentReference;
        if (!hasValidSignature("GET:" + path, signature)) {
            return invalidSignature();
        }
        applyDelay();
        Map<String, Object> tx = transactions.get(paymentReference);
        if (tx == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                            "txState", "REJECTED",
                            "code", "NOT_FOUND",
                            "detail", "Transaction not found"));
        }
        return ResponseEntity.ok(tx);
    }

    private ResponseEntity<?> invalidSignature() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                        "txState", "REJECTED",
                        "code", "INVALID_SIGNATURE",
                        "detail", "Invalid or missing HMAC signature"));
    }

    private boolean hasValidSignature(
            String canonicalPayload,
            String suppliedSignature) {
        if (suppliedSignature == null) {
            return false;
        }
        return MessageDigest.isEqual(
                suppliedSignature.getBytes(StandardCharsets.UTF_8),
                sign(canonicalPayload).getBytes(StandardCharsets.UTF_8));
    }

    private String sign(String canonicalPayload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec key =
                    new SecretKeySpec(v2Secret.getBytes(StandardCharsets.UTF_8),
                            "HmacSHA256");
            mac.init(key);
            byte[] digest =
                    mac.doFinal(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Could not verify HMAC-SHA256 signature",
                    e);
        }
    }
    private void applyDelay() throws InterruptedException {
        if ("slow".equals(mode) || delayMs > 0) {
            long wait = "slow".equals(mode) && delayMs < 1000 ? 12000L : delayMs;
            if (wait > 0) {
                Thread.sleep(wait);
            }
        }
    }
}