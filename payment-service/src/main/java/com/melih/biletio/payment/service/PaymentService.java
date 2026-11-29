package com.melih.biletio.payment.service;

import com.melih.biletio.payment.messaging.PaymentMessages.Command;

public interface PaymentService {

    ProcessAnswer process(ProcessRequest request);

    record ProcessRequest(Command command) {
    }

    record ProcessAnswer(Status status) {
    }

    enum Status {
        SUCCESS,
        INVALID_REQUEST,
        FAILURE
    }

    enum SimulationOutcome {
        SUCCEEDED,
        DECLINED
    }
}
