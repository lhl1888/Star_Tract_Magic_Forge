package com.startractmagic.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * 星子考验界面的"背景板"接口 —— 留给你以后换成自己画的星空图。
 *
 * 默认实现见 {@link ChallengeSkin}：优先用贴图
 * {@code assets/star_tract_magic/textures/gui/star_challenge_bg.png}，
 * 找不到就程序化生成一片星空（不会出紫黑方块）。
 *
 * <h3>怎么替换成自己的背景</h3>
 * 情况一：只换一张图（最简单）
 * <pre>{@code
 * // 把图片放到 assets/你的命名空间/textures/gui/xxx.png
 * ChallengeSkin.setBackground(new ChallengeSkin.TextureBackground(
 *         new ResourceLocation("你的命名空间", "textures/gui/xxx.png")));
 * }</pre>
 *
 * 情况二：要动态效果（滚动、粒子、随星子变化）
 * <pre>{@code
 * ChallengeSkin.setBackground((graphics, width, height, centerX, centerY, radiusPx, partialTick) -> {
 *     // 在这里随便画，画完再叠界面元素（界面会自动在上面加一层暗化，保证看得清）
 * });
 * }</pre>
 *
 * 建议在 {@code FMLClientSetupEvent} 里设置一次即可，全局生效。
 */
@FunctionalInterface
public interface ChallengeBackground {

    /**
     * 画背景。整块屏幕都是你的画布。
     *
     * @param graphics    画笔（1.20.1 叫 GuiGraphics）
     * @param width       屏幕宽（像素）
     * @param height      屏幕高（像素）
     * @param centerX     危险区圆心的屏幕 X 坐标
     * @param centerY     危险区圆心的屏幕 Y 坐标
     * @param radiusPx    危险区外圈在屏幕上的像素半径
     * @param partialTick 帧间插值（0~1），做动画用得上
     */
    void render(GuiGraphics graphics,
                int width,
                int height,
                int centerX,
                int centerY,
                int radiusPx,
                float partialTick);
}
