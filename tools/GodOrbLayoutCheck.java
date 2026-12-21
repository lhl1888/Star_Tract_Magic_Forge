import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 成神之球"版式不叠字"自检（纯 Java，不依赖 Minecraft）。
 *
 * <p>把 GodOrbScreen 里的新公式原样搬过来（footerHeight / dataTop / orbRadius / orbCenterY），
 * 在多种窗口尺寸下验证四段互不重叠，并把关键尺寸画成示意图方便肉眼确认。</p>
 *
 * <p>用法（工程根目录）：
 * javac -encoding UTF-8 -d tools\out tools\GodOrbLayoutCheck.java
 * java -Dfile.encoding=UTF-8 -cp tools/out GodOrbLayoutCheck</p>
 */
public class GodOrbLayoutCheck {

    private static final int HEADER_HEIGHT = 46;
    private static final int FOOTER_HEIGHT = 84;
    private static final int DATA_HEIGHT = 54;

    // ---- 和 GodOrbScreen 保持一致的公式 ----
    static int footerHeight(int height) {
        return Math.max(56, Math.min(FOOTER_HEIGHT, (int) (height * 0.20D)));
    }

    static int footerTop(int height) {
        return height - footerHeight(height);
    }

    static int dataTop(int height) {
        return footerTop(height) - 8 - DATA_HEIGHT;
    }

    static int orbRadius(int width, int height) {
        int byScreen = (int) (Math.min(width, height) * 0.19D);
        int room = dataTop(height) - HEADER_HEIGHT - 18;
        int byLayout = (int) ((room - 20) / 2.17D);
        return Math.max(16, Math.min(byScreen, byLayout));
    }

    static int orbCenterY(int width, int height) {
        int top = HEADER_HEIGHT;
        int bottom = dataTop(height);
        int radius = orbRadius(width, height);
        int center = top + (bottom - top) / 2;
        int minCenter = top + radius + 4;
        int maxCenter = bottom - 14 - radius - radius / 6;
        center = Math.max(minCenter, Math.min(center, maxCenter));
        return Math.max(minCenter, center);
    }

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        // 常见游戏窗口在 GUI 缩放 1~5 下的逻辑分辨率（宽度 × 高度）
        int[][] sizes = {
                {480, 270}, {640, 360}, {854, 480}, {960, 540},
                {1280, 720}, {1920, 1080}, {2560, 1440}, {3840, 2160}
        };

        System.out.println("尺寸        提示条  数据块顶  球心Y  半径  球底+基座  数据块底  判定");
        for (int[] size : sizes) {
            int width = size[0];
            int height = size[1];
            int footerTop = footerTop(height);
            int dataTop = dataTop(height);
            int radius = orbRadius(width, height);
            int cy = orbCenterY(width, height);

            int orbTop = cy - radius;
            int orbBottomWithBase = cy + radius + 10 + radius / 6;
            int dataBottom = dataTop + 51;

            boolean ok = true;
            ok &= orbTop >= HEADER_HEIGHT + 2;
            ok &= orbBottomWithBase <= dataTop;
            ok &= dataBottom <= footerTop;
            ok &= footerTop + 28 + 9 <= height;

            System.out.printf("%4dx%-5d %6d %8d %6d %5d %9d %8d   %s%n",
                    width, height, footerTop, dataTop, cy, radius,
                    orbBottomWithBase, dataBottom, ok ? "[OK]" : "[FAIL]");

            if (!ok) {
                failures++;
            }
        }

        drawPreview();

