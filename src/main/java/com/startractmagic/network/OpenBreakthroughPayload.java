package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端 → 客户端：突破考验的状态（既用来开界面，也用来每 tick 同步）。
 *
 * 客户端不做任何规则计算，只按这个包里的数字画界面：
 * 绿框位置、指针位置、命中次数、失误次数、是否已经开始。
 * 这样"玩家看到的指针"和"服务端判定的指针"永远是同一个，不会因为延迟判错。
 */
public record OpenBreakthroughPayload(int kind,
                                      int tier,
                                      int stageIndex,
                                      float zoneLow,
                                      float zoneHigh,
                                      float speed,
                                      int hits,
                                      int misses,
                                      int hitsRequired,
                                      int maxMisses,
                                      float pointer,
                                      int pointerDirection,
                                      int started) {

    public OpenBreakthroughPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeVarInt(tier);
        buf.writeVarInt(stageIndex);
        buf.writeFloat(zoneLow);
        buf.writeFloat(zoneHigh);
        buf.writeFloat(speed);
        buf.writeVarInt(hits);
        buf.writeVarInt(misses);
        buf.writeVarInt(hitsRequired);
        buf.writeVarInt(maxMisses);
        buf.writeFloat(pointer);
        buf.writeVarInt(pointerDirection);
        buf.writeVarInt(started);
    }

    /** 指针是否已经开始动 */
    public boolean isRunning() {
        return started != 0;
    }
}
