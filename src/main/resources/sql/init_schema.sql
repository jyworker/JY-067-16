
-- ==========================================
-- 汉字相似度学习服务 - 数据库初始化脚本
-- ==========================================

-- 学习到的相似度映射表
CREATE TABLE IF NOT EXISTS hanzi_similarity_learned (
    char_pair VARCHAR(4) NOT NULL COMMENT '汉字对（两个汉字组成的key）',
    similarity DOUBLE NOT NULL COMMENT '相似度值（0-1）',
    positive_count BIGINT NOT NULL DEFAULT 0 COMMENT '正向反馈次数',
    negative_count BIGINT NOT NULL DEFAULT 0 COMMENT '负向反馈次数',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (char_pair),
    INDEX idx_similarity (similarity),
    INDEX idx_updated_at (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='汉字相似度学习结果表';

-- 反馈事件日志表（可选，用于审计和分析）
CREATE TABLE IF NOT EXISTS hanzi_feedback_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    char_one VARCHAR(1) NOT NULL COMMENT '第一个汉字',
    char_two VARCHAR(1) NOT NULL COMMENT '第二个汉字',
    similar TINYINT(1) NOT NULL COMMENT '是否相似（1-相似，0-不相似）',
    user_id VARCHAR(64) DEFAULT NULL COMMENT '用户ID',
    source VARCHAR(32) DEFAULT NULL COMMENT '反馈来源',
    timestamp BIGINT NOT NULL COMMENT '反馈时间戳',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_char_pair (char_one, char_two),
    INDEX idx_user_id (user_id),
    INDEX idx_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户反馈日志表';
