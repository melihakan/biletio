package com.melih.biletio.payment.checkout;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class CheckoutReconciler {

    private static final Logger logger = LoggerFactory.getLogger(CheckoutReconciler.class);
    private final CheckoutService checkoutService;

    CheckoutReconciler(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @Scheduled(fixedDelayString = "${biletio.payment.checkout-delay-ms:3000}")
    public void reconcile() {
        for (Long ticketId : checkoutService.dueSessions()) {
            try {
                checkoutService.reconcile(ticketId);
            } catch (RuntimeException ex) {
                logger.error("Exception occurred.", ex);
            }
        }
    }
}
