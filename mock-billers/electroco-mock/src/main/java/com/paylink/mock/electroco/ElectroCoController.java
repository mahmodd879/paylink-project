package com.paylink.mock.electroco;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
public class ElectroCoController {

    private volatile String mode = "ok";
    private volatile long delayMs = 200;
    private volatile String errorCode = "BILLER_ERROR";
    private final Map<String, Map<String, Object>> transactions = new ConcurrentHashMap<>();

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
        if (transactions.containsKey(paymentRef)) {
            return ResponseEntity.ok(transactions.get(paymentRef));
        }
        Map<String, Object> receipt = Map.of(
                "paymentReference", paymentRef,
                "billerTransactionId", "ELC-" + UUID.randomUUID().toString().substring(0, 8),
                "meterNumber", String.valueOf(request.getOrDefault("meterNumber", "")),
                "amount", request.get("amount"),
                "status", "SUCCESS"
        );
        transactions.put(paymentRef, receipt);
        return ResponseEntity.ok(receipt);
    }
    @GetMapping("/api/v1/payments/{paymentReference}")
    public ResponseEntity<?> queryStatus(@PathVariable String paymentReference) throws InterruptedException {
        applyDelay();
        Map<String, Object> tx = transactions.get(paymentReference);
        if (tx == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("paymentReference", paymentReference, "status", "NOT_FOUND"));
        }
        return ResponseEntity.ok(tx);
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