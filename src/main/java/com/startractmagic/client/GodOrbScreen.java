package com.startractmagic.client;

import com.startractmagic.core.ElementColors;
import com.startractmagic.core.MagicElement;
import com.startractmagic.network.GodOrbActionPayload;
import com.startractmagic.network.GodOrbPayload;
import com.startractmagic.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Random;

/**
 * 成神之球（禁咒之后的无限成长界面）。
 *
 * <p>画面：一片星空 + 正中的水晶球。玩法是<b>长按灌注</b>：
 * 按住水晶球不放 → 四周的星子一颗颗飞进球里 → 球越填越满、速度越来越快 →
 * 全亮那一刻才真正献祭 100 星子（神性 +1），然后 2 秒内慢慢暗下去。</p>
 *
 * <p>球体是纯代码画的球面：从外到内画错位的同心圆（圆心往左上偏），
 * 自然就有了球体的明暗过渡；再叠左上高光、右下反光和内部游动的星点。</p>
 *
 * <p>版式分三段，互不重叠：顶部标题条 / 中间球体 + 数据块 / 底部提示条。</p>
 */
public class GodOrbScreen extends Screen {

    /** 水晶球半径占屏幕短边的比例 */
    private static final float ORB_RADIUS_RATIO = 0.19F;

    /** 长按多少秒算灌满（越长越有"蓄力"感） */
    private static final float HOLD_SECONDS = 2.4F;

    /** 点亮后亮度从 1 衰减到 0 用几秒 */
    private static final float DIM_SECONDS = 2.0F;

    /** 灌注时飞进来的星子最多同时存在多少颗 */
    private static final int PARTICLE_MAX = 140;

    private static final int DUST_COUNT = 200;

    private static final int HEADER_HEIGHT = 46;

    /// 底部提示条高度上限（两行提示 + 关闭按钮都在这里面）；矮窗口会自动收窄
    private static final int FOOTER_HEIGHT = 84;

    /// 数据块高度：等级 / 进度条 / 星子 / 魔力加成 四行固定占位
    private static final int DATA_HEIGHT = 54;

    private GodOrbPayload payload;

    /** 点亮瞬间的亮度：1 → 0 衰减，形成"亮一下再暗下去" */
    private float flash;

    /** 是否正按着球（按着才算灌注） */
    private boolean pressing;

    /** 已经按住了多少秒 */
    private float holdSeconds;

    /** 灌注进度（0~1）：跟着长按时间做加速曲线，所以越到后面涨得越快 */
    private float charge;

    /** "灌注完成"提示还要显示几秒 */
    private float doneSeconds;

    /** condition 不满足时点一下的红色反馈 */
    private float denyFlash;

    /** 系的主色，用来给飞进来的星子上色 */
    private int accent = 0x9FD4FF;

    private long lastFrameMillis = System.currentTimeMillis();

    private final float[] dustX = new float[DUST_COUNT];
    private final float[] dustY = new float[DUST_COUNT];
    private final float[] dustPhase = new float[DUST_COUNT];

    // ---- 灌注时飞向球心的星子（相对球心的极坐标，避免坐标系换算） ----
    private final float[] pDistance = new float[PARTICLE_MAX];
    private final float[] pAngle = new float[PARTICLE_MAX];
    private final float[] pProgress = new float[PARTICLE_MAX];
    private final float[] pSpeed = new float[PARTICLE_MAX];
    private float spawnAccumulator;

    public GodOrbScreen(GodOrbPayload payload) {
        super(Component.literal("成神之球"));
        this.payload = payload;

        Random random = new Random(771122L);
        for (int i = 0; i < DUST_COUNT; i++) {
            dustX[i] = random.nextFloat();
            dustY[i] = random.nextFloat();
            dustPhase[i] = random.nextFloat() * (float) Math.PI * 2.0F;
        }

        for (int i = 0; i < PARTICLE_MAX; i++) {
            pProgress[i] = -1.0F;
        }

        refreshAccent();
    }

