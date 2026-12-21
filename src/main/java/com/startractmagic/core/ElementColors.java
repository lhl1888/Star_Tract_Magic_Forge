package com.startractmagic.core;

/**
 * 各系对应的"主题色"（觉醒仪式的光效颜色）。
 *
 * 只用 RGB 三个分量，粒子那边用 {@code DustParticleOptions} 直接吃。
 * 想换某系的颜色改这里一处即可，觉醒逻辑和概率都不受影响。
 */
public final class ElementColors {

    private ElementColors() {
    }

    /** 返回打包好的 0xRRGGBB */
    public static int rgb(MagicElement element) {
        if (element == null) {
            return 0xFFFFFF;
        }

        return switch (element) {
            case LIGHTNING -> 0x7FB8FF;   // 雷：电光蓝
            case FIRE -> 0xFF6B2C;        // 火：橙红
            case ICE -> 0x8FE6FF;         // 冰：冰蓝
            case WIND -> 0xA8F0C8;        // 风：浅青
            case EARTH -> 0xC89A5B;       // 土：土黄
            case WATER -> 0x3D7BFF;       // 水：深蓝
            case LIGHT -> 0xFFF2A8;       // 光：暖白黄
            case HEALING -> 0xFFC8E0;     // 治愈：粉
            case MIND -> 0xC9A8FF;        // 心灵：淡紫
            case PLANT -> 0x6FD35A;       // 植物：草绿
            case BLESSING -> 0xFFE9C0;    // 祝福：米金
            case SHADOW -> 0x4A2E6B;      // 暗影：暗紫
            case CURSE -> 0x8E1B3A;       // 诅咒：暗红
            case UNDEAD -> 0x9FB59A;      // 亡灵：灰绿
            case POISON -> 0x9BE23C;      // 毒：荧光绿
            case SUMMON -> 0xE0B0FF;      // 召唤：粉紫
            case SPACE -> 0x6E7BFF;       // 空间：靛蓝
            case SOUND -> 0xFFD166;       // 音：琥珀
            case CHAOS -> 0xD9D9D9;       // 混沌：灰白
            case DEMON -> 0x7A0018;       // 恶魔：暗血红
        };
    }

    public static float red(MagicElement element) {
        return ((rgb(element) >> 16) & 0xFF) / 255.0F;
    }

    public static float green(MagicElement element) {
        return ((rgb(element) >> 8) & 0xFF) / 255.0F;
    }

    public static float blue(MagicElement element) {
        return (rgb(element) & 0xFF) / 255.0F;
    }
}
