package com.startractmagic;

import com.startractmagic.core.ElementProgress;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import com.startractmagic.network.MagePanelActionPayload;
import com.startractmagic.network.MagePanelPayload;
import com.startractmagic.network.ModNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 法师面板（服务端逻辑）。
 *
 * 面板上的数字和按钮"亮不亮"全在服务端算好，再用 MagePanelPayload 发给客户端；
 * 客户端只负责画出来，点按钮时把动作编号发回来（MagePanelActionPayload）。
 *
 * 这样做的原因：判断条件（星子够不够、上一阶点满没有、冷却还剩多少）只有服务端最清楚，
 * 客户端不去重复实现一遍，就不会出现"按钮亮着却点不动"这种不一致。
 */
public final class MagePanel {

    /** 五个按钮的固定顺序（和 MagePanelPayload 里的常量一致） */
    public static final int ACTION_CONDENSE = MagePanelPayload.ACTION_CONDENSE;
    public static final int ACTION_UNLOCK_TIER = MagePanelPayload.ACTION_UNLOCK_TIER;
    public static final int ACTION_ADVANCE = MagePanelPayload.ACTION_ADVANCE;
    public static final int ACTION_ADD_POINT = MagePanelPayload.ACTION_ADD_POINT;
    public static final int ACTION_AWAKEN_PREVIEW = MagePanelPayload.ACTION_AWAKEN_PREVIEW;
    /** 系别左右切换（已觉醒 2 个以上才可点） */
    public static final int ACTION_ELEMENT_PREV = MagePanelPayload.ACTION_ELEMENT_PREV;
    public static final int ACTION_ELEMENT_NEXT = MagePanelPayload.ACTION_ELEMENT_NEXT;
    /** 打开星图（点亮星子） */
    public static final int ACTION_STAR_MAP = MagePanelPayload.ACTION_STAR_MAP;
    /** 打开成神之球（禁咒后顶替"突破"那一行） */
    public static final int ACTION_GOD_ORB = MagePanelPayload.ACTION_GOD_ORB;

    private MagePanel() {
    }

    /** 打开（或刷新）面板：算好数据发给这个玩家 */
    public static void open(ServerPlayer player) {
        if (player == null) {
            return;
        }

        ModNetwork.sendToPlayer(build(player), player);
    }