    /** 服务端发来新数据（每次灌注成功都会来一份） */
    public void apply(GodOrbPayload payload) {
        int previous = this.payload == null ? 0 : this.payload.level();
        this.payload = payload;

        // 等级涨了 = 这一次灌注成功了：球全亮，提示"灌注完成"，然后按 DIM_SECONDS 慢慢暗下去
        if (payload.level() > previous) {
            this.flash = 1.0F;
            this.charge = 1.0F;
            this.doneSeconds = 2.6F;
        }

        refreshAccent();

        this.clearWidgets();
        this.init();
    }

    /** 从"火系"这种显示名反查枚举，取系的主色 */
    private void refreshAccent() {
        if (payload == null) {
            return;
        }

        for (MagicElement element : MagicElement.values()) {
            if (element.getFullName().equals(payload.elementName())) {
                accent = ElementColors.rgb(element);
                return;
            }
        }
    }

    @Override
    protected void init() {
        super.init();

        // 关闭按钮放右下角，底部中间两行提示就永远不会被它压住
        addRenderableWidget(Button.builder(Component.literal("关闭"), button -> this.onClose())
                .bounds(this.width - 86, this.height - 32, 70, 20)
                .build());
    }

    private int orbCenterX() {
        return this.width / 2;
    }

    /**
     * 底部提示条高度：矮窗口（比如 1080p 开 GUI 缩放 4，只有 270 高）自动收窄。
     *
     * <p>之前固定 84，短屏上会把大半屏吃掉，还把数据块挤得爬上来。</p>
     */
    private int footerHeight() {
        return Math.max(56, Math.min(FOOTER_HEIGHT, (int) (this.height * 0.20D)));
    }

    private int footerTop() {
        return this.height - footerHeight();
    }

    /** 数据块顶边：永远贴着底部提示条往上排，绝不会伸进提示条里 */
    private int dataTop() {
        return footerTop() - 8 - DATA_HEIGHT;
    }

    /**
     * 球心：标题条与数据块之间居中。
     *
     * <p>以前写死 height×0.42，加上"球心 + 半径 + 40 起排数据块"，
     * 短屏上球半径被压到 36 后数据块就整块滑进底部提示条，
     * 出现"神性 10005 级"压在"长按水晶球…"上、进度条压在字上的叠字。</p>
     */
    private int orbCenterY() {
        int top = HEADER_HEIGHT;
        int bottom = dataTop();
        int radius = orbRadius();
        int center = top + (bottom - top) / 2;

        // 保证球顶不出标题条、球底 + 基座不出数据块
        int minCenter = top + radius + 4;
        int maxCenter = bottom - 14 - radius - radius / 6;
        center = Math.max(minCenter, Math.min(center, maxCenter));

        return Math.max(minCenter, center);
    }

    /**
     * 球半径：既跟着屏幕缩放，又保证"标题条 - 球 + 基座 - 数据块 - 提示条"四段不打架。
     *
     * <p>竖直方向要装下：球径 2r + 基座（约 0.17r + 10）+ 上下留白，
     * 所以 r ≈ (可用高度 − 20) / 2.17。</p>
     */
    private int orbRadius() {
        int byScreen = (int) (Math.min(this.width, this.height) * ORB_RADIUS_RATIO);
        int room = dataTop() - HEADER_HEIGHT - 18;
        int byLayout = (int) ((room - 20) / 2.17D);
        return Math.max(16, Math.min(byScreen, byLayout));
    }

    // =====================================================================
    // 灌注流程
    // =====================================================================

    /** 灌满了：真正献祭（本地先亮，真正的判定与扣星子在服务端） */
    private void completePour() {
        this.charge = 1.0F;
        this.flash = 1.0F;
        this.doneSeconds = 2.6F;
        ModNetwork.sendToServer(new GodOrbActionPayload(GodOrbActionPayload.ACTION_TAP));
    }

