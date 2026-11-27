package com.melih.biletio.event.messaging;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
class EventKafkaConfiguration {

    @Bean
    KafkaAdmin.NewTopics capacityTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(CapacityMessages.CAPACITY_COMMANDS).partitions(1).replicas(1).build(),
                TopicBuilder.name(CapacityMessages.PURCHASE_RESULTS).partitions(1).replicas(1).build());
    }

    @Bean
    DefaultErrorHandler capacityCommandErrorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}
