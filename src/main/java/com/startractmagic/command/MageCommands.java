package com.startractmagic.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.startractmagic.MageData;
import com.startractmagic.MageManager;
import com.startractmagic.MagePanel;
import com.startractmagic.ModItems;
import com.startractmagic.core.ElementProgress;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import com.startractmagic.core.MagicStoneSpec;
import com.startractmagic.core.MagicStoneTier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 法师指令（Forge 版，注册在 RegisterCommandsEvent 里）。
 *
 * /stm status                 查看修为、星子、三阶魔法加点
 * /stm advance                满足条件时升阶
 * /stm point <系> <数量>      加点
 * /stm select <系>            切换面板当前操作的系（只能切到已觉醒的系）
 * /stm unlock <系>            解锁下一阶魔法
 * /stm star <系> <数量>       OP 加星子
 * /stm awaken <系>            OP 觉醒
 * /stm stone <系> <档> [数量]  OP 给对应系、对应品阶的觉醒石（如 fire spirit 3）
 * /stm stone common [数量]      OP 给普通觉醒石（不带系加成）
 * /stm stage <境界>           OP 直接设修为（如 /stm stage 中阶）
 * /stm trial <apprentice|novice|intermediate>  OP 一键摆到"马上能测突破考验"的状态
 * /stm panel                  打开法师面板（按钮操作，不用记指令）
 * /stm chance [系] [档]       查觉醒概率（不花材料），如 /stm chance lightning heaven
 * /stm breakthrough            自动判断现在该解锁下一阶还是升大境界，直接开考验
 * /stm reset                  OP 重置
 */
public final class MageCommands {

