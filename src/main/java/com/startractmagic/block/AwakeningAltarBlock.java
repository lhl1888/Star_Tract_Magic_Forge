package com.startractmagic.block;

import com.startractmagic.MageManager;
import com.startractmagic.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 觉醒台（M2）。
 *
 * 新流程（按"石头是放上去的"重做）：
 * 1. 手拿任意觉醒石右键台子 → 石头被放到台子上（台子用方块实体记着它）；
 * 2. 空手右键台子 → 开始觉醒仪式：10 秒粒子光效，先彩色、再逐渐显现抽到的那个系的颜色；
 * 3. 潜行 + 空手右键 → 把台子上的石头取回（不想觉醒时用）。
 *
 * 学徒期也能觉醒，只是"没掌握星轨"暂时放不出魔法，进初阶才能用一阶魔法。
 */
public class AwakeningAltarBlock extends Block implements EntityBlock {

    public AwakeningAltarBlock() {
        super(Properties.of()
                .mapColor(MapColor.DEEPSLATE)
                .strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .lightLevel(state -> 7)
                .sound(SoundType.STONE));
    }

    /** 让方块拥有自己的方块实体（存台子上的那颗觉醒石） */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AwakeningAltarBlockEntity(pos, state);
    }

    /** 拆台子时把台上那颗石头一起掉出来（不然玩家会白丢一颗觉醒石） */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide
                && level.getBlockEntity(pos) instanceof AwakeningAltarBlockEntity altar) {
            ItemStack stored = altar.getStone();
            if (!stored.isEmpty()) {
                Block.popResource(level, pos, stored.copy());
                altar.setStone(ItemStack.EMPTY);
            }
        }

        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult use(BlockState state,
                                 Level level,
                                 BlockPos pos,
                                 Player player,
                                 InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        if (!(level.getBlockEntity(pos) instanceof AwakeningAltarBlockEntity altar)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack held = player.getItemInHand(hand);
        ItemStack stored = altar.getStone();
        ServerLevel serverLevel = serverPlayer.serverLevel();

        // ---- 0. 仪式进行中：什么都不接受 ----
        if (MageManager.isAwakenRitualRunning(serverPlayer)) {
            serverPlayer.displayClientMessage(
                    Component.literal("觉醒仪式进行中，等光效走完（10 秒）。"), true);
            return InteractionResult.SUCCESS;
        }

        // ---- 1. 潜行 + 空手：把石头取回来 ----
        if (player.isShiftKeyDown() && held.isEmpty()) {
            if (stored.isEmpty()) {
                serverPlayer.displayClientMessage(
                        Component.literal("台子上没有觉醒石。"), true);
                return InteractionResult.SUCCESS;
            }

            ItemStack back = stored.copy();
            altar.setStone(ItemStack.EMPTY);
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }

            serverLevel.playSound(null, pos, SoundEvents.ITEM_PICKUP,
                    SoundSource.BLOCKS, 0.8F, 1.2F);
            serverPlayer.displayClientMessage(
                    Component.literal("已取回：" + back.getHoverName().getString()), true);
            return InteractionResult.CONSUME;
        }

        // ---- 2. 手里拿着觉醒石：放到台子上 ----
        if (ModItems.isAwakeningStone(held)) {
            if (!stored.isEmpty()) {
                serverPlayer.displayClientMessage(
                        Component.literal("台子上已经放着一颗觉醒石了，先潜行空手取回。"), true);
                return InteractionResult.SUCCESS;
            }

            // 台上只放一颗，剩下的留在玩家手里
            altar.setStone(held.copyWithCount(1));
            held.shrink(1);

            serverLevel.playSound(null, pos, SoundEvents.STONE_PLACE,
                    SoundSource.BLOCKS, 0.9F, 1.3F);
            serverPlayer.displayClientMessage(
                    Component.literal("已放上：" + altar.getStone().getHoverName().getString()
                            + " · 空手右键台子开始觉醒"), true);
            return InteractionResult.CONSUME;
        }

        // ---- 3. 空手：开始觉醒仪式 ----
        if (held.isEmpty()) {
            if (stored.isEmpty()) {
                serverPlayer.displayClientMessage(
                        Component.literal("觉醒台空着：先拿一颗觉醒石右键放上去。"), true);
                return InteractionResult.SUCCESS;
            }

            // 石头从台子上取下来交给仪式（仪式走完才算消耗，中途中断会退还）
            ItemStack consumed = stored.copy();
            altar.setStone(ItemStack.EMPTY);

            boolean started = MageManager.startAwakenRitual(serverPlayer, pos, consumed);

            if (!started) {
                // 没开成（名额用完 / 没候选系）→ 石头放回台子，不吞
                altar.setStone(consumed);
                return InteractionResult.SUCCESS;
            }

            serverLevel.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE,
                    SoundSource.BLOCKS, 1.0F, 0.8F);
            return InteractionResult.CONSUME;
        }

        // ---- 4. 手上拿的是别的东西：只给一行状态 ----
        serverPlayer.displayClientMessage(
                Component.literal(MageManager.describeAltar(player, stored)
                        + " · 概率用 /stm chance 查询"), true);
        return InteractionResult.SUCCESS;
    }
}
