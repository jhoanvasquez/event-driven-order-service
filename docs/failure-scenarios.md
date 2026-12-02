# Failure scenarios

Each named scenario is proven by a test. "Behaviour works as designed" means these run green.

| # | Scenario | Expected behaviour | Proven by |
|---|---|---|---|
| F1 | **Happy path** — gateway approves | Order reaches `PAID`; `PaymentCaptured` published | `OrderEventFlowIT`, `PaymentProcessingIT#approved_payment_reaches_paid` |
| F2 | **Business decline** — gateway declines | Order reaches `PAYMENT_FAILED`; not retried; acked | `ProcessPaymentServiceTest#a_decline_marks_the_order_payment_failed`, `PaymentGatewayAdapterIT#declined_response_maps_to_Declined_without_retry` |
| F3 | **Transient blip** — gateway returns 5xx once, then 200 | In-process retry recovers; order `PAID` | `PaymentGatewayAdapterIT#a_transient_5xx_is_retried_then_succeeds` |
| F4 | **Permanent gateway error** — 4xx | Not retried in-process; mapped to a domain decline | `PaymentGatewayAdapterIT#a_permanent_4xx_is_not_retried` |
| F5 | **Dependency down** — repeated failures open the breaker | Calls short-circuit; `PaymentGatewayUnavailableException` | `PaymentGatewayAdapterIT#the_circuit_breaker_opens_and_stops_calling_the_gateway` |
| F6 | **Open circuit does not burn attempts** | Message retries at tier 0 with `x-attempt` unchanged | `RetryRouterTest#an_open_circuit_retries_without_burning_an_attempt` |
| F7 | **Poison message** — gateway keeps failing | Message walks the retry tiers, then lands in the DLQ with `x-attempt` at max | `PaymentProcessingIT#a_failing_gateway_sends_the_message_through_the_tiers_to_the_dlq` |
| F8 | **DLQ replay** — operator replays after the fix | Parked message re-enters the flow; order `PAID`; replay audited | `DlqReplayIT#a_parked_message_is_replayed_and_the_order_completes` |
| F9 | **Duplicate delivery** — same event twice | Second delivery ignored by the inbox | `OrderEventFlowIT#order_placed_flows_..._duplicates_are_ignored` |
| F10 | **Illegal state transition** | Rejected by the aggregate (`IllegalOrderTransitionException`) | `OrderTest$IllegalTransitions` |

## Running them

```bash
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
```

Integration tests (`*IT`) require Docker (Testcontainers). A new failure mode gets a new row here and
a test that proves it.
