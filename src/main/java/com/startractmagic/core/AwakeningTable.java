package com.startractmagic.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

/**
 * 觉醒表（M2）：决定在某个境界、用哪颗觉醒石时，能觉醒出哪些系、各自多大概率。
 *
 * 觉醒固定走四步（{@link #plan} 一次算完，抽选和界面预览都用同一份结果）：
 * <pre>
 * 第一步 检查：看玩家现在"拥有"哪些系（主修系 + 已经觉醒出来的系）
 * 第二步 剔除：把拥有的系、本境界还没开放的系、恶魔系从池子里拿掉
 * 第三步 重新分配：剩下的系按权重重新归一化，概率合计重新变成 100%
 * 第四步 抽选：按重新分配后的概率摇一个系
 * </pre>
 *
 * 基础权重（未归一化）：
 * <pre>
 * 雷系        初阶 0.01 → 中阶起回调到 0.05（和次元魔法同档）
 * 火系 / 冰系  初阶 0.05 → 中阶起调到 0.10
 * 风 / 土 / 水 0.05（两个境界都一样）
 * 光系        0.14
 * 白魔法 0.06   黑魔法 0.06   次元魔法 0.05
 * </pre>
 *
 * 觉醒石是"按系"生效的：火系觉醒石只放大火系自己的权重（品阶 ×1.2~×2.5），
 * 对别的系一点影响都没有——所以放什么系的石头，就等于在押那个系。
 */
public final class AwakeningTable {

    /** 白/黑魔法：每系 2% */
    private static final double WHITE_WEIGHT = 0.02D;
    private static final double BLACK_WEIGHT = 0.02D;

    /** 次元魔法：每系 5%（雷系中阶回调后与它保持一致） */
    private static final double DIMENSION_WEIGHT = 0.05D;

    /** 雷系：初阶 1%，中阶起回调到 5% */
    private static final double LIGHTNING_EARLY_WEIGHT = 0.01D;
    private static final double LIGHTNING_MID_WEIGHT = 0.05D;

    /** 雷系回调成和次元魔法同档的境界序号（中阶 = 2） */
    private static final int LIGHTNING_CALLBACK_STAGE = 2;

    /** 火系 / 冰系：初阶 5%，中阶起调到 10% */
    private static final double FIRE_ICE_EARLY_WEIGHT = 0.05D;
    private static final double FIRE_ICE_MID_WEIGHT = 0.10D;

    /** 火/冰 从第几境开始把权重调高（中阶 = 2） */
    private static final int FIRE_ICE_BOOST_STAGE = 2;

    /** 平分"剩下的概率"的四个系（彼此概率永远相等） */
    private static final MagicElement[] REMAINDER_ELEMENTS = {
            MagicElement.WIND, MagicElement.EARTH, MagicElement.WATER, MagicElement.LIGHT
    };

    private AwakeningTable() {
    }

    /**
     * 某个大类从第几境开始能觉醒（学徒 0 / 初阶 1 / 中阶 2 …）
     *
     * 元素系从学徒就开放：草稿里的设定是"学徒也能觉醒，只是没掌握星轨、暂时放不出魔法"，
     * 白/黑/次元仍然要中阶才开。
     */
    public static int minStageFor(MagicCategory category) {
        return switch (category) {
            case ELEMENT -> 0;
            case WHITE, BLACK, DIMENSION -> 2;
        };
    }

    /** 这个系在当前境界是否可能出现 */
    public static boolean isAvailable(MagicElement element, int stageIndex) {
        if (element == null || element == MagicElement.DEMON) {
            return false;
        }

        return stageIndex >= minStageFor(element.getCategory());
    }

    /**
     * 某系在某个境界的"裸权重"（不含觉醒石加成）。
     *
     * 这套数值直接按"概率"来定，所以每个境界里所有系的裸权重加起来正好是 1：
     * <pre>
     * 雷        初阶 1%  → 中阶起 5%（回调）
     * 火 / 冰    初阶 5%  → 中阶起 10%（稍微调高）
     * 白 / 黑    中阶起每系 2%
     * 次元       中阶起每系 5%
     * 风 / 土 / 水 / 光  把"剩下的概率"四等分（四家永远相等）
     * </pre>
     *
     * 风 / 土 / 水 / 光不写死数值，而是用 {@link #remainderShare(int)} 现算：
     * 初阶时剩下 1 - 1% - 5% - 5% = 89%，四家各 22.25%；
     * 中阶时把白(8%)/黑(8%)/次元(20%)也算进固定值，剩下 39%，四家各 9.75%。
     */
    public static double baseWeight(MagicElement element, int stageIndex) {
        if (isRemainderElement(element)) {
            return remainderShare(stageIndex);
        }

        return fixedShare(element, stageIndex);
    }