    private void updatePour(float deltaSeconds) {
        if (pressing) {
            holdSeconds += deltaSeconds;

            // 1.75 次方 → 前段慢、后段"突然加速"，最后一下最爽
            float progress = Math.min(1.0F, holdSeconds / HOLD_SECONDS);
            charge = (float) Math.pow(progress, 1.75D);

            if (holdSeconds >= HOLD_SECONDS) {
                pressing = false;
                holdSeconds = 0.0F;
                completePour();
            }
        } else {
            holdSeconds = 0.0F;
            charge = Math.max(0.0F, charge - deltaSeconds * 2.6F);
        }

        doneSeconds = Math.max(0.0F, doneSeconds - deltaSeconds);
        denyFlash = Math.max(0.0F, denyFlash - deltaSeconds * 2.2F);

        // 生成飞向球心的星子：进度越高，生成越快、飞得越快
        if (pressing) {
            spawnAccumulator += deltaSeconds * (12.0F + 60.0F * charge);

            while (spawnAccumulator >= 1.0F) {
                spawnAccumulator -= 1.0F;
                spawnParticle();
            }
        } else {
            spawnAccumulator = 0.0F;
        }

        for (int i = 0; i < PARTICLE_MAX; i++) {
            if (pProgress[i] < 0.0F) {
                continue;
            }

            pProgress[i] += deltaSeconds * pSpeed[i] * (1.0F + charge * 1.2F);

            if (pProgress[i] >= 1.0F) {
                pProgress[i] = -1.0F;
            }
        }
    }

    private void spawnParticle() {
        for (int i = 0; i < PARTICLE_MAX; i++) {
            if (pProgress[i] >= 0.0F) {
                continue;
            }

            int radius = orbRadius();
            pDistance[i] = radius * (1.9F + (float) Math.random() * 1.7F);
            pAngle[i] = (float) (Math.random() * Math.PI * 2.0D);
            pSpeed[i] = 0.55F + (float) Math.random() * 0.55F;
            pProgress[i] = 0.0F;
            return;
        }
    }

    // =====================================================================
    // 绘制
    // =====================================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        float deltaSeconds = Math.min(0.1F, (now - lastFrameMillis) / 1000.0F);
        lastFrameMillis = now;

        // 亮度衰减：DIM_SECONDS 秒从全亮回到全暗（用户要求升完一级 2 秒内暗淡）
        flash = Math.max(0.0F, flash - deltaSeconds / DIM_SECONDS);

        updatePour(deltaSeconds);

        double time = (now % 1_000_000L) / 1000.0D;

        drawSky(graphics, time);

        if (payload == null) {
            return;
        }

        int cx = orbCenterX();
        int cy = orbCenterY();
        int radius = orbRadius();

        boolean hovered = isInsideOrb(mouseX, mouseY, cx, cy, radius);

        drawPedestal(graphics, cx, cy, radius, time);

        // 星子画在球体之前 → 越靠近球心越被球体盖住，看起来就是"飞进球里"
        drawIncomingStars(graphics, cx, cy, radius);

        float brightness = 0.10F + 0.90F * Math.max(flash, charge);
        drawOrb(graphics, cx, cy, radius, brightness, time, hovered);

        drawChargeRing(graphics, cx, cy, radius);

        drawTexts(graphics, cx, cy, radius);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** 星空：竖直渐变 + 两团星云 + 星尘 */
    private void drawSky(GuiGraphics graphics, double time) {
        int bands = 28;
        int top = 0xFF02020A;
        int bottom = 0xFF0D0A22;

        for (int i = 0; i < bands; i++) {
            int y0 = this.height * i / bands;
            int y1 = this.height * (i + 1) / bands + 1;
            graphics.fill(0, y0, this.width, Math.min(y1, this.height),
                    lerpColor(top, bottom, i / (float) (bands - 1)));
        }

        softGlow(graphics, (int) (this.width * 0.28D), (int) (this.height * 0.30D),
                (int) (Math.min(this.width, this.height) * 0.30D), 0x2A4F6BFF);
        softGlow(graphics, (int) (this.width * 0.74D), (int) (this.height * 0.68D),
                (int) (Math.min(this.width, this.height) * 0.26D), 0x257A4FB8);

        for (int i = 0; i < DUST_COUNT; i++) {
            float twinkle = 0.5F + 0.5F * (float) Math.sin(time * 1.2D + dustPhase[i]);
            int alphaValue = (int) (twinkle * 140.0F);
            int x = (int) (dustX[i] * this.width);
            int y = (int) (dustY[i] * this.height);
            graphics.fill(x, y, x + 1, y + 1, (alphaValue << 24) | 0xFFFFFF);
        }
    }