        System.out.println();
        if (failures == 0) {
            System.out.println("[PASS] 所有尺寸下标题 / 球 / 数据块 / 提示条互不重叠");
        } else {
            System.out.println("[FAIL] " + failures + " 个尺寸仍然重叠");
            System.exit(1);
        }
    }

    /** 把两种典型尺寸画成示意图（标出四段的分界线） */
    private static void drawPreview() throws Exception {
        int[][] sizes = {{480, 270}, {1280, 720}};
        int scale = 2;
        int pad = 16;

        int totalWidth = 0;
        for (int[] size : sizes) {
            totalWidth += size[0] * scale;
        }
        totalWidth += pad * (sizes.length + 1);
        int totalHeight = 0;
        for (int[] size : sizes) {
            totalHeight = Math.max(totalHeight, size[1] * scale);
        }
        totalHeight += pad * 2 + 24;

        BufferedImage image = new BufferedImage(totalWidth, totalHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x0B0A16));
        g.fillRect(0, 0, totalWidth, totalHeight);

        Font font = new Font("Microsoft YaHei", Font.PLAIN, 11);
        g.setFont(font);

        int x0 = pad;
        for (int[] size : sizes) {
            int width = size[0] * scale;
            int height = size[1] * scale;

            int gw = size[0];
            int gh = size[1];

            BufferedImage panel = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D p = panel.createGraphics();
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            p.scale(scale, scale);
            p.setFont(new Font("Microsoft YaHei", Font.PLAIN, 8));

            // 星空底
            for (int i = 0; i < gh; i++) {
                float t = i / (float) Math.max(1, gh - 1);
                p.setColor(new Color(2 + (int) (11 * t), 2 + (int) (10 * t), 10 + (int) (24 * t)));
                p.fillRect(0, i, gw, 1);
            }

            int footerTop = footerTop(gh);
            int dataTop = dataTop(gh);
            int radius = orbRadius(gw, gh);
            int cy = orbCenterY(gw, gh);
            int cx = gw / 2;

            // 顶部标题条
            p.setColor(new Color(0, 0, 0, 110));
            p.fillRect(0, 0, gw, HEADER_HEIGHT - 2);
            p.setColor(new Color(0xFF, 0xE9, 0xA8));
            center(p, "成神之球", gw, 12);
            p.setColor(new Color(0x8F, 0xA0, 0xC8));
            center(p, "禁咒之后 · 星子灌注 · 无限成长", gw, 28);

            // 水晶球
            p.setColor(new Color(0x2A, 0x3C, 0x66));
            p.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
            p.setColor(new Color(0x8F, 0xD0, 0xFF));
            p.setStroke(new BasicStroke(1.2f));
            p.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
            p.setColor(new Color(0x8F, 0xC8, 0xFF, 90));
            p.fillOval(cx - radius * 3 / 4, cy + radius + 4, radius * 3 / 2, Math.max(3, radius / 6));

            // 数据块：和游戏里一样的四行
            int levelY = dataTop;
            p.setColor(new Color(0xDC, 0xE6, 0xFF));
            center(p, "神性 10005 级", gw, levelY);

            int barWidth = Math.min(220, gw - 48);
            int barY = levelY + 16;
            p.setColor(new Color(0x1B, 0x24, 0x40));
            p.fillRect(cx - barWidth / 2, barY, barWidth, 8);
            p.setColor(new Color(0x9F, 0xE8, 0xFF));
            p.fillRect(cx - barWidth / 2, barY, barWidth, 8);

            p.setColor(new Color(0xB9, 0xC4, 0xE6));
            center(p, "星子 10005 / 100   （火系）", gw, barY + 13);
            p.setColor(new Color(0x8F, 0xA0, 0xC8));
            center(p, "魔力上限加成 +200100", gw, barY + 26);

            // 底部提示条
            p.setColor(new Color(0, 0, 0, 120));
            p.fillRect(0, footerTop, gw, gh - footerTop);
            p.setColor(new Color(0x9F, 0xE8, 0xFF));
            center(p, "长按水晶球：献祭 100 星子 → 神性 +1", gw, footerTop + 8);
            p.setColor(new Color(0x6D, 0x77, 0x99));
            center(p, "按住左键灌注（松手中断） · Esc 返回", gw, footerTop + 28);

            // 分界线（红色虚线标出三段边界，方便看有没有压线）
            p.setColor(new Color(0xFF, 0x5A, 0x5A, 150));
            p.drawLine(0, HEADER_HEIGHT, gw, HEADER_HEIGHT);
            p.drawLine(0, dataTop, gw, dataTop);
            p.drawLine(0, dataBottomLine(dataTop), gw, dataBottomLine(dataTop));
            p.drawLine(0, footerTop, gw, footerTop);

            p.dispose();
            g.drawImage(panel, x0, pad + 24, null);
            g.setColor(new Color(0xE8, 0xE8, 0xFF));
            g.drawString(gw + "×" + gh + "（GUI 逻辑像素）", x0, pad + 16);

            x0 += width + pad;
        }

        g.dispose();
        File out = new File("成神之球版式自检.png");
        ImageIO.write(image, "png", out);
        System.out.println("示意图已写入：" + out.getAbsolutePath());
    }

    /** 数据块底部（等级 9 + 进度条 16+8 + 星子 13 + 魔力 13 + 字高 9 ≈ 51） */
    private static int dataBottomLine(int dataTop) {
        return dataTop + 51;
    }

    private static void center(Graphics2D g, String text, int width, int y) {
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (width - w) / 2, y + 8);
    }

    private static List<String> unused() {
        return new ArrayList<>();
    }
}
