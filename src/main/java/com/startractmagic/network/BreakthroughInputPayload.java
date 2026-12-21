package com.startractmagic.network;

import com.startractmagic.BreakthroughChallenge;
import com.startractmagic.MageManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 → 服务端：突破考验的按键。
 *
 * action = 0：按了任意键，让指针开始动（只在开局那一次有效）
 * action = 1：按了空格，要求判定一次"进绿框了没有"
 */
public record BreakthroughInputPayload(int action) {

    /** 任意键：开始 */
    public static final int ACTION_START = 0;

    /** 空格：判定 */
    public static final int ACTION_PRESS = 1;

    public BreakthroughInputPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
    }

    public void handle(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();

        if (sender != null) {
            BreakthroughChallenge challenge = MageManager.getBreakthrough(sender);

            if (challenge != null) {
                if (action == ACTION_START) {
                    challenge.start();
                } else if (action == ACTION_PRESS) {
                    challenge.press();
                }
            }
        }

        context.setPacketHandled(true);
    }
}