    /** 底部基座：一圈发光台座 */
    private void drawPedestal(GuiGraphics graphics, int cx, int cy, int radius, double time) {
        int baseY = cy + radius + 10;
        int baseWidth = (int) (radius * 1.5D);

        float pulse = 0.5F + 0.5F * (float) Math.sin(time * 1.4D);

        for (int layer = 6; layer >= 1; layer--) {
            int rx = baseWidth * layer / 6;
            int ry = Math.max(3, rx / 6);
            int alphaValue = (int) (26 * (6 - layer + 1) / 6.0F * (0.6F + 0.4F * pulse));
            fillEllipse(graphics, cx, baseY, rx, ry, (alphaValue << 24) | 0x8FC8FF);
        }

        fillEllipse(graphics, cx, baseY, baseWidth / 2, Math.max(3, baseWidth / 10), 0xFF141A33);
        fillEllipse(graphics, cx, baseY - 1, baseWidth / 2 - 3, Math.max(2, baseWidth / 12), 0xFF25325C);
    }

    /** 灌注时从四周飞向球心的星子（系色偏白，带一点尾巴） */
    private void drawIncomingStars(GuiGraphics graphics, int cx, int cy, int radius) {
        int starColor = mixColor(accent, 0xFFFFFF, 0.55F);

        for (int i = 0; i < PARTICLE_MAX; i++) {
            float t = pProgress[i];

            if (t < 0.0F) {
                continue;
            }

            // 越接近球心半径越小；角度再稍微拧一点，轨迹带螺旋感
            float distance = pDistance[i] * (float) Math.pow(1.0D - t, 1.15D);
            double angle = pAngle[i] + t * 0.9D;

            int x = (int) (cx + Math.cos(angle) * distance);
            int y = (int) (cy + Math.sin(angle) * distance * 0.95D);

            // 淡入快、接近球心淡出（其实会被球体挡住）
            float fade = t < 0.12F ? t / 0.12F : 1.0F - Math.max(0.0F, (t - 0.72F) / 0.28F);
            int alphaValue = (int) (235 * Math.max(0.0F, Math.min(1.0F, fade)));

            int size = t > 0.62F ? 2 : 1;
            graphics.fill(x, y, x + size, y + size, (alphaValue << 24) | starColor);

            // 尾巴：往后拖 2 个像素，速度感更明显
            double backAngle = angle - 0.03D;
            float backDistance = distance + 3.0F + 3.0F * charge;
            int bx = (int) (cx + Math.cos(backAngle) * backDistance);
            int by = (int) (cy + Math.sin(backAngle) * backDistance * 0.95D);
            graphics.fill(bx, by, bx + 1, by + 1, (alphaValue / 3 << 24) | starColor);
        }
    }

