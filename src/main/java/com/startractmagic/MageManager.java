package com.startractmagic;

import com.startractmagic.core.AwakeningTable;
import com.startractmagic.core.BreakthroughConfig;
import com.startractmagic.core.ElementProgress;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import com.startractmagic.core.MagicStoneSpec;
import com.startractmagic.core.StarMapLayout;
import com.startractmagic.network.ModNetwork;
import com.startractmagic.network.OpenBreakthroughPayload;
import com.startractmagic.network.StarMapActionPayload;
import com.startractmagic.network.StarMapPayload;
import com.startractmagic.network.GodOrbPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 法师数据调度与游戏逻辑（Forge 版）。
 *
 * 这里放的都是"服务端逻辑"：凝练、凝练结算、星子考验、升阶、加点、解锁。
 * 事件监听在 ModEvents 里，指令在 command/MageCommands 里。
 */
public class MageManager {

    /** 正在凝练的玩家 */
    private static final Map<UUID, MagicCondensation> CONDENSE_CACHE = new HashMap<>();

    /** 正在进行星子考验的玩家 */
    private static final Map<UUID, StarLightChallenge> CHALLENGE_CACHE = new HashMap<>();

    /** 正在进行突破考验（温度计）的玩家 */
    private static final Map<UUID, BreakthroughChallenge> BREAKTHROUGH_CACHE = new HashMap<>();

    /** 正在进行觉醒仪式（10 秒光效）的玩家 */
    private static final Map<UUID, AwakeningRitual> RITUAL_CACHE = new HashMap<>();

    // =====================================================================
    // 基础数据读写
    // =====================================================================

    public static MageData getMageData(Player player) {
        return MageData.get(player);
    }

    public static void saveMageData(Player player, MageData data) {
        MageData.save(player, data);
    }

    // =====================================================================
    // 魔能凝练
    // =====================================================================

    public static void startCondensation(Player player, int ticks, int totalEnergy) {
        CONDENSE_CACHE.put(player.getUUID(), new MagicCondensation(ticks, totalEnergy));
    }

    public static boolean isCondensing(Player player) {
        return CONDENSE_CACHE.containsKey(player.getUUID());
    }

    /**
     * 每个 tick 调用。每满 20 tick（1 秒）加 4 点魔能，结束时补齐剩余。
     */
    public static void tickCondensation(Player player) {
        MagicCondensation condense = CONDENSE_CACHE.get(player.getUUID());
        if (condense == null) {
            return;
        }

        MageData data = getMageData(player);

        int remaining = condense.getRemainingTicks();

        if (remaining > 0 && remaining % 20 == 0) {
            int before = data.getMagicEnergy();
            data.addMagicEnergy(4);
            condense.addAccumulatedEnergy(data.getMagicEnergy() - before);

            saveMageData(player, data);

            player.displayClientMessage(
                    Component.literal("凝练中：魔能 " + data.getMagicEnergy() + "/" + data.getMaxMagicEnergy()
                            + "，剩余 " + (remaining / 20) + " 秒"),
                    true
            );
        }

        if (remaining <= 1) {
            // 收尾：把总共承诺的 20 点补齐
            int remainEnergy = condense.getRemainingEnergy();
            if (remainEnergy > 0) {
                data.addMagicEnergy(remainEnergy);
            }

            CONDENSE_CACHE.remove(player.getUUID());
            saveMageData(player, data);

            player.displayClientMessage(
                    Component.literal("凝练完成！魔能 " + data.getMagicEnergy()
                            + "/" + data.getMaxMagicEnergy()),
                    true
            );
        } else {
            condense.decrease();
        }
    }

    /** 每秒恢复 2 点魔力 */
    public static void restoreMana(Player player) {
        MageData data = getMageData(player);
        data.restoreMana(2);
        saveMageData(player, data);
    }

    // =====================================================================
    // 星子考验
    // =====================================================================

    /**
     * 开始星子考验。
     *
     * 把"本境界已经凝练了几颗星子"一起传进去，用来算这次的速度难度：
     * 学徒期第 1 颗最容易，第 7 颗最难。
     */
    public static void startStarChallenge(ServerPlayer player) {
        MageData data = getMageData(player);
        CHALLENGE_CACHE.put(player.getUUID(), new StarLightChallenge(player, data.getStageProgressStars()));
    }

    public static StarLightChallenge getStarChallenge(Player player) {
        return CHALLENGE_CACHE.get(player.getUUID());
    }

    public static void stopStarChallenge(Player player) {
        CHALLENGE_CACHE.remove(player.getUUID());
    }

    // =====================================================================
    // 突破考验（温度计）
    // =====================================================================

    public static BreakthroughChallenge getBreakthrough(Player player) {
        return player == null ? null : BREAKTHROUGH_CACHE.get(player.getUUID());
    }

    public static boolean isInBreakthrough(Player player) {
        return getBreakthrough(player) != null;
    }

    public static void stopBreakthrough(Player player) {
        if (player != null) {
            BREAKTHROUGH_CACHE.remove(player.getUUID());
        }
    }

    /** 是否正在任何一个考验里（两种考验不能同时进行） */
    public static boolean isInAnyChallenge(Player player) {
        return getBreakthrough(player) != null || getStarChallenge(player) != null;
    }

