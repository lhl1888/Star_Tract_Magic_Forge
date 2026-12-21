package com.startractmagic.client;

import com.startractmagic.core.ChallengeConfig;
import com.startractmagic.core.LightBall;
import com.startractmagic.network.AbortChallengePayload;
import com.startractmagic.network.ModNetwork;
import com.startractmagic.network.MoveInputPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * 星子点亮小游戏界面（客户端）。
 *
 * 玩法：
 * 1. 进界面不马上计时，屏幕提示"按任意方向键开始"；
 * 2. 玩家按 W/A/S/D 之后才开始 10 秒倒计时；
 * 3. 按住方向键，光球按加速度越走越快，松手就快速停住；
 * 4. 星子越多，加速度和速度上限越高，越容易冲过头；
 * 5. 结束瞬间停在绿色安全区就算成功。
 *
 * 光球运动与服务端用同一套 LightBall 物理 + 同一组参数，所以两边位置一致；
 * 成败永远以服务端结算为准。背景板见 {@link ChallengeSkin}，可以换成自己的星空图。
 */
public class StarChallengeScreen extends Screen {

    /** 外圈在屏幕上的像素半径 */
    private static final int RADIUS_PX = 140;

    private final LightBall ball = new LightBall();

    /** 本次难度的星子数（由服务端下发） */
    private final int stars;
    private final double accel;
    private final double maxSpeed;
    private final double minSpeed;

    private int ticks;
    private boolean started;

    /** 服务端已经结算并关界面，避免再发一次"放弃"包 */
    private boolean finishedByServer;

    public StarChallengeScreen(int stars) {
        super(Component.literal("星子点亮"));
        this.stars = Math.max(0, stars);
        this.accel = ChallengeConfig.accelFor(this.stars);
        this.maxSpeed = ChallengeConfig.maxSpeedFor(this.stars);
        this.minSpeed = ChallengeConfig.minSpeedFor(this.stars);
    }

