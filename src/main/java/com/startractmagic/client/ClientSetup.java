package com.startractmagic.client;

import com.startractmagic.ModBlocks;
import com.startractmagic.StarTractMagic;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 客户端初始化（只在物理客户端加载）。
 *
 * 按键必须在 MOD 事件总线上注册，所以单独放一个 Bus.MOD 的订阅类。
 */
@Mod.EventBusSubscriber(modid = StarTractMagic.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(MageKeybinds.OPEN_PANEL);
    }

    /** 觉醒台方块实体的渲染器：把台子上的觉醒石画成悬浮自转的一颗 */
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.AWAKENING_ALTAR_BE.get(),
                AwakeningAltarRenderer::new);
    }
}
