package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端 → 客户端：打开星子考验界面。
 *
 * stars：本次难度用的星子数（已凝练几颗），客户端要靠它算出同样的加速度。
 */
public record OpenChallengePayload(int stars) {

    public OpenChallengePayload(FriendlyByteBuf buf) {
        this(buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(stars);
    }
}
