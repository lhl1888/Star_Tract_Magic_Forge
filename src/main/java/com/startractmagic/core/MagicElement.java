package com.startractmagic.core;

/**
 * 魔法系（20 系）。
 *
 * 基础概率说明：
 * - 初阶只出元素系：雷系原著千分之一，模组调整为 1%；火/冰/风/土/水 0.05；光 0.14；
 * - 白魔法、黑魔法基础概率为 0，留给后续境界/特殊条件开放；
 * - 次元魔法中阶及以上才有较高概率（当前先记 0，M2 接入境界限制）。
 *
 * 数值只是本轮的占位值，M2 做觉醒台时会统一平衡。
 */
public enum MagicElement {

    // ===== 元素魔法 =====
    LIGHTNING("雷", MagicCategory.ELEMENT, 0.01D),
    FIRE("火", MagicCategory.ELEMENT, 0.05D),
    ICE("冰", MagicCategory.ELEMENT, 0.05D),
    WIND("风", MagicCategory.ELEMENT, 0.05D),
    EARTH("土", MagicCategory.ELEMENT, 0.05D),
    WATER("水", MagicCategory.ELEMENT, 0.05D),
    LIGHT("光", MagicCategory.ELEMENT, 0.14D),

    // ===== 白魔法 =====
    HEALING("治愈", MagicCategory.WHITE, 0.0D),
    MIND("心灵", MagicCategory.WHITE, 0.0D),
    PLANT("植物", MagicCategory.WHITE, 0.0D),
    BLESSING("祝福", MagicCategory.WHITE, 0.0D),

    // ===== 黑魔法 =====
    SHADOW("暗影", MagicCategory.BLACK, 0.0D),
    CURSE("诅咒", MagicCategory.BLACK, 0.0D),
    UNDEAD("亡灵", MagicCategory.BLACK, 0.0D),
    POISON("毒", MagicCategory.BLACK, 0.0D),

    /** 恶魔系：原著莫凡特有，模组里暂不构建，只保留枚举占位 */
    DEMON("恶魔", MagicCategory.BLACK, 0.0D),

    // ===== 次元魔法 =====
    SUMMON("召唤", MagicCategory.DIMENSION, 0.0D),
    SPACE("空间", MagicCategory.DIMENSION, 0.0D),
    SOUND("音", MagicCategory.DIMENSION, 0.0D),
    CHAOS("混沌", MagicCategory.DIMENSION, 0.0D);

    private final String displayName;
    private final MagicCategory category;
    private final double baseAwakenChance;

    MagicElement(String displayName, MagicCategory category, double baseAwakenChance) {
        this.displayName = displayName;
        this.category = category;
        this.baseAwakenChance = baseAwakenChance;
    }

    public String getDisplayName() {
        return displayName;
    }

    public MagicCategory getCategory() {
        return category;
    }

    /**
     * 初阶觉醒基础概率（0~1）。
     *
     * 注意：真正的觉醒权重由 {@code AwakeningTable.baseWeight(...)} 按境界现算，
     * 风 / 土 / 水 也不再取这个值（它们平分剩余概率）。这里保留原值只作为"设定备忘"，
     * 想改某系的概率请改 AwakeningTable 里的常量，改这里不会生效。
     */
    public double getBaseAwakenChance() {
        return baseAwakenChance;
    }

    /** 显示为"火系""雷系"这样的完整系名 */
    public String getFullName() {
        return displayName + "系";
    }

    /**
     * 按名称查找系，支持中文简称（"火"）、完整名（"火系"）和枚举名（"FIRE"）。
     *
     * @return 找不到返回 null
     */
    public static MagicElement byName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }

        String trimmed = name.trim();

        for (MagicElement element : values()) {
            if (element.displayName.equals(trimmed)
                    || element.getFullName().equals(trimmed)
                    || element.name().equalsIgnoreCase(trimmed)) {
                return element;
            }
        }

        return null;
    }
}
