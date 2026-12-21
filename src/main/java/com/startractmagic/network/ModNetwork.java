package com.startractmagic.network;

import com.startractmagic.StarTractMagic;
import com.startractmagic.client.ClientChallengeHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 网络通道（Forge 版）。
 *
 * Forge 用 SimpleChannel 统一管理自定义包：每个包要声明编码、解码和处理器，
 * 而 Fabric 那边是三个独立的 Identifier 频道。
 */
public final class ModNetwork {

    /** 协议版本，两边不一致就断开，避免旧客户端连新服务端（改过包结构就要 +1） */
    private static final String PROTOCOL_VERSION = "9";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(StarTractMagic.MOD_ID, "challenge"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(PROTOCOL_VERSION::equals)
            .serverAcceptedVersions(PROTOCOL_VERSION::equals)
            .simpleChannel();

    private ModNetwork() {
    }

    /** 在 FMLCommonSetupEvent 里调用一次 */
    public static void register() {
        int id = 0;

        // 服务端 → 客户端：打开考验界面（带本次难度的星子数）
        CHANNEL.messageBuilder(OpenChallengePayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenChallengePayload::encode)
                .decoder(OpenChallengePayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.open(message.stars())))
                .add();

        // 服务端 → 客户端：考验结束
        CHANNEL.messageBuilder(FinishChallengePayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FinishChallengePayload::encode)
                .decoder(FinishChallengePayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.close(message.success())))
                .add();

        // 客户端 → 服务端：方向输入
        CHANNEL.messageBuilder(MoveInputPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MoveInputPayload::encode)
                .decoder(MoveInputPayload::new)
                .consumerMainThread((message, context) -> message.handle(context.get()))
                .add();

        // 客户端 → 服务端：主动放弃（按 Esc 关界面，两种考验通用）
        CHANNEL.messageBuilder(AbortChallengePayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AbortChallengePayload::encode)
                .decoder(AbortChallengePayload::new)
                .consumerMainThread((message, context) -> message.handle(context.get()))
                .add();

        // 服务端 → 客户端：突破考验状态（开界面 + 每 tick 同步共用这个包）
        CHANNEL.messageBuilder(OpenBreakthroughPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenBreakthroughPayload::encode)
                .decoder(OpenBreakthroughPayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.syncBreakthrough(message)))
                .add();

        // 客户端 → 服务端：任意键开始 / 空格判定
        CHANNEL.messageBuilder(BreakthroughInputPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BreakthroughInputPayload::encode)
                .decoder(BreakthroughInputPayload::new)
                .consumerMainThread((message, context) -> message.handle(context.get()))
                .add();

        // 客户端 → 服务端：突破考验结束
        CHANNEL.messageBuilder(FinishBreakthroughPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FinishBreakthroughPayload::encode)
                .decoder(FinishBreakthroughPayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.closeBreakthrough(message.success())))
                .add();

        // 服务端 → 客户端：法师面板内容（按钮亮不亮也一起发）
        CHANNEL.messageBuilder(MagePanelPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MagePanelPayload::encode)
                .decoder(MagePanelPayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.openMagePanel(message)))
                .add();

        // 客户端 → 服务端：法师面板的按钮（-1 = 请求打开面板）
        CHANNEL.messageBuilder(MagePanelActionPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MagePanelActionPayload::encode)
                .decoder(MagePanelActionPayload::new)
                .consumerMainThread((message, context) -> message.handle(context.get()))
                .add();

        // 服务端 → 客户端：星图内容（打开或刷新都走这个包）
        CHANNEL.messageBuilder(StarMapPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StarMapPayload::encode)
                .decoder(StarMapPayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.openStarMap(message)))
                .add();

        // 客户端 → 服务端：星图操作（点亮某颗 / 填充 N 颗 / 全部填满）
        CHANNEL.messageBuilder(StarMapActionPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(StarMapActionPayload::encode)
                .decoder(StarMapActionPayload::new)
                .consumerMainThread((message, context) -> message.handle(context.get()))
                .add();

        // 服务端 → 客户端：成神之球（等级、星子、提示）
        CHANNEL.messageBuilder(GodOrbPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GodOrbPayload::encode)
                .decoder(GodOrbPayload::new)
                .consumerMainThread((message, context) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                                () -> () -> ClientChallengeHandler.openGodOrb(message)))
                .add();

        // 客户端 → 服务端：点一下水晶球 / 刷新
        CHANNEL.messageBuilder(GodOrbActionPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GodOrbActionPayload::encode)
                .decoder(GodOrbActionPayload::new)
                .consumerMainThread((message, context) -> message.handle(context.get()))
                .add();
    }

    /** 发给指定玩家 */
    public static void sendToPlayer(Object message, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 发给服务端 */
    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