    /** 组装一份面板数据 */
    public static MagePanelPayload build(ServerPlayer player) {
        MageData data = MageManager.getMageData(player);
        MagicStage stage = data.getStage();
        MagicElement primary = data.getPrimaryElement();

        // 面板显示/操作的都是"当前选中的那个系"，不是判阶依据（觉醒第二个系后要能切）
        MagicElement view = data.getViewElement();
        ElementProgress progress = data.getProgress(view);
        List<MagicElement> awakened = data.getAwakenedInOrder();

        List<String> lines = new ArrayList<>();

        String subLevel = stage.getSubLevelCount() > 1
                ? "   ·   小境界 " + data.getSubLevel() + " / " + stage.getSubLevelCount()
                + "（按最高系 " + primary.getFullName() + "）"
                : "";
        lines.add("境界：" + stage.getDisplayName() + subLevel);
        // 形态跟境界走（星轨/星图/星座/星宫/星宿），不再拿累计星子去推——
        // 否则用 /stm star 灌过头会出现"中阶却显示星宿"这种自相矛盾
        lines.add("精神世界：" + stage.getSpiritWorld()
                + "   ·   当前形态：" + stage.getFormationName());
        lines.add(elementLine(data, primary, view));
        lines.add("星子：" + progress.getStageStars() + " / " + stage.getStarCapacity()
                + "     魔力：" + data.getMana() + " / " + data.getMaxMana()
                + "     魔能：" + data.getMagicEnergy() + " / " + data.getMaxMagicEnergy());

        boolean hasTiers = stage.hasMagicTiers();
        int unlocked = progress.getUnlockedTiers();

        // "点满"的目标 = 所有"已解锁但没点满"的阶（addPoints 会一次全填满）
        int addTier = 0;      // 第一个没点满的阶（用来写按钮上的阶名）
        int addNeed = 0;      // 这些阶加起来一共还差多少点
        int addTierCount = 0; // 有几个阶没点满
        for (int tier = 1; tier <= unlocked; tier++) {
            if (!progress.isTierFull(stage, tier)) {
                if (addTier == 0) {
                    addTier = tier;
                }
                addTierCount++;
                addNeed += stage.getTierPointRequirement(tier) - progress.getSpentPoints(tier);
            }
        }

        int availablePoints = progress.getAvailablePoints();

        if (hasTiers) {
            lines.add(view.getFullName() + "加点：" + tierText(progress, stage, 1)
                    + "   /   " + tierText(progress, stage, 2)
                    + "   /   " + tierText(progress, stage, 3));

            // 还没解锁的阶吃不到点数，明确写出来，免得玩家以为"可用点数怎么花了不掉"
            StringBuilder locked = new StringBuilder();
            for (int tier = unlocked + 1; tier <= MagicStage.SUB_LEVELS; tier++) {
                if (locked.length() > 0) {
                    locked.append("、");
                }
                locked.append(MageManager.tierName(tier));
            }

            String lockedNote = locked.length() > 0 && availablePoints > 0
                    ? "（" + locked + "未解锁，点数先存着）"
                    : "";
            lines.add("可用点数：" + availablePoints + lockedNote);
        }

        int awakenLeft = data.getAwakenRemaining(stage);
        lines.add("本境界觉醒名额：" + awakenLeft + " / " + data.getAwakenSlotsPerStage());

        // 禁咒之后多一行：成神之球的等级（100 级 = 成神条件达成）
        if (stage.isMax()) {
            lines.add("神性等级：" + data.getGodLevel() + " 级"
                    + (data.isGodhoodReady()
                    ? "（成神条件已达成）"
                    : "（成神条件：" + MageData.GOD_LEVEL_FOR_GODHOOD + " 级）"));
        }

        // ---------- 按钮状态 ----------
        boolean inChallenge = MageManager.isInAnyChallenge(player);
        long cooldown = MageManager.breakthroughCooldownRemaining(player, data);

        int mask = 0;

        // 0 凝练星子：学徒点它开小游戏；初阶以后魔能满时点它立刻凝一颗（凝到当前选中的系上）
        // （面板不会自己刷数字，所以始终允许点，没满就提示"再等等"）
        boolean canCondense = !inChallenge;
        if (canCondense) {
            mask |= 1 << ACTION_CONDENSE;
        }

        // 1 解锁下一阶魔法（针对当前选中的系）
        int nextTier = unlocked + 1;
        boolean canUnlock = hasTiers
                && nextTier <= MagicStage.SUB_LEVELS
                && progress.isTierFull(stage, unlocked)
                && progress.getStageStars() >= stage.getTierUnlockStarRequirement(nextTier)
                && cooldown <= 0
                && !inChallenge;
        if (canUnlock) {
            mask |= 1 << ACTION_UNLOCK_TIER;
        }

        // 2 突破到下一个大境界（升阶永远按"最高系"判定，不看你当前选的是哪个系）
        boolean canAdvance = data.canAdvanceStage() && cooldown <= 0 && !inChallenge;
        if (canAdvance) {
            mask |= 1 << ACTION_ADVANCE;
        }

        // 3 点满本阶（投进当前选中系的、还没点满的已解锁阶）
        boolean canAddPoint = hasTiers && addTier > 0 && availablePoints > 0;
        if (canAddPoint) {
            mask |= 1 << ACTION_ADD_POINT;
        }

        // 4 觉醒概率预览：随时可点（只打印，不花材料）
        mask |= 1 << ACTION_AWAKEN_PREVIEW;

        // 5 / 6 系别左右切换：已觉醒 2 个以上才可点
        boolean canSwitch = awakened.size() > 1;
        if (canSwitch) {
            mask |= 1 << ACTION_ELEMENT_PREV;
            mask |= 1 << ACTION_ELEMENT_NEXT;
        }

        // 7 星图：考验中不给开（免得把考验界面顶掉），其余时候随时能点
        if (!inChallenge) {
            mask |= 1 << ACTION_STAR_MAP;
        }

        // 8 成神之球：禁咒（最高境界）才有，考验中不给开
        boolean isMaxStage = stage.isMax();
        if (isMaxStage && !inChallenge) {
            mask |= 1 << ACTION_GOD_ORB;
        }

        // ---------- 按钮文字 ----------
        List<String> actions = new ArrayList<>();
        actions.add(hasTiers ? "凝练一颗星子 → " + view.getFullName() : "点亮星子（小游戏）");
        actions.add(nextTier > MagicStage.SUB_LEVELS
                ? "三阶已解锁"
                : "解锁" + MageManager.tierName(nextTier) + "魔法（" + view.getFullName() + "）");
        actions.add(stage.isMax()
                ? "已是禁咒"
                : "突破到" + stage.next().getDisplayName());
        // 一次点满（已解锁的阶会连着一起点满），省得 300 点一下一下点
        if (!hasTiers) {
            actions.add("学徒阶段没有加点");
        } else if (addTier > 0) {
            String name = addTierCount > 1 ? "本境界" : MageManager.tierName(addTier);
            actions.add(availablePoints >= addNeed
                    ? "点满" + name + "（+" + addNeed + "）"
                    : "加 " + availablePoints + " 点（还差 " + (addNeed - availablePoints) + "）");
        } else if (nextTier <= MagicStage.SUB_LEVELS) {
            actions.add("已点满，去解锁" + MageManager.tierName(nextTier));
        } else {
            actions.add("本境界已全部点满");
        }
        actions.add("觉醒概率预览");

        MagicElement prev = neighbour(awakened, view, -1);
        MagicElement next = neighbour(awakened, view, +1);
        actions.add(canSwitch ? "< " + prev.getFullName() : "< 只有一个系");
        actions.add(canSwitch ? next.getFullName() + " >" : "只有一个系 >");
        actions.add("点亮星图");
        // 非禁咒时留空：客户端看到空字符串就把"突破"那一行还给突破按钮
        actions.add(isMaxStage
                ? (data.isGodhoodReady() ? "成神之球（已成神）" : "成神之球（星子灌注）")
                : "");

        return new MagePanelPayload("法师面板", lines, actions, mask, hint(data, stage, view, progress,
                inChallenge, cooldown, canUnlock, canAdvance, nextTier), view.name());
    }

