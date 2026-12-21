package com.startractmagic;

import com.startractmagic.command.MageCommands;
import com.startractmagic.network.FinishBreakthroughPayload;
import com.startractmagic.network.FinishChallengePayload;
import com.startractmagic.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 模组事件监听。
 *
 * @Mod.EventBusSubscriber 会自动把本类挂到 Forge 事件总线，
 * 所以不需要在构造方法里再手工 register 一次。
 */
@Mod.EventBusSubscriber(modid = StarTractMagic.MOD_ID)
public final class ModEvents {

    private ModEvents() {
    }

    /** 注册 /stm 指令 */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        MageCommands.register(event.getDispatcher());
    }

    /** 每个玩家每 tick：回魔、凝练推进、星子考验推进 */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }

        // 每秒回 2 点魔力
        if (player.tickCount % 20 == 0) {
            MageManager.restoreMana(player);
        }

        // 凝练推进
        if (MageManager.isCondensing(player)) {
            MageManager.tickCondensation(player);
        }

        // 觉醒仪式推进（10 秒光效，走完才落地觉醒结果）
        if (MageManager.isAwakenRitualRunning(player)) {
            MageManager.tickAwakenRitual(player);
        }

        // 星子考验推进，结束后通知客户端关界面
        StarLightChallenge challenge = MageManager.getStarChallenge(player);
        if (challenge != null && !challenge.tick()) {
            ModNetwork.sendToPlayer(new FinishChallengePayload(challenge.isSuccess()), player);
        }

        // 突破考验推进：进行中就每 tick 同步一次状态（客户端只负责画）。
        // 结算包由 BreakthroughChallenge 自己在结束时发，这里不再重复发。
        BreakthroughChallenge breakthrough = MageManager.getBreakthrough(player);
        if (breakthrough != null) {
            if (breakthrough.tick()) {
                ModNetwork.sendToPlayer(breakthrough.toPayload(), player);
            }
        }
    }

    /** 登录时打印一次法师状态 */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        for (Component line : MageManager.buildStatusLines(MageManager.getMageData(player))) {
            player.displayClientMessage(line, false);
        }
    }

    /**
     * 死亡重生时把模组数据搬到新玩家实体上。
     * 玩家持久化数据不会自动跟着重生走，必须手动复制。
     */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) {
            return;
        }

        CompoundTag oldData = event.getOriginal().getPersistentData();

        if (oldData.contains(MageData.NBT_KEY, Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(
                    MageData.NBT_KEY,
                    oldData.getCompound(MageData.NBT_KEY).copy()
            );
        }
    }

    /** 死亡时中断考验/凝练，避免状态挂在已死的实体上 */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // 考验中途死了：先取消，再通知客户端把界面关掉，否则界面会一直挂着
            StarLightChallenge challenge = MageManager.getStarChallenge(player);
            if (challenge != null) {
                challenge.cancel();
                ModNetwork.sendToPlayer(new FinishChallengePayload(false), player);
            }

            BreakthroughChallenge breakthrough = MageManager.getBreakthrough(player);
            if (breakthrough != null) {
                breakthrough.cancel();
                ModNetwork.sendToPlayer(new FinishBreakthroughPayload(false), player);
            }

            MageManager.clearPlayerState(player);
        }
    }

    /** 退出时清理临时状态 */
    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        MageManager.clearPlayerState(event.getEntity());
    }
}
