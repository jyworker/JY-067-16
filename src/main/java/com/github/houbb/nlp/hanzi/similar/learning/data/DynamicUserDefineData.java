
package com.github.houbb.nlp.hanzi.similar.learning.data;

import com.github.houbb.heaven.util.io.StreamUtil;
import com.github.houbb.heaven.util.lang.StringUtil;
import com.github.houbb.nlp.hanzi.similar.api.IHanziData;
import com.github.houbb.nlp.hanzi.similar.constant.HanziSimilarDataConst;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 可动态更新的用户自定义相似度数据
 * 支持运行时动态增删改相似度映射
 *
 * @since 1.4.0
 */
public class DynamicUserDefineData implements IHanziData<Double> {

    private static final Logger logger = LoggerFactory.getLogger(DynamicUserDefineData.class);

    private final ConcurrentHashMap<String, Double> dataMap;

    public DynamicUserDefineData() {
        this.dataMap = new ConcurrentHashMap<>();
        loadFromClasspath();
    }

    private void loadFromClasspath() {
        try {
            List<String> lines = StreamUtil.readAllLines(HanziSimilarDataConst.USER_DEFINE);
            if (lines != null && !lines.isEmpty()) {
                for (String line : lines) {
                    if (StringUtil.isBlank(line)) {
                        continue;
                    }
                    String[] strings = line.split(StringUtil.BLANK);
                    if (strings.length >= 2) {
                        try {
                            dataMap.put(strings[0], Double.valueOf(strings[1]));
                        } catch (NumberFormatException e) {
                            logger.warn("Invalid similarity value in line: {}", line);
                        }
                    }
                }
                logger.info("Loaded {} user-defined similarity entries from classpath", dataMap.size());
            }
        } catch (Exception e) {
            logger.warn("Failed to load user define data from classpath: {}", e.getMessage());
        }
    }

    @Override
    public Map<String, Double> dataMap() {
        return Collections.unmodifiableMap(dataMap);
    }

    public void put(String key, Double value) {
        if (key == null || value == null) {
            return;
        }
        if (value < 0.0 || value > 1.0) {
            logger.warn("Similarity value {} out of range [0, 1], clamping", value);
            value = Math.max(0.0, Math.min(1.0, value));
        }
        dataMap.put(key, value);
    }

    public void put(String charOne, String charTwo, Double value) {
        if (charOne == null || charTwo == null) {
            return;
        }
        put(charOne + charTwo, value);
        put(charTwo + charOne, value);
    }

    public void remove(String key) {
        dataMap.remove(key);
    }

    public void remove(String charOne, String charTwo) {
        if (charOne == null || charTwo == null) {
            return;
        }
        dataMap.remove(charOne + charTwo);
        dataMap.remove(charTwo + charOne);
    }

    public Double get(String key) {
        return dataMap.get(key);
    }

    public Double get(String charOne, String charTwo) {
        if (charOne == null || charTwo == null) {
            return null;
        }
        return dataMap.get(charOne + charTwo);
    }

    public boolean containsKey(String key) {
        return dataMap.containsKey(key);
    }

    public int size() {
        return dataMap.size();
    }

    public void clear() {
        dataMap.clear();
    }

    public void putAll(Map<String, Double> map) {
        if (map == null || map.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Double> entry : map.entrySet()) {
            put(entry.getKey(), entry.getValue());
        }
    }

}
