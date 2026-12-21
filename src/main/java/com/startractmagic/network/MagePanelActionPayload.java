package com.startractmagic.network;

import com.startractmagic.MagePanel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 → 服务端：法师面板的按钮。
 *
 * action = -1 表示"把面板打开"（按键 K 或 /stm panel 走这条），
 * 0~4 就是面板上五个按钮（见 MagePanelPayload 的常量）。
 */
public record MagePanelActionPayload(int action) {

    /** -1：请求打开面板 */
    public static final int ACTION_OPEN = -1;

    public MagePanelActionPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
    }

    public void handle(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();

        if (sender != null) {
            MagePanel.handle(sender, action);
        }

        context.setPacketHandled(true);
    }
}
