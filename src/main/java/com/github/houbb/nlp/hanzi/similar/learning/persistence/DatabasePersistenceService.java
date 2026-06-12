
package com.github.houbb.nlp.hanzi.similar.learning.persistence;

import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.*;
import java.util.Date;
import java.util.Map;

/**
 * 数据库持久化服务
 * 将相似度数据保存到数据库
 *
 * @since 1.4.0
 */
public class DatabasePersistenceService implements PersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(DatabasePersistenceService.class);

    private static final String DEFAULT_TABLE_NAME = "hanzi_similarity_learned";

    private final DataSource dataSource;

    private final String tableName;

    public DatabasePersistenceService(String jdbcUrl, String username, String password) {
        this(jdbcUrl, username, password, DEFAULT_TABLE_NAME);
    }

    public DatabasePersistenceService(String jdbcUrl, String username, String password, String tableName) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);

        this.dataSource = new HikariDataSource(config);
        this.tableName = tableName;

        ensureTableExists();
    }

    public DatabasePersistenceService(DataSource dataSource) {
        this(dataSource, DEFAULT_TABLE_NAME);
    }

    public DatabasePersistenceService(DataSource dataSource, String tableName) {
        this.dataSource = dataSource;
        this.tableName = tableName;
        ensureTableExists();
    }

    private void ensureTableExists() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            String sql = buildCreateTableSql();
            stmt.execute(sql);
            logger.info("Ensured table {} exists", tableName);
        } catch (SQLException e) {
            logger.error("Failed to create table {}", tableName, e);
            throw new RuntimeException("Failed to create table " + tableName, e);
        }
    }

    private String buildCreateTableSql() {
        return "CREATE TABLE IF NOT EXISTS " + tableName + " (" +
                "  char_pair VARCHAR(4) NOT NULL PRIMARY KEY," +
                "  similarity DOUBLE NOT NULL," +
                "  positive_count BIGINT NOT NULL DEFAULT 0," +
                "  negative_count BIGINT NOT NULL DEFAULT 0," +
                "  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                ")";
    }

    @Override
    public void save(SimilarityLearningService learningService) {
        Map<String, Double> similarityMap = learningService.getSimilarityMap();
        Map<String, SimilarityLearningService.FeedbackStats> statsMap = learningService.getAllFeedbackStats();

        if (similarityMap.isEmpty()) {
            logger.info("No similarity data to save, skipping database persistence");
            return;
        }

        String upsertSql = buildUpsertSql();

        int savedCount = 0;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(upsertSql)) {

            conn.setAutoCommit(false);

            int batchSize = 0;
            for (Map.Entry<String, Double> entry : similarityMap.entrySet()) {
                String key = entry.getKey();
                Double similarity = entry.getValue();

                SimilarityLearningService.FeedbackStats stats = statsMap.get(key);
                long positiveCount = 0;
                long negativeCount = 0;
                if (stats != null) {
                    positiveCount = stats.positiveCount.get();
                    negativeCount = stats.negativeCount.get();
                }

                pstmt.setString(1, key);
                pstmt.setDouble(2, similarity);
                pstmt.setLong(3, positiveCount);
                pstmt.setLong(4, negativeCount);
                pstmt.setTimestamp(5, new Timestamp(new Date().getTime()));
                pstmt.setDouble(6, similarity);
                pstmt.setLong(7, positiveCount);
                pstmt.setLong(8, negativeCount);
                pstmt.setTimestamp(9, new Timestamp(new Date().getTime()));

                pstmt.addBatch();
                batchSize++;

                if (batchSize >= 100) {
                    int[] results = pstmt.executeBatch();
                    savedCount += countAffectedRows(results);
                    batchSize = 0;
                }
            }

            if (batchSize > 0) {
                int[] results = pstmt.executeBatch();
                savedCount += countAffectedRows(results);
            }

            conn.commit();

            logger.info("Saved {} similarity entries to database table: {}", savedCount, tableName);
        } catch (SQLException e) {
            logger.error("Failed to save similarity data to database", e);
            throw new RuntimeException("Failed to save similarity data to database", e);
        }
    }

    private int countAffectedRows(int[] results) {
        int count = 0;
        for (int result : results) {
            if (result >= 0) {
                count += result;
            } else if (result == Statement.SUCCESS_NO_INFO) {
                count++;
            }
        }
        return count;
    }

    private String buildUpsertSql() {
        return "MERGE INTO " + tableName + " (char_pair, similarity, positive_count, negative_count, updated_at) " +
                "KEY(char_pair) " +
                "VALUES (?, ?, ?, ?, ?) " +
                "WHEN MATCHED THEN UPDATE SET " +
                "  similarity = ?, " +
                "  positive_count = ?, " +
                "  negative_count = ?, " +
                "  updated_at = ?";
    }

    @Override
    public boolean load(SimilarityLearningService learningService) {
        String sql = "SELECT char_pair, similarity FROM " + tableName;

        int count = 0;
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                String charPair = rs.getString("char_pair");
                double similarity = rs.getDouble("similarity");
                learningService.getDynamicUserDefineData().put(charPair, similarity);
                count++;
            }

            logger.info("Loaded {} similarity entries from database table: {}", count, tableName);
            return count > 0;
        } catch (SQLException e) {
            logger.error("Failed to load similarity data from database", e);
            return false;
        }
    }

    @Override
    public String getName() {
        return "DatabasePersistence";
    }

    public String getTableName() {
        return tableName;
    }

    public DataSource getDataSource() {
        return dataSource;
    }

}
