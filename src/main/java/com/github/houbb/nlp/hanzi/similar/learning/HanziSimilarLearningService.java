
package com.github.houbb.nlp.hanzi.similar.learning;

import com.github.houbb.nlp.hanzi.similar.learning.config.LearningServiceConfig;
import com.github.houbb.nlp.hanzi.similar.learning.kafka.FeedbackKafkaConsumer;
import com.github.houbb.nlp.hanzi.similar.learning.persistence.CompositePersistenceService;
import com.github.houbb.nlp.hanzi.similar.learning.persistence.DatabasePersistenceService;
import com.github.houbb.nlp.hanzi.similar.learning.persistence.FilePersistenceService;
import com.github.houbb.nlp.hanzi.similar.learning.persistence.PersistenceService;
import com.github.houbb.nlp.hanzi.similar.learning.scheduler.PersistenceScheduler;
import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 汉字相似度在线学习服务
 * 常驻进程，监听 Kafka 消息队列中的用户反馈事件，
 * 实时更新用户自定义相似度映射表，并定期持久化
 *
 * @since 1.4.0
 */
public class HanziSimilarLearningService {

    private static final Logger logger = LoggerFactory.getLogger(HanziSimilarLearningService.class);

    private final LearningServiceConfig config;

    private SimilarityLearningService learningService;

    private FeedbackKafkaConsumer kafkaConsumer;

    private PersistenceScheduler persistenceScheduler;

    private CompositePersistenceService compositePersistence;

    private final AtomicBoolean running = new AtomicBoolean(false);

    private final CountDownLatch shutdownLatch = new CountDownLatch(1);

    public HanziSimilarLearningService() {
        this.config = new LearningServiceConfig();
    }

    public HanziSimilarLearningService(LearningServiceConfig config) {
        this.config = config;
    }

    public void start() {
        if (running.get()) {
            logger.warn("Service is already running");
            return;
        }

        logger.info("Starting Hanzi Similarity Learning Service...");

        try {
            initLearningService();
            initPersistence();
            loadPersistedData();
            initKafkaConsumer();
            initPersistenceScheduler();

            registerShutdownHook();

            running.set(true);
            logger.info("Hanzi Similarity Learning Service started successfully");
            logServiceStatus();
        } catch (Exception e) {
            logger.error("Failed to start service", e);
            stop();
            throw new RuntimeException("Failed to start service", e);
        }
    }

    private void initLearningService() {
        learningService = new SimilarityLearningService(
                config.getLearningRate(),
                config.getLearningMinSimilarity(),
                config.getLearningMaxSimilarity()
        );
        logger.info("Learning service initialized");
    }

    private void initPersistence() {
        compositePersistence = new CompositePersistenceService();

        FilePersistenceService filePersistence = new FilePersistenceService(config.getPersistenceFilePath());
        compositePersistence.addPersistenceService(filePersistence);
        logger.info("File persistence added, path: {}", config.getPersistenceFilePath());

        if (config.isDatabasePersistenceEnabled()) {
            DatabasePersistenceService dbPersistence = new DatabasePersistenceService(
                    config.getPersistenceDbUrl(),
                    config.getPersistenceDbUsername(),
                    config.getPersistenceDbPassword(),
                    config.getPersistenceDbTable()
            );
            compositePersistence.addPersistenceService(dbPersistence);
            logger.info("Database persistence added, url: {}", config.getPersistenceDbUrl());
        } else {
            logger.info("Database persistence disabled");
        }
    }

    private void loadPersistedData() {
        logger.info("Loading persisted data...");
        boolean loaded = compositePersistence.load(learningService);
        if (loaded) {
            logger.info("Loaded {} learned similarity entries", learningService.getLearnedPairCount());
        } else {
            logger.info("No persisted data found, starting fresh");
        }
    }

    private void initKafkaConsumer() {
        kafkaConsumer = new FeedbackKafkaConsumer(
                learningService,
                config.getKafkaBootstrapServers(),
                config.getKafkaTopic(),
                config.getKafkaGroupId()
        );
        kafkaConsumer.start();
        logger.info("Kafka consumer started, topic: {}", config.getKafkaTopic());
    }

    private void initPersistenceScheduler() {
        persistenceScheduler = new PersistenceScheduler(
                learningService,
                compositePersistence,
                config.getPersistenceIntervalSeconds()
        );
        persistenceScheduler.start();
        logger.info("Persistence scheduler started, interval: {}s", config.getPersistenceIntervalSeconds());
    }

    private void registerShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutdown hook triggered");
            stop();
        }, "service-shutdown-hook"));
    }

    public void stop() {
        if (!running.getAndSet(false)) {
            return;
        }

        logger.info("Stopping Hanzi Similarity Learning Service...");

        try {
            if (kafkaConsumer != null) {
                kafkaConsumer.stop();
            }
        } catch (Exception e) {
            logger.error("Error stopping Kafka consumer", e);
        }

        try {
            if (persistenceScheduler != null) {
                persistenceScheduler.stop();
            }
        } catch (Exception e) {
            logger.error("Error stopping persistence scheduler", e);
        }

        try {
            if (compositePersistence != null && learningService != null) {
                logger.info("Performing final persistence...");
                compositePersistence.save(learningService);
            }
        } catch (Exception e) {
            logger.error("Error during final persistence", e);
        }

        shutdownLatch.countDown();
        logger.info("Hanzi Similarity Learning Service stopped");
    }

    public void awaitShutdown() throws InterruptedException {
        shutdownLatch.await();
    }

    private void logServiceStatus() {
        logger.info("=== Service Status ===");
        logger.info("Kafka bootstrap servers: {}", config.getKafkaBootstrapServers());
        logger.info("Kafka topic: {}", config.getKafkaTopic());
        logger.info("Kafka group id: {}", config.getKafkaGroupId());
        logger.info("Persistence file: {}", config.getPersistenceFilePath());
        logger.info("DB persistence enabled: {}", config.isDatabasePersistenceEnabled());
        logger.info("Persistence interval: {}s", config.getPersistenceIntervalSeconds());
        logger.info("Learning rate: {}", config.getLearningRate());
        logger.info("Learned pairs: {}", learningService.getLearnedPairCount());
        logger.info("======================");
    }

    public boolean isRunning() {
        return running.get();
    }

    public SimilarityLearningService getLearningService() {
        return learningService;
    }

    public FeedbackKafkaConsumer getKafkaConsumer() {
        return kafkaConsumer;
    }

    public PersistenceScheduler getPersistenceScheduler() {
        return persistenceScheduler;
    }

    public PersistenceService getPersistenceService() {
        return compositePersistence;
    }

    public LearningServiceConfig getConfig() {
        return config;
    }

    public static void main(String[] args) {
        logger.info("=== Hanzi Similarity Online Learning Service ===");

        HanziSimilarLearningService service = new HanziSimilarLearningService();

        try {
            service.start();
            service.awaitShutdown();
        } catch (Exception e) {
            logger.error("Service failed", e);
            System.exit(1);
        }

        logger.info("Service exited normally");
    }

}
