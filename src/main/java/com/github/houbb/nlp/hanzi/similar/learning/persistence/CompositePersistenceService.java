
package com.github.houbb.nlp.hanzi.similar.learning.persistence;

import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 复合持久化服务
 * 支持同时持久化到多个存储
 *
 * @since 1.4.0
 */
public class CompositePersistenceService implements PersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(CompositePersistenceService.class);

    private final List<PersistenceService> persistenceServices;

    public CompositePersistenceService() {
        this.persistenceServices = new ArrayList<>();
    }

    public CompositePersistenceService(List<PersistenceService> persistenceServices) {
        this.persistenceServices = new ArrayList<>(persistenceServices);
    }

    public void addPersistenceService(PersistenceService service) {
        if (service != null) {
            persistenceServices.add(service);
        }
    }

    public void removePersistenceService(PersistenceService service) {
        persistenceServices.remove(service);
    }

    @Override
    public void save(SimilarityLearningService learningService) {
        if (persistenceServices.isEmpty()) {
            logger.warn("No persistence services configured, skipping save");
            return;
        }

        for (PersistenceService service : persistenceServices) {
            try {
                service.save(learningService);
            } catch (Exception e) {
                logger.error("Persistence service {} failed to save", service.getName(), e);
            }
        }
    }

    @Override
    public boolean load(SimilarityLearningService learningService) {
        if (persistenceServices.isEmpty()) {
            logger.warn("No persistence services configured, skipping load");
            return false;
        }

        boolean loaded = false;
        for (PersistenceService service : persistenceServices) {
            try {
                if (service.load(learningService)) {
                    loaded = true;
                    logger.info("Successfully loaded data from {}", service.getName());
                }
            } catch (Exception e) {
                logger.error("Persistence service {} failed to load", service.getName(), e);
            }
        }

        return loaded;
    }

    @Override
    public String getName() {
        return "CompositePersistence";
    }

    public List<PersistenceService> getPersistenceServices() {
        return persistenceServices;
    }

    public int getServiceCount() {
        return persistenceServices.size();
    }

}
