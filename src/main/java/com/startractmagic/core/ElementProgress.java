package com.startractmagic.core;

/**
 * 单个魔法系的修炼进度。
 *
 * 星子换算（对应草稿"星子 → 星轨 → 星图 → 星座 → 星宫 → 星宿"）：
 * 7 星子 = 1 星轨
 * 7 星轨 = 1 星图（49）
 * 7 星图 = 1 星座（343）
 * 7 星座 = 1 星宫（2401）
 * 7 星宫 = 1 星宿（16807）
 *
 * 点数机制（v0.2）：
 * - 本境界凝练的每一颗星子都是一点可分配点数；
 * - 点数投进"魔法阶"里，投满才能解锁下一阶；
 * - 已投入的点数不会让星子消失，只是被占用；
 * - 升阶后进入新境界，点数与已解锁阶数一起归零重来。
 */
public class ElementProgress {

    /** 1 星轨需要的星子数 */
    public static final int STARS_PER_TRACK = 7;
    /** 1 星图需要的星子数 */
    public static final int STARS_PER_MAP = 49;
    /** 1 星座需要的星子数 */
    public static final int STARS_PER_CONSTELLATION = 343;
    /** 1 星宫需要的星子数 */
    public static final int STARS_PER_PALACE = 2401;
    /** 1 星宿需要的星子数（7 座星宫） */
    public static final int STARS_PER_MANSION = 16807;

    private final MagicElement element;

    /** 总星子数（跨境界累计） */
    private int stars;

    /** 进入本境界时的星子数 */
    private int baseline;

    /** 已解锁的魔法阶数：1 = 只有一阶，2 = 一阶二阶，3 = 三阶也解锁 */
    private int unlockedTiers = 1;

    /** 各阶已投入的点数，下标 1~3 有效 */
    private final int[] spentPoints = new int[MagicStage.SUB_LEVELS + 1];

    /**
     * 本境界的星图上已经点亮了几个节点（星子嵌进星轨/星图/星座…）。
     *
     * 只影响"星图画面里亮到第几颗"，不参与点数与解锁判定——
     * 点亮可以随时补，不会因为忘了点而卡住升阶。
     */
    private int litNodes;

    public ElementProgress(MagicElement element) {
        this.element = element;
    }

    public MagicElement getElement() {
        return element;
    }

    // =====================================================================
    // 星子
    // =====================================================================

    public int getStars() {
        return stars;
    }

    /** 直接设置总星子数（老存档迁移、调试用） */
    public void setStars(int stars) {
        this.stars = Math.max(0, stars);
        if (this.baseline > this.stars) {
            this.baseline = this.stars;
        }
    }

    /** 本境界内已凝练的星子数 */
    public int getStageStars() {
        return Math.max(0, stars - baseline);
    }

    public int getBaseline() {
        return baseline;
    }

    /** 读档时恢复起点（不能超过当前总星子数） */
    public void setBaseline(int baseline) {
        this.baseline = Math.max(0, Math.min(baseline, this.stars));
    }

    public int addStars(int amount) {
        if (amount <= 0) {
            return 0;
        }

        stars += amount;
        return amount;
    }

    /**
     * 花掉本境界的星子（成神之球的献祭、以后的消耗型玩法都走这里）。
     *
     * 只能花"本境界凝练出来的"那部分（{@code getStageStars()}），
     * 不会吃掉以前境界沉淀的星子，所以不会把更早的进度挖穿。
     */
    public boolean consumeStars(int amount) {
        if (amount <= 0 || getStageStars() < amount) {
            return false;
        }

        stars -= amount;

        // 兜底：万一 stars 掉到 baseline 以下，起点也要跟着降，
        // 否则后面凝练的星子会一直被夹成 0（"凝练了但看不见"）
        if (baseline > stars) {
            baseline = stars;
        }

        return true;
    }

    // =====================================================================
    // 点数与魔法阶
    // =====================================================================

    /** 已解锁的魔法阶数（1~3） */
    public int getUnlockedTiers() {
        return unlockedTiers;
    }

    public void setUnlockedTiers(int unlockedTiers) {
        this.unlockedTiers = Math.max(1, Math.min(MagicStage.SUB_LEVELS, unlockedTiers));
    }

    public boolean isTierUnlocked(int tier) {
        return tier >= 1 && tier <= unlockedTiers;
    }

    /** 解锁下一阶（条件由 MageManager 检查） */
    public boolean unlockNextTier() {
        if (unlockedTiers >= MagicStage.SUB_LEVELS) {
            return false;
        }

        unlockedTiers++;
        return true;
    }

    public int getSpentPoints(int tier) {
        if (tier < 1 || tier > MagicStage.SUB_LEVELS) {
            return 0;
        }
        return spentPoints[tier];
    }

