package com.startractmagic.client;

import com.startractmagic.core.BreakthroughConfig;
import com.startractmagic.core.MagicStage;
import com.startractmagic.network.AbortChallengePayload;
import com.startractmagic.network.BreakthroughInputPayload;
import com.startractmagic.network.ModNetwork;
import com.startractmagic.network.OpenBreakthroughPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/**
 * 突破考验界面（判定式）。
 *
 * 画面：一根竖直柱子，里面有一段绿色安全框和一根金色指针。
 * - 进界面时针不动，按任意键 → 指针开始匀速上下往复；
 * - 指针进绿框的瞬间按空格 → 命中，绿框换位置并变窄；
 * - 命中 7 次成功，按错 3 次失败。
 *
 * 界面不做任何计算：指针位置、绿框、命中/失误次数全部由服务端每 tick 同步过来，
 * 这样看到的和判定的永远是同一个位置。
 */
public class BreakthroughScreen extends Screen {

    /** 柱子尺寸 */
    private static final int COL_WIDTH = 46;
    private static final int COL_HEIGHT = 240;

    private int kind;
    private int tier;
    private int stageIndex;

    private float zoneLow;
    private float zoneHigh;
    private float pointer;
    private float pointerDirection;

    private int hits;
    private int misses;
    private int hitsRequired = BreakthroughConfig.HITS_REQUIRED;
    private int maxMisses = BreakthroughConfig.MAX_MISSES;

    private boolean running;
    private boolean finishedByServer;

    /** 结算提示：>0 表示正在显示"成功/失败"，倒计时结束后自动关界面 */
    private int resultTicks;
    private boolean resultSuccess;

    /** 命中后绿框闪一下 */
    private int flashTicks;

    public BreakthroughScreen(OpenBreakthroughPayload payload) {
        super(Component.literal("突破考验"));
        apply(payload);
    }

    /** 用服务端同步过来的状态刷新界面 */
    public void apply(OpenBreakthroughPayload payload) {
        // 命中数变多 → 闪一下，给玩家"打中了"的反馈
        if (payload.hits() > hits) {
            flashTicks = 8;
        }

        this.kind = payload.kind();
        this.tier = payload.tier();
        this.stageIndex = payload.stageIndex();
        this.zoneLow = payload.zoneLow();
        this.zoneHigh = payload.zoneHigh();
        this.pointer = payload.pointer();
        this.pointerDirection = payload.pointerDirection();
        this.hits = payload.hits();
        this.misses = payload.misses();
        this.hitsRequired = Math.max(1, payload.hitsRequired());
        this.maxMisses = Math.max(1, payload.maxMisses());
        this.running = payload.isRunning();
    }

    @Override
    public void tick() {
        super.tick();

        if (flashTicks > 0) {
            flashTicks--;
        }

        // 结算提示播完 → 自动关界面（不用玩家按 ESC）
        if (resultTicks > 0) {
            resultTicks--;

            if (resultTicks == 0) {
                finishedByServer = true;
                Minecraft.getInstance().setScreen(null);
            }
        }
    }

