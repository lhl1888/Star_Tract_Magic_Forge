package com.startractmagic.client;

import com.startractmagic.core.ElementColors;
import com.startractmagic.core.MagicElement;
import com.startractmagic.network.MagePanelActionPayload;
import com.startractmagic.network.MagePanelPayload;
import com.startractmagic.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 法师面板界面（v2：全屏元素法阵背景 + 自绘按钮）。
 *
 * <p>版式从上到下：标题（带系色装饰线）→ 信息行 → 系别排 → 第一排 → 第二排 → 第三排（突破/成神之球）
 * → 底部提示与快捷键说明。</p>
 *
 * <p>背景是每个系一张"星空 + 法阵 + 双手托举"的贴图（{@code textures/gui/panel_<系>.png}），
 * 由服务端发来的 {@code element} 字段决定用哪张；面板本身只画一层很淡的暗罩，
 * 让法阵从后面透出来，按钮则用该系的主色描边。</p>
 *
 * <p>界面不做任何判断：按钮亮不亮、文字是什么、缺什么条件，全部由服务端算好发过来。</p>
 */
public class MagePanelScreen extends Screen {

    private static final int MARGIN = 16;
    private static final int LINE_HEIGHT = 12;
    /** 信息行从面板顶部往下多少像素开始画 */
    private static final int LINES_TOP = 34;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_GAP = 6;
    /** 面板底部留给"提示语 + 快捷键说明"的高度 */
    private static final int FOOTER_HEIGHT = 54;

    private MagePanelPayload payload;

    /** 当前系的强调色（按钮描边、装饰线、标题下的细线都用它） */
    private int accent = 0xFF9FD4FF;

    public MagePanelScreen(MagePanelPayload payload) {
        super(Component.literal("法师面板"));
        this.payload = payload;
        refreshAccent();
    }

    /** 服务端发来新数据：换掉内容并重建按钮（加点、凝练、切系后数字会立刻刷新） */
    public void apply(MagePanelPayload payload) {
        this.payload = payload;
        refreshAccent();

        this.clearWidgets();
        this.init();
    }

    private void refreshAccent() {
        accent = 0xFF9FD4FF;

        if (payload == null) {
            return;
        }

        MagicElement element = MagicElement.byName(payload.element());

        if (element != null) {
            // 往白里提亮一点：暗影 0x4A2E6B 这种深色直接当描边会看不见
            accent = 0xFF000000 | brighten(ElementColors.rgb(element), 0.28F);
        }
    }

    /** 把颜色按 ratio 往白色混（ratio 0~1） */
    private static int brighten(int rgb, float ratio) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        r = (int) (r + (255 - r) * ratio);
        g = (int) (g + (255 - g) * ratio);
        b = (int) (b + (255 - b) * ratio);

