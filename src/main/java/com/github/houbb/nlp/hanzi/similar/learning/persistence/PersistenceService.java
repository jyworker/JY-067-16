
package com.github.houbb.nlp.hanzi.similar.learning.persistence;

import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;

/**
 * 持久化服务接口
 * 负责将学习到的相似度数据持久化
 *
 * @since 1.4.0
 */
public interface PersistenceService {

    /**
     * 保存相似度数据
     * @param learningService 学习服务实例
     */
    void save(SimilarityLearningService learningService);

    /**
     * 加载相似度数据
     * @param learningService 学习服务实例
     * @return 是否加载成功
     */
    boolean load(SimilarityLearningService learningService);

    /**
     * 获取持久化服务名称
     * @return 名称
     */
    String getName();

}
