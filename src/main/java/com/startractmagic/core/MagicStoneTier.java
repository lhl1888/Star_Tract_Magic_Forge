package com.startractmagic.core;

import java.util.Locale;

/**
 * 觉醒石品阶（M2）。
 *
 * 觉醒石是"按系分开"的：火系觉醒石只提高火系，雷系觉醒石只提高雷系，
 * 每个系都有凡种 / 灵种 / 混种 / 天种四阶（见 {@link MagicStoneSpec}）。
 *
 * 品阶只决定"这颗石头对自家系有多强"：
 * <pre>
 * 凡种 ×1.2     灵种 ×1.5     混种 ×2.0     天种 ×2.5
 * </pre>
 *
 * 纯逻辑类，不引用任何 Minecraft 类型。
 */
public enum MagicStoneTier {

    /** 凡种：最普通的一档 */
    MORTAL("凡种", 1.2D),

    /** 灵种 */
    SPIRIT("灵种", 1.5D),

    /** 混种 */
    MIXED("混种", 2.0D),

    /** 天种：最高档 */
    HEAVEN("天种", 2.5D);

    private final String displayName;
    private final double multiplier;

    MagicStoneTier(String displayName, double multiplier) {
        this.displayName = displayName;
        this.multiplier = multiplier;
    }

    /** 中文品阶名：凡种 / 灵种 / 混种 / 天种 */
    public String getDisplayName() {
        return displayName;
    }

    /** 对自家系的权重乘数 */
    public double getMultiplier() {
        return multiplier;
    }

    /** 用于物品 id 和贴图名的后缀：mortal / spirit / mixed / heaven */
    public String getItemSuffix() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 按枚举名反查（大小写不敏感） */
    public static MagicStoneTier byName(String name) {
        if (name == null) {
            return null;
        }

        for (MagicStoneTier tier : values()) {
            if (tier.name().equalsIgnoreCase(name)) {
                return tier;
            }
        }

        return null;
    }

    /** 按物品 id 后缀反查（mortal / spirit / mixed / heaven） */
    public static MagicStoneTier byItemSuffix(String suffix) {
        if (suffix == null) {
            return null;
        }

        for (MagicStoneTier tier : values()) {
            if (tier.getItemSuffix().equalsIgnoreCase(suffix)) {
                return tier;
            }
        }

        return null;
    }
}