    /** "系别：火系·最高阶 · 冰系   ← 当前：冰系" */
    private static String elementLine(MageData data, MagicElement lead, MagicElement view) {
        StringBuilder sb = new StringBuilder("系别：");
        boolean first = true;

        for (MagicElement element : data.getAwakenedInOrder()) {
            if (!first) {
                sb.append(" · ");
            }
            sb.append(element.getFullName());
            if (element == lead) {
                sb.append("·最高阶");
            }
            first = false;
        }

        sb.append("     ← 当前：").append(view.getFullName());
        return sb.toString();
    }

    /** 在已觉醒列表里按 -1 / +1 循环取邻居（只有一个系时返回它自己） */
    private static MagicElement neighbour(List<MagicElement> awakened, MagicElement current, int delta) {
        if (awakened.isEmpty()) {
            return current;
        }

        int index = awakened.indexOf(current);
        if (index < 0) {
            index = 0;
        }

        int size = awakened.size();
        return awakened.get(((index + delta) % size + size) % size);
    }

    /** 切换面板当前查看的系（存盘，退出重进还在同一个系上） */
    private static void switchElement(ServerPlayer player, MageData data, int delta) {
        List<MagicElement> awakened = data.getAwakenedInOrder();

        if (awakened.size() <= 1) {
            player.displayClientMessage(
                    Component.literal("现在只觉醒了 " + awakened.size() + " 个系，没有可切换的对象。"), true);
            return;
        }

        MagicElement target = neighbour(awakened, data.getViewElement(), delta);

        if (data.setViewElement(target)) {
            MageManager.saveMageData(player, data);
            player.displayClientMessage(
                    Component.literal("当前操作的系：").append(target.getFullName()), true);
        }
    }

