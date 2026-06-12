
package com.github.houbb.nlp.hanzi.similar.learning.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.houbb.nlp.hanzi.similar.learning.model.FeedbackEvent;
import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Kafka 消费者服务
 * 监听用户反馈事件并提交给学习服务处理
 *
 * @since 1.4.0
 */
public class FeedbackKafkaConsumer {

    private static final Logger logger = LoggerFactory.getLogger(FeedbackKafkaConsumer.class);

    private final SimilarityLearningService learningService;

    private final String bootstrapServers;

    private final String topic;

    private final String groupId;

    private final ObjectMapper objectMapper;

    private KafkaConsumer<String, String> consumer;

    private Thread consumerThread;

    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile long pollTimeoutMs = 1000;

    public FeedbackKafkaConsumer(SimilarityLearningService learningService,
                                 String bootstrapServers,
                                 String topic,
                                 String groupId) {
        this.learningService = learningService;
        this.bootstrapServers = bootstrapServers;
        this.topic = topic;
        this.groupId = groupId;
        this.objectMapper = new ObjectMapper();
    }

    public void start() {
        if (running.get()) {
            logger.warn("Kafka consumer is already running");
            return;
        }

        Properties props = buildConsumerProperties();
        consumer = new KafkaConsumer<>(props);
        consumer.subscribe(Collections.singletonList(topic));

        consumerThread = new Thread(this::consumeLoop, "kafka-feedback-consumer");
        consumerThread.setDaemon(true);
        running.set(true);
        consumerThread.start();

        logger.info("Kafka consumer started, topic={}, groupId={}, bootstrapServers={}",
                topic, groupId, bootstrapServers);
    }

    private Properties buildConsumerProperties() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "true");
        props.put(ConsumerConfig.AUTO_COMMIT_INTERVAL_MS_CONFIG, "5000");
        props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, "30000");
        props.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, "10000");
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, "500");
        return props;
    }

    private void consumeLoop() {
        try {
            while (running.get()) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(pollTimeoutMs));

                for (ConsumerRecord<String, String> record : records) {
                    try {
                        processRecord(record);
                    } catch (Exception e) {
                        logger.error("Error processing record at offset {}: {}", record.offset(), e.getMessage(), e);
                    }
                }
            }
        } catch (WakeupException e) {
            logger.info("Consumer woken up, shutting down");
        } catch (Exception e) {
            logger.error("Unexpected error in consumer loop", e);
        } finally {
            try {
                consumer.close();
                logger.info("Kafka consumer closed");
            } catch (Exception e) {
                logger.warn("Error closing consumer", e);
            }
        }
    }

    private void processRecord(ConsumerRecord<String, String> record) {
        String value = record.value();
        if (value == null || value.isEmpty()) {
            logger.warn("Empty record at offset {}", record.offset());
            return;
        }

        FeedbackEvent event = parseEvent(value);
        if (event == null) {
            logger.warn("Failed to parse event from record: {}", value);
            return;
        }

        learningService.processFeedback(event);

        if (logger.isDebugEnabled()) {
            logger.debug("Processed record: offset={}, event={}", record.offset(), event);
        }
    }

    private FeedbackEvent parseEvent(String json) {
        try {
            return objectMapper.readValue(json, FeedbackEvent.class);
        } catch (Exception e) {
            logger.warn("Failed to parse JSON: {}", e.getMessage());
            return parseSimpleFormat(json);
        }
    }

    private FeedbackEvent parseSimpleFormat(String text) {
        try {
            String[] parts = text.split(",");
            if (parts.length >= 3) {
                FeedbackEvent event = new FeedbackEvent();
                event.setCharOne(parts[0].trim());
                event.setCharTwo(parts[1].trim());
                event.setSimilar(Boolean.parseBoolean(parts[2].trim()));
                if (parts.length >= 4) {
                    event.setUserId(parts[3].trim());
                }
                return event;
            }
        } catch (Exception e) {
            logger.warn("Failed to parse simple format: {}", e.getMessage());
        }
        return null;
    }

    public void stop() {
        if (!running.get()) {
            return;
        }

        running.set(false);

        if (consumer != null) {
            consumer.wakeup();
        }

        if (consumerThread != null) {
            try {
                consumerThread.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.warn("Interrupted while waiting for consumer thread to stop");
            }
        }

        logger.info("Kafka consumer stopped");
    }

    public boolean isRunning() {
        return running.get();
    }

    public void setPollTimeoutMs(long pollTimeoutMs) {
        this.pollTimeoutMs = pollTimeoutMs;
    }

}
