package com.startractmagic.client;

import com.startractmagic.network.GodOrbPayload;
import com.startractmagic.network.MagePanelPayload;
import com.startractmagic.network.OpenBreakthroughPayload;
import com.startractmagic.network.StarMapPayload;
import net.minecraft.client.Minecraft;

/**
 * 客户端界面开关。
 *
 * 只在客户端加载：服务端不会碰到这个类，
 * 它是通过 ModNetwork 里的 DistExecutor 才被间接调用的。
 */
public final class ClientChallengeHandler {

    private ClientChallengeHandler() {
    }

    /**
     * 打开星子点亮界面。
     *
     * @param stars 本次难度的星子数（决定加速度）
     */
    public static void open(int stars) {
        Minecraft.getInstance().setScreen(new StarChallengeScreen(stars));
    }

    /** 服务端结算后关闭星子界面 */
    public static void close(boolean success) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.screen instanceof StarChallengeScreen screen) {
            // 标记一下，避免关闭时又发一次"放弃"包
            screen.markFinishedByServer();
            minecraft.setScreen(null);
        }
    }

    /** 突破考验状态：第一次来就开界面，之后每次都是刷新界面 */
    public static void syncBreakthrough(OpenBreakthroughPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.screen instanceof BreakthroughScreen screen) {
            screen.apply(payload);
        } else {
            minecraft.setScreen(new BreakthroughScreen(payload));
        }
    }

    /**
     * 服务端结算后处理突破界面：不立刻关，先让界面弹"成功/失败"提示 + 音效，
     * 播完自动关（避免玩家卡在静止的画面上还得自己按 ESC）。
     */
    public static void closeBreakthrough(boolean success) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.screen instanceof BreakthroughScreen screen) {
            screen.showResult(success);
        }
    }

    /** 法师面板：第一次来就开界面，之后每次都是刷新内容（按钮状态跟着变） */
    public static void openMagePanel(MagePanelPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.screen instanceof MagePanelScreen screen) {
            screen.apply(payload);
        } else {
            minecraft.setScreen(new MagePanelScreen(payload));
        }
    }

    /** 星图界面：第一次来就开，之后每次都是刷新点亮进度 */
    public static void openStarMap(StarMapPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.screen instanceof StarMapScreen screen) {
            screen.apply(payload);
        } else {
            minecraft.setScreen(new StarMapScreen(payload));
        }
    }

    /** 成神之球：第一次来就开，之后每次点亮都刷新（等级 +1 后画面会亮一下） */
    public static void openGodOrb(GodOrbPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.screen instanceof GodOrbScreen screen) {
            screen.apply(payload);
        } else {
            minecraft.setScreen(new GodOrbScreen(payload));
        }
    }
}
