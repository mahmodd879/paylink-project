package com.paylink.mock.topupnet;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@RestController
public class TopUpNetController {

    private volatile String mode = "ok";
    private volatile long callbackDelayMs = 1500;
    private volatile String errorCode = "TOPUP_FAILED";
    private volatile boolean duplicateCallback = false;
    private final Map<String, Map<String, Object>> transactions = new ConcurrentHashMap<>();
    private final RestClient restClient = RestClient.create();

    @PostMapping("/admin/behavior")
    public ResponseEntity<Map<String, Object>> setBehavior(@RequestBody Map<String, Object> body) {
        if (body.containsKey("mode")) {
            this.mode = String.valueOf(body.get("mode")).toLowerCase();
        }
        if (body.containsKey("delayMs")) {
            this.callbackDelayMs = Long.parseLong(String.valueOf(body.get("delayMs")));
        }
        if (body.containsKey("errorCode")) {
            this.errorCode = String.valueOf(body.get("errorCode"));
        }
        if (body.containsKey("duplicateCallback")) {
            this.duplicateCallback = Boolean.parseBoolean(String.valueOf(body.get("duplicateCallback")));
        }
        return ResponseEntity.ok(Map.of(
                "biller", "TopUpNet",
                "mode", mode,
                "delayMs", callbackDelayMs,
                "errorCode", errorCode,
                "duplicateCallback", duplicateCallback
        ));
    }
    @GetMapping("/api/v1/topup/inquiry/{phoneNumber}")
    public ResponseEntity<?> inquire(@PathVariable String phoneNumber) {
        if ("0000".equals(phoneNumber)) {
            return ResponseEntity.ok(Map.of(
                    "phoneNumber", phoneNumber,
                    "carrier", "PayLink Mobile",
                    "amountDue", BigDecimal.ZERO,
                    "status", "NO_BILL_DUE"
            ));
        }
        return ResponseEntity.ok(Map.of(
                "phoneNumber", phoneNumber,
                "carrier", "PayLink Mobile",
                "amountDue", new BigDecimal("100.00"),
                "status", "DUE"
        ));
    }
    @PostMapping("/api/v1/topup/pay")
    public ResponseEntity<?> pay(@RequestBody Map<String, Object> request) {
        String paymentRef = String.valueOf(request.get("paymentReference"));
        String callbackUrl = String.valueOf(request.getOrDefault("callbackUrl", "http://app:8080/api/callbacks/topupnet"));
        String billerTxId = "TOP-" + UUID.randomUUID().toString().substring(0, 8);

        Map<String, Object> acceptedResponse = Map.of(
                "paymentReference", paymentRef,
                "billerTransactionId", billerTxId,
                "status", "ACCEPTED"
        );
        transactions.put(paymentRef, Map.of(
                "paymentReference", paymentRef,
                "billerTransactionId", billerTxId,
                "status", "PENDING"
        ));

        CompletableFuture.runAsync(() -> sendCallbackAsync(paymentRef, billerTxId, callbackUrl));
        return ResponseEntity.accepted().body(acceptedResponse);
    }
    @GetMapping("/api/v1/topup/status/{paymentReference}")
    public ResponseEntity<?> queryStatus(@PathVariable String paymentReference) {
        Map<String, Object> tx = transactions.get(paymentReference);
        if (tx == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("paymentReference", paymentReference, "status", "NOT_FOUND"));
        }
        return ResponseEntity.ok(tx);
    }
    private void sendCallbackAsync(String paymentRef, String billerTxId, String callbackUrl) {
        try {
            long wait = "slow".equals(mode) && callbackDelayMs < 2000 ? 12000L : callbackDelayMs;
            if (wait > 0) {
                Thread.sleep(wait);
            }
            boolean isFail = "fail".equals(mode);
            Map<String, Object> callbackPayload = isFail
                    ? Map.of(
                            "paymentReference", paymentRef,
                            "billerTransactionId", billerTxId,
                            "status", "FAILED",
                            "errorCode", errorCode,
                            "message", "Top-up rejected by carrier"
                    )
                    : Map.of(
                            "paymentReference", paymentRef,
                            "billerTransactionId", billerTxId,
                            "status", "SUCCESS",
                            "message", "Top-up completed"
                    );

            transactions.put(paymentRef, callbackPayload);

            postCallback(callbackUrl, callbackPayload);
            if (duplicateCallback) {
                Thread.sleep(300);
                postCallback(callbackUrl, callbackPayload);
            }
        } catch (Exception e) {
            System.err.println("TopUpNet callback error: " + e.getMessage());
        }
    }
    private void postCallback(String url, Map<String, Object> payload) {
        try {
            restClient.post()
                    .uri(url)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            System.err.println("Failed to deliver callback to " + url + ": " + ex.getMessage());
        }
    }
}