    private MageCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("stm")
                        .then(Commands.literal("status")
                                .executes(context -> status(context.getSource())))
                        .then(Commands.literal("advance")
                                .executes(context -> advance(context.getSource())))
                        .then(Commands.literal("point")
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 5000))
                                                .executes(context -> addPoint(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "element"),
                                                        IntegerArgumentType.getInteger(context, "count")
                                                )))))
                        .then(Commands.literal("select")
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .executes(context -> select(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "element")
                                        ))))
                        .then(Commands.literal("unlock")
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .executes(context -> unlock(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "element")
                                        ))))
                        .then(Commands.literal("trial")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("mode", StringArgumentType.word())
                                        .executes(context -> trial(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "mode")
                                        ))))
                        .then(Commands.literal("star")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 20000))
                                                .executes(context -> addStar(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "element"),
                                                        IntegerArgumentType.getInteger(context, "count")
                                                )))))
                        .then(Commands.literal("awaken")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .executes(context -> awaken(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "element")
                                        ))))
                        .then(Commands.literal("stone")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("common")
                                        .executes(context -> giveCommonStone(context.getSource(), 1))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                .executes(context -> giveCommonStone(
                                                        context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "count")
                                                ))))
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .then(Commands.argument("tier", StringArgumentType.word())
                                                .executes(context -> giveStone(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "element"),
                                                        StringArgumentType.getString(context, "tier"),
                                                        1
                                                ))
                                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                        .executes(context -> giveStone(
                                                                context.getSource(),
                                                                StringArgumentType.getString(context, "element"),
                                                                StringArgumentType.getString(context, "tier"),
                                                                IntegerArgumentType.getInteger(context, "count")
                                                        ))))))
                        .then(Commands.literal("stage")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("stage", StringArgumentType.word())
                                        .executes(context -> setStage(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "stage")
                                        ))))
                        .then(Commands.literal("panel")
                                .executes(context -> panel(context.getSource())))
                        .then(Commands.literal("map")
                                .executes(context -> starMap(context.getSource())))
                        .then(Commands.literal("god")
                                .executes(context -> godOrb(context.getSource()))
                                .then(Commands.argument("level", IntegerArgumentType.integer(0))
                                        .requires(source -> source.hasPermission(2))
                                        .executes(context -> setGodLevel(
                                                context.getSource(),
                                                IntegerArgumentType.getInteger(context, "level")))))
                        .then(Commands.literal("chance")
                                .executes(context -> chance(context.getSource(), null, null))
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .then(Commands.argument("tier", StringArgumentType.word())
                                                .executes(context -> chance(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "element"),
                                                        StringArgumentType.getString(context, "tier")
                                                )))))
                        .then(Commands.literal("breakthrough")
                                .executes(context -> breakthrough(context.getSource())))
                        .then(Commands.literal("reset")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> reset(context.getSource())))
        );
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        MageData data = MageManager.getMageData(player);

        for (Component line : MageManager.buildStatusLines(data, player)) {
            source.sendSuccess(() -> line, false);
        }

        return 1;
    }

    private static int advance(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        if (MageManager.advanceStage(player)) {
            return 1;
        }

        MageData data = MageManager.getMageData(player);
        MagicStage stage = data.getStage();

        if (stage.isMax()) {
            source.sendSuccess(() -> Component.literal("已是最高境界（禁咒），无法继续升阶。"), false);
            return 0;
        }

        ElementProgress progress = data.getProgress(data.getPrimaryElement());
        boolean starsReady = data.getStageProgressStars() >= stage.getStarCapacity();

        source.sendSuccess(() -> Component.literal("升阶条件不足："), false);
        source.sendSuccess(() -> Component.literal(" · 本境界星子 "
                + data.getStageProgressStars() + "/" + stage.getStarCapacity()
                + (starsReady ? " ✔" : "")), false);

        if (stage.hasMagicTiers()) {
            boolean tier3Unlocked = progress.getUnlockedTiers() >= 3;
            source.sendSuccess(() -> Component.literal(" · 三阶魔法 "
                    + (tier3Unlocked
                    ? progress.getSpentPoints(3) + "/" + stage.getTierPointRequirement(3)
                    : "未解锁")
                    + (progress.isTierFull(stage, 3) ? " ✔" : "")), false);
        }

        return 0;
    }

    /**
     * /stm select &lt;系&gt; —— 切换"面板当前操作/查看的系"（只能切到已觉醒的系）。
     *
     * 面板上也能用 &lt; &gt; 按钮或左右方向键切，这个指令是给脚本和调试用的备用入口。
     */
    private static int select(CommandSourceStack source, String elementName)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicElement element = MagicElement.byName(elementName);
        if (element == null) {
            source.sendSuccess(() -> Component.literal("未知的魔法系：" + elementName), false);
            return 0;
        }

        MageData data = MageManager.getMageData(player);
        if (!data.setViewElement(element)) {
            source.sendSuccess(() -> Component.literal("还没觉醒" + element.getFullName()
                    + "，先用觉醒台觉醒它再切过去。"), false);
            return 0;
        }

        MageManager.saveMageData(player, data);
        source.sendSuccess(() -> Component.literal("当前操作的系已切到：" + element.getFullName()), false);
        return 1;
    }

    private static int addPoint(CommandSourceStack source, String elementName, int count)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicElement element = MagicElement.byName(elementName);
        if (element == null) {
            source.sendSuccess(() -> Component.literal("未知的魔法系：" + elementName), false);
            return 0;
        }

        return MageManager.addPoints(player, element, count) > 0 ? 1 : 0;
    }

    private static int unlock(CommandSourceStack source, String elementName) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicElement element = MagicElement.byName(elementName);
        if (element == null) {
            source.sendSuccess(() -> Component.literal("未知的魔法系：" + elementName), false);
            return 0;
        }

        return MageManager.tryUnlockNextTier(player, element) ? 1 : 0;
    }

    /**
     * 一键把角色摆到"马上能测突破考验"的状态（OP 用，方便反复调试）。
     *
     * apprentice —— 学徒火系，星子 7/7，输入 /stm advance 直接开考验（1 档）
     * novice     —— 初阶火系，一阶点满 + 星子 4/7，输入 /stm unlock fire 直接开二阶考验（2 档）
     */
    private static int trial(CommandSourceStack source, String mode) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        // 先重置成学徒火系，避免旧进度干扰
        MageManager.saveMageData(player, new MageData());
        MageData data = MageManager.getMageData(player);

        switch (mode) {
            case "apprentice" -> {
                data.addStars(MagicElement.FIRE, MagicStage.APPRENTICE.getStarCapacity());
                MageManager.saveMageData(player, data);

                source.sendSuccess(() -> Component.literal(
                        "已就绪：学徒 · 火系 · 星子 7/7（星轨已成）。输入 /stm advance 即可开突破考验。"), false);
            }

            case "novice" -> {
                data.setStage(MagicStage.JUNIOR);
                data.addStars(MagicElement.FIRE, 4);
                MageManager.saveMageData(player, data);

                // 一阶魔法的点数要求就 2 点，点满它
                MageManager.addPoints(player, MagicElement.FIRE, 2);

                source.sendSuccess(() -> Component.literal(
                        "已就绪：初阶 · 火系 · 一阶点满 + 星子 4/7。输入 /stm unlock fire 即可开二阶突破考验。"), false);
            }

            // 初阶 → 中阶：星子 7/7 + 三阶点满（2+2+3=7），面板上"突破到中阶"直接亮
            case "intermediate", "mid" -> {
                data.setStage(MagicStage.JUNIOR);
                data.addStars(MagicElement.FIRE, MagicStage.JUNIOR.getStarCapacity());

                ElementProgress progress = data.getProgress(MagicElement.FIRE);
                progress.setUnlockedTiers(MagicStage.SUB_LEVELS);

                // 把 2+2+3 一路点满（addPoints 每次只填当前那一阶，所以要循环）
                while (progress.addPoints(MagicStage.JUNIOR, 99) > 0) {
                    // 一直点到没得点
                }

                data.refreshSubLevel();
                MageManager.saveMageData(player, data);

                source.sendSuccess(() -> Component.literal(
                        "已就绪：初阶 · 火系 · 星子 7/7 · 三阶魔法全点满（小境界 3/3）。"
                                + "按 K 打开法师面板点「突破到中阶」，或输入 /stm breakthrough。"), false);
            }

            default -> {
                source.sendSuccess(() -> Component.literal(
                        "未知测试档位：" + mode
                                + "（可用：apprentice / novice / intermediate）"), false);
                return 0;
            }
        }

        return 1;
    }

    private static int addStar(CommandSourceStack source, String elementName, int count)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicElement element = MagicElement.byName(elementName);
        if (element == null) {
            source.sendSuccess(() -> Component.literal("未知的魔法系：" + elementName), false);
            return 0;
        }

        MageData data = MageManager.getMageData(player);
        data.addStars(element, count);

        ElementProgress progress = data.getProgress(element);

        // 本境界星子最多到容量为止（多给的部分沉进历史星子，不参与本境界计算）
        progress.clampStageStars(data.getStage());
        MageManager.saveMageData(player, data);

        source.sendSuccess(() -> Component.literal(element.getFullName() + " 星子 +" + count
                + "，本境界 " + progress.getStageStars() + "/" + data.getStarCapacity()
                + "（已按容量夹取），总 " + progress.getStars()
                + "，形态 " + data.getStage().getFormationName()), false);

        return 1;
    }

    private static int awaken(CommandSourceStack source, String elementName) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicElement element = MagicElement.byName(elementName);
        if (element == null) {
            source.sendSuccess(() -> Component.literal("未知的魔法系：" + elementName), false);
            return 0;
        }

        MageData data = MageManager.getMageData(player);

        if (data.hasAwakened(element)) {
            source.sendSuccess(() -> Component.literal("已经觉醒过 " + element.getFullName() + " 了。"), false);
            return 0;
        }

        if (element == MagicElement.DEMON) {
            source.sendSuccess(() -> Component.literal("恶魔系暂未开放。"), false);
            return 0;
        }

        if (!MageManager.awakenElement(player, element)) {
            source.sendSuccess(() -> Component.literal("本境界觉醒名额已用完（"
                    + data.getAwakenUsed(data.getStage()) + "/"
                    + data.getAwakenSlotsPerStage() + "），升阶后再来。"), false);
            return 0;
        }

        return 1;
    }

    /**
     * /stm panel —— 打开法师面板（按钮操作，不用记指令）。
     *
     * 和按 K 键等效：服务端算好数据后把界面推给客户端。
     */
    private static int panel(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        if (MageManager.isInAnyChallenge(player)) {
            source.sendSuccess(() -> Component.literal("考验进行中，先完成手头这一局再开面板。"), false);
            return 0;
        }

        MagePanel.open(player);
        return 1;
    }

    /**
     * /stm map —— 直接打开星图（点亮星子），和面板里的「星轨/星图」按钮等效。
     */
    private static int starMap(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        if (MageManager.isInAnyChallenge(player)) {
            source.sendSuccess(() -> Component.literal("考验进行中，先完成手头这一局再开星图。"), false);
            return 0;
        }

        MageManager.openStarMap(player);
        return 1;
    }

    /**
     * /stm god —— 打开成神之球（禁咒之后的水晶球界面）。
     */
    private static int godOrb(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        if (MageManager.isInAnyChallenge(player)) {
            source.sendSuccess(() -> Component.literal("考验进行中，先完成手头这一局再开成神之球。"), false);
            return 0;
        }

        MageManager.openGodOrb(player);
        return 1;
    }

    /**
     * /stm god <等级> —— OP：直接设神性等级（测 100 级成神条件用，例 /stm god 100）。
     */
    private static int setGodLevel(CommandSourceStack source, int level) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        MageData data = MageManager.getMageData(player);
        data.setGodLevel(level);
        MageManager.saveMageData(player, data);

        source.sendSuccess(() -> Component.literal("神性等级已设为 " + level + " 级"
                + (data.isGodhoodReady() ? "（已满足成神条件）" : "")), false);

        MageManager.openGodOrb(player);
        return 1;
    }

    /**
     * /stm breakthrough —— 一条指令走到"能突破的那一步"。
     *
     * 逻辑：能升大境界就升大境界，否则尝试解锁下一阶魔法；
     * 两者都不满足时，由被调用的方法自己打印缺什么。
     */
    private static int breakthrough(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        MageData data = MageManager.getMageData(player);

        if (data.getStage().isMax()) {
            source.sendSuccess(() -> Component.literal("已是最高境界（禁咒），无法继续突破。"), false);
            return 0;
        }

        if (data.canAdvanceStage()) {
            return MageManager.advanceStage(player) ? 1 : 0;
        }

        if (!data.getStage().hasMagicTiers()) {
            source.sendSuccess(() -> Component.literal("学徒期只能先凝练星子（"
                    + data.getStageProgressStars() + "/" + data.getStage().getStarCapacity()
                    + "）：/stm panel 里点「点亮星子」。"), false);
            return 0;
        }

        return MageManager.tryUnlockNextTier(player, data.getPrimaryElement()) ? 1 : 0;
    }

    /**
     * /stm chance [&lt;系&gt; &lt;档&gt;] —— 查觉醒概率（不花材料、不消耗名额）。
     *
     * 不带参数 = 就当台子上什么都没放；
     * 带参数 = 模拟"台子上放这颗觉醒石"时的概率，例：/stm chance lightning heaven
     */
    private static int chance(CommandSourceStack source,
                              String elementName,
                              String tierName) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicStoneSpec stone = null;

        if (elementName != null) {
            MagicElement element = MagicElement.byName(elementName);
            if (element == null || element == MagicElement.DEMON) {
                source.sendSuccess(() -> Component.literal("未知或不可用的系：" + elementName), false);
                return 0;
            }

            MagicStoneTier tier = MagicStoneTier.byName(tierName);
            if (tier == null) {
                source.sendSuccess(() -> Component.literal("未知品阶：" + tierName
                        + "（可用：mortal / spirit / mixed / heaven）"), false);
                return 0;
            }

            stone = new MagicStoneSpec(element, tier);
        }

        for (Component line : MageManager.awakenPreviewLines(player, stone)) {
            source.sendSuccess(() -> line, false);
        }

        return 1;
    }

    private static int setStage(CommandSourceStack source, String stageName) throws CommandSyntaxException {        ServerPlayer player = source.getPlayerOrException();

        MagicStage target = MagicStage.byName(stageName);
        if (target == null) {
            source.sendSuccess(() -> Component.literal("未知境界：" + stageName
                    + "（可用：学徒 / 初阶 / 中阶 / 高阶 / 超阶 / 禁咒）"), false);
            return 0;
        }

        MageData data = MageManager.getMageData(player);
        data.setStage(target);
        MageManager.saveMageData(player, data);

        source.sendSuccess(() -> Component.literal("修为已设置为：" + target.getDisplayName()
                + "，精神世界 " + target.getSpiritWorld()
                + "，本境界需 " + target.getStarCapacity() + " 星子"), false);

        return 1;
    }

    /**
     * /stm stone &lt;系&gt; &lt;档&gt; [数量]
     *
     * 觉醒石有 76 种，手写 give 指令太容易打错，这里给个按"系 + 品阶"取石的入口。
     * 例：/stm stone fire spirit 3 → 3 个火系觉醒石·灵种
     */
    private static int giveStone(CommandSourceStack source,
                                 String elementName,
                                 String tierName,
                                 int count) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MagicElement element = MagicElement.byName(elementName);
        if (element == null || element == MagicElement.DEMON) {
            source.sendSuccess(() -> Component.literal("未知或不可用的系：" + elementName
                    + "（恶魔系不开放；可用：火 / 雷 / 冰 / 风 / 土 / 水 / 光 / 治愈 / 心灵 / 植物 / 祝福 /"
                    + " 暗影 / 诅咒 / 亡灵 / 毒 / 召唤 / 空间 / 音 / 混沌）"), false);
            return 0;
        }

        MagicStoneTier tier = MagicStoneTier.byName(tierName);
        if (tier == null) {
            source.sendSuccess(() -> Component.literal("未知品阶：" + tierName
                    + "（可用：mortal / spirit / mixed / heaven）"), false);
            return 0;
        }

        MagicStoneSpec spec = new MagicStoneSpec(element, tier);
        Item stone = ModItems.stoneItem(spec);
        if (stone == null) {
            source.sendSuccess(() -> Component.literal("这个组合没有对应的觉醒石：" + spec.itemId()), false);
            return 0;
        }

        ItemStack stack = new ItemStack(stone, count);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }

        source.sendSuccess(() -> Component.literal("已给予 " + count + " × " + spec.fullName()
                + "（" + spec.itemId() + "，" + spec.bonusText() + "）"), false);

        return 1;
    }

    /**
     * /stm stone common [数量] —— 给普通觉醒石（不带任何系加成，只用来开启仪式）。
     */
    private static int giveCommonStone(CommandSourceStack source, int count) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        ItemStack stack = new ItemStack(ModItems.COMMON_STONE.get(), count);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }

        source.sendSuccess(() -> Component.literal("已给予 " + count + " × 普通觉醒石"), false);
        return 1;
    }

    private static int reset(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        MageData fresh = new MageData();
        MageManager.saveMageData(player, fresh);
        MageManager.clearPlayerState(player);

        source.sendSuccess(() -> Component.literal("法师数据已重置为学徒（火系）。"), false);
        return 1;
    }
}
