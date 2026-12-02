package com.melih.biletio.observability;

import java.nio.charset.StandardCharsets;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.listener.RecordInterceptor;

public final class CorrelationKafka implements RecordInterceptor<Object, Object> {

    private static final Logger logger = LoggerFactory.getLogger(CorrelationKafka.class);
    private final ThreadLocal<LogContext.Scope> context = new ThreadLocal<>();

    private final LogContext logContext;

    public CorrelationKafka(LogContext logContext) {
        this.logContext = logContext;
    }

    public ProducerRecord<String, String> record(
            String topic, long ticketId, String payload, String correlationId, String userId) {
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, Long.toString(ticketId), payload);
        record.headers().add(LogContext.CORRELATION_HEADER,
                logContext.normalize(correlationId).getBytes(StandardCharsets.UTF_8));
        record.headers().add(LogContext.TICKET_HEADER, Long.toString(ticketId).getBytes(StandardCharsets.UTF_8));
        if (userId != null) {
            record.headers().add(LogContext.USER_HEADER, userId.getBytes(StandardCharsets.UTF_8));
        }
        return record;
    }

    @Override
    public ConsumerRecord<Object, Object> intercept(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        context.set(logContext.open(
                header(record, LogContext.CORRELATION_HEADER),
                header(record, LogContext.USER_HEADER),
                header(record, LogContext.TICKET_HEADER) == null
                        ? String.valueOf(record.key()) : header(record, LogContext.TICKET_HEADER)));
        logger.info("Kafka record received topic={} partition={} offset={}",
                record.topic(), record.partition(), record.offset());
        return record;
    }

    @Override
    public void success(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        logger.info("Kafka record processed topic={} partition={} offset={}",
                record.topic(), record.partition(), record.offset());
    }

    @Override
    public void failure(ConsumerRecord<Object, Object> record, Exception exception, Consumer<Object, Object> consumer) {
        logger.error("Exception occurred.", exception);
    }

    @Override
    public void afterRecord(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        LogContext.Scope scope = context.get();
        if (scope != null) {
            scope.close();
        }
        context.remove();
    }

    private String header(ConsumerRecord<Object, Object> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null || header.value() == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
