# ADR 0004: One Database, One Owner per Module

- **Status:** Accepted
- **Date:** 2026-12-18
- **Owners:** Mahmoud (Biller Integration, DevOps) with the whole team
- **Related:** ADR 0003 (modular monolith), Flyway migrations `V1`–`V15`, `V100`, `V101`

## Context

All modules currently run against one PostgreSQL 16 database. The schema is
created only by Flyway migrations under `src/main/resources/db/migration/`.
Several members work on different areas at the same time, and money records
must stay consistent and auditable. The question is who may read and write
which tables, and how a module gets data that belongs to another module.

The migrations show the current data areas:

- `V1` account and staff tables;
- `V2`–`V5` and `V7` wallet, top-up, hold and ledger tables;
- `V6` audit log;
- `V8` and `V15` notifications;
- `V9`–`V14` bill inquiries, payments, payment status history, retry tracking
  and callback log;
- `V100` system settings;
- `V101` reconciliation reports and items.

## Options considered

| Option | Short description | Pros | Cons |
|---|---|---|---|
| A. Shared tables with direct access | Any module may use any repository or query any table | Fast to write at first | No ownership; a schema or query change breaks other modules; hard to reason about money rules; testing needs the whole schema |
| B. Module-owned tables in one database **(chosen)** | Each module owns its tables; other modules use its service interface, a port or an event | Clear ownership; modules can change internals behind the contract; one transaction still protects financial flows; simple local setup | Shared database; discipline needed; cross-module reads go through a few adapter queries |
| C. Separate database per module | Every module has its own database or schema and syncs data | Strong isolation, independent scaling | Distributed transactions for hold/ledger/payment are hard; reporting needs data copies; too much operations work for a 4-person Phase 2 project |

## Decision

Use **Option B: one physical database, with one logical owner per table**.
A module writes only the tables it owns. When another module needs that data,
it calls an exported interface/port or listens to a domain event. It does not
inject another module's repository.

### Table ownership map

| Owner module | Tables | Migrations | How other modules use it |
|---|---|---|---|
| Account | `account_holder`, `customer`, `agent`, `staff_user`, `staff_permission` | V1 | Through `AccountService` (registration, verification level, block/unblock, permissions) |
| Wallet / Ledger / Top-up | `wallet`, `topup`, `hold`, `ledger_entry` | V2, V3, V4, V5, V7 | Through `WalletService` and payment's `WalletPort` (`WalletServiceAdapter`: `hold`, `capture`, `release`, balances, commission); top-up endpoints use `TopUpService` |
| Audit | `audit_log` | V6 | Through `AuditService`; normal records use `Propagation.MANDATORY`, rejected attempts use `REQUIRES_NEW` |
| Notification | `notification` | V8, V15 | Through events from `com.paylink.paylink.events`; `PaymentNotificationListener` and `NotificationDispatcher` |
| Payment | `bill_inquiry`, `payment`, `payment_status_history`, `callback_log` | V9, V10, V11, V12, V13, V14 | Through `PaymentService`, `PaymentQueryService`, `PaymentReconciliationPort` (implemented by `PaymentReconciliationAdapter`) and `PaymentHistoryPort` (used by fraud rules; its payment-table adapter is added with the fees/fraud wiring branch) |
| Settings | `system_setting` | V100 | Through `SettingStore` / `ConfigService` (`getDecimal`, `updateDecimal`) |
| Reconciliation | `reconciliation_report`, `reconciliation_item` | V101 | Through `ReconciliationService` and the reconciliation REST endpoints; reads payments only via `PaymentReconciliationPort` |
| Biller Integration | No persistent tables; external HTTP providers and mock servers | — | Through `BillerAdapter` / `BillerAdapterRegistry`; payment reaches it through `PaymentBillerPortAdapter` when `paylink.payment.biller=real` |

### Access rules

1. **Write:** a module writes only its own tables. Ledger rows are append-only
   (never updated or deleted); corrections are new `ADJUSTMENT`
   rows linked to the original entry, and every update of a setting writes an
   `audit_log` record.
2. **Read across modules:** use a port or service, not a foreign repository.
   Examples: payment uses `WalletPort` and `FeePort`/`FraudPort`; the fraud
   rules in Nada's module depend on `PaymentHistoryPort` (`sumToday`,
   `countSince`) and not on `PaymentRepository`; reconciliation depends on
   `PaymentReconciliationPort`; notifications depend on events only.
3. **Shared identifiers are values:** entities store IDs such as `customerId`,
   `walletId`, `billInquiryId` or `paymentId` as `UUID` fields, not as JPA
   relationships to another module's entities.
4. **Database constraints are allowed for integrity:** some foreign keys cross
   a module boundary: `payment.wallet_id -> wallet(id)`,
   `topup.customer_id -> customer(id)`, `topup.agent_id -> agent(id)`,
   `audit_log.ledger_entry_id -> ledger_entry(id)` and
   `reconciliation_item.payment_id -> payment(id)`. These constraints protect
   consistency in the shared database; they do not give a module permission to
   use another module's repository. `notification` deliberately has no foreign
   key to `payment` or `customer` (stated in V8) because those tables belong to
   other modules; it stores the values it receives in the event.
5. **Migration ownership:** every schema change is a new, higher-numbered
   Flyway migration; an already merged migration is never edited. A migration
   that changes another module's table needs that owner's agreement. Example:
   V15 updates the `notification.notification_type` check constraint to allow
   `PAYMENT_UNKNOWN` after agreement with the notification owner.

## Consequences

**Positive**

- Each member can change their tables and code behind a small contract while
  the rest of the team keeps working.
- Module tests can use fakes (`FakeWalletPort`, `FakeBillerPort`, `FakeFeePort`,
  `FakeFraudPort`) or an in-memory `SettingStore` without depending on another
  module's JPA entities.
- Financial history is traceable: ledger entries, payment status history,
  callback log and audit log each live in the module that owns them.
- The ports are the natural seams if a module ever moves to its own database or
  service.

**Negative / accepted costs**

- The database is shared, so logical ownership is enforced by code review and
  tests, not by separate database users.
- Cross-module reads go through adapter queries (for example
  `PaymentHistoryAdapter` and `PaymentReconciliationAdapter`), which is a
  little more code than a direct repository call.
- Cross-module foreign keys can make migration order matter; Flyway version
  numbering (`V1`..`V15`, then `V100`, `V101`) leaves room for each module.

## Follow-ups

- Keep new cross-module needs behind a port or an event; do not add a new
  repository injection.
- When events move to RabbitMQ, notification will consume from the queue
  instead of the in-process listener; the ownership rules stay the same.
- If a module gets its own database later, replace its in-process adapter with
  a remote adapter; its tables move with the module.
