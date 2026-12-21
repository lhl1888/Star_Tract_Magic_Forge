package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端 → 客户端：成神之球（禁咒之后的无限成长界面）。
 *
 * @param level        当前神性等级（0 = 一次都没点过）
 * @param stars        当前系本境界的星子（够 100 就能灌注一次）
 * @param starsPerTap  每次灌注要献祭多少星子
 * @param manaBonus    已经吃到的魔力上限加成（等级 × 每级加成）
 * @param elementName  当前系（扣的就是这个系的星子）
 * @param hint         底部提示语
 * @param ready        是否已达 100 级（成神条件满足）
 * @param unlocked     "这个系现在能献祭吗"（禁咒境界 + 三阶魔法全解锁）；
 *                     为 false 时客户端连长按都不允许，只显示提示
 */
public record GodOrbPayload(int level,
                           int stars,
                           int starsPerTap,
                           int manaBonus,
                           String elementName,
                           String hint,
                           boolean ready,
                           boolean unlocked) {

    public GodOrbPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(32), buf.readUtf(200), buf.readBoolean(), buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(level);
        buf.writeVarInt(stars);
        buf.writeVarInt(starsPerTap);
        buf.writeVarInt(manaBonus);
        buf.writeUtf(elementName, 32);
        buf.writeUtf(hint, 200);
        buf.writeBoolean(ready);
        buf.writeBoolean(unlocked);
    }

    /** 条件齐了吗（禁咒 + 三阶全解锁） */
    public boolean canPour() {
        return unlocked;
    }

    /** 现在能不能真的灌满（条件齐 + 星子够） */
    public boolean canTap() {
        return unlocked && stars >= starsPerTap;
    }

    /** 还差多少星子才能灌一次（够了返回 0） */
    public int missingStars() {
        return Math.max(0, starsPerTap - stars);
    }
}
