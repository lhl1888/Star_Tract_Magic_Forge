package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端 → 客户端：考验结束，带成功/失败。
 */
public record FinishChallengePayload(boolean success) {

    public FinishChallengePayload(FriendlyByteBuf buf) {
        this(buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(success);
    }
}