    /**
     * 水晶球本体。
     *
     * @param brightness 0 = 全暗（初始状态），1 = 刚点亮 / 刚灌满
     */
    private void drawOrb(GuiGraphics graphics, int cx, int cy, int radius,
                         float brightness, double time, boolean hovered) {
        // 1. 外发光（越亮范围越大）
        int glowOuter = radius + (int) (18 + 26 * brightness);
        int glowAlpha = (int) (18 + 110 * brightness);

        for (int r = glowOuter; r >= radius; r -= 2) {
            float ratio = (r - radius) / (float) Math.max(1, glowOuter - radius);
            int alphaValue = (int) (glowAlpha * (1.0F - ratio) * 0.6F);
            fillCircle(graphics, cx, cy, r, (Math.min(255, alphaValue) << 24) | 0x9FD4FF);
        }

        // 2. 球面：从外到内画同心圆，圆心往左上偏 → 自带明暗
        for (int r = radius; r >= 1; r--) {
            int offset = (int) ((radius - r) * 0.30F);
            float t = r / (float) radius;

            int edge = lerpColor(0xFF0A1130, 0xFF3E6BD8, brightness);
            int core = lerpColor(0xFF16224A, 0xFFDCEBFF, brightness);
            int color = lerpColor(edge, core, 1.0F - t);

            fillCircle(graphics, cx - offset, cy - offset, r, 0xFF000000 | (color & 0x00FFFFFF));
        }

        // 3. 内部游动的星点（亮度越高越明显）
        int starAlpha = (int) (60 + 150 * brightness);

        for (int i = 0; i < 7; i++) {
            double angle = time * 0.35D + i * (Math.PI * 2.0D / 7.0D);
            double distance = radius * (0.20D + 0.26D * ((i % 3) + 1) / 3.0D);
            int sx = (int) (cx + Math.cos(angle) * distance);
            int sy = (int) (cy + Math.sin(angle) * distance * 0.9D);

            graphics.fill(sx, sy, sx + 2, sy + 2, (Math.min(255, starAlpha) << 24) | 0xFFFFFF);
            graphics.fill(sx - 1, sy + 1, sx + 3, sy + 2, (Math.min(255, starAlpha / 3) << 24) | 0xBFE0FF);
        }

        // 4. 球内星云涡（两条淡弧，让球心不空）
        int swirlAlpha = (int) (10 + 46 * brightness);
        drawArc(graphics, cx - 2, cy + 2, Math.max(4, radius - radius / 4), 120, 240,
                (Math.min(255, swirlAlpha) << 24) | 0xBFE0FF);
        drawArc(graphics, cx + 3, cy - 1, Math.max(3, radius / 2), 300, 420,
                (Math.min(255, swirlAlpha / 2) << 24) | 0x9FD4FF);

        // 5. 左上高光（几层逐渐收缩，边缘才不生硬）
        int highlightAlpha = (int) (40 + 120 * brightness);
        int hx = cx - radius / 3;
        int hy = cy - radius / 3;

        for (int layer = 4; layer >= 1; layer--) {
            int rx = Math.max(2, radius / 3) * layer / 4;
            int ry = Math.max(2, radius / 6) * layer / 4;
            int alphaValue = Math.min(255, highlightAlpha * (5 - layer) / 4);
            fillEllipse(graphics, hx, hy, Math.max(1, rx), Math.max(1, ry),
                    (alphaValue << 24) | 0xFFFFFF);
        }

        // 6. 右下反光弧（贴着球缘）
        drawArc(graphics, cx, cy, radius - 2, 20, 110,
                (Math.min(255, (int) (30 + 90 * brightness)) << 24) | 0xCFE6FF);

        // 7. 球体外框
        drawRing(graphics, cx, cy, radius, (0x66 << 24) | 0x9FD4FF);

        // 8. 悬停提示环（够星子时金色，不够时灰蓝）
        if (hovered) {
            drawRing(graphics, cx, cy, radius + 6,
                    payload != null && payload.canTap() ? 0xAAFFE066 : 0x66A8B4D8);
        }
    }

    /** 球外一圈灌注进度弧：从正上方顺时针长出来，长满就灌满了 */
    private void drawChargeRing(GuiGraphics graphics, int cx, int cy, int radius) {
        if (charge > 0.01F) {
            int end = (int) (360 * charge);
            drawArcSweep(graphics, cx, cy, radius + 10, -90, -90 + end,
                    ((int) (120 + 135 * charge) << 24) | 0xFFE9A8, 2);
        }

        // 条件不满足时点一下的红色反馈
        if (denyFlash > 0.01F) {
            int alphaValue = (int) (200 * denyFlash);
            drawRing(graphics, cx, cy, radius + 3, (alphaValue << 24) | 0xFF6A6A);
        }
    }

