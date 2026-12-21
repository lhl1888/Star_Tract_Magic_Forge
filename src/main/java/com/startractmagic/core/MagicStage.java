package com.startractmagic.core;

/**
 * 法师修为大境界。
 *
 * 星子数量每升一阶是前一阶的 7 倍：7 → 49 → 343 → 2401。
 * 每个大境界内部还有 3 个小境界，小境界 = 该系已解锁的魔法阶数（一阶/二阶/三阶）。
 *
 * 关键规则（v0.2）：
 * - 进入新境界自动学会"一阶魔法"，但只是能用的基础版；
 * - 一阶魔法的强化点数点满，才能解锁二阶魔法；
 * - 二阶点满，才能解锁三阶魔法；
 * - 三阶点满 + 本境界星子达标，才能升阶。
 * 也就是说小境界不是自动涨的，要靠"加点 + 过关"。
 *
 * 点数需求按境界写在 tierPointRequirements 里，总和正好等于本境界星子容量
 * （初阶 2+2+3=7 = 容量 7，中阶 6+14+29=49，高阶 40+100+203=343……
 *  这样"三阶点满"和"星子攒满"是同一个时刻，升阶条件不会互相打架）。
 */
public enum MagicStage {

    // 序  修为   精神世界  星子容量  形态  魔法等级   基础魔力  一阶/二阶/三阶点数需求
    APPRENTICE(0, "学徒", "星尘", 7, "星轨", "初阶魔法", 100, new int[]{0, 0, 0}),
    JUNIOR(1, "初阶", "星尘", 7, "星轨", "初阶魔法", 200, new int[]{2, 2, 3}),
    INTERMEDIATE(2, "中阶", "星云", 49, "星图", "中阶魔法", 400, new int[]{6, 14, 29}),
    SENIOR(3, "高阶", "星河", 343, "星座", "高阶魔法", 800, new int[]{40, 100, 203}),
    SUPER(4, "超阶", "星海", 2401, "星宫", "超阶魔法", 1600, new int[]{300, 700, 1401}),
    FORBIDDEN(5, "禁咒", "星宇", 2401, "星宿", "禁咒魔法", 3200, new int[]{300, 700, 1401});

    /** 每个大境界内的小境界数量 */
    public static final int SUB_LEVELS = 3;

    private final int index;
    private final String displayName;
    private final String spiritWorld;
    private final int starCapacity;
    private final String formationName;
    private final String magicLevelName;
    private final int baseMaxMana;
    /** 依次是 一阶、二阶、三阶魔法强化到满所需的点数 */
    private final int[] tierPointRequirements;

    MagicStage(int index,
               String displayName,
               String spiritWorld,
               int starCapacity,
               String formationName,
               String magicLevelName,
               int baseMaxMana,
               int[] tierPointRequirements) {
        this.index = index;
        this.displayName = displayName;
        this.spiritWorld = spiritWorld;
        this.starCapacity = starCapacity;
        this.formationName = formationName;
        this.magicLevelName = magicLevelName;
        this.baseMaxMana = baseMaxMana;
        this.tierPointRequirements = tierPointRequirements;
    }

    /** 境界序号：学徒 0，禁咒 5 */
    public int getIndex() {
        return index;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** 精神世界名称：星尘 / 星云 / 星河 / 星海 / 星宇 */
    public String getSpiritWorld() {
        return spiritWorld;
    }

    /** 本境界需要凝练的星子数（升阶门槛，不是上限） */
    public int getStarCapacity() {
        return starCapacity;
    }

    /** 本境界的形态：星轨 / 星图 / 星座 / 星宫 / 星宿 */
    public String getFormationName() {
        return formationName;
    }

    public String getMagicLevelName() {
        return magicLevelName;
    }

    public int getBaseMaxMana() {
        return baseMaxMana;
    }

    /**
     * 学徒还没有正式的三阶魔法体系，只练第一道星轨。
     * 初阶及以上才有一阶/二阶/三阶魔法。
     */
    public boolean hasMagicTiers() {
        return index >= JUNIOR.index;
    }

    /**
     * 本境界有几个小境界。
     *
     * 学徒只有一个阶段：它只有"星轨"这一道基本功，没有一阶/二阶/三阶魔法，
     * 所以不存在"学徒初期/中期/后期"，攒满 7 颗星子直接就升初阶。
     * 初阶及以上才按三阶魔法分成 3 个小境界。
     */
    public int getSubLevelCount() {
        return hasMagicTiers() ? SUB_LEVELS : 1;
    }

    /**
     * 某一阶魔法点满需要的点数。
     *
     * @param tier 1~3
     */
    public int getTierPointRequirement(int tier) {
        if (tier < 1 || tier > SUB_LEVELS) {
            return 0;
        }
        return tierPointRequirements[tier - 1];
    }

    /**
     * 解锁某一阶魔法需要本境界已凝练多少星子。
     * 二阶：容量的 50%；三阶：容量的 100%。
     *
     * @param tier 2~3
     */
    public int getTierUnlockStarRequirement(int tier) {
        if (tier <= 1) {
            return 0;
        }
        if (tier == 2) {
            return (starCapacity + 1) / 2;
        }
        return starCapacity;
    }

    /** 三阶魔法点满需要的总点数（等于本境界全部点数需求之和） */
    public int getTotalPointRequirement() {
        int sum = 0;
        for (int value : tierPointRequirements) {
            sum += value;
        }
        return sum;
    }

    public boolean isMax() {
        return index >= values().length - 1;
    }

    public MagicStage next() {
        return isMax() ? this : values()[index + 1];
    }

    /**
     * 按名称查找境界，支持中文名和英文枚举名。
     *
     * @return 找不到时返回 null
     */
    public static MagicStage byName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }

        for (MagicStage stage : values()) {
            if (stage.displayName.equals(name)
                    || stage.name().equalsIgnoreCase(name)) {
                return stage;
            }
        }

        return null;
    }
}