    /**
     * "剩下多少概率"四等分后每系拿到的份额（风 / 土 / 水 / 光 共用）。
     *
     * 只统计当前境界已开放、且不参与平分的系；固定值加起来超过 1 时返回 0（保底不出现负数）。
     */
    public static double remainderShare(int stageIndex) {
        double fixed = 0.0D;

        for (MagicElement element : MagicElement.values()) {
            if (!isAvailable(element, stageIndex) || isRemainderElement(element)) {
                continue;
            }

            fixed += fixedShare(element, stageIndex);
        }

        double remainder = 1.0D - fixed;
        if (remainder <= 0.0D) {
            return 0.0D;
        }

        return remainder / REMAINDER_ELEMENTS.length;
    }

    /** 是不是"平分剩余概率"的那四个系（风 / 土 / 水 / 光） */
    private static boolean isRemainderElement(MagicElement element) {
        for (MagicElement each : REMAINDER_ELEMENTS) {
            if (each == element) {
                return true;
            }
        }

        return false;
    }

    /** 写死的那部分权重（风 / 土 / 水 / 光 返回 0，它们的值由 remainderShare 现算） */
    private static double fixedShare(MagicElement element, int stageIndex) {
        if (element == MagicElement.LIGHTNING) {
            return stageIndex >= LIGHTNING_CALLBACK_STAGE
                    ? LIGHTNING_MID_WEIGHT
                    : LIGHTNING_EARLY_WEIGHT;
        }

        if (element == MagicElement.FIRE || element == MagicElement.ICE) {
            return stageIndex >= FIRE_ICE_BOOST_STAGE
                    ? FIRE_ICE_MID_WEIGHT
                    : FIRE_ICE_EARLY_WEIGHT;
        }

        if (element == MagicElement.DEMON) {
            return 0.0D;
        }

        return switch (element.getCategory()) {
            case WHITE -> WHITE_WEIGHT;
            case BLACK -> BLACK_WEIGHT;
            case DIMENSION -> DIMENSION_WEIGHT;
            default -> 0.0D;
        };
    }

    /**
     * 某系的最终权重 = 裸权重 ×（如果是这颗觉醒石对应的系，再乘品阶）。
     *
     * @param stone 手里的觉醒石（null = 不放石头）
     */
    public static double weight(MagicElement element, int stageIndex, MagicStoneSpec stone) {
        double base = baseWeight(element, stageIndex);

        // 觉醒石只放大"自己那个系"，别的系一律不动
        if (stone != null && stone.element() == element) {
            base *= stone.tier().getMultiplier();
        }

        return base;
    }

    /**
     * 一次觉醒的完整方案：谁被剔除了、谁在池子里、每个系最终多少概率。
     *
     * 不可变对象，可以被界面拿去画概率表，也可以直接交给 {@link #roll(Plan, DoubleSupplier)} 用。
     */
    public static final class Plan {

        private final MagicStoneSpec stone;
        private final List<MagicElement> excluded;
        private final List<MagicElement> candidates;
        private final Map<MagicElement, Double> chances;
        private final double totalWeight;

        private Plan(MagicStoneSpec stone,
                     List<MagicElement> excluded,
                     List<MagicElement> candidates,
                     Map<MagicElement, Double> chances,
                     double totalWeight) {
            this.stone = stone;
            this.excluded = excluded;
            this.candidates = candidates;
            this.chances = chances;
            this.totalWeight = totalWeight;
        }

        /** 这次用的觉醒石（null = 没放） */
        public MagicStoneSpec getStone() {
            return stone;
        }

        /** 因为"已经拥有"而被剔除的系（第一步/第二步的结果，给玩家看的） */
        public List<MagicElement> getExcluded() {
            return excluded;
        }

        /** 真正参与抽选的系（顺序固定，便于界面排版） */
        public List<MagicElement> getCandidates() {
            return candidates;
        }

