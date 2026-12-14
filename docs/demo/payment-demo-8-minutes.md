# 8-Minute Demo Script: Payment Processing (FR-8, 9, 10, 11, 13, 17, 20)

The demo runs entirely on the simulated adapters: no external biller, no SMS
provider. The simulated biller understands `demo=REFUSE` and `demo=UNKNOWN`,
so the refund and timeout paths can be shown live.

The real path is one property away. With the mock billers running
(`docker compose up -d`) start the application with:

```powershell
$env:PAYLINK_PAYMENT_BILLER = "real"
```

The payment then goes through `PaymentBillerPortAdapter` to Mahmoud's
ElectroCo / AquaCo / TopUpNet adapters. The recording keeps the default
`simulated` mode because the mock billers do not implement `demo=REFUSE` /
`demo=UNKNOWN`.

## Before recording (5 minutes, not on camera)

```powershell
docker compose up -d db

$env:SPRING_DATASOURCE_URL      = "jdbc:postgresql://localhost:5432/paylink"
$env:SPRING_DATASOURCE_USERNAME = "paylink_user"
$env:SPRING_DATASOURCE_PASSWORD = "paylink_password"

# Short retry delays so the UNKNOWN case resolves during the demo
$env:PAYLINK_PAYMENT_RETRY_DELAYS   = "5s,10s"
$env:PAYLINK_PAYMENT_RETRY_SCAN_MS  = "2000"

mvn spring-boot:run
```

Open Swagger UI at http://localhost:8080/swagger-ui.html and keep a
PowerShell window with:

```powershell
$base = "http://localhost:8080/api/v1"
```

## Timeline

| Time | What is shown | What is said |
|---|---|---|
| 0:00-0:40 | Problem and scope | "Paying a bill touches the wallet, the biller, fees and fraud. The demo shows the happy path, a refusal, a timeout and a duplicate click." |
| 0:40-1:20 | Swagger + architecture picture | "Payment depends on ports; the wallet, fee and fraud come from their modules. The biller goes through a bridge to Mahmoud's adapters, and this run uses the simulated biller so the refusal and timeout are reproducible." |
| 1:20-2:10 | Register + top up | "A customer gets a wallet. Card top-up uses the simulated gateway." |
| 2:10-3:00 | Bill inquiry | "FR-8: no money moves. The amount and the fee come from the inquiry, never from the client." |
| 3:00-4:10 | Pay + history + list | "FR-9/11/20: the state machine and the status trail." |
| 4:10-5:10 | Duplicate click | "FR-10: same key, same answer, no second charge; different request with the same key is a 409." |
| 5:10-6:10 | Biller refuses | "The hold is released, the payment passes FAILED then REFUNDED, and the event fires." |
| 6:10-7:10 | Biller timeout | "UNKNOWN keeps the hold and sends one PaymentUnknown notification. The retry job asks the biller again; a late success captures the hold and notifies completion." |
| 7:10-7:45 | Insufficient funds | "A business refusal is stored as REJECTED and the inquiry stays usable; no 500." |
| 7:45-8:00 | CI + coverage | "The pipeline runs all tests on PostgreSQL and enforces the 70% JaCoCo gate." |

## Step 1 - Customer and wallet (0:40)

```powershell
$customer = Invoke-RestMethod -Method Post -Uri "$base/customers" `
  -ContentType "application/json" -Body (@{
    fullName = "Mariam Demo"
    phone    = "01012345678"
    email    = "demo@paylink.test"
    password = "StrongPass123!"
  } | ConvertTo-Json)

$customerId = $customer.customerId
$walletId   = $customer.walletId
$customerId; $walletId
```

Expected: `201`, a `customerId` and a `walletId`.

## Step 2 - Top up (1:20)

```powershell
Invoke-RestMethod -Method Post -Uri "$base/wallets/$walletId/top-ups/card" `
  -ContentType "application/json" -Body '{"amount": 1000.00}'
```

Expected: `201`, one `topUpId`.

## Step 3 - Bill inquiry (2:10)

```powershell
$inquiry = Invoke-RestMethod -Method Post -Uri "$base/bill-inquiries" `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
    inputFields = @{ meterNumber = "123" }
  } | ConvertTo-Json)

$inquiryId = $inquiry.inquiryId
$inquiry
```

Expected: `201`, a positive `billAmount`, a `fee` of `2.50` and
`total = billAmount + fee`. Use `demo = "REFUSE"` or `demo = "UNKNOWN"` in
`inputFields` for the later scenes.

**Talking point:** the inquiry valid window is 5 minutes and it is stored with
the provider reference; nothing is held yet.

## Step 4 - Pay, history and list (3:00)

```powershell
$payment = Invoke-RestMethod -Method Post -Uri "$base/payments" `
  -Headers @{ "Idempotency-Key" = "demo-happy-1" } `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    walletId    = $walletId
    inquiryId   = $inquiryId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
  } | ConvertTo-Json)

$payment
```

Expected: `201`, `state = "COMPLETED"`, `billerReference` filled.

```powershell
Invoke-RestMethod -Uri "$base/payments/$($payment.reference)"
Invoke-RestMethod -Uri "$base/payments/$($payment.reference)/history"
Invoke-RestMethod -Uri "$base/payments?customerId=$customerId"
```

**Talking point:** the detail endpoint returns `{ payment, history }`; the
history endpoint returns the trail alone, which is what the support screen
shows. The trail is `INITIATED -> FUNDS_HELD -> SENT_TO_BILLER -> COMPLETED`,
each row with its reason and who changed it.

## Step 5 - Duplicate click (4:10)

Run the exact same call again (same `Idempotency-Key`):

```powershell
Invoke-RestMethod -Method Post -Uri "$base/payments" `
  -Headers @{ "Idempotency-Key" = "demo-happy-1" } `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    walletId    = $walletId
    inquiryId   = $inquiryId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
  } | ConvertTo-Json)