    /**
     * 开一局突破考验，并把参数下发给客户端。
     *
     * @param kind    解锁下一阶 / 晋升大境界
     * @param element 解锁哪一系（升阶时为 null）
     * @param tier    解锁第几阶（升阶时传 1，同时决定指针速度）
     * @return 是否成功开始
     */
    public static boolean startBreakthrough(ServerPlayer player,
                                            BreakthroughChallenge.Kind kind,
                                            MagicElement element,
                                            int tier) {
        BreakthroughChallenge challenge =
                new BreakthroughChallenge(player, kind, element, tier);

        BREAKTHROUGH_CACHE.put(player.getUUID(), challenge);

        ModNetwork.sendToPlayer(challenge.toPayload(), player);

        player.displayClientMessage(
                Component.literal("突破考验开始：按任意键让指针动起来，进绿框的瞬间按空格。"), true);

        return true;
    }

    /**
     * 突破考验结算：成功则真正解锁/升阶，失败则进入冷却。
     */
    public static void completeBreakthrough(ServerPlayer player,
                                            boolean success,
                                            BreakthroughChallenge.Kind kind,
                                            MagicElement element,
                                            int tier) {
        MageData data = getMageData(player);

        if (success) {
            data.setBreakthroughCooldownEnd(0);

            if (kind == BreakthroughChallenge.Kind.UNLOCK_TIER && element != null) {
                ElementProgress progress = data.getProgress(element);
                progress.unlockNextTier();
                data.refreshSubLevel();
                saveMageData(player, data);

                player.displayClientMessage(
                        Component.literal("突破成功！" + element.getFullName()
                                + tierName(tier) + "魔法已解锁，小境界 "
                                + data.getSubLevel() + "/" + data.getStage().getSubLevelCount()
                                + "，去加点把它点满吧。"),
                        false
                );
            } else if (kind == BreakthroughChallenge.Kind.ADVANCE_STAGE) {
                MagicStage oldStage = data.getStage();

                if (!oldStage.isMax()) {
                    data.setStage(oldStage.next());
                    saveMageData(player, data);

                    player.displayClientMessage(
                            Component.literal("突破成功！" + oldStage.getDisplayName()
                                    + " → " + data.getStage().getDisplayName()
                                    + "，精神世界：" + data.getStage().getSpiritWorld()
                                    + "，魔力上限：" + data.getMaxMana()),
                            false
                    );
                }
            }

            return;
        }

        // 失败：只给冷却，星子与已投点数不扣
        long now = player.level().getGameTime();
        data.setBreakthroughCooldownEnd(now + BreakthroughConfig.FAIL_COOLDOWN_TICKS);
        saveMageData(player, data);

        int cooldownSeconds = BreakthroughConfig.FAIL_COOLDOWN_TICKS / 20;

        player.displayClientMessage(
                Component.literal("突破失败：7 次里按错满 " + BreakthroughConfig.MAX_MISSES
                        + " 次。冷却 " + cooldownSeconds + " 秒后再来（星子与点数保留）。"),
                false
        );
    }

    /** 距离冷却结束还有多少 tick，0 表示可以突破 */
    public static long breakthroughCooldownRemaining(Player player, MageData data) {
        if (!(player instanceof ServerPlayer serverPlayer) || data == null) {
            return 0;
        }

        return Math.max(0, data.getBreakthroughCooldownEnd() - serverPlayer.level().getGameTime());
    }

    /** 退出、死亡时清理临时状态 */
    public static void clearPlayerState(Player player) {
        if (player == null) {
            return;
        }

        CONDENSE_CACHE.remove(player.getUUID());
        CHALLENGE_CACHE.remove(player.getUUID());

        // 觉醒仪式还在跑就中断，并把台子上那颗石头退回背包（不吞材料）
        if (player instanceof ServerPlayer serverPlayer) {
            cancelAwakenRitual(serverPlayer);
        } else {
            RITUAL_CACHE.remove(player.getUUID());
        }

        BreakthroughChallenge breakthrough = BREAKTHROUGH_CACHE.remove(player.getUUID());
        if (breakthrough != null) {
            breakthrough.cancel();
        }
    }

    // =====================================================================
    // 升阶 / 自动凝练
    // =====================================================================

    /**
     * 尝试晋升大境界：条件满足就开突破考验。
     *
     * @return true 表示考验已经开始（不再"条件满足就直接升阶"）
     */
    public static boolean advanceStage(Player player) {
        if (player == null) {
            return false;
        }

        MageData data = getMageData(player);

        if (data.getStage().isMax()) {
            player.displayClientMessage(Component.literal("已是最高境界（禁咒），无法继续升阶。"), false);
            return false;
        }

        if (!data.canAdvanceStage()) {
            return false;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }

        long remain = breakthroughCooldownRemaining(serverPlayer, data);
        if (remain > 0) {
            player.displayClientMessage(
                    Component.literal("突破冷却中，还需 " + ((remain + 19) / 20) + " 秒。"), true);
            return false;
        }

        if (isInAnyChallenge(serverPlayer)) {
            player.displayClientMessage(Component.literal("正在考验中，先完成手头的这一局。"), true);
            return false;
        }

        // 难度只来自指针速度：境界越高越快（见 BreakthroughConfig.pointerSpeed）
        return startBreakthrough(serverPlayer, BreakthroughChallenge.Kind.ADVANCE_STAGE,
                null, 1);
    }

