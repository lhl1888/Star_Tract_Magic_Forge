import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * 成神之球界面的预览图（四个状态：初始暗淡 / 长按灌注中 / 点亮瞬间 / 100 级成神）。
 *
 * <p>版式严格照 client/GodOrbScreen 现在的算法：
 * 顶部标题条 46 / 球心 height×0.42 / 半径 = min(短边×0.19, 0.58h-156) /
 * 球下数据块从 球底+22 起、行距 18+14+14 / 底部提示条 84（两行 + 右下角关闭按钮）。</p>
 *
 * 运行：
 * javac -encoding UTF-8 -d tools\out tools\GodOrbPreview.java
 * java "-Dfile.encoding=UTF-8" -cp tools/out GodOrbPreview
 */
public class GodOrbPreview {

    private static final int PANEL_WIDTH = 680;
    private static final int PANEL_HEIGHT = 470;
    private static final int GAP = 16;

    private static final int HEADER_HEIGHT = 46;
    private static final int FOOTER_HEIGHT = 84;

    /** 一个面板要画的状态 */
    private static final class State {
        String caption;
        float brightness;
        float charge;      // 灌注进度（画进度弧 + 金色条 + 星子）
        int level;
        int stars;
        boolean ready;
        boolean canPour;
        String status;
        int statusColor;

        State(String caption, float brightness, float charge, int level, int stars,
              boolean ready, boolean canPour, String status, int statusColor) {
            this.caption = caption;
            this.brightness = brightness;
            this.charge = charge;
            this.level = level;
            this.stars = stars;
            this.ready = ready;
            this.canPour = canPour;
            this.status = status;
            this.statusColor = statusColor;
        }
    }

    public static void main(String[] args) throws Exception {
        State[] states = {
                // 初始：球是暗的，星子已经攒满 100，提示"长按"
                new State("初始状态（球是暗的）", 0.10F, 0.0F, 0, 100, false, true,
                        "长按水晶球：献祭 100 星子 → 神性 +1", 0x9FE8FF),
                // 长按灌注中：62%，星子正在飞进来
                new State("长按灌注中（62%）", 0.10F + 0.90F * 0.62F, 0.62F, 0, 100, false, true,
                        "灌注中… 62%（松手会中断）", 0xFFE9A8),
                // 刚灌满：全亮 + "灌注完成"
                new State("灌满瞬间 · 升到 1 级", 1.00F, 1.00F, 1, 0, false, true,
                        "灌注完成 · 神性 +1（现在是 1 级）", 0xFFD75E),
                // 100 级
                new State("100 级：成神条件达成", 0.55F, 0.0F, 100, 100, true, true,
                        "长按水晶球：献祭 100 星子 → 神性 +1", 0x9FE8FF)
        };

        int width = states.length * PANEL_WIDTH + (states.length + 1) * GAP;
        int height = PANEL_HEIGHT + 2 * GAP;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(0x02, 0x02, 0x0A));
        g.fillRect(0, 0, width, height);

        Font titleFont = new Font("Microsoft YaHei", Font.BOLD, 17);
        Font textFont = new Font("Microsoft YaHei", Font.PLAIN, 11);

        for (int i = 0; i < states.length; i++) {
            drawPanel(g, GAP + i * (PANEL_WIDTH + GAP), GAP, states[i], titleFont, textFont);
        }

        g.dispose();

