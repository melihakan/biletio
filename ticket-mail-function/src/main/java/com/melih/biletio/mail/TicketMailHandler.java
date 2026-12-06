package com.melih.biletio.mail;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import com.melih.biletio.mail.service.TicketMailService.SendAnswer;
import com.melih.biletio.mail.service.TicketMailService.SendRequest;
import com.melih.biletio.mail.service.TicketMailService;
import com.melih.biletio.observability.LogContext;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.ObjectMapper;

public class TicketMailHandler implements RequestStreamHandler {

    private final ConfigurableApplicationContext application;

    public TicketMailHandler() {
        this.application = new SpringApplicationBuilder(MailFunctionApplication.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .run();
    }

    @Override
    public void handleRequest(InputStream input, OutputStream output, Context context) throws IOException {
        ObjectMapper objectMapper = application.getBean(ObjectMapper.class);
        LogContext logContext = application.getBean(LogContext.class);
        SendRequest request = objectMapper.readValue(input, SendRequest.class);
        try (LogContext.Scope scope = logContext.open(
                request == null ? null : request.correlationId(),
                request == null ? null : request.userId(),
                request == null ? null : Long.toString(request.ticketId()))) {
            SendAnswer answer = application.getBean(TicketMailService.class).send(request);
            if (!"SUCCESS".equals(answer.status())) {
                throw new IOException("Ticket email delivery failed.");
            }
            objectMapper.writeValue(output, answer);
        }
    }
}
