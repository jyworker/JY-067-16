
package com.github.houbb.nlp.hanzi.similar.learning.service;

import com.github.houbb.nlp.hanzi.similar.bs.HanziSimilarBs;
import com.github.houbb.nlp.hanzi.similar.learning.data.DynamicUserDefineData;
import com.github.houbb.nlp.hanzi.similar.learning.model.FeedbackEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 相似度学习服务
 * 处理用户反馈，实时更新用户自定义相似度映射表
 * 采用增量学习策略，基于反馈调整相似度值
 *
 * @since 1.4.0
 */
public class SimilarityLearningService {

    private static final Logger logger = LoggerFactory.getLogger(SimilarityLearningService.class);

    private final DynamicUserDefineData dynamicUserDefineData;

    private final HanziSimilarBs hanziSimilarBs;

    private final ConcurrentHashMap<String, FeedbackStats> feedbackStatsMap;

    private final AtomicLong totalFeedbackCount;

    private final double learningRate;

    private final double minSimilarity;

    private final double maxSimilarity;

    public SimilarityLearningService() {
        this(0.05, 0.0, 1.0);
    }

    public SimilarityLearningService(double learningRate, double minSimilarity, double maxSimilarity) {
        this.learningRate = learningRate;
        this.minSimilarity = minSimilarity;
        this.maxSimilarity = maxSimilarity;
        this.dynamicUserDefineData = new DynamicUserDefineData();
        this.feedbackStatsMap = new ConcurrentHashMap<>();
        this.totalFeedbackCount = new AtomicLong(0);
        this.hanziSimilarBs = HanziSimilarBs.newInstance()
                .userDefineData(dynamicUserDefineData)
                .init();
        logger.info("SimilarityLearningService initialized, learningRate={}", learningRate);
    }

    public void processFeedback(FeedbackEvent event) {
        if (event == null || !event.isValid()) {
            logger.warn("Invalid feedback event: {}", event);
            return;
        }

        String key = event.getKey();
        String charOne = event.getCharOne();
        String charTwo = event.getCharTwo();

        FeedbackStats stats = feedbackStatsMap.computeIfAbsent(key, k -> new FeedbackStats());

        if (event.isSimilar()) {
            stats.positiveCount.incrementAndGet();
        } else {
            stats.negativeCount.incrementAndGet();
        }
        stats.lastUpdateTime = System.currentTimeMillis();

        totalFeedbackCount.incrementAndGet();

        updateSimilarity(charOne, charTwo, event.isSimilar(), stats);

        logger.debug("Processed feedback: {} - {}, similar={}, total feedbacks={}",
                charOne, charTwo, event.isSimilar(), totalFeedbackCount.get());
    }

    private void updateSimilarity(String charOne, String charTwo, boolean similar, FeedbackStats stats) {
        double currentSimilarity;
        Double existing = dynamicUserDefineData.get(charOne, charTwo);

        if (existing != null) {
            currentSimilarity = existing;
        } else {
            try {
                currentSimilarity = hanziSimilarBs.similar(charOne.charAt(0), charTwo.charAt(0));
            } catch (Exception e) {
                logger.error("Failed to calculate base similarity for {}-{}", charOne, charTwo, e);
                return;
            }
        }

        double newSimilarity = calculateNewSimilarity(currentSimilarity, similar, stats);

        newSimilarity = Math.max(minSimilarity, Math.min(maxSimilarity, newSimilarity));

        dynamicUserDefineData.put(charOne, charTwo, newSimilarity);
        stats.currentSimilarity = newSimilarity;

        logger.trace("Updated similarity for {}-{}: {} -> {}", charOne, charTwo, currentSimilarity, newSimilarity);
    }

    private double calculateNewSimilarity(double currentSimilarity, boolean similar, FeedbackStats stats) {
        long total = stats.positiveCount.get() + stats.negativeCount.get();
        if (total <= 0) {
            return currentSimilarity;
        }

        double positiveRatio = (double) stats.positiveCount.get() / total;

        double targetSimilarity = positiveRatio;

        double adjustedLearningRate = learningRate * (1.0 / (1.0 + Math.log(total)));

        return currentSimilarity + adjustedLearningRate * (targetSimilarity - currentSimilarity);
    }

    public DynamicUserDefineData getDynamicUserDefineData() {
        return dynamicUserDefineData;
    }

    public HanziSimilarBs getHanziSimilarBs() {
        return hanziSimilarBs;
    }

    public long getTotalFeedbackCount() {
        return totalFeedbackCount.get();
    }

    public int getLearnedPairCount() {
        return dynamicUserDefineData.size();
    }

    public Map<String, Double> getSimilarityMap() {
        return dynamicUserDefineData.dataMap();
    }

    public FeedbackStats getFeedbackStats(String key) {
        return feedbackStatsMap.get(key);
    }

    public Map<String, FeedbackStats> getAllFeedbackStats() {
        return feedbackStatsMap;
    }

    public double getSimilarity(String charOne, String charTwo) {
        return hanziSimilarBs.similar(charOne.charAt(0), charTwo.charAt(0));
    }

    public static class FeedbackStats {
        public final AtomicLong positiveCount = new AtomicLong(0);
        public final AtomicLong negativeCount = new AtomicLong(0);
        public volatile long lastUpdateTime;
        public volatile double currentSimilarity;

        public long getTotalCount() {
            return positiveCount.get() + negativeCount.get();
        }

        public double getPositiveRatio() {
            long total = getTotalCount();
            if (total == 0) {
                return 0.0;
            }
            return (double) positiveCount.get() / total;
        }

        @Override
        public String toString() {
            return "FeedbackStats{" +
                    "positiveCount=" + positiveCount +
                    ", negativeCount=" + negativeCount +
                    ", lastUpdateTime=" + lastUpdateTime +
                    ", currentSimilarity=" + currentSimilarity +
                    '}';
        }
    }

}
