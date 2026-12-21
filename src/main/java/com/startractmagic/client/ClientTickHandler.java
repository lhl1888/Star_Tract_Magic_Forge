package com.startractmagic.client;

import com.startractmagic.StarTractMagic;
import com.startractmagic.network.MagePanelActionPayload;
import com.startractmagic.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 客户端每帧检查按键（FORGE 事件总线）。
 *
 * 按 K 时只是发一个"请打开面板"的请求包，真正的数据由服务端算好再发回来——
 * 这样面板上显示的数字永远和服务端一致。
 */
@Mod.EventBusSubscriber(modid = StarTractMagic.MOD_ID, value = Dist.CLIENT)
public final class ClientTickHandler {

    private ClientTickHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        // 有别的界面开着（聊天、物品栏、考验界面）时不做处理，避免抢输入
        if (minecraft.player == null || minecraft.screen != null) {
            // 仍然要把点击"吃掉"，否则按键会积压到下次开界面时突然触发
            while (MageKeybinds.OPEN_PANEL.consumeClick()) {
                // 丢弃
            }
            return;
        }

        while (MageKeybinds.OPEN_PANEL.consumeClick()) {
            ModNetwork.sendToServer(new MagePanelActionPayload(MagePanelActionPayload.ACTION_OPEN));
        }
    }
}
