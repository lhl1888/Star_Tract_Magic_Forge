import com.startractmagic.core.ElementColors;
import com.startractmagic.core.MagicElement;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * 法师面板 v2 效果预览（纯 Java，不依赖 Minecraft）。
 *
 * <p>用真实的背景贴图（{@code textures/gui/panel_<系>.png}）按 MagePanelScreen 的版式重画一遍，
 * 用来在进游戏之前确认：背景铺满、暗罩够不够、按钮描边和文字能不能看清。</p>
 *
 * <p>用法（工程根目录，先编译 core）：
 * javac -encoding UTF-8 -d tools\out tools\MagePanelPreview.java src\main\java\com\startractmagic\core\*.java
 * java -Dfile.encoding=UTF-8 -cp tools/out MagePanelPreview</p>
 */
public class MagePanelPreview {

    // ---- 和 MagePanelScreen 保持一致的版式常量 ----
    private static final int MARGIN = 16;
    private static final int LINE_HEIGHT = 12;
    private static final int LINES_TOP = 34;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_GAP = 6;
    private static final int FOOTER_HEIGHT = 54;

    /** 逻辑分辨率（MC 在 GUI 缩放 2 时就是 960×540），最后放大 2 倍出图 */
    private static final int W = 960;
    private static final int H = 540;
    private static final int SCALE = 2;

    public static void main(String[] args) throws Exception {
        render("fire", new String[]{
                "境界：禁咒   ·   小境界 3 / 3（按最高系 火系）",
                "精神世界：星宇   ·   当前形态：星宿",
                "系别：雷系 · 火系·最高阶 · 混沌系     ← 当前：火系",
                "星子：2401 / 2401     魔力：203300 / 203300     魔能：72 / 100",
                "火系加点：一阶 300/300 √   /   二阶 700/700 √   /   三阶 1401/1401 √",
                "可用点数：0",
                "本境界觉醒名额：1 / 1",
                "神性等级：100 级（成神条件已达成）"
        }, new String[]{
                "< 雷系", "点亮星图", "混沌系 >",
                "凝练一颗星子 → 火系", "点满一阶（+300）",
                "三阶已解锁", "觉醒概率预览",
                "成神之球（已成神）"
        }, new boolean[]{true, true, true, true, false, false, true, true},
                "长按水晶球献祭星子：神性 100 级，已成神", "法师面板预览_火系.png");

        render("shadow", new String[]{
                "境界：超阶   ·   小境界 2 / 3（按最高系 暗影系）",
                "精神世界：星海   ·   当前形态：星宫",
                "系别：暗影系·最高阶 · 毒系     ← 当前：暗影系",
                "星子：1680 / 2401     魔力：1600 / 1600     魔能：40 / 100",
                "暗影系加点：一阶 300/300 √   /   二阶 420/700   /   三阶 未解锁",
                "可用点数：960（三阶未解锁，点数先存着）",
                "本境界觉醒名额：0 / 1"
        }, new String[]{
                "< 毒系", "点亮星图", "暗影系 >",
                "凝练一颗星子 → 暗影系", "点满二阶（+280）",
                "解锁三阶魔法（暗影系）", "觉醒概率预览",
                ""
        }, new boolean[]{true, true, true, true, true, false, true, false},
                "可以解锁三阶魔法（暗影系）：点按钮开考验", "法师面板预览_暗影系.png");
    }

