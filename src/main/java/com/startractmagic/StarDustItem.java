package com.startractmagic;

import com.startractmagic.core.MagicStage;
import com.startractmagic.network.ModNetwork;
import com.startractmagic.network.OpenChallengePayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 星尘碎片。
 *
 * 右键的三种结果：
 * 1. 魔能未满 → 消耗 10 点魔力，凝练 5 秒获得 20 点魔能；
 * 2. 魔能满 + 学徒 → 打开星子点亮小游戏；
 * 3. 魔能满 + 初阶以上 → 自动凝练一颗星子。
 */
public class StarDustItem extends Item {

    /** 一次凝练消耗的魔力 */
    private static final int MANA_COST = 10;
    /** 凝练时长：5 秒 */
    private static final int CONDENSE_TICKS = 100;
    /** 一次凝练得到的魔能总量 */
    private static final int CONDENSE_TOTAL_ENERGY = 20;

    public StarDustItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 客户端只负责播动作，真正的逻辑都在服务端
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }

        MageData data = MageManager.getMageData(serverPlayer);

        // 正在考验 / 正在凝练时不许重复触发
        if (MageManager.isInAnyChallenge(serverPlayer)) {
            serverPlayer.displayClientMessage(Component.literal("正在进行考验，先完成这一局。"), true);
            return InteractionResultHolder.fail(stack);
        }

        if (MageManager.isCondensing(serverPlayer)) {
            serverPlayer.displayClientMessage(Component.literal("正在凝练魔能，请等待完成。"), true);
            return InteractionResultHolder.fail(stack);
        }

        // 魔能已满
        if (data.isMagicEnergyFull()) {

            // 初阶及以上：自动凝练，不弹小游戏
            if (data.getStage() != MagicStage.APPRENTICE) {
                MageManager.autoCondenseStar(serverPlayer);

                if (!serverPlayer.isCreative()) {
                    stack.shrink(1);
                }

                level.playSound(null, player.blockPosition(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.5F);

                return InteractionResultHolder.success(stack);
            }

            // 学徒：星子已满，等升阶
            if (data.getStageProgressStars() >= data.getStarCapacity()) {
                serverPlayer.displayClientMessage(
                        Component.literal("星轨已成！用 /stm advance 突破初阶（衔接考验在 M3 实现）。"),
                        true
                );
                return InteractionResultHolder.fail(stack);
            }

            // 学徒：打开星子点亮小游戏（学徒期每颗星子都要玩一次，共 7 颗）
            MageManager.startStarChallenge(serverPlayer);
            ModNetwork.sendToPlayer(
                    new OpenChallengePayload(data.getStageProgressStars()), serverPlayer);

            serverPlayer.displayClientMessage(
                    Component.literal("星子点亮：进界面后按 W/A/S/D 才开始计时，"
                            + "10 秒内停在绿圈里。（本境界第 "
                            + (data.getStageProgressStars() + 1) + "/" + data.getStarCapacity() + " 颗）"),
                    true
            );

            return InteractionResultHolder.success(stack);
        }

        // 魔能未满：消耗魔力开始凝练
        if (!data.consumeMana(MANA_COST)) {
            serverPlayer.displayClientMessage(
                    Component.literal("魔力不足！凝练需要 " + MANA_COST + " 点魔力，当前 "
                            + data.getMana() + "/" + data.getMaxMana()),
                    true
            );
            return InteractionResultHolder.fail(stack);
        }

        MageManager.startCondensation(serverPlayer, CONDENSE_TICKS, CONDENSE_TOTAL_ENERGY);
        MageManager.saveMageData(serverPlayer, data);

        // 粒子：眼睛前方一小团光点
        if (level instanceof ServerLevel serverLevel) {
            var look = serverPlayer.getLookAngle();
            var eye = serverPlayer.getEyePosition();
            double px = eye.x + look.x * 1.5D;
            double py = eye.y + look.y * 1.5D;
            double pz = eye.z + look.z * 1.5D;

            serverLevel.sendParticles(ParticleTypes.END_ROD, px, py, pz, 30, 0.4D, 0.4D, 0.4D, 0.02D);
        }

        level.playSound(null, player.blockPosition(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);

        if (!serverPlayer.isCreative()) {
            stack.shrink(1);
        }

        serverPlayer.displayClientMessage(
                Component.literal("开始凝练魔能，5 秒后获得 " + CONDENSE_TOTAL_ENERGY + " 点魔能。"),
                true
        );

        return InteractionResultHolder.success(stack);
    }
}