        File out = new File("成神之球预览.png");
        ImageIO.write(image, "png", out);
        System.out.println("已生成 " + out.getAbsolutePath() + "（" + width + "×" + height + "）");
    }

    private static void drawPanel(Graphics2D g, int x, int y, State state,
                                  Font titleFont, Font textFont) {
        g.setClip(x, y, PANEL_WIDTH, PANEL_HEIGHT);

        int cx = x + PANEL_WIDTH / 2;
        int cy = y + (int) (PANEL_HEIGHT * 0.42D);

        // 和界面同一套半径算法，字号放大所以不再额外缩
        int byScreen = (int) (Math.min(PANEL_WIDTH, PANEL_HEIGHT) * 0.19D);
        int byLayout = (int) (PANEL_HEIGHT * 0.58D) - (FOOTER_HEIGHT + 93);
        int radius = Math.max(36, Math.min(byScreen, byLayout));

        drawSky(g, x, y);
        drawPedestal(g, cx, cy, radius);

        if (state.charge > 0.01F) {
            drawIncomingStars(g, cx, cy, radius, state.charge);
        }

        drawOrb(g, cx, cy, radius, state.brightness);
        drawChargeRing(g, cx, cy, radius, state.charge);
        drawTexts(g, x, y, cx, cy, radius, state, titleFont, textFont);

        g.setClip(null);
        g.setColor(new Color(0x3A, 0x35, 0x60));
        g.drawRect(x, y, PANEL_WIDTH - 1, PANEL_HEIGHT - 1);
    }

    private static void drawSky(Graphics2D g, int x, int y) {
        g.setPaint(new java.awt.GradientPaint(x, y, new Color(0x02, 0x02, 0x0A),
                x, y + PANEL_HEIGHT, new Color(0x0D, 0x0A, 0x22)));
        g.fillRect(x, y, PANEL_WIDTH, PANEL_HEIGHT);

        drawNebula(g, x + (int) (PANEL_WIDTH * 0.28D), y + (int) (PANEL_HEIGHT * 0.30D),
                (int) (PANEL_HEIGHT * 0.42D), new Color(0x4F, 0x6B, 0xFF), 0.22F);
        drawNebula(g, x + (int) (PANEL_WIDTH * 0.74D), y + (int) (PANEL_HEIGHT * 0.68D),
                (int) (PANEL_HEIGHT * 0.36D), new Color(0x7A, 0x4F, 0xB8), 0.18F);

        Random random = new Random(771122L);
        for (int i = 0; i < 220; i++) {
            int sx = x + random.nextInt(PANEL_WIDTH);
            int sy = y + random.nextInt(PANEL_HEIGHT);
            g.setColor(new Color(255, 255, 255, 30 + random.nextInt(110)));
            g.fillRect(sx, sy, 1, 1);
        }
    }

    private static void drawPedestal(Graphics2D g, int cx, int cy, int radius) {
        int baseY = cy + radius + 10;
        int baseWidth = (int) (radius * 1.5D);

        for (int layer = 6; layer >= 1; layer--) {
            int rx = baseWidth * layer / 6;
            int ry = Math.max(3, rx / 6);
            g.setColor(new Color(0x8F, 0xC8, 0xFF, 20 + (6 - layer) * 6));
            g.fillOval(cx - rx, baseY - ry, rx * 2, ry * 2);
        }
        g.setColor(new Color(0x14, 0x1A, 0x33));
        g.fillOval(cx - baseWidth / 2, baseY - 6, baseWidth, 12);
        g.setColor(new Color(0x25, 0x32, 0x5C));
        g.fillOval(cx - baseWidth / 2 + 3, baseY - 5, baseWidth - 6, 9);
    }

    /** 飞向球心的星子：进度越大越多、越快、越亮 */
    private static void drawIncomingStars(Graphics2D g, int cx, int cy, int radius, float charge) {
        Random random = new Random(20261222L);
        int count = (int) (18 + 60 * charge);

        for (int i = 0; i < count; i++) {
            float start = random.nextFloat();
            float distance = radius * (1.9F + random.nextFloat() * 1.7F);
            double angle = random.nextDouble() * Math.PI * 2.0D;

            // 用随机起点模拟"某一时刻在途"的星子分布
            float t = (start + charge * 0.9F) % 1.0F;
            float current = distance * (float) Math.pow(1.0D - t, 1.15D);
            double a = angle + t * 0.9D;

            int sx = (int) (cx + Math.cos(a) * current);
            int sy = (int) (cy + Math.sin(a) * current * 0.95D);

            float fade = t < 0.12F ? t / 0.12F : 1.0F - Math.max(0.0F, (t - 0.72F) / 0.28F);
            int alpha = (int) (235 * Math.max(0.0F, Math.min(1.0F, fade)));

            g.setColor(new Color(0xE8, 0xF2, 0xFF, alpha));
            g.fillRect(sx, sy, t > 0.62F ? 2 : 1, t > 0.62F ? 2 : 1);

            int bx = (int) (cx + Math.cos(a - 0.03D) * (current + 4 + 4 * charge));
            int by = (int) (cy + Math.sin(a - 0.03D) * (current + 4 + 4 * charge) * 0.95D);
            g.setColor(new Color(0xE8, 0xF2, 0xFF, Math.max(10, alpha / 3)));
            g.fillRect(bx, by, 1, 1);
        }
    }

    private static void drawOrb(Graphics2D g, int cx, int cy, int radius, float brightness) {
        int glowOuter = radius + (int) (18 + 26 * brightness);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), glowOuter,
                new float[]{radius / (float) glowOuter, 1.0F},
                new Color[]{new Color(0x9F, 0xD4, 0xFF, (int) (150 * brightness)),
                        new Color(0x9F, 0xD4, 0xFF, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillOval(cx - glowOuter, cy - glowOuter, glowOuter * 2, glowOuter * 2);

        Color edge = mix(new Color(0x0A, 0x11, 0x30), new Color(0x3E, 0x6B, 0xD8), brightness);
        Color core = mix(new Color(0x16, 0x22, 0x4A), new Color(0xDC, 0xEB, 0xFF), brightness);

        Point2D center = new Point2D.Float(cx - radius * 0.30F, cy - radius * 0.30F);
        g.setPaint(new RadialGradientPaint(center, radius * 1.35F,
                new float[]{0.0F, 0.45F, 1.0F},
                new Color[]{core, mix(edge, core, 0.45F), edge},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);

        int starAlpha = (int) (60 + 150 * brightness);
        for (int i = 0; i < 7; i++) {
            double angle = i * (Math.PI * 2.0D / 7.0D) + 0.6D;
            double distance = radius * (0.20D + 0.26D * ((i % 3) + 1) / 3.0D);
            int sx = (int) (cx + Math.cos(angle) * distance);
            int sy = (int) (cy + Math.sin(angle) * distance * 0.9D);
            g.setColor(new Color(255, 255, 255, Math.min(255, starAlpha)));
            g.fillRect(sx, sy, 2, 2);
            g.setColor(new Color(0xBF, 0xE0, 0xFF, Math.min(255, starAlpha / 3)));
            g.fillRect(sx - 1, sy + 1, 4, 1);
        }

        int swirlAlpha = Math.min(255, (int) (10 + 46 * brightness));
        g.setStroke(new BasicStroke(1.4F));
        g.setColor(new Color(0xBF, 0xE0, 0xFF, swirlAlpha));
        g.drawArc(cx - radius + radius / 4, cy - radius + radius / 4, radius, radius, 120, 120);
        g.setColor(new Color(0x9F, 0xD4, 0xFF, Math.max(6, swirlAlpha / 2)));
        g.drawArc(cx - radius / 2, cy - radius / 2, radius, radius, 200, 100);

        int highlightAlpha = Math.min(255, (int) (40 + 120 * brightness));
        int hx = cx - radius / 3;
        int hy = cy - radius / 3;
        int hr = Math.max(4, radius / 3);

        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0F));
        g.setPaint(new RadialGradientPaint(new Point2D.Float(hx, hy), hr,
                new float[]{0.0F, 0.55F, 1.0F},
                new Color[]{new Color(255, 255, 255, highlightAlpha),
                        new Color(255, 255, 255, highlightAlpha / 2),
                        new Color(255, 255, 255, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillOval(hx - hr, hy - hr / 2, hr * 2, hr);

        g.setStroke(new BasicStroke(1.6F));
        g.setColor(new Color(0xCF, 0xE6, 0xFF, Math.min(255, (int) (30 + 90 * brightness))));
        g.drawArc(cx - radius + 2, cy - radius + 2, radius * 2 - 4, radius * 2 - 4, 20, 90);

        g.setStroke(new BasicStroke(1.0F));
        g.setColor(new Color(0x9F, 0xD4, 0xFF, 100));
        g.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
    }

    /** 球外灌注进度弧（从正上方顺时针长出来）+ 悬停提示环 */
    private static void drawChargeRing(Graphics2D g, int cx, int cy, int radius, float charge) {
        g.setStroke(new BasicStroke(2.0F));
        g.setColor(new Color(0xA8, 0xB4, 0xD8, 90));
        g.drawOval(cx - radius - 6, cy - radius - 6, radius * 2 + 12, radius * 2 + 12);

        if (charge > 0.01F) {
            Arc2D arc = new Arc2D.Double(cx - radius - 10, cy - radius - 10,
                    radius * 2 + 20, radius * 2 + 20, 90, -360 * charge, Arc2D.OPEN);
            g.setColor(new Color(0xFF, 0xE9, 0xA8, (int) (120 + 135 * charge)));
            g.setStroke(new BasicStroke(2.0F));
            g.draw(arc);
        }
    }

    private static void drawTexts(Graphics2D g, int x, int y, int cx, int cy, int radius,
                                  State state, Font titleFont, Font textFont) {
        // ---------- 顶部标题条 ----------
        g.setColor(new Color(0, 0, 0, 102));
        g.fillRect(x, y, PANEL_WIDTH, HEADER_HEIGHT - 2);
        g.setColor(new Color(0xFF, 0xE9, 0xA8, 102));
        g.fillRect(x, y + HEADER_HEIGHT - 2, PANEL_WIDTH, 1);

        g.setFont(titleFont);
        g.setColor(new Color(0xFF, 0xE9, 0xA8));
        String head = state.ready ? "成神之球 · 已成神" : "成神之球";
        g.drawString(head, x + (PANEL_WIDTH - g.getFontMetrics().stringWidth(head)) / 2, y + 22);

        g.setFont(textFont);
        g.setColor(new Color(0x8F, 0xA0, 0xC8));
        String sub = "禁咒之后 · 星子灌注 · 无限成长";
        g.drawString(sub, x + (PANEL_WIDTH - g.getFontMetrics().stringWidth(sub)) / 2, y + 39);

        // ---------- 球下数据块（等级 → 进度条 → 星子 → 魔力加成） ----------
        int levelY = cy + radius + 40;
        String levelText = "神性 " + state.level + " 级";
        center(g, levelText, cx, levelY,
                state.ready ? new Color(0xFF, 0xD7, 0x5E) : new Color(0xDC, 0xE6, 0xFF));

        int barWidth = 220;
        int barHeight = 8;
        int barX = cx - barWidth / 2;
        int barY = levelY + 16;
        int perTap = 100;
        int current = Math.min(state.stars, perTap);

        g.setColor(new Color(0x0A, 0x0F, 0x22, 170));
        g.fillRect(barX - 1, barY - 1, barWidth + 2, barHeight + 2);
        g.setColor(new Color(0x1B, 0x24, 0x40));
        g.fillRect(barX, barY, barWidth, barHeight);
        g.setColor(state.canPour ? new Color(0x9F, 0xE8, 0xFF) : new Color(0x5A, 0x6F, 0xA8));
        g.fillRect(barX, barY, barWidth * current / perTap, barHeight);

        if (state.charge > 0.01F) {
            g.setColor(new Color(0xFF, 0xE9, 0xA8, 204));
            g.fillRect(barX, barY, (int) (barWidth * state.charge), barHeight);
        }

        String starText = "星子 " + state.stars + " / " + perTap + "   （雷系）";
        center(g, starText, cx, barY + 13, new Color(0xB9, 0xC4, 0xE6));

        String bonus = "魔力上限加成 +" + (state.level * 20);
        center(g, bonus, cx, barY + 26,
                state.ready ? new Color(0xFF, 0xD7, 0x5E) : new Color(0x8F, 0xA0, 0xC8));

        // ---------- 底部提示条（两行 + 右下角关闭按钮） ----------
        int footerTop = y + PANEL_HEIGHT - FOOTER_HEIGHT;
        g.setColor(new Color(0, 0, 0, 119));
        g.fillRect(x, footerTop, PANEL_WIDTH, FOOTER_HEIGHT);
        g.setColor(new Color(0xFF, 0xE9, 0xA8, 68));
        g.fillRect(x, footerTop, PANEL_WIDTH, 1);

        g.setColor(new Color(state.statusColor));
        g.drawString(state.status, x + (PANEL_WIDTH - g.getFontMetrics().stringWidth(state.status)) / 2,
                footerTop + 18);

        String tip = "按住左键灌注（松手中断） · Esc 返回";
        g.setColor(new Color(0x6D, 0x77, 0x99));
        g.drawString(tip, x + (PANEL_WIDTH - g.getFontMetrics().stringWidth(tip)) / 2,
                footerTop + 40);

        // 关闭按钮（右下角，不压底部文字）
        int buttonX = x + PANEL_WIDTH - 86;
        int buttonY = y + PANEL_HEIGHT - 32;
        g.setColor(new Color(0x2A, 0x2A, 0x38));
        g.fillRect(buttonX, buttonY, 70, 20);
        g.setColor(new Color(0x5A, 0x54, 0x74));
        g.drawRect(buttonX, buttonY, 70, 20);
        g.setColor(new Color(0xE6, 0xE6, 0xF0));
        g.drawString("关闭", buttonX + 35 - g.getFontMetrics().stringWidth("关闭") / 2, buttonY + 15);

        // 面板说明（放在标题条正下方，避免和界面内的文字混淆）
        g.setColor(new Color(0x53, 0x5C, 0x7A));
        g.drawString(state.caption, x + 8, y + HEADER_HEIGHT + 12);
    }

    /**
     * 居中画一行字。
     *
     * <p>这里的 (topY) 按 Minecraft 的"文字左上角"给，+10 换算成 Java2D 的基线，
     * 这样预览图和游戏里的实际间距一模一样，能直接看出有没有叠字。</p>
     */
    private static void center(Graphics2D g, String text, int cx, int topY, Color color) {
        g.setColor(color);
        g.drawString(text, cx - g.getFontMetrics().stringWidth(text) / 2, topY + 10);
    }

    private static void drawNebula(Graphics2D g, int cx, int cy, int radius, Color color, float alpha) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), radius,
                new float[]{0.0F, 0.55F, 1.0F},
                new Color[]{color, color, new Color(0, 0, 0, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
        g.setComposite(AlphaComposite.SrcOver);
    }

    private static Color mix(Color a, Color b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return new Color(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
