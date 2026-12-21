package com.startractmagic;

import com.startractmagic.core.ElementColors;
import com.startractmagic.core.MagicElement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.util.Random;

/**
 * 觉醒仪式（M2）：一次持续 10 秒的粒子光效。
 *
 * 设计要点：
 * 1. 结果在仪式【开始那一刻】就已经摇定（不然没法决定最后要收束成哪一系的颜色），
 *    但真正写进玩家数据是在仪式【结束那一刻】——中途被打断就当作没觉醒，石头退还。
 * 2. 光效分三段：
 *    - 前 40%：彩色乱闪（谁都不知道会出什么系）；
 *    - 40%~75%：彩色逐渐减少、目标系的颜色逐渐增多（"要显现了"）；
 *    - 最后 25%：只剩目标系的颜色，收束成一个光柱。
 * 3. 整个仪式只用服务端发粒子，客户端什么都不用改：
 *    光圈是围着台子转的，玩家在哪儿看都一致。
 */
public class AwakeningRitual {

    /** 仪式总时长：200 tick = 10 秒 */
    public static final int DURATION_TICKS = 200;

    /** 中途允许离台子的最远距离（格），超过就算中断 */
    private static final double MAX_DISTANCE_SQR = 12.0D * 12.0D;

    /** 仪式的三种结局 */
    public enum Outcome {
        /** 还在进行 */
        RUNNING,
        /** 正常结束，可以落地觉醒结果 */
        SUCCESS,
        /** 中断（走开、跨维度、死亡），石头要退还 */
        ABORTED
    }

    private final BlockPos pos;
    private final int stageIndex;
    private final MagicElement element;
    private final double chance;

    /** 仪式消耗掉的那颗石头（普通觉醒石没有 spec，所以存 ItemStack 而不是 spec），中断时原样退还 */
    private final ItemStack consumed;

    private int ticks;
    private final Random random = new Random();

    public AwakeningRitual(BlockPos pos,
                           int stageIndex,
                           MagicElement element,
                           double chance,
                           ItemStack consumed) {
        this.pos = pos;
        this.stageIndex = stageIndex;
        this.element = element;
        this.chance = chance;
        this.consumed = consumed == null ? ItemStack.EMPTY : consumed.copy();
    }

    public MagicElement getElement() {
        return element;
    }

    public double getChance() {
        return chance;
    }

    public int getStageIndex() {
        return stageIndex;
    }

    public ItemStack getConsumed() {
        return consumed;
    }

    public int getTicks() {
        return ticks;
    }

    /** 0.0 ~ 1.0 的进度 */
    public double getProgress() {
        return Math.min(1.0D, (double) ticks / DURATION_TICKS);
    }

