package com.startractmagic;

import com.startractmagic.core.ElementProgress;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 玩家法师数据（Forge 版）。
 *
 * 与 Fabric 版最大的差别：Forge 没有 Fabric 那种"随便读写玩家 NBT"的写法，
 * 这里统一存在玩家的持久化数据里（player.getPersistentData()），
 * Forge 会把它写进存档的玩家 .dat 文件，退出重进、死亡重生都能保留。
 *
 * 字段结构与 Fabric 版一致，方便以后两边同步。
 */
public class MageData {

    /** 存在玩家持久化数据里的键名 */
    public static final String NBT_KEY = "star_tract_magic_data";

    /** 凝练满一颗星子需要的魔能 */
    public static final int MAGIC_ENERGY_PER_STAR = 100;

    /** 成神之球：点亮一次要献祭多少星子 */
    public static final int GOD_STARS_PER_TAP = 100;

    /** 成神之球：每级给多少额外魔力上限 */
    public static final int GOD_MANA_PER_LEVEL = 20;

    /** 成神之球：达到这个等级就算满足"成神条件" */
    public static final int GOD_LEVEL_FOR_GODHOOD = 100;

    // ===== 基础数值 =====
    private int mana;
    private int maxMana;
    private int magicEnergy;
    private int maxMagicEnergy;

    /** 成神之球的等级：0 = 还没点亮过，没有上限（禁咒之后的无限成长） */
    private int godLevel;

    // ===== 境界 =====
    private MagicStage stage = MagicStage.APPRENTICE;
    private int subLevel = 1;

    /** 突破考验失败后的冷却结束时间（世界游戏刻，0 = 没有冷却） */
    private long breakthroughCooldownEnd;

    // ===== 觉醒 =====
    private MagicElement primaryElement = MagicElement.FIRE;
    private final Set<MagicElement> awakenedElements = EnumSet.noneOf(MagicElement.class);
    private final Map<MagicStage, Integer> awakenUsed = new EnumMap<>(MagicStage.class);
    private int awakenSlotsPerStage = 1;

    /**
     * 面板上"当前正在查看/操作"的系（不等于主修）。
     *
     * 觉醒出第二个系之后，加点和凝练都要针对"你选中的那个系"，
     * 所以这个选择要存下来（存盘），面板刷新、退出重进都还在同一个系上。
     */
    private MagicElement viewElement = MagicElement.FIRE;

    // ===== 各系进度 =====
    private final Map<MagicElement, ElementProgress> elements = new EnumMap<>(MagicElement.class);

    public MageData() {
        this.maxMana = MagicStage.APPRENTICE.getBaseMaxMana();
        this.mana = this.maxMana;
        this.maxMagicEnergy = MAGIC_ENERGY_PER_STAR;

        // 开局默认已觉醒火系（主修）；学徒期也有 1 个觉醒名额，可以在觉醒台上再抽一系
        this.awakenedElements.add(MagicElement.FIRE);
        this.elements.put(MagicElement.FIRE, new ElementProgress(MagicElement.FIRE));
        this.viewElement = this.primaryElement;
    }

    /** 从玩家持久化数据里读出法师数据 */
    public static MageData get(Player player) {
        MageData data = new MageData();

        if (player == null) {
            return data;
        }

        CompoundTag root = player.getPersistentData();
        if (root.contains(NBT_KEY, Tag.TAG_COMPOUND)) {
            data.readNbt(root.getCompound(NBT_KEY));
        }

        return data;
    }

    /** 把法师数据写回玩家持久化数据 */
    public static void save(Player player, MageData data) {
        if (player == null || data == null) {
            return;
        }

        player.getPersistentData().put(NBT_KEY, data.writeNbt());
    }

    // =====================================================================
    // 读写 NBT
    // =====================================================================

