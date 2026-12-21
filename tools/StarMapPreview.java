import com.startractmagic.core.ElementColors;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import com.startractmagic.core.StarMapLayout;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * 把六个境界的星图画成一张预览图（只在电脑上看，不进游戏）。
 *
 * 用的是和游戏里同一份 StarMapLayout + 同一套配色（core/ElementColors），
 * 画法也照着 StarMapScreen 来：深空渐变 → 系色星云 → 刻度椭圆 → 星尘 → 虚线/亮线 → 发光星子。
 *
 * 运行（工作目录 Star_Tract_Magic_Forge）：
 * javac -encoding UTF-8 -d tools\out tools\StarMapPreview.java src\main\java\com\startractmagic\core\*.java
 * java "-Dfile.encoding=UTF-8" -cp tools/out StarMapPreview
 */
public class StarMapPreview {

    private static final int PANEL_WIDTH = 660;
    private static final int PANEL_HEIGHT = 406;
    private static final int COLUMNS = 3;
    private static final int GAP = 16;

    /** 每个境界演示时用的系（只是为了让六个画面颜色不同，好看清楚） */
    private static final MagicElement[] DEMO_ELEMENT = {
            MagicElement.FIRE,
            MagicElement.ICE,
            MagicElement.LIGHTNING,
            MagicElement.WIND,
            MagicElement.LIGHT,
            MagicElement.SPACE
    };

    public static void main(String[] args) throws Exception {
        MagicStage[] stages = MagicStage.values();

        int rows = (stages.length + COLUMNS - 1) / COLUMNS;
        int width = COLUMNS * PANEL_WIDTH + (COLUMNS + 1) * GAP;
        int height = rows * PANEL_HEIGHT + (rows + 1) * GAP;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(0x03, 0x03, 0x0B));
        g.fillRect(0, 0, width, height);

        Font titleFont = new Font("Microsoft YaHei", Font.BOLD, 21);
        Font smallFont = new Font("Microsoft YaHei", Font.PLAIN, 13);

        for (int i = 0; i < stages.length; i++) {
            int col = i % COLUMNS;
            int row = i / COLUMNS;
            int x = GAP + col * (PANEL_WIDTH + GAP);
            int y = GAP + row * (PANEL_HEIGHT + GAP);

            drawPanel(g, stages[i], DEMO_ELEMENT[i], x, y, titleFont, smallFont);
        }

        g.dispose();