    /**
     * 初阶及以上：魔能满自动凝练一颗星子（不弹小游戏）。
     *
     * 默认凝练到"面板当前选中的那个系"——觉醒出第二个系之后，
     * 玩家要练哪个系就在面板上切到哪个系，凝练和加点都跟着走。
     */
    public static boolean autoCondenseStar(Player player) {
        if (player == null) {
            return false;
        }

        return autoCondenseStar(player, getMageData(player).getViewElement());
    }

    /** 指定系凝练一颗星子（魔能必须满） */
    public static boolean autoCondenseStar(Player player, MagicElement element) {
        if (player == null) {
            return false;
        }

        MageData data = getMageData(player);
        if (!data.isMagicEnergyFull()) {
            return false;
        }

        if (element == null || !data.hasAwakened(element)) {
            element = data.getPrimaryElement();
        }

        data.addStars(element, 1);
        data.setMagicEnergy(0);
        saveMageData(player, data);

        ElementProgress progress = data.getProgress(element);

        player.displayClientMessage(
                Component.literal("自动凝练：" + element.getFullName()
                        + " 星子 " + progress.getStageStars() + "/" + data.getStarCapacity()
                        + "（总 " + progress.getStars() + "，" + progress.getHighestFormation() + "）"),
                true
        );

        if (data.canAdvanceStage()) {
            player.displayClientMessage(
                    Component.literal("星轨已成，可用 /stm advance 突破下一境界！"),
                    false
            );
        }

        return true;
    }

    // =====================================================================
    // 星图（把星子嵌进星轨 / 星图 / 星座 / 星宫 / 星宿）
    // =====================================================================

    /** 打开（或刷新）当前系的星图界面 */
    public static void openStarMap(ServerPlayer player) {
        if (player == null) {
            return;
        }

        ModNetwork.sendToPlayer(buildStarMap(player), player);
    }

    /** 组装星图数据（节点坐标由客户端按同一份布局算，包里只发数字和文字） */
    public static StarMapPayload buildStarMap(ServerPlayer player) {
        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        MagicElement view = data.getViewElement();
        ElementProgress progress = data.getProgress(view);

        int nodes = StarMapLayout.nodeCount(stage);
        int per = StarMapLayout.starsPerNode(stage);
        int stars = progress.getStageStars();
        int maxLit = per <= 0 ? 0 : Math.min(nodes, stars / per);
        int lit = Math.min(progress.getLitNodes(), maxLit);

        String hint;
        if (stars <= 0) {
            hint = "本境界还没有星子：先凝练（魔能满 100 → 面板点「凝练」）";
        } else if (lit >= nodes) {
            hint = "本境界星图已全部点亮，可以安心冲下一阶了";
        } else if (lit >= maxLit) {
            hint = "星子暂时不够：已点亮 " + lit + " / " + nodes
                    + "，再凝练 " + (per - stars % per) + " 颗就能再点一个";
        } else {
            hint = "点一颗星子把它嵌进去 · 数量多就用「自动填充」";
        }

        return new StarMapPayload(stage.getIndex(), view.getFullName(), stage.getDisplayName(),
                stage.getFormationName(), nodes, per, stars, lit, hint);
    }