```

Expected: the same `paymentId` and `reference`; the balance moved once.

Now reuse the key with a different service:

```powershell
curl.exe -i -X POST "$base/payments" `
  -H "Idempotency-Key: demo-happy-1" -H "Content-Type: application/json" `
  -d "{\"customerId\":\"$customerId\",\"walletId\":\"$walletId\",\"inquiryId\":\"$inquiryId\",\"billerCode\":\"AQUA\",\"serviceCode\":\"WATER\"}"
```

Expected: `409 Conflict`, message about the same key with a different request.

## Step 6 - Biller refuses (5:10)

Create an inquiry with `demo = "REFUSE"`, then pay with a new key.

```powershell
$refused = Invoke-RestMethod -Method Post -Uri "$base/bill-inquiries" `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
    inputFields = @{ meterNumber = "123"; demo = "REFUSE" }
  } | ConvertTo-Json)

$refusedPayment = Invoke-RestMethod -Method Post -Uri "$base/payments" `
  -Headers @{ "Idempotency-Key" = "demo-refuse-1" } `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    walletId    = $walletId
    inquiryId   = $refused.inquiryId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
  } | ConvertTo-Json)

$refusedPayment.state       # REFUNDED
Invoke-RestMethod -Uri "$base/payments/$($refusedPayment.reference)"
```

**Talking point:** the hold is released and the trail contains `FAILED` then
`REFUNDED`. A `PaymentFailed` event is published only for this confirmed
outcome.

## Step 7 - Biller timeout, then retry (6:10)

```powershell
$unknown = Invoke-RestMethod -Method Post -Uri "$base/bill-inquiries" `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
    inputFields = @{ meterNumber = "123"; demo = "UNKNOWN" }
  } | ConvertTo-Json)

$unknownPayment = Invoke-RestMethod -Method Post -Uri "$base/payments" `
  -Headers @{ "Idempotency-Key" = "demo-unknown-1" } `
  -ContentType "application/json" -Body (@{
    customerId  = $customerId
    walletId    = $walletId
    inquiryId   = $unknown.inquiryId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
  } | ConvertTo-Json)

$unknownPayment.state       # UNKNOWN
Invoke-RestMethod -Uri "$base/payments/unresolved"
```

**Talking point:** while `UNKNOWN` the hold stays reserved; there is no
auto-refund, and the payment appears in the support queue. The payment side
publishes `PaymentUnknown` once (Notifications sends it on SMS, email and push),
and the late outcome publishes `PaymentCompleted` or `PaymentFailed`. The
scheduled retry
job asks for the status after the configured delay. For the demo, trigger the
same check immediately through the support endpoint:

```powershell
Invoke-RestMethod -Method Post `
  -Uri "$base/payments/$($unknownPayment.paymentId)/retry"
```

Expected: `COMPLETED`. The late `SUCCESS` captures the hold and publishes the
completion event. The retry counter and `unknownAt` are on the payment row, so
a restart does not lose the retry.

## Step 8 - Insufficient funds (7:10)

Register a second customer, skip the top-up, make an inquiry and pay.

```powershell
$poor = Invoke-RestMethod -Method Post -Uri "$base/customers" `
  -ContentType "application/json" -Body (@{
    fullName = "Poor Demo"
    phone    = "01098765432"
    email    = "poor@paylink.test"
    password = "StrongPass123!"
  } | ConvertTo-Json)

$poorInquiry = Invoke-RestMethod -Method Post -Uri "$base/bill-inquiries" `
  -ContentType "application/json" -Body (@{
    customerId  = $poor.customerId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
    inputFields = @{ meterNumber = "999" }
  } | ConvertTo-Json)

$rejected = Invoke-RestMethod -Method Post -Uri "$base/payments" `
  -Headers @{ "Idempotency-Key" = "demo-poor-1" } `
  -ContentType "application/json" -Body (@{
    customerId  = $poor.customerId
    walletId    = $poor.walletId
    inquiryId   = $poorInquiry.inquiryId
    billerCode  = "ELECTRO"
    serviceCode = "ELECTRICITY"
  } | ConvertTo-Json)

$rejected.state    # REJECTED
```

**Talking point:** this is a business answer, not a server error. The response
is `201` with `REJECTED`, the losing payment is stored, and the inquiry stays
`ACTIVE` so the customer can retry after a top-up. This is the hard case #4
scenario; the concurrency test proves it with two simultaneous payments.

## Step 9 - Wrap-up (7:45)

Show the GitHub Actions run: Checkstyle, `mvn verify` on PostgreSQL, JaCoCo
line coverage gate at 70%. Mention that the payment suite has a real
transaction-boundary test (`ConcurrentPaymentTest`) running on H2, so it does
not need Docker.

## Fallback if a live step fails
- Prefer the automated tests in IntelliJ as evidence:
  `PaymentServiceImplTest`, `PaymentRetryServiceImplTest`,
  `ConcurrentPaymentTest`, `PaymentControllerTest`.
- If the database is not available, run only the unit tests:
  `mvn -Dtest='!*IntegrationTest,!*RepositoryTest,!PaylinkApplicationTests' test`.
