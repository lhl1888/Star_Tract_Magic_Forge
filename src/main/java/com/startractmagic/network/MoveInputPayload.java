package com.startractmagic.network;

import com.startractmagic.MageManager;
import com.startractmagic.StarLightChallenge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 → 服务端：星子考验的方向输入。
 * 每 tick 发一次，服务端按同一套物理规则推进光球。
 */
public record MoveInputPayload(double x, double y) {

    public MoveInputPayload(FriendlyByteBuf buf) {
        this(buf.readDouble(), buf.readDouble());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
    }

    public void handle(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            StarLightChallenge challenge = MageManager.getStarChallenge(sender);
            if (challenge != null) {
                challenge.setInput(x, y);
            }
        }

        context.setPacketHandled(true);
    }
}