    public void readNbt(CompoundTag tag) {
        MagicStage readStage = MagicStage.byName(tag.getString("Stage"));
        this.stage = readStage == null ? MagicStage.APPRENTICE : readStage;

        this.subLevel = tag.getInt("SubLevel");
        if (subLevel <= 0) {
            subLevel = 1;
        }
        subLevel = Math.min(stage.getSubLevelCount(), subLevel);

        MagicElement readPrimary = MagicElement.byName(tag.getString("PrimaryElement"));
        if (readPrimary != null) {
            this.primaryElement = readPrimary;
        }

        this.mana = tag.getInt("MageMana");
        this.maxMana = tag.getInt("MageMaxMana");
        this.magicEnergy = tag.getInt("MageMagicEnergy");
        this.maxMagicEnergy = tag.getInt("MageMaxMagicEnergy");
        this.godLevel = Math.max(0, tag.getInt("GodLevel"));

        this.breakthroughCooldownEnd = tag.getLong("BreakthroughCooldown");

        if (maxMana <= 0) {
            maxMana = stage.getBaseMaxMana();
        }
        if (maxMagicEnergy <= 0) {
            maxMagicEnergy = MAGIC_ENERGY_PER_STAR;
        }

        this.awakenSlotsPerStage = tag.getInt("AwakenSlots");
        if (awakenSlotsPerStage <= 0) {
            awakenSlotsPerStage = 1;
        }

        this.awakenedElements.clear();
        ListTag awakenedList = tag.getList("Awakened", Tag.TAG_STRING);
        for (int i = 0; i < awakenedList.size(); i++) {
            MagicElement element = MagicElement.byName(awakenedList.getString(i));
            if (element != null) {
                awakenedElements.add(element);
            }
        }

        this.awakenUsed.clear();
        // 数据版本 1（没有这个字段的老档）里 AwakenUsed_ 被旧逻辑污染过：
        // 以前每次读档都会把"当前境界已用名额"强行写成 1，导致升到中阶后名额是 0/1。
        // 老档直接清空这些计数（每个境界按满名额重来），新档才信任存档里的值。
        if (tag.getInt("DataVersion") >= 2) {
            for (MagicStage each : MagicStage.values()) {
                int used = tag.getInt("AwakenUsed_" + each.name());
                if (used > 0) {
                    awakenUsed.put(each, used);
                }
            }
        }

        this.elements.clear();
        if (tag.contains("Elements", Tag.TAG_COMPOUND)) {
            CompoundTag elementTag = tag.getCompound("Elements");
            for (String key : elementTag.getAllKeys()) {
                MagicElement element = MagicElement.byName(key);
                if (element == null) {
                    continue;
                }

                CompoundTag one = elementTag.getCompound(key);
                ElementProgress progress = new ElementProgress(element);
                progress.setStars(one.getInt("Stars"));

                int unlocked = one.contains("Unlocked", Tag.TAG_INT)
                        ? one.getInt("Unlocked")
                        : Math.max(1, one.getInt("Tier"));
                progress.setUnlockedTiers(unlocked);

                progress.setSpentPoints(1, one.getInt("Spent1"));
                progress.setSpentPoints(2, one.getInt("Spent2"));
                progress.setSpentPoints(3, one.getInt("Spent3"));

                // 星图上已点亮的节点数（按本境界星图上限夹一下，防止改档改出超界）
                int litCap = com.startractmagic.core.StarMapLayout.nodeCount(stage);
                progress.setLitNodes(Math.min(one.getInt("Lit"), litCap));

                int baseline = Math.max(0, one.getInt("Baseline"));
                progress.setBaseline(Math.min(baseline, progress.getStars()));

                elements.put(element, progress);
            }
        } else {
            // 老数据迁移：只有全局星子数时，全给主修系
            int legacyStars = tag.getInt("MageStarCount");
            ElementProgress progress = new ElementProgress(primaryElement);
            progress.setStars(legacyStars);
            elements.put(primaryElement, progress);
        }

        elements.computeIfAbsent(primaryElement, ElementProgress::new);
        awakenedElements.add(primaryElement);

        // 本境界星子一律夹到当前境界容量：/stm star 这类测试指令灌过头时，
        // 读档就能自动修正成"星子 49 / 49"，不会留下 70300 / 49 这种怪显示
        for (ElementProgress progress : elements.values()) {
            progress.clampStageStars(stage);
        }

        // 这里以前会不分境界一律 awakenUsed.put(stage, 1)，
        // 导致"一进中阶名额就是 0/1、觉醒台提示可觉醒数 0"。现在只信存档里的真实计数。

        // 面板当前查看的系：必须是已觉醒的系，否则退回主修（老档没有这个字段）
        MagicElement readView = MagicElement.byName(tag.getString("ViewElement"));
        if (readView != null && awakenedElements.contains(readView)) {
            this.viewElement = readView;
        } else {
            this.viewElement = this.primaryElement;
        }

        this.mana = Math.max(0, Math.min(getMaxMana(), mana));
        this.magicEnergy = Math.max(0, Math.min(maxMagicEnergy, magicEnergy));

        refreshSubLevel();
    }

