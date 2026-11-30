package com.melih.biletio.payment.service;

import java.util.Optional;
import com.melih.biletio.payment.checkout.CheckoutService;

import com.melih.biletio.observability.LogContext;
import com.melih.biletio.payment.messaging.PaymentMessages.Command;
import com.melih.biletio.payment.messaging.PaymentMessages.PurchaseResult;
import com.melih.biletio.payment.messaging.PaymentOutbox;
import com.melih.biletio.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class PaymentServiceImpl implements PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);

    private final LogContext logContext;
    private final PaymentRepository paymentRepository;
    private final PaymentOutbox paymentOutbox;
    private final TransactionTemplate transactionTemplate;
    private final SimulationOutcome simulationOutcome;
    private final CheckoutService checkoutService;
    private final String provider;

    PaymentServiceImpl(
            PaymentRepository paymentRepository,
            PaymentOutbox paymentOutbox,
            TransactionTemplate transactionTemplate,
            @Value("${biletio.payment.simulation-outcome}") SimulationOutcome simulationOutcome,
            @Value("${biletio.payment.provider}") String provider,
            CheckoutService checkoutService,
            LogContext logContext) {
        this.checkoutService = checkoutService;
        this.provider = provider;
        this.logContext = logContext;
        this.paymentRepository = paymentRepository;
        this.paymentOutbox = paymentOutbox;
        this.transactionTemplate = transactionTemplate;
        this.simulationOutcome = simulationOutcome;
    }

    @Override
    public ProcessAnswer process(ProcessRequest request) {
        Command command = request.command();
        if (command == null || !command.isValid()) {
            return new ProcessAnswer(Status.INVALID_REQUEST);
        }

        logContext.user(command.buyerId());
        logContext.ticket(Long.toString(command.ticketId()));
        try {
            if ("CANCEL_PAYMENT".equals(command.type())) {
                checkoutService.cancel(command);
                return new ProcessAnswer(Status.SUCCESS);
            }
            if ("IYZICO".equals(provider)) {
                checkoutService.register(command);
                return new ProcessAnswer(Status.SUCCESS);
            }
            if (!"SIMULATION".equals(provider)) {
                throw new IllegalStateException("Unsupported payment provider.");
            }
            return transactionTemplate.execute(transaction -> {
                boolean claimed = paymentRepository.claimCommand(command);
                Optional<String> resultType;
                if (claimed) {
                    paymentRepository.insertPayment(command, simulationOutcome);
                    resultType = paymentRepository.getPaymentOutcome(command)
                            .map(outcome -> SimulationOutcome.SUCCEEDED.name().equals(outcome)
                                    ? "PAYMENT_SUCCEEDED" : "PAYMENT_FAILED");
                } else {
                    resultType = paymentRepository.getPreviousResult(command);
                }

                if (resultType.isEmpty()) {
                    transaction.setRollbackOnly();
                    logger.warn("Ignoring conflicting fields in a repeated payment request.");
                    return new ProcessAnswer(Status.INVALID_REQUEST);
                }

                paymentRepository.completeCommand(command, resultType.get());
                paymentOutbox.enqueue(new PurchaseResult(
                        command.commandId(), resultType.get(), command.ticketId(), command.amountMinor(), command.currency()));
                return new ProcessAnswer(Status.SUCCESS);
            });
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new ProcessAnswer(Status.FAILURE);
        }
    }
}