        return (r << 16) | (g << 8) | b;
    }

    // =====================================================================
    // 尺寸
    // =====================================================================

    private int panelWidth() {
        return Math.max(280, Math.min(404, this.width - 32));
    }

    private int panelHeight() {
        int lineCount = payload == null ? 8 : payload.lines().size();
        return LINES_TOP + lineCount * LINE_HEIGHT + 10
                + 4 * (BUTTON_HEIGHT + BUTTON_GAP) + FOOTER_HEIGHT;
    }

    private int panelLeft() {
        return (this.width - panelWidth()) / 2;
    }

    /** 面板整体略往上偏一点：背景图里的双手在画面下方，别把按钮压到手背上 */
    private int panelTop() {
        return Math.max(8, (this.height - panelHeight()) / 2 - 8);
    }

    // =====================================================================
    // 按钮
    // =====================================================================

    @Override
    protected void init() {
        super.init();

        if (payload == null) {
            return;
        }

        int left = panelLeft();
        int top = panelTop();

        int innerWidth = panelWidth() - MARGIN * 2;
        int columnWidth = (innerWidth - MARGIN) / 2;

        int lineCount = payload.lines().size();
        int rowY = top + LINES_TOP + lineCount * LINE_HEIGHT + 8;

        // 系别切换排：< 上一个系 ｜ 星图 ｜ 下一个系 >
        int triad = (innerWidth - BUTTON_GAP * 2) / 3;
        addButton(left + MARGIN, rowY, triad, MagePanelPayload.ACTION_ELEMENT_PREV, false);
        addButton(left + MARGIN + triad + BUTTON_GAP, rowY, triad, MagePanelPayload.ACTION_STAR_MAP, true);
        addButton(left + MARGIN + (triad + BUTTON_GAP) * 2, rowY, triad,
                MagePanelPayload.ACTION_ELEMENT_NEXT, false);

        // 第一排：凝练星子 ｜ 点满加点
        rowY += BUTTON_HEIGHT + BUTTON_GAP;
        addButton(left + MARGIN, rowY, columnWidth, MagePanelPayload.ACTION_CONDENSE, false);
        addButton(left + MARGIN + columnWidth + MARGIN, rowY, columnWidth,
                MagePanelPayload.ACTION_ADD_POINT, false);

        // 第二排：解锁下一阶 ｜ 觉醒概率预览
        rowY += BUTTON_HEIGHT + BUTTON_GAP;
        addButton(left + MARGIN, rowY, columnWidth, MagePanelPayload.ACTION_UNLOCK_TIER, false);
        addButton(left + MARGIN + columnWidth + MARGIN, rowY, columnWidth,
                MagePanelPayload.ACTION_AWAKEN_PREVIEW, false);

        // 第三排：突破 / 成神之球（整行宽的主行动按钮）
        rowY += BUTTON_HEIGHT + BUTTON_GAP;

        int godOrb = MagePanelPayload.ACTION_GOD_ORB;
        boolean useGodOrb = !payload.actionLabel(godOrb).isEmpty();
        int rowAction = useGodOrb ? godOrb : MagePanelPayload.ACTION_ADVANCE;

        addButton(left + MARGIN, rowY, innerWidth, rowAction, true);
    }

    private void addButton(int x, int y, int width, int action, boolean primary) {
        PanelButton button = new PanelButton(x, y, width, BUTTON_HEIGHT, action, primary);
        button.active = payload.isEnabled(action);
        button.visible = payload.actionLabel(action) != null && !payload.actionLabel(action).isEmpty();
        addRenderableWidget(button);
    }

    /** 把按钮动作发给服务端（后续刷新或开考验都由服务端决定） */
    private void send(int action) {
        ModNetwork.sendToServer(new MagePanelActionPayload(action));
    }

    /**
     * 自绘按钮：深色半透明底 + 系色描边 + 左侧强调条，悬停时整块提亮。
     *
     * <p>不用原版 Button 是为了不画那张灰色贴图——它和"星空法阵"背景完全不搭。</p>
     */
    private class PanelButton extends AbstractWidget {

        private final int action;
        private final boolean primary;

        PanelButton(int x, int y, int width, int height, int action, boolean primary) {
            super(x, y, width, height, Component.literal(payload.actionLabel(action)));
            this.action = action;
            this.primary = primary;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (this.active) {
                send(this.action);
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();

            boolean on = this.active;
            boolean hover = on && this.isHoveredOrFocused();

            int bright = accent & 0x00FFFFFF;

            // 底：可点 → 深紫黑半透明；不可点 → 更暗，像"凹进去"
            int bg;
            if (!on) {
                bg = 0xB2080712;
            } else if (primary) {
                bg = hover ? 0xE6241A3C : 0xCC1A1230;
            } else {
                bg = hover ? 0xDD171029 : 0xC40D0A1E;
            }

            graphics.fill(x, y, x + w, y + h, bg);

            // 主行动按钮：上下一层系色渐隐，做出"发光"的感觉
            if (primary && on) {
                graphics.fill(x, y, x + w, y + 1, (hover ? 0xFF : 0xAA) << 24 | bright);
                graphics.fill(x, y + h - 1, x + w, y + h, 0x66 << 24 | bright);
            }

            // 左侧强调条（主行动按钮整条更亮）
            int bar = on ? (primary ? 0xFF : 0xCC) : 0x33;
            graphics.fill(x, y, x + 3, y + h, (bar << 24) | bright);

            // 描边：可用时是系色，不可用时是灰紫
            int edge = on ? ((hover ? 0xFF : 0x99) << 24 | bright) : 0x552A2740;
            drawOutline(graphics, x, y, w, h, edge);

            // 悬停时在框外再描一圈更淡的，等于"外发光"
            if (hover) {
                drawOutline(graphics, x - 1, y - 1, w + 2, h + 2, 0x44 << 24 | bright);
            }

            // 主行动按钮两端的小菱形装饰
            if (primary) {
                int dy = y + h / 2;
                int dot = on ? (hover ? 0xFF : 0xCC) : 0x44;
                graphics.fill(x + 10, dy - 1, x + 13, dy + 1, (dot << 24) | bright);
                graphics.fill(x + w - 13, dy - 1, x + w - 10, dy + 1, (dot << 24) | bright);
            }

            int textColor;
            if (!on) {
                textColor = 0xFF5B6178;
            } else if (hover) {
                textColor = 0xFFFFFFFF;
            } else {
                textColor = primary ? 0xFFFFF0C0 : 0xFFE6EBFF;
            }

            String label = this.getMessage().getString();
            graphics.drawCenteredString(MagePanelScreen.this.font, label,
                    x + w / 2 + 1, y + (h - 8) / 2, textColor);
        }

        private void drawOutline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
            graphics.fill(x, y, x + w, y + 1, color);
            graphics.fill(x, y + h - 1, x + w, y + h, color);
            graphics.fill(x, y, x + 1, y + h, color);
            graphics.fill(x + w - 1, y, x + w, y + h, color);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    // =====================================================================
    // 绘制
    // =====================================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics);

        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();

        drawPanelFrame(graphics, left, top, right, bottom);

        // 标题 + 系色装饰线
        graphics.drawCenteredString(this.font,
                payload == null ? "法师面板" : payload.title(),
                this.width / 2, top + 12, 0xFFFFF1C4);

        int barWidth = 88;
        graphics.fill(this.width / 2 - barWidth, top + 24, this.width / 2 + barWidth, top + 25,
                0x99 << 24 | (accent & 0x00FFFFFF));
        graphics.fill(this.width / 2 - barWidth / 2, top + 24, this.width / 2 + barWidth / 2, top + 25,
                accent);

        // 信息行（带阴影：背景是法阵，不加阴影会看不清）
        if (payload != null) {
            int lineY = top + LINES_TOP;
            int maxWidth = panelWidth() - MARGIN * 2;

            for (String line : payload.lines()) {
                drawClippedLine(graphics, line, left + MARGIN, lineY, 0xFFE2E7F8, maxWidth);
                lineY += LINE_HEIGHT;
            }

            String hint = payload.hint();

            if (hint != null && !hint.isEmpty()) {
                drawCenteredClipped(graphics, hint, this.width / 2, bottom - 34,
                        0xFFFFE066, panelWidth() - MARGIN * 2);
            }
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawString(this.font, "Esc 关闭   ·   再按 K 刷新数值   ·   < > 切系",
                left + MARGIN, bottom - 17, 0xFF8890A8, false);
    }

    /** 左对齐画一行；超出面板宽度就用"…"截断（19 系全觉醒时"系别"那行会很长） */
    private void drawClippedLine(GuiGraphics graphics, String text, int x, int y,
                                 int color, int maxWidth) {
        graphics.drawString(this.font, clip(text, maxWidth), x, y, color, true);
    }

    private void drawCenteredClipped(GuiGraphics graphics, String text, int cx, int y,
                                     int color, int maxWidth) {
        String draw = clip(text, maxWidth);
        graphics.drawCenteredString(this.font, draw, cx, y, color);
    }

    private String clip(String text, int maxWidth) {
        if (maxWidth <= 24 || this.font.width(text) <= maxWidth) {
            return text;
        }

        String cut = text;

        while (cut.length() > 1 && this.font.width(cut + "…") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }

        return cut + "…";
    }

    /** 全屏背景：该系的法阵贴图 + 暗罩（保证文字能读） */
    private void drawBackdrop(GuiGraphics graphics) {
        ResourceLocation texture = panelTexture();

        // 整张图拉伸铺满屏幕
        graphics.blit(texture, 0, 0, 0, 0, this.width, this.height, this.width, this.height);

        // 上暗下更暗：法阵保留氛围，文字区域压得住（太重的话法阵就看不见了）
        graphics.fillGradient(0, 0, this.width, this.height, 0x88000000, 0xBB050308);

        // 面板正后方再加一层柔和的暗块（不是实心框，四周留出法阵的光）
        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();

        graphics.fill(left - 24, top - 12, right + 24, bottom + 12, 0x55000000);
        graphics.fill(left, top, right, bottom, 0x8C000000);
    }

    private ResourceLocation panelTexture() {
        String id = "light";

        if (payload != null && payload.element() != null && !payload.element().isEmpty()) {
            id = payload.element().toLowerCase(java.util.Locale.ROOT);
        }

        return new ResourceLocation("star_tract_magic", "textures/gui/panel_" + id + ".png");
    }

    /** 面板边框：四条细线 + 四角小折角，颜色跟着系走 */
    private void drawPanelFrame(GuiGraphics graphics, int left, int top, int right, int bottom) {
        int bright = accent & 0x00FFFFFF;

        graphics.fill(left, top, right, top + 1, 0x88 << 24 | bright);
        graphics.fill(left, bottom - 1, right, bottom, 0x55 << 24 | bright);
        graphics.fill(left, top, left + 1, bottom, 0x44 << 24 | bright);
        graphics.fill(right - 1, top, right, bottom, 0x44 << 24 | bright);

        // 四角折角
        int len = 16;
        graphics.fill(left, top, left + len, top + 2, accent);
        graphics.fill(left, top, left + 2, top + len, accent);
        graphics.fill(right - len, top, right, top + 2, accent);
        graphics.fill(right - 2, top, right, top + len, accent);
        graphics.fill(left, bottom - 2, left + len, bottom, accent);
        graphics.fill(left, bottom - len, left + 2, bottom, accent);
        graphics.fill(right - len, bottom - 2, right, bottom, accent);
        graphics.fill(right - 2, bottom - len, right, bottom, accent);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 界面开着时再按一次 K = 让服务端重发一份数据（刷新数字/按钮）
        if (MageKeybinds.OPEN_PANEL.matches(keyCode, scanCode)) {
            send(MagePanelActionPayload.ACTION_OPEN);
            return true;
        }

        // 键盘也能切系：← / → （A / D 会冲突走动，这里只用方向键）
        if (keyCode == 263) { // GLFW_KEY_LEFT
            send(MagePanelPayload.ACTION_ELEMENT_PREV);
            return true;
        }

        if (keyCode == 262) { // GLFW_KEY_RIGHT
            send(MagePanelPayload.ACTION_ELEMENT_NEXT);
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        // 不暂停：面板开着时魔能照样恢复，数字才是活的
        return false;
    }
}
