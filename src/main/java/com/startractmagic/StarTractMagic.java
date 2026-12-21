package com.startractmagic;

import com.mojang.logging.LogUtils;
import com.startractmagic.network.ModNetwork;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * 全职法师模组主类（Forge 1.20.1）。
 *
 * 与 Fabric 版的结构差别：
 * Fabric 主类实现 ModInitializer，框架回调 onInitialize()；
 * Forge 主类用 @Mod 注解，构造方法就是入口，注册表在这里挂到 modEventBus 上。
 * 事件监听则放在 ModEvents（@Mod.EventBusSubscriber 自动注册）。
 */
@Mod(StarTractMagic.MOD_ID)
public class StarTractMagic {

    /** 模组 ID，必须和 gradle.properties 的 mod_id、mods.toml 的 modId 一致 */
    public static final String MOD_ID = "star_tract_magic";

    public static final Logger LOGGER = LogUtils.getLogger();

    public StarTractMagic() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // 注册物品和创造模式标签页
        ModItems.ITEMS.register(modEventBus);
        ModItems.Tabs.TABS.register(modEventBus);

        // M2：方块（觉醒台）和它的方块物品
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.BLOCK_ITEMS.register(modEventBus);

        // M2：方块实体（觉醒台用来存"台子上放着哪颗觉醒石"）
        ModBlocks.BLOCK_ENTITIES.register(modEventBus);

        // 网络通道必须在公共初始化阶段注册
        modEventBus.addListener(this::commonSetup);

        LOGGER.info("全职法师模组（Forge）已加载");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