    public CompoundTag writeNbt() {
        CompoundTag tag = new CompoundTag();

        tag.putString("Stage", stage.name());
        tag.putInt("SubLevel", subLevel);
        tag.putString("PrimaryElement", primaryElement.name());
        tag.putString("ViewElement", getViewElement().name());

        tag.putInt("MageMana", mana);
        tag.putInt("MageMaxMana", maxMana);
        tag.putInt("MageMagicEnergy", magicEnergy);
        tag.putInt("MageMaxMagicEnergy", maxMagicEnergy);
        tag.putInt("GodLevel", godLevel);

        tag.putLong("BreakthroughCooldown", breakthroughCooldownEnd);

        // 数据版本：2 起 AwakenUsed_ 才是可信的（见 readNbt 的迁移说明）
        tag.putInt("DataVersion", 2);
        tag.putInt("AwakenSlots", awakenSlotsPerStage);

        ListTag awakenedList = new ListTag();
        for (MagicElement element : awakenedElements) {
            awakenedList.add(StringTag.valueOf(element.name()));
        }
        tag.put("Awakened", awakenedList);

        for (Map.Entry<MagicStage, Integer> entry : awakenUsed.entrySet()) {
            tag.putInt("AwakenUsed_" + entry.getKey().name(), entry.getValue());
        }

        CompoundTag elementTag = new CompoundTag();
        for (Map.Entry<MagicElement, ElementProgress> entry : elements.entrySet()) {
            ElementProgress progress = entry.getValue();
            CompoundTag one = new CompoundTag();
            one.putInt("Stars", progress.getStars());
            one.putInt("Baseline", progress.getBaseline());
            one.putInt("Unlocked", progress.getUnlockedTiers());
            one.putInt("Spent1", progress.getSpentPoints(1));
            one.putInt("Spent2", progress.getSpentPoints(2));
            one.putInt("Spent3", progress.getSpentPoints(3));
            one.putInt("Lit", progress.getLitNodes());
            one.putInt("Tier", progress.getUnlockedTiers());
            elementTag.put(entry.getKey().name(), one);
        }
        tag.put("Elements", elementTag);

        // 旧字段，便于以后和 Fabric 版互相迁移
        tag.putInt("MageLevel", stage.getIndex() + 1);
        tag.putInt("MageStarCount", getStarCount());

        return tag;
    }

    // =====================================================================
    // 境界 / 小境界
    // =====================================================================

    public MagicStage getStage() {
        return stage;
    }

    public void setStage(MagicStage stage) {
        if (stage == null) {
            return;
        }

        this.stage = stage;
        this.subLevel = 1;
        this.maxMana = stage.getBaseMaxMana();
        this.mana = this.maxMana;
        this.breakthroughCooldownEnd = 0;

        for (ElementProgress progress : elements.values()) {
            progress.resetForNewStage();
        }
    }

    public int getSubLevel() {
        if (subLevel <= 0) {
            subLevel = 1;
        }
        return subLevel;
    }

    public void setSubLevel(int subLevel) {
        this.subLevel = Math.max(1, Math.min(stage.getSubLevelCount(), subLevel));
    }

    /** 突破考验失败的冷却结束时间（世界游戏刻） */
    public long getBreakthroughCooldownEnd() {
        return breakthroughCooldownEnd;
    }

    public void setBreakthroughCooldownEnd(long breakthroughCooldownEnd) {
        this.breakthroughCooldownEnd = Math.max(0, breakthroughCooldownEnd);
    }

    /** 小境界 = 全法师"最高那个系"已解锁的魔法阶数（没有固定主修，见 {@link #getPrimaryElement()}） */
    public void refreshSubLevel() {
        if (!stage.hasMagicTiers()) {
            setSubLevel(1);
            return;
        }

        setSubLevel(getProgress(getPrimaryElement()).getUnlockedTiers());
    }

    public int getStageProgressStars() {
        return getProgress(getPrimaryElement()).getStageStars();
    }

    public int getStarCapacity() {
        return stage.getStarCapacity();
    }