    private void drawTexts(GuiGraphics graphics, int cx, int cy, int radius) {
        int level = payload.level();
        boolean ready = payload.ready();
        boolean canTap = payload.canTap();

        // ---------- 顶部标题条 ----------
        graphics.fill(0, 0, this.width, HEADER_HEIGHT - 2, 0x66000000);
        graphics.fill(0, HEADER_HEIGHT - 2, this.width, HEADER_HEIGHT - 1, 0x66FFE9A8);

        String title = ready ? "成神之球 · 已成神" : "成神之球";
        graphics.drawCenteredString(this.font, title, this.width / 2, 12, 0xFFFFE9A8);
        graphics.drawCenteredString(this.font, "禁咒之后 · 星子灌注 · 无限成长",
                this.width / 2, 28, 0xFF8FA0C8);

        // ---------- 球下方数据块（等级 → 进度条 → 星子 → 魔力加成，固定行距不重叠） ----------
        // 顶边钉在"提示条上方"，球再大也不会把这一块推进提示条里
        int levelY = dataTop();
        drawCenteredClipped(graphics, "神性 " + level + " 级", levelY,
                ready ? 0xFFFFD75E : 0xFFDCE6FF, 12);

        int barWidth = Math.min(220, this.width - 48);
        int barHeight = 8;
        int barX = cx - barWidth / 2;
        int barY = levelY + 16;
        int perTap = Math.max(1, payload.starsPerTap());
        int current = Math.min(payload.stars(), perTap);

        graphics.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + barHeight + 1, 0xAA0A0F22);
        graphics.fill(barX, barY, barX + barWidth, barY + barHeight, 0xFF1B2440);

        int filled = barWidth * current / perTap;
        graphics.fill(barX, barY, barX + filled, barY + barHeight,
                canTap ? 0xFF9FE8FF : 0xFF5A6FA8);

        // 灌注进度直接压在进度条上，玩家能看见"球在填满"
        if (charge > 0.01F) {
            graphics.fill(barX, barY, barX + (int) (barWidth * charge), barY + barHeight,
                    (0xCC << 24) | 0xFFE9A8);
        }

        drawCenteredClipped(graphics,
                "星子 " + payload.stars() + " / " + perTap + "   （" + payload.elementName() + "）",
                barY + 13, 0xFFB9C4E6, 12);

        // "成神条件已达成"交给顶部标题和底部状态条说，这里只显示数值，避免一行太长溢出
        drawCenteredClipped(graphics, "魔力上限加成 +" + payload.manaBonus(), barY + 26,
                ready ? 0xFFFFD75E : 0xFF8FA0C8, 12);

        // ---------- 底部提示条（两行，各占各的 y，不再和按钮/数据挤在一起） ----------
        int footerTop = footerTop();
        graphics.fill(0, footerTop, this.width, this.height, 0x77000000);
        graphics.fill(0, footerTop, this.width, footerTop + 1, 0x44FFE9A8);

        String status;
        int statusColor;

        if (!payload.canPour()) {
            status = payload.hint();
            statusColor = 0xFFFFB05A;
        } else if (doneSeconds > 0.0F) {
            status = "灌注完成 · 神性 +1（现在是 " + level + " 级）";
            statusColor = 0xFFFFD75E;
        } else if (pressing) {
            status = "灌注中… " + (int) (charge * 100) + "%（松手会中断）";
            statusColor = 0xFFFFE9A8;
        } else if (payload.missingStars() > 0) {
            status = "星子不足：还差 " + payload.missingStars() + " 颗（回面板凝练，攒够再来）";
            statusColor = 0xFFFFB05A;
        } else {
            status = "长按水晶球：献祭 " + perTap + " 星子 → 神性 +1";
            statusColor = 0xFF9FE8FF;
        }