        File out = new File("星图界面预览.png");
        ImageIO.write(image, "png", out);
        System.out.println("已生成 " + out.getAbsolutePath() + "（" + width + "×" + height + "）");
    }

    private static void drawPanel(Graphics2D g, MagicStage stage, MagicElement element,
                                  int x, int y, Font titleFont, Font smallFont) {
        int nodes = StarMapLayout.nodeCount(stage);
        int per = StarMapLayout.starsPerNode(stage);
        float[] positions = StarMapLayout.positions(stage);
        int[] links = StarMapLayout.links(stage);

        int accentRgb = ElementColors.rgb(element);
        Color accent = new Color(accentRgb);

        // 已点亮比例取 62%，这样既有亮星也有空心星，两种状态都看得到
        int lit = Math.max(1, nodes * 62 / 100);

        // ---------- 1. 深空渐变 ----------
        g.setClip(x, y, PANEL_WIDTH, PANEL_HEIGHT);
        g.setPaint(new java.awt.GradientPaint(x, y, new Color(0x03, 0x03, 0x0B),
                x, y + PANEL_HEIGHT, new Color(0x0C, 0x0A, 0x1E)));
        g.fillRect(x, y, PANEL_WIDTH, PANEL_HEIGHT);

        // ---------- 2. 系色星云 ----------
        Random random = new Random(913L + stage.getIndex());

        for (int i = 0; i < 3; i++) {
            int cx = x + (int) (PANEL_WIDTH * (0.2D + random.nextDouble() * 0.6D));
            int cy = y + (int) (PANEL_HEIGHT * (0.18D + random.nextDouble() * 0.6D));
            int radius = (int) (PANEL_HEIGHT * (0.35D + random.nextDouble() * 0.25D));

            Color tint = i == 0 ? accent : (i == 1 ? new Color(0x6E, 0x7B, 0xFF)
                    : new Color(0xB0, 0x6B, 0xFF));

            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, i == 0 ? 0.24F : 0.15F));
            g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), radius,
                    new float[]{0.0F, 0.55F, 1.0F},
                    new Color[]{tint, tint, new Color(0, 0, 0, 0)},
                    MultipleGradientPaint.CycleMethod.NO_CYCLE));
            g.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
            g.setComposite(AlphaComposite.SrcOver);
        }

        // 中心压暗，保证星子对比
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5F));
        g.setPaint(new RadialGradientPaint(
                new Point2D.Float(x + PANEL_WIDTH / 2F, y + PANEL_HEIGHT / 2F),
                PANEL_WIDTH * 0.36F,
                new float[]{0.0F, 1.0F},
                new Color[]{Color.BLACK, new Color(0, 0, 0, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillOval(x + PANEL_WIDTH / 2 - (int) (PANEL_WIDTH * 0.36F),
                y + PANEL_HEIGHT / 2 - (int) (PANEL_WIDTH * 0.36F),
                (int) (PANEL_WIDTH * 0.72F), (int) (PANEL_WIDTH * 0.72F));
        g.setComposite(AlphaComposite.SrcOver);

        // ---------- 3. 天文刻度椭圆 ----------
        g.setStroke(new BasicStroke(1.0F));
        for (int scale = 10; scale >= 8; scale--) {
            g.setColor(new Color(255, 255, 255, 12 + (10 - scale) * 6));
            int rx = PANEL_WIDTH * scale / 100 * 4 / 10;
            int ry = PANEL_HEIGHT * scale / 100 * 4 / 10;
            g.drawOval(x + PANEL_WIDTH / 2 - rx, y + PANEL_HEIGHT / 2 - ry, rx * 2, ry * 2);
        }

        // ---------- 4. 星尘 ----------
        for (int i = 0; i < 220; i++) {
            int sx = x + random.nextInt(PANEL_WIDTH);
            int sy = y + random.nextInt(PANEL_HEIGHT);
            g.setColor(new Color(255, 255, 255, 40 + random.nextInt(110)));
            g.fillRect(sx, sy, 1, 1);
        }

        // ---------- 5. 标题条（含左右两颗"看上下阶"的按钮） ----------
        g.setColor(new Color(0, 0, 0, 110));
        g.fillRect(x, y, PANEL_WIDTH, 46);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 110));
        g.fillRect(x, y + 45, PANEL_WIDTH, 1);

        g.setFont(titleFont);
        g.setColor(new Color(0xFF, 0xE9, 0xA8));
        String title = StarMapLayout.formName(stage) + " · " + element.getFullName()
                + " · " + stage.getDisplayName();
        int titleWidth = g.getFontMetrics().stringWidth(title);
        g.drawString(title, x + (PANEL_WIDTH - titleWidth) / 2, y + 26);

        g.setFont(smallFont);
        g.setColor(new Color(0xB9, 0xC4, 0xE6));
        String sub = "已点亮 " + lit + " / " + nodes + " 颗   ·   每颗 " + per
                + " 星子   ·   本境界星子 " + stage.getStarCapacity();
        int subWidth = g.getFontMetrics().stringWidth(sub);
        g.drawString(sub, x + (PANEL_WIDTH - subWidth) / 2, y + 42);

        // 顶部左右按钮：上一阶 / 下一阶（预览用，只读）
        drawTopButton(g, x + 10, y + 6, "< " + stageName(stage.getIndex() - 1), false);
        drawTopButton(g, x + PANEL_WIDTH - 98, y + 6, stageName(stage.getIndex() + 1) + " >", false);

        // ---------- 6. 节点坐标 ----------
        int areaLeft = x + 58;
        int areaTop = y + 56;
        int areaWidth = PANEL_WIDTH - 116;
        int areaHeight = PANEL_HEIGHT - 56 - 96;

        int[] px = new int[nodes];
        int[] py = new int[nodes];

        for (int i = 0; i < nodes; i++) {
            px[i] = areaLeft + (int) (positions[i * 2] * areaWidth);
            py[i] = areaTop + (int) (positions[i * 2 + 1] * areaHeight);
        }

        // ---------- 7. 连线：已点亮亮线，未点亮虚线 ----------
        for (int i = 0; i + 1 < links.length; i += 2) {
            int a = links[i];
            int b = links[i + 1];

            if (Math.max(a, b) < lit) {
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 180));
                g.setStroke(new BasicStroke(1.2F));
                g.drawLine(px[a], py[a], px[b], py[b]);
            } else {
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 55));
                g.setStroke(new BasicStroke(1.0F, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                        1.0F, new float[]{4.0F, 4.0F}, 0.0F));
                g.drawLine(px[a], py[a], px[b], py[b]);
            }
        }

        g.setStroke(new BasicStroke(1.0F));

        // ---------- 8. 星子 ----------
        for (int i = 0; i < nodes; i++) {
            if (i < lit) {
                int glowRadius = 12;
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85F));
                g.setPaint(new RadialGradientPaint(new Point2D.Float(px[i], py[i]), glowRadius,
                        new float[]{0.0F, 0.35F, 1.0F},
                        new Color[]{Color.WHITE, accent, new Color(0, 0, 0, 0)},
                        MultipleGradientPaint.CycleMethod.NO_CYCLE));
                g.fillOval(px[i] - glowRadius, py[i] - glowRadius,
                        glowRadius * 2, glowRadius * 2);
                g.setComposite(AlphaComposite.SrcOver);

                g.setColor(Color.WHITE);
                g.fillOval(px[i] - 2, py[i] - 2, 5, 5);

                int mainSpike = 8 + (i % 3);
                int diag = mainSpike / 2;

                g.setColor(new Color(255, 255, 255, 140));
                g.drawLine(px[i] - mainSpike, py[i], px[i] + mainSpike, py[i]);
                g.drawLine(px[i], py[i] - mainSpike, px[i], py[i] + mainSpike);
                g.setColor(new Color(255, 255, 255, 85));
                g.drawLine(px[i] - diag, py[i] - diag, px[i] + diag, py[i] + diag);
                g.drawLine(px[i] - diag, py[i] + diag, px[i] + diag, py[i] - diag);
            } else {
                boolean isNext = i == lit;
                g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 120));
                g.drawOval(px[i] - 4, py[i] - 4, 8, 8);
                g.setColor(new Color(255, 255, 255, 170));
                g.fillRect(px[i], py[i], 1, 1);

                if (isNext) {
                    g.setColor(new Color(255, 255, 255, 120));
                    g.drawOval(px[i] - 9, py[i] - 9, 18, 18);
                }
            }
        }

        // ---------- 9. 底部提示条：操作说明 / 状态提示 / 按钮，三行各占各的 ----------
        int footerTop = y + PANEL_HEIGHT - 84;
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(x, footerTop, PANEL_WIDTH, 84);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 90));
        g.fillRect(x, footerTop, PANEL_WIDTH, 1);

        g.setFont(smallFont);
        center(g, "点击星子点亮   ·   顶部左右按钮看上下阶形态   ·   Esc 返回",
                x + PANEL_WIDTH / 2, footerTop + 8, new Color(0x6D, 0x77, 0x99));

        String hint = lit >= nodes
                ? "全部点亮了：这个境界的" + StarMapLayout.formName(stage) + "已经完整"
                : "星子暂时不够：已点亮 " + lit + " / " + nodes + "，再凝练 "
                        + per + " 颗就能再点一个";
        center(g, hint, x + PANEL_WIDTH / 2, footerTop + 26, new Color(0x8F, 0xA0, 0xC8));

        // 按钮行（和界面同一套宽度/间距，验证"提示行不再压按钮"）
        int buttonY = y + PANEL_HEIGHT - 36;
        int gap = 6;
        int[] widths = {40, 74, 84, 56};
        String[] labels = {"7", "填充", "全部填满", "关闭"};
        int total = widths[0] + widths[1] + widths[2] + widths[3] + gap * 3;
        int bx = x + (PANEL_WIDTH - total) / 2;

        for (int i = 0; i < widths.length; i++) {
            boolean dark = i == widths.length - 1;
            g.setColor(dark ? new Color(0x3A, 0x3A, 0x48) : new Color(0x22, 0x22, 0x2E));
            g.fillRect(bx, buttonY, widths[i], 20);
            g.setColor(new Color(0x5A, 0x54, 0x74));
            g.drawRect(bx, buttonY, widths[i], 20);

            g.setColor(dark ? new Color(0xE6, 0xE6, 0xF0) : new Color(0xC8, 0xCC, 0xD8));
            int textWidth = g.getFontMetrics().stringWidth(labels[i]);
            g.drawString(labels[i], bx + (widths[i] - textWidth) / 2, buttonY + 15);

            bx += widths[i] + gap;
        }

        g.setClip(null);

        // 边框
        g.setColor(new Color(0x3A, 0x35, 0x60));
        g.drawRect(x, y, PANEL_WIDTH - 1, PANEL_HEIGHT - 1);
    }

    /** 顶部切换阶别的小按钮（第一阶/最高阶那一侧画成灰的） */
    private static void drawTopButton(Graphics2D g, int x, int y, String label, boolean disabled) {
        g.setColor(new Color(0x22, 0x22, 0x2E, 220));
        g.fillRect(x, y, 88, 18);
        g.setColor(new Color(0x5A, 0x54, 0x74));
        g.drawRect(x, y, 88, 18);

        Font old = g.getFont();
        g.setFont(old.deriveFont(Font.PLAIN, 11.0F));
        g.setColor(disabled ? new Color(0x6D, 0x77, 0x99) : new Color(0xD8, 0xDC, 0xE8));
        int width = g.getFontMetrics().stringWidth(label);
        g.drawString(label, x + (88 - width) / 2, y + 13);
        g.setFont(old);
    }

    /** 境界名，越界时给"已是第一阶 / 最高阶" */
    private static String stageName(int index) {
        MagicStage[] stages = MagicStage.values();

        if (index < 0) {
            return "已是第一阶";
        }

        if (index >= stages.length) {
            return "已是最高阶";
        }

        return stages[index].getDisplayName();
    }

    /** 居中画一行字（topY 按 Minecraft 的文字左上角给，+10 换成基线） */
    private static void center(Graphics2D g, String text, int cx, int topY, Color color) {
        g.setColor(color);
        g.drawString(text, cx - g.getFontMetrics().stringWidth(text) / 2, topY + 10);
    }
}
