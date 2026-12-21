package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端 → 客户端：突破考验结束，关界面。
 */
public record FinishBreakthroughPayload(boolean success) {

    public FinishBreakthroughPayload(FriendlyByteBuf buf) {
        this(buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(success);
    }
}
