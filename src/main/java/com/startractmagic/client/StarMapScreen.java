package com.startractmagic.client;

import com.startractmagic.core.ElementColors;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import com.startractmagic.core.StarMapLayout;
import com.startractmagic.network.ModNetwork;
import com.startractmagic.network.StarMapActionPayload;
import com.startractmagic.network.StarMapPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Random;

/**
 * 星图界面（把星子嵌进星轨 / 星图 / 星座 / 星宫 / 星宿）。
 *
 * <p>画面全部程序化绘制，不依赖任何贴图：
 * 深空渐变 → 几团带系色的星云 → 天文刻度圈 → 星尘 → 连线 → 星子。
 * 主色调跟着"当前系"走（火系橙、冰系青蓝、雷系电蓝…见 {@code core/ElementColors}），
 * 所以同一个界面换个系，气质也不一样。</p>
 *
 * <p>节点坐标来自 {@code core/StarMapLayout}（服务端客户端同一份），
 * 界面只需要服务端发来的数字（几个节点、点亮到第几颗）。</p>
 */
public class StarMapScreen extends Screen {

    /** 星图绘制区四周留白（给顶部标题条和底部按钮条让位置） */
    private static final int AREA_TOP = 56;
    private static final int AREA_BOTTOM = 96;
    private static final int AREA_SIDE = 58;

    /** 底部提示条高度：操作说明行 + 状态提示行 + 按钮行，三行各占各的 */
    private static final int FOOTER_HEIGHT = 84;

    /** 点星子的判定半径（像素） */
    private static final int HIT_RADIUS = 11;

    /** 背景星尘数量 */
    private static final int DUST_COUNT = 220;

    private StarMapPayload payload;

    private float[] nodeX = new float[0];
    private float[] nodeY = new float[0];
    private int[] links = new int[0];

    /** 当前系的主色（0xRRGGBB） */
    private int accent = 0x9FD4FF;

    /** 背景星尘（固定种子，每次打开位置一样；闪烁靠时间算） */
    private final float[] dustX = new float[DUST_COUNT];
    private final float[] dustY = new float[DUST_COUNT];
    private final float[] dustPhase = new float[DUST_COUNT];
    private final float[] dustSize = new float[DUST_COUNT];

    private EditBox countBox;
    /** 记住玩家输入的数量，服务端刷新数据后不会被重置成默认值 */
    private String pendingCount = "7";

    /**
     * 当前"在看"的境界序号。
     *
     * <p>等于玩家自己的境界时是正常玩法；用顶部的「< / >」切换后就是<b>只读预览</b>：
     * 只画那个境界的图形和参数，不能点亮、不能填充。</p>
     */
    private int previewStage;

    public StarMapScreen(StarMapPayload payload) {
        super(Component.literal("星图"));
        this.payload = payload;

        Random random = new Random(20261221L);
        for (int i = 0; i < DUST_COUNT; i++) {
            dustX[i] = random.nextFloat();
            dustY[i] = random.nextFloat();
            dustPhase[i] = random.nextFloat() * (float) Math.PI * 2.0F;
            dustSize[i] = random.nextFloat() < 0.9F ? 1.0F : 2.0F;
        }

        refreshAccent();
        this.previewStage = payload.stageIndex();
    }

    /** 服务端发来新数据（点亮、填充、切换后刷新画面） */
    public void apply(StarMapPayload payload) {
        if (this.countBox != null) {
            this.pendingCount = this.countBox.getValue();
        }

        this.payload = payload;
        refreshAccent();

        // 服务端刷新 = 刚刚做了操作，预览状态跟着回到自己的境界
        this.previewStage = payload.stageIndex();

        this.clearWidgets();
        this.init();
    }

    /** 正在看别人的境界（只读预览） */
    private boolean isPreviewing() {
        return payload != null && previewStage != payload.stageIndex();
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

        if (payload == null) {
            return;
        }

        this.previewStage = Math.max(0, Math.min(previewStage, MagicStage.values().length - 1));

        rebuildNodes();
        buildTopBar();
        buildBottomBar();
    }

