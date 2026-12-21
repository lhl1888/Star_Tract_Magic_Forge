package com.startractmagic.network;

import com.startractmagic.MageManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 → 服务端：星图上的操作。
 *
 * - LIGHT：点某颗星子，value = 节点下标（会把从当前位置到它之间的都点亮）
 * - FILL：自动填充，value = 想填几个节点
 * - FILL_ALL：能点多少点多少
 */
public record StarMapActionPayload(int action, int value) {

    /** 点亮到某个节点 */
    public static final int ACTION_LIGHT = 0;
    /** 自动填充 N 个节点 */
    public static final int ACTION_FILL = 1;
    /** 全部填满 */
    public static final int ACTION_FILL_ALL = 2;

    public StarMapActionPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeVarInt(value);
    }

    public void handle(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();

        if (sender != null) {
            MageManager.applyStarMapAction(sender, action, value);
        }

        context.setPacketHandled(true);
    }
}
