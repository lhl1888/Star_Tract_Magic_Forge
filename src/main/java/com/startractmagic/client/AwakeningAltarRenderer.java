package com.startractmagic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.startractmagic.block.AwakeningAltarBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 把"台子上放着的那颗觉醒石"画出来（悬浮 + 缓慢自转）。
 *
 * 方块实体本身不会自己显示物品，没有这个渲染器的话，
 * 玩家把石头放上去之后台子上看起来还是空的，很难判断"到底放上了没"。
 */
public class AwakeningAltarRenderer implements BlockEntityRenderer<AwakeningAltarBlockEntity> {

    private final ItemRenderer itemRenderer;

    public AwakeningAltarRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(AwakeningAltarBlockEntity altar,
                       float partialTick,
                       PoseStack pose,
                       MultiBufferSource buffer,
                       int packedLight,
                       int packedOverlay) {
        ItemStack stack = altar.getStone();
        if (stack.isEmpty() || altar.getLevel() == null) {
            return;
        }

        float time = altar.getLevel().getGameTime() + partialTick;

        pose.pushPose();

        // 悬浮在台面上方，上下轻微浮动
        double bob = 0.06D * Math.sin(time * 0.08D);
        pose.translate(0.5D, 1.05D + bob, 0.5D);

        // 缓慢自转
        pose.mulPose(Axis.YP.rotationDegrees(time * 2.0F));

        pose.scale(0.7F, 0.7F, 0.7F);

        itemRenderer.renderStatic(stack, ItemDisplayContext.GROUND,
                packedLight, packedOverlay, pose, buffer,
                altar.getLevel(), (int) altar.getBlockPos().asLong());

        pose.popPose();
    }
}