    /**
     * 能否升阶：
     * 学徒 —— 星子达到 7（星轨成形）；
     * 初阶及以上 —— "最高那个系"的三阶魔法已解锁且点满 + 该系本境界星子达标。
     *
     * 注意：这里的"那个系"是动态算出来的最高系（见 getPrimaryElement），
     * 所以玩家练哪个系都行，谁练得最高就按谁判阶。
     */
    public boolean canAdvanceStage() {
        if (stage.isMax()) {
            return false;
        }

        ElementProgress progress = getProgress(getPrimaryElement());

        if (progress.getStageStars() < stage.getStarCapacity()) {
            return false;
        }

        if (!stage.hasMagicTiers()) {
            return true;
        }

        return progress.getUnlockedTiers() >= MagicStage.SUB_LEVELS
                && progress.isTierFull(stage, MagicStage.SUB_LEVELS);
    }

    // =====================================================================
    // 判阶依据（最高系） / 觉醒
    // =====================================================================

    /**
     * 判阶依据：所有已觉醒的系里"练得最高"的那一个（不再有固定主修系）。
     *
     * 排序规则（依次比较，谁高谁当）：
     * 1. 已解锁的魔法阶数（三阶 > 二阶 > 一阶）；
     * 2. 三阶累计投入的点数；
     * 3. 本境界星子数；
     * 4. 枚举顺序靠前的优先（保证结果稳定，不会每次刷新换人）。
     *
     * 换掉固定主修系的原因：玩家随机觉醒到的可能是不喜欢的辅助系，
     * 真正会主练的往往是攻击系；按"最高系"判阶就不会被开局那个系绑住。
     */
    public MagicElement getPrimaryElement() {
        MagicElement best = null;

        for (MagicElement element : MagicElement.values()) {
            if (!awakenedElements.contains(element)) {
                continue;
            }

            if (best == null || compareProgress(element, best) > 0) {
                best = element;
            }
        }

        if (best == null) {
            best = primaryElement;
        }

        return best;
    }

    /** @deprecated 现在"主修"是算出来的，改这个字段只影响"一个系都没觉醒"时的兜底，不再决定判阶 */
    @Deprecated
    public void setPrimaryElement(MagicElement element) {
        if (element == null) {
            return;
        }

        this.primaryElement = element;
        this.elements.computeIfAbsent(element, ElementProgress::new);
    }

    /** 比较两个系的"高低"：>0 表示 a 更高 */
    private int compareProgress(MagicElement a, MagicElement b) {
        ElementProgress pa = getProgress(a);
        ElementProgress pb = getProgress(b);

        int result = Integer.compare(pa.getUnlockedTiers(), pb.getUnlockedTiers());
        if (result != 0) {
            return result;
        }

        result = Integer.compare(spentTotal(pa), spentTotal(pb));
        if (result != 0) {
            return result;
        }

        result = Integer.compare(pa.getStageStars(), pb.getStageStars());
        if (result != 0) {
            return result;
        }

        // 完全一样时按枚举顺序，保证"最高系"是稳定的一个，不会来回跳
        return -Integer.compare(a.ordinal(), b.ordinal());
    }

    private static int spentTotal(ElementProgress progress) {
        return progress.getSpentPoints(1) + progress.getSpentPoints(2) + progress.getSpentPoints(3);
    }

    public Set<MagicElement> getAwakenedElements() {
        return Collections.unmodifiableSet(awakenedElements);
    }

    /**
     * 面板当前查看/操作的系。
     *
     * 如果存的那个系已经不合法（比如被 OP 洗掉了），自动退回"最高系"，
     * 保证界面永远有东西可显示。
     */
    public MagicElement getViewElement() {
        if (viewElement == null || !awakenedElements.contains(viewElement)) {
            viewElement = getPrimaryElement();
        }
        return viewElement;
    }

    /** 切换面板查看的系：只能切到已觉醒的系 */
    public boolean setViewElement(MagicElement element) {
        if (element == null || !awakenedElements.contains(element)) {
            return false;
        }

        this.viewElement = element;
        return true;
    }

    /** 已觉醒的系，按枚举顺序排好（面板上左右切换就按这个顺序循环） */
    public List<MagicElement> getAwakenedInOrder() {
        List<MagicElement> list = new ArrayList<>();

        for (MagicElement element : MagicElement.values()) {
            if (awakenedElements.contains(element)) {
                list.add(element);
            }
        }

        return list;
    }

    public boolean hasAwakened(MagicElement element) {
        return awakenedElements.contains(element);
    }

    public int getAwakenSlotsPerStage() {
        return awakenSlotsPerStage;
    }

    public void setAwakenSlotsPerStage(int slots) {
        this.awakenSlotsPerStage = Math.max(1, slots);
    }

