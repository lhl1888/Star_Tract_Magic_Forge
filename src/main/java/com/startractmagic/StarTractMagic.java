package com.startractmagic;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * 全职法师模组主类。
 * <p>
 * Forge 与 Fabric 最大的结构差别就在这里：
 * Fabric 的主类实现 ModInitializer 接口，由框架回调 onInitialize()；
 * Forge 的主类用 @Mod 注解标记，构造方法就是入口，注册表、事件都从这里分发出去。
 */
@Mod(StarTractMagic.MOD_ID)
public class StarTractMagic {

    /** 模组 ID，必须和 gradle.properties 里的 mod_id、mods.toml 里的 modId 完全一致 */
    public static final String MOD_ID = "star_tract_magic";

    public static final Logger LOGGER = LogUtils.getLogger();

    public StarTractMagic() {
        // modEventBus：注册物品、方块、创造模式标签页等“注册类”内容
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // 下面这行把本类注册到 Forge 主事件总线，后面写 @SubscribeEvent 事件处理时才会生效
        MinecraftForge.EVENT_BUS.register(this);

        LOGGER.info("全职法师模组已加载");
    }
}