    /**
     * 处理星图上的操作：点亮某颗 / 自动填充 N 颗 / 全部填满。
     *
     * 点亮是"顺序推进"：点第 5 颗会把前面没点的都补上，所以不管怎么点，
     * 亮着的永远是连续的一段，画面上不会出现"中间断了一截"的怪画面。
     */
    public static void applyStarMapAction(ServerPlayer player, int action, int value) {
        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        MagicElement view = data.getViewElement();
        ElementProgress progress = data.getProgress(view);

        int nodes = StarMapLayout.nodeCount(stage);
        int per = StarMapLayout.starsPerNode(stage);
        int stars = progress.getStageStars();
        int maxLit = per <= 0 ? 0 : Math.min(nodes, stars / per);
        int lit = Math.min(progress.getLitNodes(), maxLit);

        int target = switch (action) {
            case StarMapActionPayload.ACTION_LIGHT -> Math.min(value + 1, maxLit);
            case StarMapActionPayload.ACTION_FILL -> Math.min(lit + Math.max(1, value), maxLit);
            case StarMapActionPayload.ACTION_FILL_ALL -> maxLit;
            default -> lit;
        };

        if (target <= lit) {
            if (action == StarMapActionPayload.ACTION_LIGHT) {
                player.displayClientMessage(
                        Component.literal("这颗点不了：每颗节点要 " + per + " 颗星子，现在只够点亮 "
                                + maxLit + " / " + nodes + " 颗。"), true);
            }
            openStarMap(player);
            return;
        }

        progress.setLitNodes(target);
        saveMageData(player, data);

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.8F, 1.6F);
        level.sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2D, player.getZ(),
                12, 0.35D, 0.5D, 0.35D, 0.02D);

        if (target >= nodes) {
            player.displayClientMessage(
                    Component.literal(stage.getFormationName() + "已成：" + view.getFullName()
                            + " " + nodes + " / " + nodes + " 颗全部点亮"), false);
        }

        openStarMap(player);
    }

    // =====================================================================
    // 成神之球（禁咒之后的无限成长）
    // =====================================================================

    /** 打开（或刷新）成神之球界面 */
    public static void openGodOrb(ServerPlayer player) {
        if (player == null) {
            return;
        }

        ModNetwork.sendToPlayer(buildGodOrb(player), player);
    }

    public static GodOrbPayload buildGodOrb(ServerPlayer player) {
        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        MagicElement view = data.getViewElement();
        ElementProgress progress = data.getProgress(view);

        int stars = progress.getStageStars();
        int level = data.getGodLevel();
        int perTap = MageData.GOD_STARS_PER_TAP;

        String hint;
        if (!stage.isMax()) {
            hint = "成神之球只在禁咒境界开启（现在是" + stage.getDisplayName() + "）";
        } else if (progress.getUnlockedTiers() < MagicStage.SUB_LEVELS) {
            hint = "先把" + view.getFullName() + "三阶魔法全部解锁，再来献祭星子";
        } else if (data.isGodhoodReady()) {
            hint = "成神条件已达成（100 级），之后还能继续点：等级没有上限";
        } else if (stars < perTap) {
            hint = "星子不够：现在 " + view.getFullName() + " " + stars + " / " + perTap
                    + "，回面板凝练满了再来";
        } else {
            hint = "点一下水晶球：献祭 " + perTap + " 星子（" + view.getFullName()
                    + "），魔力上限永久 +" + MageData.GOD_MANA_PER_LEVEL;
        }

        boolean unlocked = stage.isMax() && progress.getUnlockedTiers() >= MagicStage.SUB_LEVELS;

        return new GodOrbPayload(level, stars, perTap, level * MageData.GOD_MANA_PER_LEVEL,
                view.getFullName(), hint, data.isGodhoodReady(), unlocked);
    }

    /**
     * 点一下水晶球：献祭本境界 100 星子 → 神性等级 +1。
     *
     * 为什么扣的是"本境界星子"：禁咒是本境界的终点，星子扣掉之后可以继续凝练回来
     * （容量按 stageStars 算，扣掉就腾出空间），于是"献祭—凝练—再献祭"能一直循环，
     * 这就是"无限成长"的来源。
     */
    public static void tapGodOrb(ServerPlayer player) {
        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        MagicElement view = data.getViewElement();
        ElementProgress progress = data.getProgress(view);

        if (!stage.isMax()) {
            player.displayClientMessage(
                    Component.literal("成神之球要禁咒境界才能点亮（现在是"
                            + stage.getDisplayName() + "）。"), true);
            openGodOrb(player);
            return;
        }

        if (progress.getUnlockedTiers() < MagicStage.SUB_LEVELS) {
            player.displayClientMessage(
                    Component.literal("先把" + view.getFullName() + "的三阶魔法解锁完，再来献祭星子。"), true);
            openGodOrb(player);
            return;
        }

        int perTap = MageData.GOD_STARS_PER_TAP;
        int stars = progress.getStageStars();

        if (stars < perTap) {
            player.displayClientMessage(
                    Component.literal("星子还差 " + (perTap - stars) + " 颗（现在 "
                            + stars + " / " + perTap + "），先回去凝练。"), true);
            openGodOrb(player);
            return;
        }

        progress.consumeStars(perTap);
        int level = data.addGodLevel();
        data.setMana(data.getMaxMana());   // 每次点亮顺手把魔力补满，能直观感到"变强了"
        saveMageData(player, data);

        ServerLevel level0 = player.serverLevel();

        if (level >= MageData.GOD_LEVEL_FOR_GODHOOD && level == MageData.GOD_LEVEL_FOR_GODHOOD) {
            // 正好点到 100 级：来一发大动静
            level0.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            level0.sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 1.0D, player.getZ(),
                    80, 1.2D, 1.4D, 1.2D, 0.08D);

            Component announcement = Component.literal("【成神】" + player.getGameProfile().getName()
                    + " 的神性已达 100 级，成神条件已满足！");
            for (ServerPlayer online : player.server.getPlayerList().getPlayers()) {
                online.sendSystemMessage(announcement);
            }
        } else {
            level0.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.9F, 1.1F + Math.min(0.8F, level * 0.01F));
            level0.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    player.getX(), player.getY() + 1.2D, player.getZ(),
                    24, 0.5D, 0.7D, 0.5D, 0.03D);

            player.displayClientMessage(Component.literal("神性 +1 → " + level + " 级（魔力上限 +"
                    + (MageData.GOD_MANA_PER_LEVEL * level) + "）"), true);
        }

        openGodOrb(player);
    }

    // =====================================================================
    // 加点与解锁
    // =====================================================================

    /** 把点数投进当前可加的最高阶魔法，返回实际投入点数 */
    public static int addPoints(Player player, MagicElement element, int amount) {
        if (player == null || element == null || amount <= 0) {
            return 0;
        }

        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        ElementProgress progress = data.getProgress(element);

        if (!stage.hasMagicTiers()) {
            player.displayClientMessage(
                    Component.literal("学徒阶段还没有三阶魔法体系，先凝练出第一道星轨（7 星子）。"),
                    false
            );
            return 0;
        }

        int before1 = progress.getSpentPoints(1);
        int before2 = progress.getSpentPoints(2);
        int before3 = progress.getSpentPoints(3);

        int added = progress.addPoints(stage, amount);
        if (added <= 0) {
            player.displayClientMessage(
                    Component.literal("没有可投入的点数：可用 "
                            + progress.getAvailablePoints() + "，当前阶可能已点满。"),
                    false
            );
            return 0;
        }

        data.refreshSubLevel();
        saveMageData(player, data);

        player.displayClientMessage(
                Component.literal("加点 " + added + " 点 → " + element.getFullName() + " "
                        + whichTier(before1, before2, before3, progress)
                        + "，剩余可用点数 " + progress.getAvailablePoints()),
                true
        );

        if (progress.getUnlockedTiers() < MagicStage.SUB_LEVELS
                && progress.isTierFull(stage, progress.getUnlockedTiers())) {
            player.displayClientMessage(
                    Component.literal(tierName(progress.getUnlockedTiers())
                            + "魔法已点满，用「解锁" + tierName(progress.getUnlockedTiers() + 1)
                            + "魔法」按钮（或 /stm unlock " + element.getFullName() + "）解锁下一阶！"),
                    false
            );
        }

        return added;
    }

    private static String whichTier(int before1, int before2, int before3, ElementProgress progress) {
        if (progress.getSpentPoints(3) != before3) {
            return "三阶魔法";
        }
        if (progress.getSpentPoints(2) != before2) {
            return "二阶魔法";
        }
        if (progress.getSpentPoints(1) != before1) {
            return "一阶魔法";
        }
        return "魔法";
    }

    /** 解锁下一个魔法阶 */
    public static boolean tryUnlockNextTier(Player player, MagicElement element) {
        if (player == null || element == null) {
            return false;
        }

        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        ElementProgress progress = data.getProgress(element);

        if (!stage.hasMagicTiers()) {
            player.displayClientMessage(Component.literal("学徒阶段没有魔法阶可解锁。"), false);
            return false;
        }

        int nextTier = progress.getUnlockedTiers() + 1;
        if (nextTier > MagicStage.SUB_LEVELS) {
            player.displayClientMessage(
                    Component.literal(element.getFullName() + " 三阶魔法已解锁，去加点把它点满吧。"),
                    false
            );
            return false;
        }

        int prevTier = nextTier - 1;
        if (!progress.isTierFull(stage, prevTier)) {
            player.displayClientMessage(
                    Component.literal("解锁" + tierName(nextTier) + "魔法失败："
                            + tierName(prevTier) + "魔法还没点满（"
                            + progress.getSpentPoints(prevTier) + "/"
                            + stage.getTierPointRequirement(prevTier) + "）。"),
                    false
            );
            return false;
        }

        int requiredStars = stage.getTierUnlockStarRequirement(nextTier);
        if (progress.getStageStars() < requiredStars) {
            player.displayClientMessage(
                    Component.literal("解锁" + tierName(nextTier) + "魔法失败：本境界星子 "
                            + progress.getStageStars() + "/" + requiredStars + " 不足。"),
                    false
            );
            return false;
        }

        // 条件齐了：开突破考验（温度计），成功才真正解锁；失败进冷却
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }

        long remain = breakthroughCooldownRemaining(serverPlayer, data);
        if (remain > 0) {
            player.displayClientMessage(
                    Component.literal("突破冷却中，还需 " + ((remain + 19) / 20) + " 秒。"), true);
            return false;
        }

        if (isInAnyChallenge(serverPlayer)) {
            player.displayClientMessage(Component.literal("正在考验中，先完成手头的这一局。"), true);
            return false;
        }

        // 阶数越高指针越快（绿框宽度对所有阶别都一样）
        return startBreakthrough(serverPlayer, BreakthroughChallenge.Kind.UNLOCK_TIER,
                element, nextTier);
    }

    // =====================================================================
    // 觉醒
    // =====================================================================

    public static boolean awakenElement(Player player, MagicElement element) {
        if (player == null || element == null) {
            return false;
        }

        MageData data = getMageData(player);
        if (!data.awaken(element)) {
            return false;
        }

        saveMageData(player, data);

        player.displayClientMessage(
                Component.literal("觉醒成功：" + element.getFullName()
                        + "（" + element.getCategory().getDisplayName() + "）"),
                false
        );

        return true;
    }

    // ------------------------------------------------------------------
    // 觉醒台（M2）：按概率表现摇一个系
    // ------------------------------------------------------------------

    /** 这个玩家现在还能不能觉醒（名额没满） */
    public static boolean canAwakenAtAltar(Player player) {
        if (player == null) {
            return false;
        }

        MageData data = getMageData(player);
        return data.getAwakenRemaining(data.getStage()) > 0;
    }

    /**
     * 剔除已拥有的系之后，还有没有可觉醒的系。
     * 觉醒台扣材料之前要先问这个，避免"扣了材料才发现池子是空的"。
     */
    public static boolean hasAwakenCandidates(Player player) {
        if (player == null) {
            return false;
        }

        MageData data = getMageData(player);
        return !AwakeningTable.plan(
                data.getStage().getIndex(), null, data.getAwakenedElements()).isEmpty();
    }

    /**
     * 开始觉醒仪式：把"要觉醒哪一个系"在这一刻就摇定，然后放 10 秒光效。
     *
     * 顺序仍然严格按"检查 → 剔除 → 重新分配 → 抽选"走：
     * 1. 先取玩家已拥有的系（主修系 + 已觉醒的系）；
     * 2. 把这些系、本境界未开放的大类、恶魔系都从池子里剔除；
     * 3. 剩下的系按权重重新归一化，概率合计重新变回 100%；
     * 4. 再按这份重新分配后的概率摇一个系。
     *
     * 摇出来的结果先存在仪式对象里，等仪式正常走完 200 tick 才写进玩家数据，
     * 中途被打断（走开 / 死亡 / 下线）就当没觉醒，觉醒石退还。
     *
     * @param pos      觉醒台坐标（粒子围着它转）
     * @param consumed 从台子上取下来的那颗觉醒石（普通觉醒石 / 某一系的某一档）
     * @return 仪式是否成功开始
     */
    public static boolean startAwakenRitual(ServerPlayer player, BlockPos pos, ItemStack consumed) {
        if (player == null || consumed == null || consumed.isEmpty()) {
            return false;
        }

        if (isAwakenRitualRunning(player)) {
            player.displayClientMessage(
                    Component.literal("觉醒仪式已经开始了，等它走完（10 秒）。"), true);
            return false;
        }

        MageData data = getMageData(player);
        MagicStage stage = data.getStage();

        // 名额先查，别白扣石头
        if (data.getAwakenRemaining(stage) <= 0) {
            player.displayClientMessage(
                    Component.literal("本境界的觉醒名额已经用完了，升阶后再来。"), true);
            return false;
        }

        // 普通觉醒石 → spec 为 null（只有"开启仪式"的作用），某系的石头 → 只加自己那一系
        MagicStoneSpec stone = ModItems.stoneSpecOf(consumed);

        Set<MagicElement> owned = data.getAwakenedElements();
        AwakeningTable.Plan plan = AwakeningTable.plan(stage.getIndex(), stone, owned);

        if (plan.isEmpty()) {
            player.displayClientMessage(
                    Component.literal("剔除已拥有的系之后，这个境界已经没有可以觉醒的系了。"), true);
            return false;
        }

        MagicElement rolled = AwakeningTable.roll(plan, () -> player.getRandom().nextDouble());
        if (rolled == null) {
            player.displayClientMessage(
                    Component.literal("这个境界已经没有可以觉醒的系了。"), true);
            return false;
        }

        // 概率要在"还没把它加进已觉醒列表"之前取，否则算出来是 0
        double chance = plan.chanceOf(rolled);

        RITUAL_CACHE.put(player.getUUID(),
                new AwakeningRitual(pos, stage.getIndex(), rolled, chance, consumed));

        player.displayClientMessage(
                Component.literal("觉醒仪式开始：光效持续 10 秒，别走远。"), true);

        return true;
    }

    public static AwakeningRitual getAwakenRitual(Player player) {
        return player == null ? null : RITUAL_CACHE.get(player.getUUID());
    }

    public static boolean isAwakenRitualRunning(Player player) {
        return getAwakenRitual(player) != null;
    }

    /** 每个 tick 推进觉醒仪式（在 ModEvents 的 PlayerTick 里调） */
    public static void tickAwakenRitual(ServerPlayer player) {
        AwakeningRitual ritual = RITUAL_CACHE.get(player.getUUID());
        if (ritual == null) {
            return;
        }

        AwakeningRitual.Outcome outcome = ritual.tick(player);

        if (outcome == AwakeningRitual.Outcome.RUNNING) {
            return;
        }

        RITUAL_CACHE.remove(player.getUUID());

        if (outcome == AwakeningRitual.Outcome.SUCCESS) {
            finishAwakenRitual(player, ritual);
            return;
        }

        // 中断：石头原样退回，不给结果
        giveOrDrop(player, ritual.getConsumed());
        player.displayClientMessage(
                Component.literal("觉醒仪式中断（离台子太远或状态变化），觉醒石已退还。"), false);
    }

    /** 死亡 / 下线时强制中断（石头退回背包，退不进去就掉在脚下） */
    public static void cancelAwakenRitual(ServerPlayer player) {
        if (player == null) {
            return;
        }

        AwakeningRitual ritual = RITUAL_CACHE.remove(player.getUUID());
        if (ritual != null) {
            giveOrDrop(player, ritual.getConsumed());
        }
    }

    /** 仪式走完：真正把"摇定的那一系"写进玩家数据，并给成功表现 */
    private static void finishAwakenRitual(ServerPlayer player, AwakeningRitual ritual) {
        MageData data = getMageData(player);
        MagicElement element = ritual.getElement();

        // 10 秒里状态可能变了（比如被 OP 改境界、名额被别处用掉）
        if (!data.canAwaken(element)) {
            giveOrDrop(player, ritual.getConsumed());
            player.displayClientMessage(
                    Component.literal("觉醒仪式无效：名额或状态已变化，觉醒石已退还。"), false);
            return;
        }

        data.awaken(element);
        saveMageData(player, data);

        MagicStage stage = data.getStage();
        String extra = stage == MagicStage.APPRENTICE
                ? "  学徒期还放不出魔法，攒满星轨进初阶后就能用一阶魔法了。"
                : "";

        player.displayClientMessage(
                Component.literal("觉醒成功：" + element.getFullName()
                        + "（" + element.getCategory().getDisplayName() + "）"
                        + "  本次命中概率约 " + String.format("%.1f", ritual.getChance() * 100.0D) + "%"
                        + "  本境界剩余名额 " + data.getAwakenRemaining(stage)
                        + extra),
                false
        );

        // 成功表现：挑战完成音 + 元素色光柱（仪式最后已经喷过一圈，这里补一记"落地"感）
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.0D, player.getZ(),
                40, 0.5D, 0.8D, 0.5D, 0.05D);
    }

    /** 把物品塞进背包，塞不进就丢在脚下（不吞东西） */
    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }

        ItemStack copy = stack.copy();
        if (!player.getInventory().add(copy)) {
            player.drop(copy, false);
        }
    }

    /** 把 plan 里因"已拥有"被剔除的系拼成一句话（"火系、冰系"），没有就返回空串 */
    public static String describeExcluded(AwakeningTable.Plan plan) {
        if (plan == null || plan.getExcluded().isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (MagicElement element : plan.getExcluded()) {
            if (!first) {
                sb.append("、");
            }
            sb.append(element.getFullName());
            first = false;
        }

        return sb.toString();
    }

    /**
     * 觉醒台的一行状态提示（右键时用 actionbar 显示，替代以前刷一屏的概率表）。
     *
     * 形如：`觉醒台：初阶 · 台上有 灵品火系觉醒石 · 可觉醒 6 个系 · 名额 1/1`
     *
     * @param stoneStack 台子上放着的那颗觉醒石（空 = 还没放）
     */
    public static String describeAltar(Player player, ItemStack stoneStack) {
        if (player == null) {
            return "觉醒台";
        }

        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        Set<MagicElement> owned = data.getAwakenedElements();

        MagicStoneSpec stone = ModItems.stoneSpecOf(stoneStack);
        AwakeningTable.Plan plan = AwakeningTable.plan(stage.getIndex(), stone, owned);

        int remaining = data.getAwakenRemaining(stage);
        String slots = "名额 " + remaining + "/" + data.getAwakenSlotsPerStage();

        String stoneText;
        if (stoneStack == null || stoneStack.isEmpty()) {
            stoneText = "台上空着（放一颗觉醒石再右键开始仪式）";
        } else if (stone != null) {
            stoneText = "台上有 " + stone.fullName();
        } else {
            stoneText = "台上有 普通觉醒石";
        }

        if (remaining <= 0) {
            return "觉醒台：" + stage.getDisplayName() + " · " + stoneText
                    + " · " + slots + "（已用完，升阶后再来）";
        }

        if (plan.isEmpty()) {
            return "觉醒台：" + stage.getDisplayName() + " · " + stoneText
                    + " · " + slots + "（没有可觉醒的系）";
        }

        return "觉醒台：" + stage.getDisplayName()
                + " · " + stoneText
                + " · 可觉醒 " + plan.getSortedByChance().size() + " 个系"
                + " · " + slots;
    }

    /**
     * 觉醒概率预览（不花材料）：这就是以后觉醒台界面要显示的内容。
     *
     * 顺序和真正觉醒完全一致：先列出"已拥有 → 自动剔除"的系，
     * 再显示"剔除后重新分配"的候选和概率（合计 100%）。
     *
     * @param stone 假设用的哪颗觉醒石（null = 不放；只影响它自己那个系）
     */
    public static List<Component> awakenPreviewLines(Player player, MagicStoneSpec stone) {
        List<Component> lines = new ArrayList<>();
        if (player == null) {
            return lines;
        }

        MageData data = getMageData(player);
        MagicStage stage = data.getStage();
        Set<MagicElement> owned = data.getAwakenedElements();

        lines.add(Component.literal("【觉醒台】" + stage.getDisplayName()
                + " · 本境界剩余名额 " + data.getAwakenRemaining(stage)
                + (stone == null
                        ? " · 未放魔法石"
                        : " · " + stone.fullName() + "（" + stone.bonusText() + "）")));

        // 第一步：玩家现在拥有什么（主修系 + 已觉醒的系）
        StringBuilder ownedText = new StringBuilder("已拥有（自动剔除）：");
        if (owned.isEmpty()) {
            ownedText.append("无");
        } else {
            boolean first = true;
            for (MagicElement element : MagicElement.values()) {
                if (!owned.contains(element)) {
                    continue;
                }
                if (!first) {
                    ownedText.append("、");
                }
                ownedText.append(element.getFullName());
                first = false;
            }
        }
        lines.add(Component.literal(ownedText.toString()));

        // 第二步 + 第三步：剔除之后重新分配
        AwakeningTable.Plan plan = AwakeningTable.plan(stage.getIndex(), stone, owned);
        if (plan.isEmpty()) {
            lines.add(Component.literal("剔除后没有可觉醒的系了，等升阶开放更多大类。"));
            return lines;
        }

        List<MagicElement> sorted = plan.getSortedByChance();
        StringBuilder chunk = new StringBuilder("重新分配后概率（合计 100%）：");
        int inLine = 0;

        for (MagicElement element : sorted) {
            chunk.append(String.format("%s %.1f%%  ",
                    element.getFullName(), plan.chanceOf(element) * 100.0D));
            inLine++;

            if (inLine == 3) {
                lines.add(Component.literal(chunk.toString()));
                chunk.setLength(0);
                chunk.append("                    ");
                inLine = 0;
            }
        }

        if (inLine != 0) {
            lines.add(Component.literal(chunk.toString()));
        }

        return lines;
    }

    // =====================================================================
    // 状态文本
    // =====================================================================

    public static List<Component> buildStatusLines(MageData data) {
        List<Component> lines = new ArrayList<>();

        MagicStage stage = data.getStage();
        MagicElement primary = data.getPrimaryElement();
        ElementProgress progress = data.getProgress(primary);

        lines.add(Component.literal("=== 法师状态 ==="));

        // 学徒只有 1 个阶段（只有星轨），初阶及以上才有 3 个小境界
        String subLevelText = stage.getSubLevelCount() > 1
                ? "（小境界 " + data.getSubLevel() + "/" + stage.getSubLevelCount() + "）"
                : "（学徒只有一段，攒满星轨即升阶）";

        lines.add(Component.literal("修为：" + stage.getDisplayName()
                + subLevelText
                + "  精神世界：" + stage.getSpiritWorld()));

        lines.add(Component.literal("最高系（判阶依据）：" + primary.getFullName()
                + "  本境界星子 " + progress.getStageStars() + "/" + stage.getStarCapacity()
                + "  " + buildBar(progress.getStageStars(), stage.getStarCapacity())));

        lines.add(Component.literal("形态：" + progress.getHighestFormation()
                + "（星轨 " + progress.getStarTracks()
                + " / 星图 " + progress.getStarMaps()
                + " / 星座 " + progress.getConstellations()
                + " / 星宫 " + progress.getStarPalaces() + "）"));

        if (stage.hasMagicTiers()) {
            lines.add(Component.literal("魔法：" + buildTierText(progress, stage)));
            lines.add(Component.literal("可用点数：" + progress.getAvailablePoints()
                    + "（每凝练一颗星子得 1 点）"));
        } else {
            lines.add(Component.literal("下一门槛：本境界星子满 " + stage.getStarCapacity()
                    + " 星轨成形 → /stm advance 晋升初阶"));
        }

        lines.add(Component.literal("魔力：" + data.getMana() + "/" + data.getMaxMana()
                + "  魔能：" + data.getMagicEnergy() + "/" + data.getMaxMagicEnergy()));

        StringBuilder awaken = new StringBuilder("已觉醒：");
        boolean first = true;
        for (MagicElement element : data.getAwakenedElements()) {
            if (!first) {
                awaken.append("、");
            }
            awaken.append(element.getFullName());
            first = false;
        }
        awaken.append("（本境界剩余名额 ").append(data.getAwakenRemaining(stage)).append("）");
        lines.add(Component.literal(awaken.toString()));

        if (data.canAdvanceStage()) {
            lines.add(Component.literal(">> 条件已满足，可用 /stm advance 升阶（要先过突破考验）"));
        }

        return lines;
    }

    /** 带玩家版本：额外显示突破冷却剩余时间 */
    public static List<Component> buildStatusLines(MageData data, Player player) {
        List<Component> lines = buildStatusLines(data);

        long remain = breakthroughCooldownRemaining(player, data);
        if (remain > 0) {
            lines.add(Component.literal("突破冷却中：还需 " + ((remain + 19) / 20) + " 秒"));
        }

        return lines;
    }

    private static String buildTierText(ElementProgress progress, MagicStage stage) {
        StringBuilder text = new StringBuilder();

        for (int tier = 1; tier <= MagicStage.SUB_LEVELS; tier++) {
            if (tier > 1) {
                text.append("  |  ");
            }

            text.append(tierName(tier)).append(' ');

            if (!progress.isTierUnlocked(tier)) {
                text.append("未解锁");
                continue;
            }

            text.append(progress.getSpentPoints(tier))
                    .append('/')
                    .append(stage.getTierPointRequirement(tier));

            if (progress.isTierFull(stage, tier)) {
                text.append(" ✔");
            }
        }

        return text.toString();
    }

    private static String buildBar(int current, int max) {
        int filled = max <= 0 ? 0 : (int) Math.round((double) current * 20 / max);
        filled = Math.max(0, Math.min(20, filled));

        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < 20; i++) {
            bar.append(i < filled ? '■' : '□');
        }
        bar.append(']');
        return bar.toString();
    }

    public static String tierName(int tier) {
        return switch (tier) {
            case 1 -> "一阶";
            case 2 -> "二阶";
            default -> "三阶";
        };
    }
}