    public int getAwakenUsed(MagicStage stage) {
        return awakenUsed.getOrDefault(stage, 0);
    }

    /**
     * 本境界还剩几个觉醒名额。
     *
     * 学徒也有 1 个：按新设定，学徒只是"没掌握星轨、放不出魔法"，
     * 觉醒仪式照样能在初阶之前做（只是觉醒出来的系要先攒满星轨才能用）。
     */
    public int getAwakenRemaining(MagicStage stage) {
        if (stage == null) {
            return 0;
        }

        return Math.max(0, awakenSlotsPerStage - getAwakenUsed(stage));
    }

    public boolean canAwaken(MagicElement element) {
        return element != null
                && element != MagicElement.DEMON
                && !awakenedElements.contains(element)
                && getAwakenRemaining(stage) > 0;
    }

    public boolean awaken(MagicElement element) {
        if (!canAwaken(element)) {
            return false;
        }

        awakenedElements.add(element);
        awakenUsed.put(stage, getAwakenUsed(stage) + 1);
        elements.computeIfAbsent(element, ElementProgress::new);

        // 刚觉醒出来的系自动成为"面板当前查看的系"，省得玩家再手动切一次
        this.viewElement = element;
        return true;
    }

    // =====================================================================
    // 各系进度
    // =====================================================================

    public ElementProgress getProgress(MagicElement element) {
        return elements.computeIfAbsent(
                element == null ? primaryElement : element,
                ElementProgress::new
        );
    }

    public Map<MagicElement, ElementProgress> getAllProgress() {
        return Collections.unmodifiableMap(elements);
    }

    public int addStars(MagicElement element, int amount) {
        if (amount <= 0) {
            return 0;
        }

        int gained = getProgress(element).addStars(amount);
        refreshSubLevel();
        return gained;
    }

    // =====================================================================
    // 旧接口（主修系）
    // =====================================================================

    public int getStarCount() {
        return getProgress(primaryElement).getStars();
    }

    public void setStarCount(int starCount) {
        getProgress(primaryElement).setStars(starCount);
        refreshSubLevel();
    }

    public void addStar() {
        // 默认加到"面板当前选中的系"上（旧版是加到固定主修系）
        addStars(getViewElement(), 1);
    }

    public int getMana() {
        return mana;
    }

    public void setMana(int mana) {
        this.mana = Math.max(0, Math.min(getMaxMana(), mana));
    }

    public boolean consumeMana(int amount) {
        if (amount < 0 || mana < amount) {
            return false;
        }

        mana -= amount;
        return true;
    }

    public void restoreMana(int amount) {
        setMana(mana + amount);
    }

    public int getMaxMana() {
        // 成神之球：每级给固定魔力上限加成，等级没有上限（禁咒之后的无限成长）
        return maxMana + godLevel * GOD_MANA_PER_LEVEL;
    }

    // ===== 成神之球 =====

    public int getGodLevel() {
        return godLevel;
    }

    public void setGodLevel(int godLevel) {
        this.godLevel = Math.max(0, godLevel);
    }

    /** 点亮一次（服务端已经扣过星子才会调这里） */
    public int addGodLevel() {
        this.godLevel++;
        return this.godLevel;
    }

    /** 是否已经满足"成神条件"（100 级） */
    public boolean isGodhoodReady() {
        return godLevel >= GOD_LEVEL_FOR_GODHOOD;
    }

    /** 离成神还差几级 */
    public int getGodLevelsToGodhood() {
        return Math.max(0, GOD_LEVEL_FOR_GODHOOD - godLevel);
    }

    public void setMaxMana(int maxMana) {
        this.maxMana = Math.max(1, maxMana);
        setMana(mana);
    }

    public int getMagicEnergy() {
        return magicEnergy;
    }

    public void setMagicEnergy(int magicEnergy) {
        this.magicEnergy = Math.max(0, Math.min(maxMagicEnergy, magicEnergy));
    }

    public void addMagicEnergy(int amount) {
        setMagicEnergy(magicEnergy + amount);
    }

    public int getMaxMagicEnergy() {
        return maxMagicEnergy;
    }

    public void setMaxMagicEnergy(int maxMagicEnergy) {
        this.maxMagicEnergy = Math.max(1, maxMagicEnergy);
        setMagicEnergy(magicEnergy);
    }

    public boolean isMagicEnergyFull() {
        return magicEnergy >= maxMagicEnergy;
    }
}