        // 提示条可能只有 56 高，两行分别贴 +8 / +28，第二行也不会掉出屏幕
        drawCenteredClipped(graphics, status, footerTop + 8, statusColor, 150);
        drawCenteredClipped(graphics, "按住左键灌注（松手中断） · Esc 返回",
                footerTop + 28, 0xFF6D7799, 150);
    }

    /** 居中画一行字；太宽就用"…"截断，免得长数字把字挤出屏幕 */
    private void drawCenteredClipped(GuiGraphics graphics, String text, int y, int color, int reserved) {
        int maxWidth = this.width - reserved * 2;

        if (maxWidth > 24 && this.font.width(text) > maxWidth) {
            String ellipsis = "…";
            String cut = text;

            while (cut.length() > 1 && this.font.width(cut + ellipsis) > maxWidth) {
                cut = cut.substring(0, cut.length() - 1);
            }

            text = cut + ellipsis;
        }

        graphics.drawCenteredString(this.font, text, this.width / 2, y, color);
    }

    private boolean isInsideOrb(int mouseX, int mouseY, int cx, int cy, int radius) {
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        return dx * dx + dy * dy <= (double) radius * radius;
    }

    // =====================================================================
    // 绘制小工具
    // =====================================================================

    private void fillCircle(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
            graphics.fill(cx - dx, cy + dy, cx + dx, cy + dy + 1, color);
        }
    }

    private void fillEllipse(GuiGraphics graphics, int cx, int cy, int rx, int ry, int color) {
        for (int dy = -ry; dy <= ry; dy++) {
            double ratio = 1.0D - (double) dy * dy / ((double) ry * ry);
            if (ratio <= 0.0D) {
                continue;
            }

            int dx = (int) (rx * Math.sqrt(ratio));
            graphics.fill(cx - dx, cy + dy, cx + dx, cy + dy + 1, color);
        }
    }

    private void drawRing(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int degree = 0; degree < 360; degree += 4) {
            double radians = Math.toRadians(degree);
            int x = (int) Math.round(cx + Math.cos(radians) * radius);
            int y = (int) Math.round(cy + Math.sin(radians) * radius);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private void drawArc(GuiGraphics graphics, int cx, int cy, int radius,
                         int fromDegree, int toDegree, int color) {
        for (int degree = fromDegree; degree <= toDegree; degree += 2) {
            double radians = Math.toRadians(degree);
            int x = (int) Math.round(cx + Math.cos(radians) * radius);
            int y = (int) Math.round(cy + Math.sin(radians) * radius);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    /** 带线宽的弧（灌注进度环用） */
    private void drawArcSweep(GuiGraphics graphics, int cx, int cy, int radius,
                              int fromDegree, int toDegree, int color, int thickness) {
        for (int degree = fromDegree; degree <= toDegree; degree++) {
            double radians = Math.toRadians(degree);
            int x = (int) Math.round(cx + Math.cos(radians) * radius);
            int y = (int) Math.round(cy + Math.sin(radians) * radius);

            for (int t = 0; t < thickness; t++) {
                graphics.fill(x, y + t, x + 1, y + t + 1, color);
            }
        }
    }

    private void softGlow(GuiGraphics graphics, int cx, int cy, int radius, int argb) {
        int baseAlpha = (argb >>> 24) & 0xFF;
        int rgb = argb & 0x00FFFFFF;

        for (int layer = 7; layer >= 1; layer--) {
            int r = radius * layer / 7;
            int alphaValue = baseAlpha * (8 - layer) / 7;
            fillCircle(graphics, cx, cy, r, (alphaValue << 24) | rgb);
        }
    }

    private static int lerpColor(int from, int to, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int mixColor(int base, int other, float ratio) {
        int r = (int) (((base >> 16) & 0xFF) * (1 - ratio) + ((other >> 16) & 0xFF) * ratio);
        int g = (int) (((base >> 8) & 0xFF) * (1 - ratio) + ((other >> 8) & 0xFF) * ratio);
        int b = (int) ((base & 0xFF) * (1 - ratio) + (other & 0xFF) * ratio);
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    // =====================================================================
    // 交互：长按才灌注，点一下不算
    // =====================================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button != 0 || payload == null) {
            return false;
        }

        if (!isInsideOrb((int) mouseX, (int) mouseY, orbCenterX(), orbCenterY(), orbRadius())) {
            return false;
        }

        if (payload.canTap()) {
            // 按下去只是"开始灌注"，真正的献祭要按满 HOLD_SECONDS 秒
            pressing = true;
            holdSeconds = 0.0F;
        } else {
            // 星子不够 / 还没到禁咒：红圈提示一下，别让玩家以为点了没反应
            denyFlash = 1.0F;
            doneSeconds = 0.0F;
        }

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // 松手 = 中断，进度条会快速退回去（已经灌满的那一次除外，它在 completePour 里就结束了）
            pressing = false;
            holdSeconds = 0.0F;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        // 按住后把鼠标拖出球外就中断，避免"按着不放挂机"
        if (button == 0 && pressing
                && !isInsideOrb((int) mouseX, (int) mouseY, orbCenterX(), orbCenterY(), orbRadius())) {
            pressing = false;
            holdSeconds = 0.0F;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
