package com.startractmagic.network;

import com.startractmagic.BreakthroughChallenge;
import com.startractmagic.MageData;
import com.startractmagic.MageManager;
import com.startractmagic.StarLightChallenge;
import com.startractmagic.core.BreakthroughConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 → 服务端：玩家主动放弃当前考验（按 Esc 关界面）。
 *
 * 星子考验和突破考验共用这个包。星子考验放弃不扣任何东西；
 * 突破考验放弃不算失败，但要等 10 秒短冷却才能重开，
 * 免得反复 Esc 重开一直摇到好过的目标区。
 */
public record AbortChallengePayload() {

    public AbortChallengePayload(FriendlyByteBuf buf) {
        this();
    }

    public void encode(FriendlyByteBuf buf) {
        // 无字段
    }

    public void handle(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();

        if (sender != null) {
            StarLightChallenge star = MageManager.getStarChallenge(sender);
            if (star != null) {
                star.cancel();
                sender.displayClientMessage(
                        Component.literal("已放弃本次星子考验（魔能保留）。"), true);
            }

            BreakthroughChallenge breakthrough = MageManager.getBreakthrough(sender);
            if (breakthrough != null) {
                breakthrough.cancel();

                // 放弃不判失败，但给 10 秒短冷却，防止反复重开摇目标区
                MageData data = MageManager.getMageData(sender);
                if (data != null) {
                    data.setBreakthroughCooldownEnd(
                            sender.level().getGameTime() + BreakthroughConfig.ABORT_COOLDOWN_TICKS);
                    MageManager.saveMageData(sender, data);
                }

                sender.displayClientMessage(
                        Component.literal("已放弃本次突破考验（不算失败，10 秒后可再试）。"), true);
            }
        }

        context.setPacketHandled(true);
    }
}
