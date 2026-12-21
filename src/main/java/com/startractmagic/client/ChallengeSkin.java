package com.startractmagic.client;

import com.startractmagic.StarTractMagic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Random;

/**
 * 星子考验界面的外观配置（外观皮肤）。
 *
 * 现在只管"背景板"一件事：默认用一张星空贴图；
 * 贴图缺失时程序化画一片星空当兜底，不会出现紫黑方块。
 *
 * 想换成自己的图 / 自己的动态背景：
 * <pre>{@code
 * ChallengeSkin.setBackground(new ChallengeSkin.TextureBackground(
 *         new ResourceLocation("你的命名空间", "textures/gui/我的星空.png")));
 * // 或者
 * ChallengeSkin.setBackground((graphics, w, h, cx, cy, r, partial) -> { ... });
 * }</pre>
 * 建议放在 {@code FMLClientSetupEvent} 里调用一次。
 */
public final class ChallengeSkin {

    /** 默认背景贴图路径：assets/star_tract_magic/textures/gui/star_challenge_bg.png */
    public static final ResourceLocation DEFAULT_BACKGROUND =
            new ResourceLocation(StarTractMagic.MOD_ID, "textures/gui/star_challenge_bg.png");

    private static ChallengeBackground background = new DefaultBackground();

    private ChallengeSkin() {
    }

    public static ChallengeBackground getBackground() {
        return background;
    }

    /** 替换背景板；传 null 无效 */
    public static void setBackground(ChallengeBackground newBackground) {
        if (newBackground != null) {
            background = newBackground;
        }
    }

    /** 恢复默认背景 */
    public static void resetBackground() {
        background = new DefaultBackground();
    }

    // =====================================================================
    // 内置实现
    // =====================================================================

    /**
     * 默认背景：有贴图就用贴图，没有就用程序化星空。
     */
    public static final class DefaultBackground implements ChallengeBackground {

        private final TextureBackground texture = new TextureBackground(DEFAULT_BACKGROUND);
        private final StarfieldBackground starfield = new StarfieldBackground();

        @Override
        public void render(GuiGraphics graphics, int width, int height,
                           int centerX, int centerY, int radiusPx, float partialTick) {
            if (texture.exists()) {
                texture.render(graphics, width, height, centerX, centerY, radiusPx, partialTick);
            } else {
                starfield.render(graphics, width, height, centerX, centerY, radiusPx, partialTick);
            }
        }
    }

    /**
     * 用一张贴图铺满整个屏幕（自动拉伸，不保持比例）。
     *
     * 图片建议 1920×1080，越暗越好，界面上面还会再压一层暗色，
     * 太亮的背景会让绿圈和光球看不清。
     */
    public static final class TextureBackground implements ChallengeBackground {

        private final ResourceLocation texture;
        private Boolean available;

        public TextureBackground(ResourceLocation texture) {
            this.texture = texture;
        }

        /** 贴图是否存在（只查一次，结果缓存） */
        public boolean exists() {
            if (available == null) {
                boolean found = false;

                try {
                    found = Minecraft.getInstance().getResourceManager()
                            .getResource(texture)
                            .isPresent();
                } catch (Exception ignored) {
                    // 资源管理器还没就绪或路径非法，当作不存在
                }

                available = found;
            }

            return available;
        }

        @Override
        public void render(GuiGraphics graphics, int width, int height,
                           int centerX, int centerY, int radiusPx, float partialTick) {
            if (!exists()) {
                return;
            }

            // 采样区域 = 整张图 → 拉伸铺满屏幕
            graphics.blit(texture, 0, 0, 0, 0, width, height, width, height);
        }
    }

    /**
     * 程序化星空：深空渐变 + 几百颗闪烁星点 + 两团星云。
     * 不依赖任何贴图，纯代码画，所以永远不会缺资源。
     */
    public static final class StarfieldBackground implements ChallengeBackground {

        private static final int STAR_COUNT = 180;

        private final float[] starX = new float[STAR_COUNT];
        private final float[] starY = new float[STAR_COUNT];
        private final float[] starSize = new float[STAR_COUNT];
        private final float[] starAlpha = new float[STAR_COUNT];
        private final float[] starPhase = new float[STAR_COUNT];
        private final int[] starColor = new int[STAR_COUNT];

        public StarfieldBackground() {
            // 固定种子：每次打开界面星空位置一样，不会一跳一跳
            Random random = new Random(20261221L);

            for (int i = 0; i < STAR_COUNT; i++) {
                starX[i] = random.nextFloat();
                starY[i] = random.nextFloat();
                starSize[i] = random.nextFloat() < 0.85F ? 1.0F : 2.0F;
                starAlpha[i] = 0.35F + random.nextFloat() * 0.65F;
                starPhase[i] = random.nextFloat() * (float) Math.PI * 2.0F;
                starColor[i] = random.nextFloat() < 0.2F ? 0xFFCFE0FF : 0xFFFFFFFF;
            }
        }

        @Override
        public void render(GuiGraphics graphics, int width, int height,
                           int centerX, int centerY, int radiusPx, float partialTick) {
            // 1. 竖直渐变（上下各一个颜色，中间分 24 段过渡）
            int top = 0xFF05030F;
            int bottom = 0xFF171129;
            int bands = 24;

            for (int i = 0; i < bands; i++) {
                int y0 = height * i / bands;
                int y1 = height * (i + 1) / bands;
                graphics.fill(0, y0, width, y1, lerpColor(top, bottom, i / (float) (bands - 1)));
            }

            // 2. 两团星云（很淡的蓝紫色光斑）
            softGlow(graphics, centerX - radiusPx / 2, centerY - radiusPx / 3, radiusPx, 0x222B5C9E);
            softGlow(graphics, centerX + radiusPx / 2, centerY + radiusPx / 2, radiusPx, 0x1E5B2F7A);

            // 3. 星点（带缓慢闪烁）
            double time = (System.currentTimeMillis() % 100_000L) / 1000.0D;

            for (int i = 0; i < STAR_COUNT; i++) {
                float twinkle = 0.65F + 0.35F * (float) Math.sin(time * 1.6D + starPhase[i]);
                int alpha = (int) (starAlpha[i] * twinkle * 255.0F);
                alpha = Math.max(0, Math.min(255, alpha));

                int x = (int) (starX[i] * width);
                int y = (int) (starY[i] * height);
                int size = (int) starSize[i];

                graphics.fill(x, y, x + size, y + size, (alpha << 24) | (starColor[i] & 0x00FFFFFF));
            }
        }

        /** 用几层同心圆叠出一个柔和光斑（由外到内越来越亮） */
        private static void softGlow(GuiGraphics graphics, int cx, int cy, int radius, int argb) {
            int baseAlpha = (argb >>> 24) & 0xFF;
            int rgb = argb & 0x00FFFFFF;

            for (int layer = 8; layer >= 1; layer--) {
                int r = radius * layer / 8;
                int alpha = baseAlpha * (9 - layer) / 8;

                fillCircle(graphics, cx, cy, r, (alpha << 24) | rgb);
            }
        }

        private static void fillCircle(GuiGraphics graphics, int centerX, int centerY, int radius, int color) {
            for (int dy = -radius; dy <= radius; dy++) {
                int dx = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
                graphics.fill(centerX - dx, centerY + dy, centerX + dx, centerY + dy + 1, color);
            }
        }

        private static int lerpColor(int from, int to, float t) {
            int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
            int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
            int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
            int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);

            return (a << 24) | (r << 16) | (g << 8) | b;
        }
    }
}
