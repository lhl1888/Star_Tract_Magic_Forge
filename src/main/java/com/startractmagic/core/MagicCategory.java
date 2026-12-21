package com.startractmagic.core;

/**
 * 魔法四大类。
 * 对应草稿：元素魔法、白魔法、黑魔法、次元魔法。
 */
public enum MagicCategory {

    ELEMENT("元素魔法", "初阶最常觉醒，战斗主力"),
    WHITE("白魔法", "治愈、心灵、植物、祝福"),
    BLACK("黑魔法", "暗影、诅咒、亡灵、毒、恶魔"),
    DIMENSION("次元魔法", "召唤、空间、音、混沌，中阶及以上才有较高概率觉醒");

    private final String displayName;
    private final String description;

    MagicCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
