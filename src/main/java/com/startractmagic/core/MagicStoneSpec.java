package com.startractmagic.core;

import java.util.Locale;

/**
 * 一颗觉醒石的完整身份 = 哪个系 + 哪一档。
 *
 * 物品 id 规则：<code>&lt;系&gt;_stone_&lt;档&gt;</code>，例如
 * <pre>
 * fire_stone_mortal        火系觉醒石·凡种
 * lightning_stone_heaven   雷系觉醒石·天种
 * summon_stone_mixed       召唤系觉醒石·混种
 * </pre>
 *
 * @param element 这颗石头指向的系
 * @param tier    品阶
 */
public record MagicStoneSpec(MagicElement element, MagicStoneTier tier) {

    public MagicStoneSpec {
        if (element == null || tier == null) {
            throw new IllegalArgumentException("觉醒石必须同时有系和品阶");
        }
    }

    /** 物品 id（不含命名空间），如 fire_stone_spirit */
    public String itemId() {
        return element.name().toLowerCase(Locale.ROOT) + "_stone_" + tier.getItemSuffix();
    }

    /** 完整中文名，如"火系觉醒石·灵种" */
    public String fullName() {
        return element.getFullName() + "觉醒石·" + tier.getDisplayName();
    }

    /** 加成说明，如"火系 ×1.5" */
    public String bonusText() {
        return element.getFullName() + " ×" + String.format("%.1f", tier.getMultiplier());
    }

    /** 从物品 id 反解（找不到返回 null） */
    public static MagicStoneSpec fromItemId(String id) {
        if (id == null) {
            return null;
        }

        int split = id.lastIndexOf("_stone_");
        if (split <= 0) {
            return null;
        }

        MagicElement element = MagicElement.byName(id.substring(0, split));
        MagicStoneTier tier = MagicStoneTier.byItemSuffix(id.substring(split + "_stone_".length()));
        if (element == null || tier == null) {
            return null;
        }

        return new MagicStoneSpec(element, tier);
    }
}
