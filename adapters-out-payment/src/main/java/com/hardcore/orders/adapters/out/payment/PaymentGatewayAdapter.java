package com.hardcore.orders.adapters.out.payment;

import com.hardcore.orders.adapters.out.payment.gateway.GatewayRequest;
import com.hardcore.orders.adapters.out.payment.gateway.GatewayResponse;
import com.hardcore.orders.adapters.out.payment.gateway.PaymentGatewayClient;
import com.hardcore.orders.adapters.out.payment.gateway.PermanentGatewayException;
import com.hardcore.orders.adapters.out.payment.gateway.TransientGatewayException;
import com.hardcore.orders.application.port.out.PaymentGateway;
import com.hardcore.orders.application.service.PaymentGatewayUnavailableException;
import com.hardcore.orders.domain.TransactionId;
import com.hardcore.orders.domain.payment.PaymentResult;
import com.hardcore.orders.domain.payment.PaymentResult.Approved;
import com.hardcore.orders.domain.payment.PaymentResult.Declined;
import com.hardcore.orders.domain.payment.PaymentResult.RetryableFailure;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.stereotype.Component;

/**
 * Anti-corruption layer for the payment gateway. Calls the resilient client and translates its model
 * and failures into a domain {@link PaymentResult}:
 *
 * <ul>
 *   <li>APPROVED → {@link Approved}; DECLINED → {@link Declined} (a business outcome).
 *   <li>circuit open / transient failure after retries → {@link RetryableFailure} (message-level retry).
 *   <li>permanent gateway error → {@link Declined} (not retryable).
 * </ul>
 */
@Component
class PaymentGatewayAdapter implements PaymentGateway {

    private final PaymentGatewayClient client;

    PaymentGatewayAdapter(PaymentGatewayClient client) {
        this.client = client;
    }

    @Override
    public PaymentResult authorize(PaymentInstruction instruction) {
        try {
            GatewayResponse response =
                    client.authorize(
                            new GatewayRequest(
                                    instruction.orderId(), instruction.amount(), instruction.currency()));
            return toDomain(response);
        } catch (CallNotPermittedException e) {
            // Circuit open: the dependency is down. Signal the messaging layer to retry without
            // counting an attempt, rather than returning a per-request RetryableFailure.
            throw new PaymentGatewayUnavailableException("payment gateway circuit open");
        } catch (TransientGatewayException e) {
            return new RetryableFailure(e.getMessage());
        } catch (PermanentGatewayException e) {
            return new Declined(e.getMessage());
        }
    }

    private static PaymentResult toDomain(GatewayResponse response) {
        return switch (response.status()) {
            case "APPROVED" -> new Approved(TransactionId.of(response.transactionId()));
            case "DECLINED" ->
                    new Declined(response.reason() != null ? response.reason() : "payment declined");
            default -> new RetryableFailure("unexpected gateway status: " + response.status());
        };
    }
}