    public void setSpentPoints(int tier, int points) {
        if (tier < 1 || tier > MagicStage.SUB_LEVELS) {
            return;
        }
        spentPoints[tier] = Math.max(0, points);
    }

    public int getTotalSpentPoints() {
        int sum = 0;
        for (int i = 1; i <= MagicStage.SUB_LEVELS; i++) {
            sum += spentPoints[i];
        }
        return sum;
    }

    /** 还能分配的点数 = 本境界星子 - 已投入 */
    public int getAvailablePoints() {
        return Math.max(0, getStageStars() - getTotalSpentPoints());
    }

    /** 某一阶是否已点满 */
    public boolean isTierFull(MagicStage stage, int tier) {
        if (stage == null || !stage.hasMagicTiers() || !isTierUnlocked(tier)) {
            return false;
        }

        int required = stage.getTierPointRequirement(tier);
        return required > 0 && spentPoints[tier] >= required;
    }

    /**
     * 把点数按顺序投进"所有已解锁但还没点满的阶"（一阶 → 二阶 → 三阶）。
     *
     * <p>以前一次只投第一个没满的阶，中阶要 49 点、超阶要 2401 点就得"加 1 点"点几百下，
     * 体验不可用。现在一次调用会把能投的全投满：比如超阶三阶都已解锁、可用 2401 点，
     * 调用一次就是 300 + 700 + 1401 全满；点数不够就有多少投多少。</p>
     *
     * @return 实际投入的点数（可能因为点数不足而少于 amount）
     */
    public int addPoints(MagicStage stage, int amount) {
        if (stage == null || amount <= 0 || !stage.hasMagicTiers()) {
            return 0;
        }

        int total = 0;
        int budget = amount;

        for (int tier = 1; tier <= unlockedTiers && budget > 0; tier++) {
            if (isTierFull(stage, tier)) {
                continue;
            }

            int need = stage.getTierPointRequirement(tier) - spentPoints[tier];
            // getAvailablePoints() 会随着 spentPoints 变化，所以放进循环里每次重新算
            int add = Math.min(budget, Math.min(need, getAvailablePoints()));

            if (add <= 0) {
                break;
            }

            spentPoints[tier] += add;
            budget -= add;
            total += add;
        }

        return total;
    }

    /**
     * 把"本境界星子"夹到当前境界的容量以内。
     *
     * <p>什么时候会超：`/stm star` 这类测试指令一次灌太多（比如中阶灌 7 万）。
     * 超了之后面板会出现"星子 70300 / 49"、形态跑到"星宿"这种怪显示，
     * 所以这里把多出来的部分沉到 baseline 里——总量不变（升阶还会用到历史星子），
     * 只是"本境界还能用多少"回到容量上限。</p>
     */
    public void clampStageStars(MagicStage stage) {
        if (stage == null) {
            return;
        }

        if (baseline < 0) {
            baseline = 0;
        }

        int capacity = stage.getStarCapacity();
        if (stars - baseline > capacity) {
            baseline = stars - capacity;
        }
    }

    /** 升阶时调用：星子重新作为起点，点数、已解锁阶数、已点亮节点一起归零 */
    public void resetForNewStage() {
        this.baseline = this.stars;
        this.unlockedTiers = 1;
        this.litNodes = 0;
        for (int i = 0; i <= MagicStage.SUB_LEVELS; i++) {
            spentPoints[i] = 0;
        }
    }

    // =====================================================================
    // 星图点亮进度
    // =====================================================================

    public int getLitNodes() {
        return litNodes;
    }

    public void setLitNodes(int litNodes) {
        this.litNodes = Math.max(0, litNodes);
    }

    // =====================================================================
    // 形态换算
    // =====================================================================

    public int getStarTracks() {
        return stars / STARS_PER_TRACK;
    }

    public int getStarMaps() {
        return stars / STARS_PER_MAP;
    }

    public int getConstellations() {
        return stars / STARS_PER_CONSTELLATION;
    }

    public int getStarPalaces() {
        return stars / STARS_PER_PALACE;
    }

    public int getStarMansions() {
        return stars / STARS_PER_MANSION;
    }

    /** 当前已经勾画出的最高形态名称 */
    public String getHighestFormation() {
        if (stars >= STARS_PER_MANSION) {
            return "星宿";
        }
        if (stars >= STARS_PER_PALACE) {
            return "星宫";
        }
        if (stars >= STARS_PER_CONSTELLATION) {
            return "星座";
        }
        if (stars >= STARS_PER_MAP) {
            return "星图";
        }
        if (stars >= STARS_PER_TRACK) {
            return "星轨";
        }
        return "星子";
    }
}