    /**
     * 服务端结算：弹提示 + 音效，30~40 tick 后自动关闭界面。
     *
     * @param success 是否突破成功
     */
    public void showResult(boolean success) {
        if (resultTicks > 0 || finishedByServer) {
            return;
        }

        this.resultSuccess = success;

        // 成功多停一会儿，失败短一点
        this.resultTicks = success ? 40 : 26;

        if (Minecraft.getInstance().player != null) {
            if (success) {
                Minecraft.getInstance().player.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
            } else {
                Minecraft.getInstance().player.playSound(SoundEvents.VILLAGER_NO, 1.0F, 0.9F);
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 已经在播结算提示：什么都不受理，等它自己关
        if (resultTicks > 0) {
            return true;
        }

        // Esc 交给父类：会走 onClose，发"放弃"包
        if (finishedByServer || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        // 还没开始：按任意键让指针动起来（这一次按键不判定）
        if (!running) {
            running = true;
            ModNetwork.sendToServer(new BreakthroughInputPayload(BreakthroughInputPayload.ACTION_START));
            return true;
        }

        // 已经开始：空格 = 判定
        if (keyCode == GLFW.GLFW_KEY_SPACE) {
            ModNetwork.sendToServer(new BreakthroughInputPayload(BreakthroughInputPayload.ACTION_PRESS));
        }

        // 其它键吞掉，避免误触
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 没开始时左键也算"按一下开始"，省得有人不知道要敲键盘
        if (!finishedByServer && !running && button == 0) {
            running = true;
            ModNetwork.sendToServer(new BreakthroughInputPayload(BreakthroughInputPayload.ACTION_START));
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // 背景板（和星子考验共用一套，可用 ChallengeSkin 换）
        ChallengeSkin.getBackground().render(
                graphics, this.width, this.height, centerX, centerY, 140, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0x88000000);

        int colX = centerX - COL_WIDTH / 2;
        int colTop = centerY - COL_HEIGHT / 2 + 10;
        int colBottom = colTop + COL_HEIGHT;

        // 面板底色
        graphics.fill(colX - 90, colTop - 56, colX + COL_WIDTH + 90, colBottom + 46, 0xAA0B0A18);
        drawBorder(graphics, colX - 90, colTop - 56, colX + COL_WIDTH + 90, colBottom + 46, 0xFF3A3560);

        // ---------- 柱子 ----------
        graphics.fill(colX, colTop, colX + COL_WIDTH, colBottom, 0xCC151327);
        drawBorder(graphics, colX, colTop, colX + COL_WIDTH, colBottom, 0xFF4A4470);

        // ---------- 绿色安全框 ----------
        int zoneTop = yForPosition(zoneHigh, colTop);
        int zoneBottom = yForPosition(zoneLow, colTop);
        int zoneColor = flashTicks > 0 ? 0xAA66FFB0 : 0x7755E39A;

        graphics.fill(colX + 1, zoneTop, colX + COL_WIDTH - 1, zoneBottom, zoneColor);
        graphics.fill(colX + 1, zoneTop, colX + COL_WIDTH - 1, zoneTop + 2, 0xEE77FFBB);
        graphics.fill(colX + 1, zoneBottom - 2, colX + COL_WIDTH - 1, zoneBottom, 0xEE77FFBB);

        // ---------- 指针 ----------
        int pointerY = yForPosition(pointer, colTop);
        boolean inZone = pointer >= zoneLow && pointer <= zoneHigh;
        int pointerColor = inZone ? 0xFFFFE066 : 0xFFFFB347;

        graphics.fill(colX - 8, pointerY - 1, colX + COL_WIDTH + 8, pointerY + 2, pointerColor);
        // 两端的小三角感觉的加粗块
        graphics.fill(colX - 8, pointerY - 3, colX - 2, pointerY + 4, pointerColor);
        graphics.fill(colX + COL_WIDTH + 2, pointerY - 3, colX + COL_WIDTH + 8, pointerY + 4, pointerColor);

        // ---------- 文字 ----------
        renderTexts(graphics, colX, colTop, colBottom);

        super.render(graphics, mouseX, mouseY, partialTick);

        // ---------- 结算提示（盖在最上层） ----------
        if (resultTicks > 0) {
            renderResultOverlay(graphics, centerX, centerY);
        }
    }

    /** 结算提示：大字 + 副标题，播完界面会自动关 */
    private void renderResultOverlay(GuiGraphics graphics, int centerX, int centerY) {
        graphics.fill(0, 0, this.width, this.height, 0xCC000000);

        String title = resultSuccess ? "突破成功" : "突破失败";

        String sub;
        if (resultSuccess) {
            // kind：0 = 解锁下一阶魔法，1 = 晋升大境界
            sub = kind == 1 ? "境界已提升，魔力已补满" : (tier + " 阶魔法已解锁，去加点吧");
        } else {
            sub = "按早了或按晚了 —— 冷却后再来一次";
        }

        int titleColor = resultSuccess ? 0xFFFFE066 : 0xFFFF8080;

        graphics.drawCenteredString(this.font, title, centerX, centerY - 22, titleColor);
        graphics.drawCenteredString(this.font, sub, centerX, centerY + 2, 0xFFD8DDF0);

        String hint = resultSuccess ? "" : "（" + (BreakthroughConfig.FAIL_COOLDOWN_TICKS / 20) + " 秒后可重试）";
        if (!hint.isEmpty()) {
            graphics.drawCenteredString(this.font, hint, centerX, centerY + 18, 0xFF8A93B5);
        }
    }

    private void renderTexts(GuiGraphics graphics, int colX, int colTop, int colBottom) {
        int textX = colX - 88;

        graphics.drawString(this.font, title(), textX, colTop - 48, 0xFFFFE9A8, true);

        String progress = "第 " + Math.min(hits + 1, hitsRequired) + " / " + hitsRequired + " 次"
                + (maxMisses > 0 ? "   失误 " + misses + " / " + maxMisses : "   按错即失败");
        graphics.drawString(this.font, progress, textX, colTop - 34, 0xFFFFFFFF, false);

        String zoneHint = "绿框高度 " + String.format("%.0f", (zoneHigh - zoneLow) * 100) + "%";
        graphics.drawString(this.font, zoneHint, textX, colTop - 22, 0xFF8A93B5, false);

        if (!running) {
            graphics.drawString(this.font, "按任意键（或左键）让指针开始上下移动", textX, colBottom + 10, 0xFFFFE066, true);
            graphics.drawString(this.font, "指针进入绿框的一瞬间按 空格", textX, colBottom + 24, 0xFF9AA8C8, false);
            return;
        }

        graphics.drawString(this.font, "指针进入绿框的一瞬间按 空格", textX, colBottom + 10, 0xFF66E39A, true);
        graphics.drawString(this.font, "命中 7 次突破成功，按错 3 次失败", textX, colBottom + 24, 0xFF9AA8C8, false);
    }

    private String title() {
        if (kind == 1) {
            MagicStage[] stages = MagicStage.values();
            int nextIndex = Math.min(stageIndex + 1, stages.length - 1);
            return "突破考验 · 晋升" + stages[nextIndex].getDisplayName();
        }

        String tierName = switch (tier) {
            case 2 -> "二阶";
            case 3 -> "三阶";
            default -> "一阶";
        };

        return "突破考验 · " + tierName + "魔法";
    }

    /** 把 0~1 的位置换算成屏幕 Y（1 在顶上） */
    private int yForPosition(double position, int colTop) {
        double clamped = Math.max(0.0D, Math.min(1.0D, position));
        return colTop + (int) Math.round((1.0D - clamped) * COL_HEIGHT);
    }

    private void drawBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top, left + 1, bottom, color);
        graphics.fill(right - 1, top, right, bottom, color);
    }

    @Override
    public void onClose() {
        if (!finishedByServer) {
            ModNetwork.sendToServer(new AbortChallengePayload());
        }

        super.onClose();
    }

    public void markFinishedByServer() {
        this.finishedByServer = true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
