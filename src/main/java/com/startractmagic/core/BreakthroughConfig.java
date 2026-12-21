package com.startractmagic.core;

/**
 * "突破考验"（判定式）的共用参数。
 *
 * 玩法：
 * 1. 进界面后指针不动，玩家按任意键 → 指针开始在柱子上下匀速往复；
 * 2. 指针进入绿框的瞬间按空格 → 命中一次；
 * 3. 每次命中后绿框换位置，并按"幅度系数"继续变窄；
 * 4. 命中 7 次 = 突破成功；按错 1 次 = 立即失败。
 *
 * 难度只体现在指针速度上（境界越高、阶数越高越快），
 * 绿框的起始宽度和收缩幅度系数对所有阶别都一样。
 */
public final class BreakthroughConfig {

    /** 需要命中多少次 */
    public static final int HITS_REQUIRED = 7;

    /** 允许失误几次：0 = 按错一次直接失败 */
    public static final int MAX_MISSES = 0;

    /** 失败后的冷却：60 秒 */
    public static final int FAIL_COOLDOWN_TICKS = 20 * 60;

    /** 主动放弃（Esc）后的短冷却：10 秒，防止反复重开刷到好判的目标区 */
    public static final int ABORT_COOLDOWN_TICKS = 20 * 10;

    /** 一直不按键多久自动结束（不算失败）：60 秒 */
    public static final int IDLE_CANCEL_TICKS = 20 * 60;

    /** 指针起始位置（0 = 柱底，1 = 柱顶） */
    public static final double POINTER_START = 0.5D;

    /** 指针基础速度：每 tick 走多长 */
    public static final double SPEED_BASE = 0.016D;

    /** 境界（学徒→禁咒）每高一层，指针快多少 */
    public static final double SPEED_PER_STAGE = 0.004D;

    /** 同一境界内，魔法阶数（一阶→三阶）每高一阶，指针快多少 */
    public static final double SPEED_PER_TIER = 0.0025D;

    /** 指针速度上限，免得高阶快到没法玩 */
    public static final double SPEED_MAX = 0.036D;

    /** 按下后多少 tick 内再按无效（0.3 秒，防止一路狂按） */
    public static final int PRESS_LOCK_TICKS = 6;

    /** 判定容错：看当前 + 前 2 tick 的指针位置，抵消网络/画面延迟 */
    public static final int HIT_TOLERANCE_TICKS = 2;

    /** 绿框与柱子上下的最小边距，避免贴边看不见 */
    public static final double ZONE_MARGIN = 0.10D;

    /** 第一次判定的绿框高度（所有阶别一样，难度不在这里） */
    public static final double ZONE_BASE = 0.24D;

    /**
     * 收缩幅度系数：每命中一次，绿框高度乘这个数。
     *
     * 注意它是"乘"不是"减"，所以每次变窄的绝对幅度是不一样的
     * （越往后同样比例、绝对量越小）。所有阶别共用同一个系数。
     */
    public static final double ZONE_SHRINK = 0.86D;

    /** 绿框最小高度，再怎么缩也不低于这个 */
    public static final double ZONE_MIN = 0.09D;

    private BreakthroughConfig() {
    }

    /**
     * 第 hitIndex 次命中时用的绿框高度（hitIndex 从 0 开始，0 是第一次）。
     */
    public static double zoneHeightForHit(int hitIndex) {
        double height = ZONE_BASE;

        for (int i = 0; i < Math.max(0, hitIndex); i++) {
            height *= ZONE_SHRINK;
        }

        return Math.max(ZONE_MIN, height);
    }

    /**
     * 指针速度：同一局内不变，只跟境界和阶数有关。
     *
     * @param stageIndex 境界序号（学徒 0 … 禁咒 5）
     * @param tier       魔法阶数（一阶 1 / 二阶 2 / 三阶 3；升大境界时传 1）
     */
    public static double pointerSpeed(int stageIndex, int tier) {
        double speed = SPEED_BASE
                + SPEED_PER_STAGE * Math.max(0, stageIndex)
                + SPEED_PER_TIER * Math.max(0, Math.min(3, tier) - 1);

        return Math.min(SPEED_MAX, speed);
    }
}