    /** 底部提示：告诉玩家现在该点哪个按钮（或者为什么都点不了） */
    private static String hint(MageData data,
                               MagicStage stage,
                               MagicElement view,
                               ElementProgress progress,
                               boolean inChallenge,
                               long cooldown,
                               boolean canUnlock,
                               boolean canAdvance,
                               int nextTier) {
        if (inChallenge) {
            return "考验进行中：先完成手头这一局";
        }

        if (cooldown > 0) {
            return "突破冷却中，还需 " + ((cooldown + 19) / 20) + " 秒";
        }

        if (canAdvance) {
            return "条件齐了：点「突破到" + stage.next().getDisplayName() + "」开考验（7 次判定）";
        }

        if (canUnlock) {
            return "可以解锁" + MageManager.tierName(nextTier) + "魔法（" + view.getFullName()
                    + "）：点按钮开考验";
        }

        if (!stage.hasMagicTiers()) {
            return progress.getStageStars() >= stage.getStarCapacity()
                    ? "星轨已成：升阶按钮已亮，去点「突破到初阶」"
                    : "先凝练星子：点「点亮星子」，攒满 " + stage.getStarCapacity() + " 颗";
        }

        if (progress.getAvailablePoints() > 0) {
            int tier = 0;
            int need = 0;
            for (int t = 1; t <= progress.getUnlockedTiers(); t++) {
                if (!progress.isTierFull(stage, t)) {
                    tier = t;
                    need += stage.getTierPointRequirement(t) - progress.getSpentPoints(t);
                }
            }

            if (tier > 0) {
                return "先加点（" + view.getFullName() + "）：还剩 " + need
                        + " 点没分配，点一下「点满…」就全投进去";
            }

            if (nextTier <= MagicStage.SUB_LEVELS) {
                return MageManager.tierName(progress.getUnlockedTiers()) + "魔法已点满：点「解锁"
                        + MageManager.tierName(nextTier) + "魔法」继续（剩余点数会存着）";
            }
        }

        if (progress.getStageStars() < stage.getTierUnlockStarRequirement(nextTier)
                && nextTier <= MagicStage.SUB_LEVELS) {
            return "继续凝练星子：解锁" + MageManager.tierName(nextTier) + "魔法需要 "
                    + stage.getTierUnlockStarRequirement(nextTier) + " 颗（现在是 "
                    + view.getFullName() + " " + progress.getStageStars() + " 颗）";
        }

        return "继续凝练星子，攒满 " + stage.getStarCapacity() + " 颗才能升阶";
    }

    /** "一阶 2/2 ✔" 这种文字；未解锁就写"未解锁" */
    private static String tierText(ElementProgress progress, MagicStage stage, int tier) {
        String name = MageManager.tierName(tier);

        if (progress.getUnlockedTiers() < tier) {
            return name + " 未解锁";
        }

        int spent = progress.getSpentPoints(tier);
        int required = stage.getTierPointRequirement(tier);

        return name + " " + spent + "/" + required + (spent >= required ? " ✔" : "");
    }

    /**
     * 执行面板上的某个动作。
     *
     * 动作执行完会重新发一份面板数据；如果这一下已经开出考验（界面会被考验界面顶掉），
     * 就不再发面板，免得把考验界面盖回去。
     */
    public static void perform(ServerPlayer player, int action) {
        if (player == null) {
            return;
        }

        MageData data = MageManager.getMageData(player);
        MagicElement view = data.getViewElement();

        switch (action) {
            case ACTION_CONDENSE -> {
                if (data.getStage().hasMagicTiers()) {
                    // 凝练到"当前选中的系"上：觉醒第二个系之后要能分别练
                    if (!MageManager.autoCondenseStar(player, view)) {
                        player.displayClientMessage(
                                Component.literal("魔能还没满，再等一会儿（满 100 才能凝一颗）。"), true);
                    }
                } else if (!MageManager.isInAnyChallenge(player)) {
                    MageManager.startStarChallenge(player);
                }
            }

            case ACTION_UNLOCK_TIER -> MageManager.tryUnlockNextTier(player, view);

            case ACTION_ADVANCE -> MageManager.advanceStage(player);

            // 一次点满当前这一阶（addPoints 内部会把数量夹到"还差多少"和"可用点数"）
            case ACTION_ADD_POINT -> MageManager.addPoints(player, view, 9999);

            case ACTION_ELEMENT_PREV -> switchElement(player, data, -1);

            case ACTION_ELEMENT_NEXT -> switchElement(player, data, 1);

            case ACTION_AWAKEN_PREVIEW -> {
                // 只打印概率，不扣材料、不消耗名额
                for (Component line : MageManager.awakenPreviewLines(player, null)) {
                    player.sendSystemMessage(line);
                }
                return;
            }

            case ACTION_STAR_MAP -> {
                // 直接开星图界面，不开回来再发面板（否则会把星图顶掉）
                MageManager.openStarMap(player);
                return;
            }

            case ACTION_GOD_ORB -> {
                // 禁咒之后：开成神之球
                MageManager.openGodOrb(player);
                return;
            }

            default -> {
                return;
            }
        }

        // 开局了就让考验界面接管，否则刷新面板（加点/凝练后数字要立刻变）
        if (!MageManager.isInAnyChallenge(player)) {
            open(player);
        }
    }

    /** 客户端点了按钮（含 -1 = 只要打开面板） */
    public static void handle(ServerPlayer player, int action) {
        if (action == MagePanelActionPayload.ACTION_OPEN) {
            open(player);
            return;
        }

        perform(player, action);
    }
}
