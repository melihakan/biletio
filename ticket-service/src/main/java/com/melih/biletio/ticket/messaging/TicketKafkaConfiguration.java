package com.melih.biletio.ticket.messaging;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
class TicketKafkaConfiguration {

    @Bean
    KafkaAdmin.NewTopics ticketPurchaseTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(TicketPurchaseMessages.CAPACITY_COMMANDS).partitions(1).replicas(1).build(),
                TopicBuilder.name(TicketPurchaseMessages.PAYMENT_COMMANDS).partitions(1).replicas(1).build(),
                TopicBuilder.name(TicketPurchaseMessages.TICKET_CONFIRMED).partitions(1).replicas(1).build(),
                TopicBuilder.name(TicketPurchaseMessages.PURCHASE_RESULTS).partitions(1).replicas(1).build());
    }

    @Bean
    DefaultErrorHandler purchaseResultErrorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}
