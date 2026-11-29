package com.melih.biletio.payment.messaging;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
class PaymentKafkaConfiguration {

    @Bean
    KafkaAdmin.NewTopics paymentTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(PaymentMessages.PAYMENT_COMMANDS).partitions(1).replicas(1).build(),
                TopicBuilder.name(PaymentMessages.PURCHASE_RESULTS).partitions(1).replicas(1).build());
    }

    @Bean
    DefaultErrorHandler paymentCommandErrorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}
