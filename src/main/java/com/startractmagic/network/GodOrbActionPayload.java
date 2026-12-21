package com.startractmagic.network;

import com.startractmagic.MageManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 → 服务端：点一下成神之球（或请求一次刷新）。
 */
public record GodOrbActionPayload(int action) {

    /** 点一下水晶球（献祭 100 星子 → 等级 +1） */
    public static final int ACTION_TAP = 0;
    /** 只要刷新数据（开界面时用） */
    public static final int ACTION_REFRESH = 1;

    public GodOrbActionPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
    }

    public void handle(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();

        if (sender != null) {
            if (action == ACTION_TAP) {
                MageManager.tapGodOrb(sender);
            } else {
                MageManager.openGodOrb(sender);
            }
        }

        context.setPacketHandled(true);
    }
}
