package com.melih.biletio.mail.service;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Currency;

import jakarta.mail.internet.MimeMessage;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
class TicketMailServiceImpl implements TicketMailService {

    private static final Logger logger = LoggerFactory.getLogger(TicketMailServiceImpl.class);
    private static final DateTimeFormatter EVENT_TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Europe/Istanbul"));

    private final JavaMailSender mailSender;
    private final Validator validator;
    private final String from;

    TicketMailServiceImpl(
            JavaMailSender mailSender,
            Validator validator,
            @Value("${biletio.mail.from}") String from) {
        this.mailSender = mailSender;
        this.validator = validator;
        this.from = from;
    }

    @Override
    public SendAnswer send(SendRequest request) {
        if (request == null || !validator.validate(request).isEmpty()) {
            return new SendAnswer("INVALID_REQUEST", request == null ? 0 : request.ticketId());
        }
        try {
            int fractionDigits = Currency.getAvailableCurrencies().stream()
                    .filter(currency -> currency.getCurrencyCode().equals(request.currency()))
                    .mapToInt(Currency::getDefaultFractionDigits)
                    .findFirst()
                    .orElse(-1);
            String amount = fractionDigits < 0 ? request.amountMinor() + " alt birim"
                    : BigDecimal.valueOf(request.amountMinor(), fractionDigits).toPlainString();

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setValidateAddresses(true);
            helper.setFrom(from);
            helper.setTo(request.recipient());
            helper.setSubject("Biletio - Bilet onayı #" + request.ticketId());
            helper.setText("""
                    Biletiniz onaylandı.

                    Bilet numarası: %d
                    Etkinlik: %s
                    Konum: %s
                    Tarih: %s (Türkiye saati)
                    Ödenen tutar: %s %s
                    """.formatted(
                    request.ticketId(), request.eventTitle(), request.location(),
                    EVENT_TIME.format(request.startsAt()), amount, request.currency()));
            message.setHeader("Message-ID", "<biletio-ticket-" + request.ticketId() + "@biletio.local>");
            mailSender.send(message);
            logger.info("Ticket email accepted by SMTP.");
            return new SendAnswer("SUCCESS", request.ticketId());
        } catch (Exception ex) {
            logger.error("Exception occurred.", ex);
            return new SendAnswer("FAILURE", request.ticketId());
        }
    }
}