        /** 归一化后的概率表，合计 1（没有候选时为空表） */
        public Map<MagicElement, Double> getChances() {
            return chances;
        }

        /** 某系最终概率（0~1）；不在池子里返回 0 */
        public double chanceOf(MagicElement element) {
            return chances.getOrDefault(element, 0.0D);
        }

        public double getTotalWeight() {
            return totalWeight;
        }

        public boolean isEmpty() {
            return candidates.isEmpty() || totalWeight <= 0.0D;
        }

        /** 按概率从高到低排好的系（界面预览用） */
        public List<MagicElement> getSortedByChance() {
            List<MagicElement> sorted = new ArrayList<>(candidates);
            sorted.sort((a, b) -> Double.compare(chanceOf(b), chanceOf(a)));
            return sorted;
        }
    }

    /**
     * 走完"检查 → 剔除 → 重新分配"三步，得到这次觉醒的抽奖池。
     *
     * @param stageIndex 当前境界序号（学徒 0 / 初阶 1 / 中阶 2 …）
     * @param stone      用的哪颗觉醒石（null = 不放石头）
     * @param owned      玩家已拥有的系（主修系 + 已觉醒的系；null 当作一个都没有）
     */
    public static Plan plan(int stageIndex, MagicStoneSpec stone, Set<MagicElement> owned) {
        List<MagicElement> excluded = new ArrayList<>();
        List<MagicElement> candidates = new ArrayList<>();
        Map<MagicElement, Double> weights = new LinkedHashMap<>();

        for (MagicElement element : MagicElement.values()) {
            if (!isAvailable(element, stageIndex)) {
                continue;
            }

            double weight = weight(element, stageIndex, stone);
            if (weight <= 0.0D) {
                continue;
            }

            // 第二步：已经拥有的系直接剔除，但要记下来告诉玩家"剔除了什么"
            if (owned != null && owned.contains(element)) {
                excluded.add(element);
                continue;
            }

            candidates.add(element);
            weights.put(element, weight);
        }

        // 第三步：只在剩下的候选里求和，再归一化 → 概率合计重新变成 100%
        double total = 0.0D;
        for (double weight : weights.values()) {
            total += weight;
        }

        Map<MagicElement, Double> chances = new EnumMap<>(MagicElement.class);
        if (total > 0.0D) {
            for (Map.Entry<MagicElement, Double> entry : weights.entrySet()) {
                chances.put(entry.getKey(), entry.getValue() / total);
            }
        }

        return new Plan(
                stone,
                Collections.unmodifiableList(excluded),
                Collections.unmodifiableList(candidates),
                Collections.unmodifiableMap(chances),
                total
        );
    }

    /** 当前境界会出哪些系（不含已拥有的，不放石头）——本质是 {@link #plan} 里的候选列表 */
    public static List<MagicElement> candidates(int stageIndex, Set<MagicElement> owned) {
        return plan(stageIndex, null, owned).getCandidates();
    }

    /**
     * 第四步：按重新分配后的概率摇一个系。
     *
     * @param plan     已经算好的方案（保证"摇"和"看"用的是同一份概率）
     * @param random01 返回 [0,1) 的随机源
     * @return 摇到的系；池子里没人时返回 null
     */
    public static MagicElement roll(Plan plan, DoubleSupplier random01) {
        if (plan == null || plan.isEmpty()) {
            return null;
        }

        double target = random01.getAsDouble() * plan.totalWeight;
        double acc = 0.0D;

        for (MagicElement element : plan.candidates) {
            acc += plan.totalWeight * plan.chanceOf(element);

            if (target <= acc) {
                return element;
            }
        }

        return plan.candidates.get(plan.candidates.size() - 1);
    }

    /** 便捷版：没提前算方案时用（内部会重新走一遍 plan） */
    public static MagicElement roll(int stageIndex,
                                    MagicStoneSpec stone,
                                    Set<MagicElement> owned,
                                    DoubleSupplier random01) {
        return roll(plan(stageIndex, stone, owned), random01);
    }

    /** 某个系在这次觉醒里的实际概率（0~1），用来给玩家看 */
    public static double chanceOf(MagicElement element,
                                  int stageIndex,
                                  MagicStoneSpec stone,
                                  Set<MagicElement> owned) {
        if (element == null) {
            return 0.0D;
        }

        return plan(stageIndex, stone, owned).chanceOf(element);
    }
}