    private static void render(String elementId, String[] lines, String[] labels,
                               boolean[] enabled, String hint, String fileName) throws Exception {
        MagicElement element = MagicElement.valueOf(elementId.toUpperCase());
        int accent = brighten(ElementColors.rgb(element), 0.28F);
        int bright = accent & 0x00FFFFFF;

        BufferedImage canvas = new BufferedImage(W * SCALE, H * SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // 之后所有坐标都按逻辑像素（960×540）写，等于 MC 的 GUI 缩放 2
        g.scale(SCALE, SCALE);

        // ---------- 1. 全屏背景贴图（拉伸铺满） ----------
        File bgFile = new File("src/main/resources/assets/star_tract_magic/textures/gui/panel_"
                + elementId + ".png");
        BufferedImage bg = ImageIO.read(bgFile);
        g.drawImage(bg, 0, 0, W, H, null);

        // ---------- 2. 暗罩（fillGradient 0xAA→0xCC） ----------
        g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 0x88),
                0, H, new Color(5, 3, 8, 0xBB)));
        g.fillRect(0, 0, W, H);

        // ---------- 3. 面板尺寸 ----------
        int panelWidth = Math.max(280, Math.min(404, W - 32));
        int panelHeight = LINES_TOP + lines.length * LINE_HEIGHT + 10
                + 4 * (BUTTON_HEIGHT + BUTTON_GAP) + FOOTER_HEIGHT;
        int left = (W - panelWidth) / 2;
        int top = Math.max(8, (H - panelHeight) / 2 - 8);
        int right = left + panelWidth;
        int bottom = top + panelHeight;

        // 面板后面的柔和暗块
        g.setColor(new Color(0, 0, 0, 0x55));
        g.fillRect(left - 24, top - 12, panelWidth + 48, panelHeight + 24);
        g.setColor(new Color(0, 0, 0, 0x8C));
        g.fillRect(left, top, panelWidth, panelHeight);

        // ---------- 4. 边框 + 四角 ----------
        g.setColor(new Color(bright | (0x88 << 24), true));
        g.fillRect(left, top, panelWidth, 1);
        g.setColor(new Color(bright | (0x55 << 24), true));
        g.fillRect(left, bottom - 1, panelWidth, 1);
        g.fillRect(left, top, 1, panelHeight);
        g.fillRect(right - 1, top, 1, panelHeight);

        g.setColor(new Color(accent));
        int len = 16;
        g.fillRect(left, top, len, 2);
        g.fillRect(left, top, 2, len);
        g.fillRect(right - len, top, len, 2);
        g.fillRect(right - 2, top, 2, len);
        g.fillRect(left, bottom - 2, len, 2);
        g.fillRect(left, bottom - len, 2, len);
        g.fillRect(right - len, bottom - 2, len, 2);
        g.fillRect(right - 2, bottom - len, 2, len);

        // ---------- 5. 标题 + 装饰线 ----------
        Font font = new Font("Microsoft YaHei", Font.PLAIN, 9);
        g.setFont(font);
        g.setColor(new Color(0xFFF1C4));
        center(g, "法师面板", top + 12);

        g.setColor(new Color(bright | (0x99 << 24), true));
        g.fillRect(W / 2 - 88, top + 24, 176, 1);
        g.setColor(new Color(accent));
        g.fillRect(W / 2 - 44, top + 24, 88, 1);

        // ---------- 6. 信息行 ----------
        g.setColor(new Color(0xE2, 0xE7, 0xF8));
        int lineY = top + LINES_TOP;

        for (String line : lines) {
            g.drawString(line, left + MARGIN, lineY + 7);
            lineY += LINE_HEIGHT;
        }

        // ---------- 7. 按钮 ----------
        int innerWidth = panelWidth - MARGIN * 2;
        int columnWidth = (innerWidth - MARGIN) / 2;
        int triad = (innerWidth - BUTTON_GAP * 2) / 3;
        int rowY = top + LINES_TOP + lines.length * LINE_HEIGHT + 8;

        int index = 0;
        drawButton(g, left + MARGIN, rowY, triad, labels[index], enabled[index++], false, accent);
        drawButton(g, left + MARGIN + triad + BUTTON_GAP, rowY, triad, labels[index], enabled[index++], true, accent);
        drawButton(g, left + MARGIN + (triad + BUTTON_GAP) * 2, rowY, triad, labels[index], enabled[index++], false, accent);

        rowY += BUTTON_HEIGHT + BUTTON_GAP;
        drawButton(g, left + MARGIN, rowY, columnWidth, labels[index], enabled[index++], false, accent);
        drawButton(g, left + MARGIN + columnWidth + MARGIN, rowY, columnWidth,
                labels[index], enabled[index++], false, accent);

        rowY += BUTTON_HEIGHT + BUTTON_GAP;
        drawButton(g, left + MARGIN, rowY, columnWidth, labels[index], enabled[index++], false, accent);
        drawButton(g, left + MARGIN + columnWidth + MARGIN, rowY, columnWidth,
                labels[index], enabled[index++], false, accent);

        rowY += BUTTON_HEIGHT + BUTTON_GAP;

        if (labels[index] != null && !labels[index].isEmpty()) {
            drawButton(g, left + MARGIN, rowY, innerWidth, labels[index], enabled[index], true, accent);
        }

        // ---------- 8. 底部 ----------
        g.setColor(new Color(0xFF, 0xE0, 0x66));
        center(g, hint, bottom - 34);

        g.setColor(new Color(0x88, 0x90, 0xA8));
        g.drawString("Esc 关闭   ·   再按 K 刷新数值   ·   < > 切系", left + MARGIN, bottom - 17+9);

        // ---------- 9. 出图 ----------
        g.dispose();

        File file = new File(fileName);
        ImageIO.write(canvas, "png", file);
        System.out.println("已生成：" + file.getAbsolutePath());
    }

    /** PanelButton.renderWidget 的等价实现 */
    private static void drawButton(Graphics2D g, int x, int y, int w, String label,
                                   boolean on, boolean primary, int accent) {
        int bright = accent & 0x00FFFFFF;

        int bg;
        if (!on) {
            bg = 0xB2080712;
        } else if (primary) {
            bg = 0xCC1A1230;
        } else {
            bg = 0xC40D0A1E;
        }

        g.setColor(new Color(bg, true));
        g.fillRect(x, y, w, BUTTON_HEIGHT);

        if (primary && on) {
            g.setColor(new Color(bright | (0xAA << 24), true));
            g.fillRect(x, y, w, 1);
            g.setColor(new Color(bright | (0x66 << 24), true));
            g.fillRect(x, y + BUTTON_HEIGHT - 1, w, 1);
        }

        int barAlpha = on ? (primary ? 0xFF : 0xCC) : 0x33;
        g.setColor(new Color(bright | (barAlpha << 24), true));
        g.fillRect(x, y, 3, BUTTON_HEIGHT);

        int edge = on ? (0x99 << 24 | bright) : 0x552A2740;
        g.setColor(new Color(edge, true));
        g.fillRect(x, y, w, 1);
        g.fillRect(x, y + BUTTON_HEIGHT - 1, w, 1);
        g.fillRect(x, y, 1, BUTTON_HEIGHT);
        g.fillRect(x + w - 1, y, 1, BUTTON_HEIGHT);

        if (primary) {
            int dy = y + BUTTON_HEIGHT / 2;
            int dot = on ? 0xCC : 0x44;
            g.setColor(new Color(bright | (dot << 24), true));
            g.fillRect(x + 10, dy - 1, 3, 2);
            g.fillRect(x + w - 13, dy - 1, 3, 2);
        }

        int textColor;
        if (!on) {
            textColor = 0xFF5B6178;
        } else if (primary) {
            textColor = 0xFFFFF0C0;
        } else {
            textColor = 0xFFE6EBFF;
        }

        g.setColor(new Color(textColor));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, x + (w - fm.stringWidth(label)) / 2, y + (BUTTON_HEIGHT + fm.getAscent()) / 2 - 2);
    }

    private static void center(Graphics2D g, String text, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (W - fm.stringWidth(text)) / 2, y + 8);
    }

    private static int brighten(int rgb, float ratio) {
        int r = (rgb >> 16) & 0xFF;
        int gg = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        r = (int) (r + (255 - r) * ratio);
        gg = (int) (gg + (255 - gg) * ratio);
        b = (int) (b + (255 - b) * ratio);

        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }
}

