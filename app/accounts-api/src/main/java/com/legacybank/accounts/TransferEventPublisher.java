package com.legacybank.accounts;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.Startup;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.json.Json;
import java.time.Duration;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

/** Publishes one JSON message to the "transfers" topic for each committed transfer. */
@ApplicationScoped
public class TransferEventPublisher {

    static final String TOPIC = "transfers";
    private static final Logger LOG = Logger.getLogger(TransferEventPublisher.class.getName());

    private String bootstrap;
    private Producer<String, String> producer;

    @PostConstruct
    void readConfig() {
        bootstrap = System.getenv("KAFKA_BOOTSTRAP");
        if (bootstrap == null || bootstrap.isBlank()) {
            throw new IllegalStateException("environment variable KAFKA_BOOTSTRAP is not set");
        }
    }

    /** Creates this bean at deployment, so a missing KAFKA_BOOTSTRAP fails the deployment right away. */
    void onStartup(@Observes Startup startup) {
        LOG.info("transfer events go to topic " + TOPIC + " on " + bootstrap);
    }

    /** Runs only after the transfer's transaction has committed; never for a rolled-back transfer. */
    void publish(@Observes(during = TransactionPhase.AFTER_SUCCESS) TransferCompleted event) {
        String json = toJson(event);
        ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC, String.valueOf(event.transferId()), json);
        try {
            producer().send(record, (metadata, error) -> {
                if (error != null) {
                    LOG.log(Level.SEVERE, "transfer event not delivered: " + json, error);
                }
            });
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "transfer event not sent: " + json, e);
        }
    }

    static String toJson(TransferCompleted e) {
        return Json.createObjectBuilder()
                .add("transferId", e.transferId())
                .add("from", e.from())
                .add("to", e.to())
                .add("amount", e.amount())
                .add("createdAt", e.createdAt().toString())
                .build()
                .toString();
    }

    /** Created on the first event, so Kafka being down or unresolvable doesn't stop the app from deploying. */
    private synchronized Producer<String, String> producer() {
        if (producer == null) {
            Properties props = new Properties();
            props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
            props.put(ProducerConfig.CLIENT_ID_CONFIG, "accounts-api");
            props.put(ProducerConfig.ACKS_CONFIG, "all");
            // send() runs on the HTTP thread after commit: don't hold it long when Kafka is unreachable.
            props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 5000);
            // Serializer instances, not class names: avoids class loading trouble inside WildFly.
            producer = new KafkaProducer<>(props, new StringSerializer(), new StringSerializer());
        }
        return producer;
    }

    @PreDestroy
    synchronized void close() {
        if (producer != null) {
            producer.close(Duration.ofSeconds(5));
        }
    }
}