    @Override
    public void tick() {
        super.tick();

        if (finishedByServer) {
            return;
        }

        double inputX = 0;
        double inputY = 0;

        long window = Minecraft.getInstance().getWindow().getWindow();

        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_A)) {
            inputX -= 1;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_D)) {
            inputX += 1;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_W)) {
            inputY -= 1;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_S)) {
            inputY += 1;
        }

        // 还没开始：等玩家按第一个方向键，按之前球不动、计时不走
        if (!started) {
            if (inputX == 0 && inputY == 0) {
                return;
            }

            started = true;
            ticks = 0;
        }

        ticks++;
        ball.step(inputX, inputY, accel, maxSpeed, minSpeed);

        // 把这一 tick 的方向告诉服务端，由服务端算同样的运动
        ModNetwork.sendToServer(new MoveInputPayload(inputX, inputY));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // ---------- 背景板（可替换，见 ChallengeSkin） ----------
        ChallengeSkin.getBackground().render(
                graphics, this.width, this.height, centerX, centerY, RADIUS_PX, partialTick);

        // 压一层暗色，保证圈和光球在任何背景上都看得清
        graphics.fill(0, 0, this.width, this.height, 0x66000000);

        // ---------- 危险区（外圈） ----------
        fillCircle(graphics, centerX, centerY, RADIUS_PX, 0x22AA2222);
        fillRing(graphics, centerX, centerY, RADIUS_PX, RADIUS_PX - 3, 0xCCAA2222);

        // 快贴到边缘时，整圈开始闪红光提醒
        if (started && ball.getDistance() > ChallengeConfig.OUTER_RADIUS - ChallengeConfig.EDGE_WARNING_DISTANCE) {
            int alpha = (int) (110 + 110 * (0.5D + 0.5D * Math.sin(ticks * 0.7D)));
            fillRing(graphics, centerX, centerY, RADIUS_PX, RADIUS_PX - 7, (alpha << 24) | 0xFF3B3B);
        }

        // ---------- 安全区（中心） ----------
        int safePx = (int) (RADIUS_PX * ChallengeConfig.SAFE_RADIUS / ChallengeConfig.OUTER_RADIUS);

        fillCircle(graphics, centerX, centerY, safePx, 0x5522AA66);
        fillRing(graphics, centerX, centerY, safePx, safePx - 2, 0xCC44DD88);

        // ---------- 光球 ----------
        int ballX = centerX + (int) (ball.getX() / ChallengeConfig.OUTER_RADIUS * RADIUS_PX);
        int ballY = centerY + (int) (ball.getY() / ChallengeConfig.OUTER_RADIUS * RADIUS_PX);

        fillCircle(graphics, ballX, ballY, 13, 0x33FFDD55);
        fillCircle(graphics, ballX, ballY, 8, 0x99FFDD55);
        fillCircle(graphics, ballX, ballY, 4, 0xFFFFEE99);

        // ---------- 文字 ----------
        renderTexts(graphics, centerX, centerY);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderTexts(GuiGraphics graphics, int centerX, int centerY) {
        int topY = centerY - RADIUS_PX - 30;

        if (!started) {
            // 未开始：只提示按键，不显示倒计时
            drawCentered(graphics, "按任意方向键开始", centerX, topY, 0xFFFFEE99);

            drawCentered(graphics,
                    "本次难度：" + stars + " 星 · 加速度 " + String.format("%.2f", accel),
                    centerX, topY + 14, 0xFFB9C6E6);

            drawCentered(graphics,
                    "开始后光球会一直移动，按方向键转向",
                    centerX, centerY + RADIUS_PX + 18, 0xFFFFFFFF);

            drawCentered(graphics,
                    "冲出大圈立即失败；撑满 10 秒且停在绿圈内算成功",
                    centerX, centerY + RADIUS_PX + 32, 0xFF9AA8C8);

            drawCentered(graphics,
                    "Esc 放弃（不扣魔能）",
                    centerX, centerY + RADIUS_PX + 46, 0xFF7A87A8);

            return;
        }

        int remainTicks = Math.max(0, ChallengeConfig.DURATION_TICKS - ticks);
        int remainSeconds = (remainTicks + 19) / 20;

        drawCentered(graphics, "剩余 " + remainSeconds + " 秒", centerX, topY, 0xFFFFFFFF);

        drawCentered(graphics,
                "第 " + (stars + 1) + " 颗星子 · 加速度 " + String.format("%.2f", accel),
                centerX, topY + 14, 0xFFB9C6E6);

        double distance = ball.getDistance();
        String status;
        int statusColor;

        if (distance > ChallengeConfig.OUTER_RADIUS - ChallengeConfig.EDGE_WARNING_DISTANCE) {
            status = "快到边缘了！";
            statusColor = 0xFFFF5555;
        } else if (ball.isInSafeZone()) {
            status = "光球在安全区";
            statusColor = 0xFF66E39A;
        } else {
            status = "光球在大圈内";
            statusColor = 0xFFDDDD66;
        }

        drawCentered(graphics, status, centerX, centerY + RADIUS_PX + 18, statusColor);
    }

    private void drawCentered(GuiGraphics graphics, String text, int centerX, int y, int color) {
        int w = this.font.width(text);
        graphics.drawString(this.font, text, centerX - w / 2, y, color, true);
    }

    /** 用逐行填充画实心圆，避免额外引入渲染管线 */
    private void fillCircle(GuiGraphics graphics, int centerX, int centerY, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
            graphics.fill(centerX - dx, centerY + dy, centerX + dx, centerY + dy + 1, color);
        }
    }

    /** 画一个圆环（外半径 outer，内半径 inner） */
    private void fillRing(GuiGraphics graphics, int centerX, int centerY,
                          int outer, int inner, int color) {
        if (inner < 0) {
            inner = 0;
        }

        for (int dy = -outer; dy <= outer; dy++) {
            int outerDx = (int) Math.sqrt((double) outer * outer - (double) dy * dy);
            int innerDx = Math.abs(dy) < inner
                    ? (int) Math.sqrt((double) inner * inner - (double) dy * dy)
                    : 0;

            // 左边一段 + 右边一段
            graphics.fill(centerX - outerDx, centerY + dy, centerX - innerDx, centerY + dy + 1, color);
            graphics.fill(centerX + innerDx, centerY + dy, centerX + outerDx, centerY + dy + 1, color);
        }
    }

    /** 按 Esc 关界面 = 主动放弃（服务端收到后不扣魔能） */
    @Override
    public void onClose() {
        if (!finishedByServer) {
            ModNetwork.sendToServer(new AbortChallengePayload());
        }

        super.onClose();
    }

    /** 服务端结算时调用：标记一下，之后不再发放弃包 */
    public void markFinishedByServer() {
        this.finishedByServer = true;
    }

    /** 打开界面时不暂停游戏，服务端还要继续跑 tick */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
