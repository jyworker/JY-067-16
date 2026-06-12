
package com.github.houbb.nlp.hanzi.similar.learning.persistence;

import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

/**
 * 文件持久化服务
 * 将相似度数据保存到本地文件
 *
 * @since 1.4.0
 */
public class FilePersistenceService implements PersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(FilePersistenceService.class);

    private final String filePath;

    private final boolean backupEnabled;

    public FilePersistenceService(String filePath) {
        this(filePath, true);
    }

    public FilePersistenceService(String filePath, boolean backupEnabled) {
        this.filePath = filePath;
        this.backupEnabled = backupEnabled;
    }

    @Override
    public void save(SimilarityLearningService learningService) {
        Map<String, Double> similarityMap = learningService.getSimilarityMap();

        try {
            Path path = Paths.get(filePath);
            Path parentDir = path.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }

            if (backupEnabled && Files.exists(path)) {
                backupFile(path);
            }

            File tempFile = new File(filePath + ".tmp");
            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(tempFile), StandardCharsets.UTF_8))) {

                for (Map.Entry<String, Double> entry : similarityMap.entrySet()) {
                    writer.write(entry.getKey() + " " + entry.getValue());
                    writer.newLine();
                }
            }

            File targetFile = new File(filePath);
            if (!tempFile.renameTo(targetFile)) {
                throw new IOException("Failed to rename temp file to target file");
            }

            logger.info("Saved {} similarity entries to file: {}", similarityMap.size(), filePath);
        } catch (Exception e) {
            logger.error("Failed to save similarity data to file: {}", filePath, e);
            throw new RuntimeException("Failed to save similarity data to file", e);
        }
    }

    private void backupFile(Path path) throws IOException {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss");
        String backupPath = filePath + "." + sdf.format(new Date()) + ".bak";
        Files.copy(path, Paths.get(backupPath));
        logger.debug("Backed up file to: {}", backupPath);
    }

    @Override
    public boolean load(SimilarityLearningService learningService) {
        File file = new File(filePath);
        if (!file.exists()) {
            logger.info("Persistence file not found: {}, starting with empty data", filePath);
            return false;
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {

            String line;
            int count = 0;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }

                String[] parts = line.split(" ");
                if (parts.length >= 2) {
                    String key = parts[0];
                    try {
                        double value = Double.parseDouble(parts[1]);
                        learningService.getDynamicUserDefineData().put(key, value);
                        count++;
                    } catch (NumberFormatException e) {
                        logger.warn("Invalid similarity value in line: {}", line);
                    }
                }
            }

            logger.info("Loaded {} similarity entries from file: {}", count, filePath);
            return true;
        } catch (Exception e) {
            logger.error("Failed to load similarity data from file: {}", filePath, e);
            return false;
        }
    }

    @Override
    public String getName() {
        return "FilePersistence";
    }

    public String getFilePath() {
        return filePath;
    }

}