    /** 按"当前在看的境界"重新算一遍节点屏幕坐标（图形本身是本地根据境界算的，不用问服务端） */
    private void rebuildNodes() {
        MagicStage stage = stageOf(previewStage);
        float[] raw = StarMapLayout.positions(stage);

        int count = StarMapLayout.nodeCount(stage);

        this.nodeX = new float[count];
        this.nodeY = new float[count];
        this.links = StarMapLayout.links(stage);

        int areaWidth = this.width - AREA_SIDE * 2;
        int areaHeight = this.height - AREA_TOP - AREA_BOTTOM;

        for (int i = 0; i < count && i * 2 + 1 < raw.length; i++) {
            nodeX[i] = AREA_SIDE + raw[i * 2] * areaWidth;
            nodeY[i] = AREA_TOP + raw[i * 2 + 1] * areaHeight;
        }
    }

    /** 顶部左右两颗按钮：查看上一个 / 下一个境界的形态（只读预览） */
    private void buildTopBar() {
        MagicStage[] stages = MagicStage.values();
        int y = 6;
        int buttonWidth = 88;

        MagicStage previous = previewStage > 0 ? stages[previewStage - 1] : null;
        MagicStage next = previewStage < stages.length - 1 ? stages[previewStage + 1] : null;

        Button prevButton = Button.builder(
                        Component.literal(previous == null ? "< 已是第一阶" : "< " + previous.getDisplayName()),
                        button -> {
                            if (previewStage > 0) {
                                previewStage--;
                                refreshPreview();
                            }
                        })
                .bounds(10, y, buttonWidth, 18)
                .build();
        prevButton.active = previous != null;
        addRenderableWidget(prevButton);

        Button nextButton = Button.builder(
                        Component.literal(next == null ? "已是最高阶 >" : next.getDisplayName() + " >"),
                        button -> {
                            if (previewStage < stages.length - 1) {
                                previewStage++;
                                refreshPreview();
                            }
                        })
                .bounds(this.width - buttonWidth - 10, y, buttonWidth, 18)
                .build();
        nextButton.active = next != null;
        addRenderableWidget(nextButton);
    }

    /** 切阶后重建坐标和底部按钮状态（图形本地算，不用问服务端） */
    private void refreshPreview() {
        rebuildNodes();

        this.clearWidgets();
        this.init();
    }

    /** 底部一排：[数量输入] [填充] [全部填满] [关闭] */
    private void buildBottomBar() {
        int y = this.height - 36;
        boolean interactive = !isPreviewing();
        int boxWidth = 40;
        int fillWidth = 74;
        int allWidth = 84;
        int closeWidth = 56;
        int gap = 6;

        int total = boxWidth + fillWidth + allWidth + closeWidth + gap * 3;
        int x = (this.width - total) / 2;

        this.countBox = new EditBox(this.font, x, y, boxWidth, 18, Component.literal("数量"));
        this.countBox.setMaxLength(4);
        this.countBox.setFilter(text -> text.isEmpty() || text.matches("\\d{1,4}"));
        this.countBox.setValue(pendingCount);
        this.countBox.setEditable(interactive);
        addRenderableWidget(this.countBox);

        x += boxWidth + gap;
        Button fillButton = Button.builder(Component.literal("填充"), button -> {
                    int value = parseCount();
                    if (value > 0) {
                        send(StarMapActionPayload.ACTION_FILL, value);
                    }
                })
                .bounds(x, y, fillWidth, 20)
                .build();
        fillButton.active = interactive && payload.maxLit() > payload.litNodes();
        addRenderableWidget(fillButton);

        x += fillWidth + gap;
        Button allButton = Button.builder(Component.literal("全部填满"), button ->
                        send(StarMapActionPayload.ACTION_FILL_ALL, 0))
                .bounds(x, y, allWidth, 20)
                .build();
        allButton.active = interactive && payload.maxLit() > payload.litNodes();
        addRenderableWidget(allButton);

        x += allWidth + gap;
        addRenderableWidget(Button.builder(Component.literal("关闭"), button -> this.onClose())
                .bounds(x, y, closeWidth, 20)
                .build());
    }

