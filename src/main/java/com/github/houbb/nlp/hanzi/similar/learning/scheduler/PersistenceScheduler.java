
package com.github.houbb.nlp.hanzi.similar.learning.scheduler;

import com.github.houbb.nlp.hanzi.similar.learning.persistence.PersistenceService;
import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 定时持久化调度器
 * 定期将学习到的相似度数据持久化
 *
 * @since 1.4.0
 */
public class PersistenceScheduler {

    private static final Logger logger = LoggerFactory.getLogger(PersistenceScheduler.class);

    private final SimilarityLearningService learningService;

    private final PersistenceService persistenceService;

    private final long intervalSeconds;

    private ScheduledExecutorService scheduler;

    private ScheduledFuture<?> scheduledFuture;

    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile long lastPersistenceTime;

    public PersistenceScheduler(SimilarityLearningService learningService,
                                PersistenceService persistenceService,
                                long intervalSeconds) {
        this.learningService = learningService;
        this.persistenceService = persistenceService;
        this.intervalSeconds = intervalSeconds;
    }

    public void start() {
        if (running.get()) {
            logger.warn("Persistence scheduler is already running");
            return;
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "persistence-scheduler");
            t.setDaemon(true);
            return t;
        });

        scheduledFuture = scheduler.scheduleAtFixedRate(
                this::persist,
                intervalSeconds,
                intervalSeconds,
                TimeUnit.SECONDS
        );

        running.set(true);
        lastPersistenceTime = System.currentTimeMillis();

        logger.info("Persistence scheduler started, interval={} seconds", intervalSeconds);
    }

    private void persist() {
        try {
            logger.info("Starting scheduled persistence...");
            persistenceService.save(learningService);
            lastPersistenceTime = System.currentTimeMillis();
            logger.info("Scheduled persistence completed successfully");
        } catch (Exception e) {
            logger.error("Scheduled persistence failed", e);
        }
    }

    public void triggerNow() {
        logger.info("Manual persistence triggered");
        persist();
    }

    public void stop() {
        if (!running.get()) {
            return;
        }

        running.set(false);

        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
        }

        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(30, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        try {
            persist();
            logger.info("Final persistence completed before shutdown");
        } catch (Exception e) {
            logger.error("Final persistence failed", e);
        }

        logger.info("Persistence scheduler stopped");
    }

    public boolean isRunning() {
        return running.get();
    }

    public long getIntervalSeconds() {
        return intervalSeconds;
    }

    public long getLastPersistenceTime() {
        return lastPersistenceTime;
    }

    public long getSecondsSinceLastPersistence() {
        return (System.currentTimeMillis() - lastPersistenceTime) / 1000;
    }

}
