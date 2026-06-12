
package com.github.houbb.nlp.hanzi.similar.learning.model;

import java.io.Serializable;

/**
 * 用户反馈事件
 * 包含汉字对和相似/不相似标签
 *
 * @since 1.4.0
 */
public class FeedbackEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private String charOne;

    private String charTwo;

    private boolean similar;

    private String userId;

    private long timestamp;

    private String source;

    public FeedbackEvent() {
        this.timestamp = System.currentTimeMillis();
    }

    public FeedbackEvent(String charOne, String charTwo, boolean similar) {
        this.charOne = charOne;
        this.charTwo = charTwo;
        this.similar = similar;
        this.timestamp = System.currentTimeMillis();
    }

    public String getCharOne() {
        return charOne;
    }

    public void setCharOne(String charOne) {
        this.charOne = charOne;
    }

    public String getCharTwo() {
        return charTwo;
    }

    public void setCharTwo(String charTwo) {
        this.charTwo = charTwo;
    }

    public boolean isSimilar() {
        return similar;
    }

    public void setSimilar(boolean similar) {
        this.similar = similar;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getKey() {
        if (charOne == null || charTwo == null) {
            return null;
        }
        return charOne + charTwo;
    }

    public String getReverseKey() {
        if (charOne == null || charTwo == null) {
            return null;
        }
        return charTwo + charOne;
    }

    public boolean isValid() {
        return charOne != null && !charOne.isEmpty()
                && charTwo != null && !charTwo.isEmpty()
                && charOne.length() == 1
                && charTwo.length() == 1;
    }

    @Override
    public String toString() {
        return "FeedbackEvent{" +
                "charOne='" + charOne + '\'' +
                ", charTwo='" + charTwo + '\'' +
                ", similar=" + similar +
                ", userId='" + userId + '\'' +
                ", timestamp=" + timestamp +
                ", source='" + source + '\'' +
                '}';
    }

}