    private int parseCount() {
        try {
            return Integer.parseInt(this.countBox == null ? "0" : this.countBox.getValue().trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static MagicStage stageOf(int index) {
        MagicStage[] stages = MagicStage.values();
        return stages[Math.max(0, Math.min(index, stages.length - 1))];
    }

    private void send(int action, int value) {
        ModNetwork.sendToServer(new StarMapActionPayload(action, value));
    }

    // =====================================================================
    // 绘制
    // =====================================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        double time = (System.currentTimeMillis() % 1_000_000L) / 1000.0D;

        if (payload == null) {
            graphics.fill(0, 0, this.width, this.height, 0xFF05040E);
            return;
        }

        drawDeepSpace(graphics, time);

        drawAstronomicalRings(graphics);
        drawDust(graphics, time);

        boolean preview = isPreviewing();

        // 预览别人的境界时一律不显示"已点亮"（那个境界的进度不属于现在的你）
        int lit = preview ? 0 : payload.litNodes();
        int maxLit = preview ? nodeX.length : payload.maxLit();

        drawLinks(graphics, lit);

        int hovered = hoveredNode(mouseX, mouseY);
        int nextNode = (!preview && lit < maxLit) ? lit : -1;

        for (int i = 0; i < nodeX.length; i++) {
            boolean isLit = i < lit;

            if (isLit) {
                drawLitStar(graphics, i, time);
            } else {
                drawHollowStar(graphics, i, i == nextNode, time);
            }

            if (i == hovered) {
                drawRing(graphics, (int) nodeX[i], (int) nodeY[i], HIT_RADIUS, 0xFFFFE066, 2);
            }
        }

        drawHeader(graphics);
        drawFooter(graphics);

        // 悬停说明
        if (hovered >= 0) {
            String text;
            if (preview) {
                text = "第 " + (hovered + 1) + " 颗（预览，不可点亮）";
            } else if (hovered < lit) {
                text = "第 " + (hovered + 1) + " 颗：已点亮";
            } else {
                text = "第 " + (hovered + 1) + " 颗：需 " + payload.starsPerNode() + " 星子";
            }

            graphics.drawString(this.font, text, mouseX + 12, mouseY - 6, 0xFFDCE6FF, true);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** 深空底：竖直渐变 + 几团带系色的星云 */
    private void drawDeepSpace(GuiGraphics graphics, double time) {
        int top = 0xFF03030B;
        int bottom = mixColor(0xFF0B0A1C, accent, 0.10F);
        int bands = 32;

        for (int i = 0; i < bands; i++) {
            int y0 = this.height * i / bands;
            int y1 = this.height * (i + 1) / bands + 1;
            graphics.fill(0, y0, this.width, Math.min(y1, this.height),
                    lerpColor(top, bottom, i / (float) (bands - 1)));
        }

        // 星云位置随境界稍微变一下，六个形态各有各的"天际"
        Random random = new Random(913L + previewStage);

        for (int i = 0; i < 3; i++) {
            int cx = (int) (this.width * (0.2D + random.nextDouble() * 0.6D));
            int cy = (int) (this.height * (0.18D + random.nextDouble() * 0.6D));
            int rx = (int) (Math.min(this.width, this.height) * (0.22D + random.nextDouble() * 0.12D));
            int ry = (int) (rx * (0.62D + random.nextDouble() * 0.3D));

            // 缓慢呼吸，让背景"活"一点（幅度很小，不干扰注意力）
            double breathe = 1.0D + Math.sin(time * 0.35D + i * 1.9D) * 0.06D;
            int tint = (i == 0) ? accent : (i == 1 ? 0x6E7BFF : 0xB06BFF);

            softEllipse(graphics, cx, cy, (int) (rx * breathe), (int) (ry * breathe),
                    tint, i == 0 ? 0x26 : 0x1A);
        }

        // 中心再压一团暗色，保证星子对比度
        softEllipse(graphics, this.width / 2,
                (AREA_TOP + this.height - AREA_BOTTOM) / 2,
                (int) (this.width * 0.34D), (int) (this.height * 0.30D), 0x000000, 0x30);
    }

    /** 天文刻度圈：两个很淡的椭圆 + 中心大弧，做出"星盘"的感觉 */
    private void drawAstronomicalRings(GuiGraphics graphics) {
        int cx = this.width / 2;
        int cy = (AREA_TOP + this.height - AREA_BOTTOM) / 2;
        int rx = (int) (this.width * 0.40D);
        int ry = (int) ((this.height - AREA_TOP - AREA_BOTTOM) * 0.46D);

        for (int scale = 10; scale >= 8; scale--) {
            drawEllipse(graphics, cx, cy, rx * scale / 10, ry * scale / 10, 0x18 + (10 - scale) * 4);
        }

        // 内圈刻度：每 6° 一个小点
        int innerRx = (int) (rx * 0.56D);
        int innerRy = (int) (ry * 0.56D);

        for (int degree = 0; degree < 360; degree += 6) {
            double radians = Math.toRadians(degree);
            int x = (int) Math.round(cx + Math.cos(radians) * innerRx);
            int y = (int) Math.round(cy + Math.sin(radians) * innerRy);
            graphics.fill(x, y, x + 1, y + 1, 0x22FFFFFF);
        }
    }

    private void drawDust(GuiGraphics graphics, double time) {
        for (int i = 0; i < DUST_COUNT; i++) {
            float twinkle = 0.55F + 0.45F * (float) Math.sin(time * 1.3D + dustPhase[i]);
            int alpha = (int) (twinkle * 150.0F);

            int x = (int) (dustX[i] * this.width);
            int y = (int) (dustY[i] * this.height);
            int size = (int) dustSize[i];

            graphics.fill(x, y, x + size, y + size, (Math.min(255, alpha) << 24) | 0xFFFFFF);
        }
    }

    private void drawLinks(GuiGraphics graphics, int lit) {
        for (int i = 0; i + 1 < links.length; i += 2) {
            int a = links[i];
            int b = links[i + 1];

            if (a >= nodeX.length || b >= nodeX.length) {
                continue;
            }

            if (Math.max(a, b) < lit) {
                // 已点亮的连线：主光 + 两侧淡光晕
                drawLine(graphics, nodeX[a], nodeY[a], nodeX[b], nodeY[b], 1, alpha(accent, 0xB4));
                drawLine(graphics, nodeX[a] - 1, nodeY[a] - 1, nodeX[b] - 1, nodeY[b] - 1,
                        1, alpha(accent, 0x28));
                drawLine(graphics, nodeX[a] + 1, nodeY[a] + 1, nodeX[b] + 1, nodeY[b] + 1,
                        1, alpha(accent, 0x28));
            } else {
                // 未点亮：虚线，暗示"还没铺好的轨道"
                drawDashedLine(graphics, nodeX[a], nodeY[a], nodeX[b], nodeY[b],
                        alpha(accent, 0x3A));
            }
        }
    }

    /** 已点亮的星子：系色光晕 + 白核 + 长短不一的十字星芒 */
    private void drawLitStar(GuiGraphics graphics, int index, double time) {
        int cx = (int) nodeX[index];
        int cy = (int) nodeY[index];

        float twinkle = 0.82F + 0.18F * (float) Math.sin(time * 1.9D + index * 1.7D);
        int outer = (int) (11 * twinkle) + 4;

        for (int layer = outer; layer >= 1; layer--) {
            float ratio = 1.0F - layer / (float) outer;
            int alphaValue = (int) (70.0F * ratio * ratio * twinkle) + 4;
            fillCircle(graphics, cx, cy, layer, alpha(accent, Math.min(255, alphaValue)));
        }

        // 白核
        fillCircle(graphics, cx, cy, 2, 0xFFFFFFFF);

        // 十字星芒：主芒较长，副芒较短，长度按序号错开，看起来更自然
        int main = (int) (7 * twinkle) + 5 + (index % 3);
        int sub = main / 2;

        graphics.fill(cx - main, cy, cx + main + 1, cy + 1, 0x8AFFFFFF);
        graphics.fill(cx, cy - main, cx + 1, cy + main + 1, 0x8AFFFFFF);
        graphics.fill(cx - sub, cy - sub, cx - sub + 1, cy - sub + 1, 0x55FFFFFF);
        graphics.fill(cx + sub, cy - sub, cx + sub + 1, cy - sub + 1, 0x55FFFFFF);
        graphics.fill(cx - sub, cy + sub, cx - sub + 1, cy + sub + 1, 0x55FFFFFF);
        graphics.fill(cx + sub, cy + sub, cx + sub + 1, cy + sub + 1, 0x55FFFFFF);
    }

    /** 未点亮的星子：淡色空心环；"下一颗"额外加一圈呼吸光提示可点 */
    private void drawHollowStar(GuiGraphics graphics, int index, boolean isNext, double time) {
        int cx = (int) nodeX[index];
        int cy = (int) nodeY[index];

        drawRing(graphics, cx, cy, 4, alpha(accent, 0x66), 1);
        graphics.fill(cx, cy, cx + 1, cy + 1, alpha(0xFFFFFF, 0x99));

        if (isNext) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(time * 3.2D);
            int radius = 7 + (int) (pulse * 2);
            drawRing(graphics, cx, cy, radius, alpha(0xFFFFFF, (int) (0x40 + 0x50 * pulse)), 1);
        }
    }

    /** 顶部标题区：半透明底条 + 系色下划线（左右两颗切换阶别的按钮由 init 添加） */
    private void drawHeader(GuiGraphics graphics) {
        graphics.fill(0, 0, this.width, 46, 0x66000000);
        graphics.fill(0, 45, this.width, 46, alpha(accent, 0x66));

        MagicStage viewing = stageOf(previewStage);
        boolean preview = isPreviewing();

        String title = StarMapLayout.formName(viewing) + " · " + payload.elementName()
                + " · " + viewing.getDisplayName()
                + (preview ? "   （预览）" : "");
        graphics.drawCenteredString(this.font, title, this.width / 2, 10, 0xFFFFE9A8);

        String secondLine;
        if (preview) {
            secondLine = "预览：节点 " + nodeX.length + " 颗   ·   每颗 "
                    + StarMapLayout.starsPerNode(viewing) + " 星子   ·   境界容量 "
                    + viewing.getStarCapacity() + " 星子";
        } else {
            secondLine = "已点亮 " + payload.litNodes() + " / " + payload.nodeCount()
                    + " 颗   ·   每颗 " + payload.starsPerNode() + " 星子   ·   本境界星子 "
                    + payload.stageStars();
        }

        graphics.drawCenteredString(this.font, secondLine, this.width / 2, 26,
                preview ? 0xFFFFC46B : 0xFFB9C4E6);
    }

    /**
     * 底部提示区：三行各占各的 y（操作说明 / 状态提示 / 按钮），
     * 以前"Esc 返回"和按钮挤在同一行，所以看起来叠在一起。
     */
    private void drawFooter(GuiGraphics graphics) {
        int top = this.height - FOOTER_HEIGHT;
        graphics.fill(0, top, this.width, this.height, 0x77000000);
        graphics.fill(0, top, this.width, top + 1, alpha(accent, 0x44));

        // 第一行：操作说明
        graphics.drawCenteredString(this.font,
                "点击星子点亮   ·   顶部左右按钮看上下阶形态   ·   Esc 返回",
                this.width / 2, top + 8, 0xFF6D7799);

        // 第二行：状态提示（预览时给出醒目的"只看不改"提示）
        String hint = isPreviewing()
                ? "预览模式：这是" + stageOf(previewStage).getDisplayName() + "的形态，回到自己的境界才能点亮"
                : payload.hint();
        graphics.drawCenteredString(this.font, hint, this.width / 2, top + 26,
                isPreviewing() ? 0xFFFFC46B : 0xFF8FA0C8);

        // 第三行：按钮（y 由 buildBottomBar 决定，这里不用画）
    }

    /** 鼠标离哪颗星子最近（在判定半径内就算） */
    private int hoveredNode(int mouseX, int mouseY) {
        int best = -1;
        double bestDistance = (double) HIT_RADIUS * HIT_RADIUS;

        for (int i = 0; i < nodeX.length; i++) {
            double dx = mouseX - nodeX[i];
            double dy = mouseY - nodeY[i];
            double distance = dx * dx + dy * dy;

            if (distance <= bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }

        return best;
    }

    // =====================================================================
    // 绘制小工具
    // =====================================================================

    /** 把 0xRRGGBB 加上透明度 */
    private static int alpha(int rgb, int alphaValue) {
        return ((Math.max(0, Math.min(255, alphaValue)) & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    private void fillCircle(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
            graphics.fill(cx - dx, cy + dy, cx + dx, cy + dy + 1, color);
        }
    }

    private void drawRing(GuiGraphics graphics, int cx, int cy, int radius, int color, int thickness) {
        for (int angle = 0; angle < 360; angle += 4) {
            double radians = Math.toRadians(angle);
            int x = (int) Math.round(cx + Math.cos(radians) * radius);
            int y = (int) Math.round(cy + Math.sin(radians) * radius);

            for (int t = 0; t < thickness; t++) {
                graphics.fill(x + t, y, x + t + 1, y + 1, color);
            }
        }
    }

    private void drawLine(GuiGraphics graphics, float x0, float y0, float x1, float y1,
                          int thickness, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        int steps = (int) Math.max(Math.abs(dx), Math.abs(dy));

        if (steps <= 0) {
            return;
        }

        for (int i = 0; i <= steps; i++) {
            int x = (int) (x0 + dx * i / steps);
            int y = (int) (y0 + dy * i / steps);
            graphics.fill(x, y, x + thickness, y + thickness, color);
        }
    }

    private void drawDashedLine(GuiGraphics graphics, float x0, float y0, float x1, float y1, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        int steps = (int) Math.max(Math.abs(dx), Math.abs(dy));

        if (steps <= 0) {
            return;
        }

        for (int i = 0; i <= steps; i++) {
            if (i % 7 > 3) {
                continue;
            }

            int x = (int) (x0 + dx * i / steps);
            int y = (int) (y0 + dy * i / steps);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    /** 用很淡的椭圆（逐行扫描，2 像素一行省一半开销）叠出星云/刻度圈 */
    private void softEllipse(GuiGraphics graphics, int cx, int cy, int rx, int ry,
                             int rgb, int baseAlpha) {
        int layers = 6;

        for (int layer = layers; layer >= 1; layer--) {
            int currentRx = rx * layer / layers;
            int currentRy = ry * layer / layers;
            int alphaValue = (int) (baseAlpha * (layers - layer + 1) / (float) layers);

            for (int dy = -currentRy; dy <= currentRy; dy += 2) {
                double ratio = 1.0D - (double) dy * dy / ((double) currentRy * currentRy);
                if (ratio <= 0.0D) {
                    continue;
                }

                int dx = (int) (currentRx * Math.sqrt(ratio));
                graphics.fill(cx - dx, cy + dy, cx + dx, cy + dy + 2, alpha(rgb, alphaValue));
            }
        }
    }

    /** 只画椭圆轮廓 */
    private void drawEllipse(GuiGraphics graphics, int cx, int cy, int rx, int ry, int alphaValue) {
        for (int degree = 0; degree < 360; degree += 2) {
            double radians = Math.toRadians(degree);
            int x = (int) Math.round(cx + Math.cos(radians) * rx);
            int y = (int) Math.round(cy + Math.sin(radians) * ry);
            graphics.fill(x, y, x + 1, y + 1, alpha(0xFFFFFF, alphaValue));
        }
    }

    private static int lerpColor(int from, int to, float t) {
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
    // 交互
    // =====================================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button != 0 || payload == null) {
            return false;
        }

        // 预览别人的境界时只读：点星子不点亮，免得"看着 49 颗却点了自己 7 颗"这种错乱
        if (isPreviewing()) {
            return false;
        }

        int hovered = hoveredNode((int) mouseX, (int) mouseY);

        if (hovered >= 0) {
            send(StarMapActionPayload.ACTION_LIGHT, hovered);
            return true;
        }

        return false;
    }

    @Override
    public boolean isPauseScreen() {
        // 不暂停：界面开着时魔能照样恢复
        return false;
    }
}
