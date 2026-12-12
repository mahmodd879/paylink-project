package com.paylink.mock.aquaco;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
public class AquaCoSoapController {
    private volatile String mode = "ok"; 
    private volatile long delayMs = -1;
    private volatile String errorCode = "AQ_ERR_500";
    private static final BigDecimal DEFAULT_BILL_AMOUNT = new BigDecimal("220.00");
    private final Map<String, String> transactions = new ConcurrentHashMap<>();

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
                "biller", "AquaCo",
                "mode", mode,
                "delayMs", delayMs,
                "errorCode", errorCode
        ));
    }
    @PostMapping(value = "/soap/water", consumes = {MediaType.TEXT_XML_VALUE, MediaType.APPLICATION_XML_VALUE},
            produces = MediaType.TEXT_XML_VALUE)
    public ResponseEntity<String> handleSoap(@RequestBody String xmlBody) throws InterruptedException {
        applyDelay();

        if ("fail".equals(mode)) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(soapFault(errorCode, "AquaCo service rejected request"));
        }
        if (xmlBody.contains("GetWaterBillRequest")) {
            String accountNo = extractTag(xmlBody, "AccountNo");
            if ("0000".equals(accountNo)) {
                String xml = """
                        <Envelope><Body><GetWaterBillResponse>
                            <AccountNo>%s</AccountNo>
                            <SubscriberName>Sara Mahmoud</SubscriberName>
                            <DueBalance>0.00</DueBalance>
                            <BillState>NO_BILL_DUE</BillState>
                        </GetWaterBillResponse></Body></Envelope>
                        """.formatted(accountNo);
                return ResponseEntity.ok(xml);
            }
            String xml = """
                    <Envelope><Body><GetWaterBillResponse>
                        <AccountNo>%s</AccountNo>
                        <SubscriberName>Sara Mahmoud</SubscriberName>
                        <DueBalance>220.00</DueBalance>
                        <BillState>DUE</BillState>
                    </GetWaterBillResponse></Body></Envelope>
                    """.formatted(accountNo);
            return ResponseEntity.ok(xml);
        }
        if (xmlBody.contains("PayWaterBillRequest")) {
            String payRef = extractTag(xmlBody, "ClientTxRef");
            String amountStr = extractTag(xmlBody, "PaidAmount");
            BigDecimal paidAmount = amountStr.isEmpty() ? BigDecimal.ZERO : new BigDecimal(amountStr);

            if (paidAmount.compareTo(DEFAULT_BILL_AMOUNT) > 0) {
                return ResponseEntity.badRequest().body(soapFault("AQ_OVERPAYMENT", "Paid amount exceeds due bill"));
            }

            if (transactions.containsKey(payRef)) {
                return ResponseEntity.ok(transactions.get(payRef));
            }
            String receiptXml = """
                    <Envelope><Body><PayWaterBillResponse>
                        <ClientTxRef>%s</ClientTxRef>
                        <WaterReceiptId>AQC-%s</WaterReceiptId>
                        <ResultCode>APPROVED</ResultCode>
                    </PayWaterBillResponse></Body></Envelope>
                    """.formatted(payRef, UUID.randomUUID().toString().substring(0, 8));
            transactions.put(payRef, receiptXml);
            return ResponseEntity.ok(receiptXml);
        }
        if (xmlBody.contains("QueryWaterTxRequest")) {
            String payRef = extractTag(xmlBody, "ClientTxRef");
            String existing = transactions.get(payRef);
            if (existing == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(soapFault("AQ_NOT_FOUND", "Transaction not found"));
            }
            return ResponseEntity.ok(existing);
        }
        return ResponseEntity.badRequest().body(soapFault("AQ_BAD_SOAP", "Unknown SOAP operation"));
    }
    private String soapFault(String code, String reason) {
        return """
                <Envelope><Body><Fault>
                    <FaultCode>%s</FaultCode>
                    <FaultString>%s</FaultString>
                </Fault></Body></Envelope>
                """.formatted(code, reason);
    }
    private String extractTag(String xml, String tag) {
        Matcher m = Pattern.compile("<" + tag + ">(.*?)</" + tag + ">", Pattern.DOTALL).matcher(xml);
        return m.find() ? m.group(1).trim() : "";
    }
    private void applyDelay() throws InterruptedException {
        long wait;
        if ("slow".equals(mode)) {
            wait = (delayMs > 0) ? delayMs : 12000L;
        } else if (delayMs >= 0) {
            wait = delayMs;
        } else {
            wait = ThreadLocalRandom.current().nextLong(2000L, 4001L);
        }
        if (wait > 0) {
            Thread.sleep(wait);
        }
    }
}