    /**
     * 每 tick 推进一步。
     *
     * @return RUNNING / SUCCESS / ABORTED
     */
    public Outcome tick(ServerPlayer player) {
        ticks++;

        ServerLevel level = player.serverLevel();

        // 走太远 / 死了 → 中断
        if (player.isDeadOrDying()
                || player.blockPosition().distSqr(pos) > MAX_DISTANCE_SQR) {
            return Outcome.ABORTED;
        }

        spawnParticles(level);

        // 起手音 + 中段提示音
        if (ticks == 1) {
            level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE,
                    SoundSource.BLOCKS, 1.0F, 0.7F);
        } else if (ticks == DURATION_TICKS / 2) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.BLOCKS, 1.0F, 1.4F);
        }

        // 每 20 tick 报一次进度（actionbar，不刷聊天栏）
        if (ticks % 20 == 0) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal(
                            "觉醒仪式进行中… " + (int) Math.round(getProgress() * 100.0D) + "%"),
                    true);
        }

        if (ticks >= DURATION_TICKS) {
            // 收尾一击：元素色光柱
            level.sendParticles(new DustParticleOptions(colorOf(element), 1.4F),
                    centerX(), pos.getY() + 1.0D, centerZ(),
                    50, 0.25D, 0.9D, 0.25D, 0.05D);
            level.sendParticles(ParticleTypes.END_ROD,
                    centerX(), pos.getY() + 1.4D, centerZ(),
                    24, 0.3D, 0.6D, 0.3D, 0.03D);

            return Outcome.SUCCESS;
        }

        return Outcome.RUNNING;
    }

    // ------------------------------------------------------------------
    // 粒子
    // ------------------------------------------------------------------

    /** 每 2 tick 喷一次，三段颜色互不相同 */
    private void spawnParticles(ServerLevel level) {
        if (ticks % 2 != 0) {
            return;
        }

        double progress = getProgress();

        if (progress < 0.40D) {
            // 第一段：纯彩色乱闪
            for (int i = 0; i < 5; i++) {
                level.sendParticles(randomColor(0.9F), centerX(), pos.getY() + 0.9D, centerZ(),
                        1, 0.8D, 0.5D, 0.8D, 0.0D);
            }
            level.sendParticles(ParticleTypes.ENCHANT,
                    centerX(), pos.getY() + 1.0D, centerZ(),
                    3, 0.7D, 0.4D, 0.7D, 0.3D);
            return;
        }

        if (progress < 0.75D) {
            // 第二段：彩色与目标系颜色混合，目标色占比逐 tick 升高
            double elementRatio = (progress - 0.40D) / 0.35D;
            int elementCount = 1 + (int) Math.round(elementRatio * 5.0D);

            for (int i = 0; i < elementCount; i++) {
                level.sendParticles(new DustParticleOptions(colorOf(element), 1.1F),
                        centerX(), pos.getY() + 1.0D, centerZ(),
                        1, 0.6D, 0.6D, 0.6D, 0.0D);
            }
            for (int i = 0; i < 5 - elementCount; i++) {
                level.sendParticles(randomColor(0.9F), centerX(), pos.getY() + 1.0D, centerZ(),
                        1, 0.8D, 0.6D, 0.8D, 0.0D);
            }
            return;
        }

        // 第三段：只剩目标系颜色，越靠近结束越收紧
        double radius = 0.75D - (progress - 0.75D) * 2.0D;
        radius = Math.max(0.15D, radius);

        level.sendParticles(new DustParticleOptions(colorOf(element), 1.3F),
                centerX(), pos.getY() + 1.0D, centerZ(),
                10, radius, 0.8D, radius, 0.0D);
        level.sendParticles(ParticleTypes.END_ROD,
                centerX(), pos.getY() + 1.2D, centerZ(),
                2, radius * 0.6D, 0.5D, radius * 0.6D, 0.02D);
    }

    private double centerX() {
        return pos.getX() + 0.5D;
    }

    private double centerZ() {
        return pos.getZ() + 0.5D;
    }

    /** 目标系的颜色 */
    private static Vector3f colorOf(MagicElement element) {
        return new Vector3f(ElementColors.red(element),
                ElementColors.green(element),
                ElementColors.blue(element));
    }

    /** 随机彩色（色相转一圈），第一段的"不知道会出什么"就靠它 */
    private ParticleOptions randomColor(float scale) {
        return new DustParticleOptions(hsbToRgb(random.nextFloat(), 0.75F, 1.0F), scale);
    }

    /**
     * HSB → RGB（自己写，避免依赖 java.awt：服务端不保证带桌面模块）。
     *
     * @param hue        色相 0~1
     * @param saturation 饱和度 0~1
     * @param brightness 亮度 0~1
     */
    private static Vector3f hsbToRgb(float hue, float saturation, float brightness) {
        int sector = (int) (hue * 6.0F) % 6;
        float fraction = hue * 6.0F - (float) (int) (hue * 6.0F);

        float p = brightness * (1.0F - saturation);
        float q = brightness * (1.0F - saturation * fraction);
        float t = brightness * (1.0F - saturation * (1.0F - fraction));

        return switch (sector) {
            case 0 -> new Vector3f(brightness, t, p);
            case 1 -> new Vector3f(q, brightness, p);
            case 2 -> new Vector3f(p, brightness, t);
            case 3 -> new Vector3f(p, q, brightness);
            case 4 -> new Vector3f(t, p, brightness);
            default -> new Vector3f(brightness, p, q);
        };
    }
}
