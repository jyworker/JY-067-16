
package com.github.houbb.nlp.hanzi.similar.learning.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * 服务配置
 *
 * @since 1.4.0
 */
public class LearningServiceConfig {

    private static final Logger logger = LoggerFactory.getLogger(LearningServiceConfig.class);

    private static final String CONFIG_FILE = "application.properties";

    private static final String KAFKA_BOOTSTRAP_SERVERS = "kafka.bootstrap.servers";
    private static final String KAFKA_TOPIC = "kafka.topic";
    private static final String KAFKA_GROUP_ID = "kafka.group.id";

    private static final String PERSISTENCE_FILE_PATH = "persistence.file.path";
    private static final String PERSISTENCE_DB_URL = "persistence.db.url";
    private static final String PERSISTENCE_DB_USERNAME = "persistence.db.username";
    private static final String PERSISTENCE_DB_PASSWORD = "persistence.db.password";
    private static final String PERSISTENCE_DB_TABLE = "persistence.db.table";
    private static final String PERSISTENCE_INTERVAL_SECONDS = "persistence.interval.seconds";

    private static final String LEARNING_RATE = "learning.rate";
    private static final String LEARNING_MIN_SIMILARITY = "learning.min.similarity";
    private static final String LEARNING_MAX_SIMILARITY = "learning.max.similarity";

    private final Properties properties;

    public LearningServiceConfig() {
        this.properties = new Properties();
        loadConfig();
    }

    private void loadConfig() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (is != null) {
                properties.load(is);
                logger.info("Loaded configuration from {}", CONFIG_FILE);
            } else {
                logger.warn("Configuration file {} not found, using defaults", CONFIG_FILE);
            }
        } catch (IOException e) {
            logger.warn("Failed to load configuration: {}", e.getMessage());
        }

        loadSystemProperties();
    }

    private void loadSystemProperties() {
        String[] keys = {
                KAFKA_BOOTSTRAP_SERVERS, KAFKA_TOPIC, KAFKA_GROUP_ID,
                PERSISTENCE_FILE_PATH, PERSISTENCE_DB_URL, PERSISTENCE_DB_USERNAME,
                PERSISTENCE_DB_PASSWORD, PERSISTENCE_DB_TABLE, PERSISTENCE_INTERVAL_SECONDS,
                LEARNING_RATE, LEARNING_MIN_SIMILARITY, LEARNING_MAX_SIMILARITY
        };

        for (String key : keys) {
            String value = System.getProperty(key);
            if (value != null && !value.isEmpty()) {
                properties.setProperty(key, value);
                logger.debug("Overrode config {} from system property", key);
            }
        }
    }

    public String getKafkaBootstrapServers() {
        return properties.getProperty(KAFKA_BOOTSTRAP_SERVERS, "localhost:9092");
    }

    public String getKafkaTopic() {
        return properties.getProperty(KAFKA_TOPIC, "hanzi-similarity-feedback");
    }

    public String getKafkaGroupId() {
        return properties.getProperty(KAFKA_GROUP_ID, "hanzi-similarity-learning");
    }

    public String getPersistenceFilePath() {
        return properties.getProperty(PERSISTENCE_FILE_PATH, "data/hanzi_similar_learned.txt");
    }

    public String getPersistenceDbUrl() {
        return properties.getProperty(PERSISTENCE_DB_URL, "");
    }

    public String getPersistenceDbUsername() {
        return properties.getProperty(PERSISTENCE_DB_USERNAME, "");
    }

    public String getPersistenceDbPassword() {
        return properties.getProperty(PERSISTENCE_DB_PASSWORD, "");
    }

    public String getPersistenceDbTable() {
        return properties.getProperty(PERSISTENCE_DB_TABLE, "hanzi_similarity_learned");
    }

    public long getPersistenceIntervalSeconds() {
        return Long.parseLong(properties.getProperty(PERSISTENCE_INTERVAL_SECONDS, "3600"));
    }

    public double getLearningRate() {
        return Double.parseDouble(properties.getProperty(LEARNING_RATE, "0.05"));
    }

    public double getLearningMinSimilarity() {
        return Double.parseDouble(properties.getProperty(LEARNING_MIN_SIMILARITY, "0.0"));
    }

    public double getLearningMaxSimilarity() {
        return Double.parseDouble(properties.getProperty(LEARNING_MAX_SIMILARITY, "1.0"));
    }

    public boolean isDatabasePersistenceEnabled() {
        String url = getPersistenceDbUrl();
        return url != null && !url.trim().isEmpty();
    }

    public String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

}
