package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端 → 客户端：星图（星子嵌入图）内容。
 *
 * 节点坐标不传：客户端用同一份 {@code core/StarMapLayout} 按境界算坐标，
 * 两边永远一致，也省得把几十个浮点数塞进包里。
 *
 * @param stageIndex   境界序号（决定用哪套图形）
 * @param elementName  当前系的名字（"火系"）
 * @param stageName    境界名（"初阶"）
 * @param formName     形态名（"星轨" / "星图" / "星座" / "星宫" / "星宿"）
 * @param nodeCount    这套图形有几个节点
 * @param starsPerNode 每点亮一个节点要几颗星子
 * @param stageStars   本境界已凝练的星子数
 * @param litNodes     已点亮节点数
 * @param hint         底部提示语
 */
public record StarMapPayload(int stageIndex,
                             String elementName,
                             String stageName,
                             String formName,
                             int nodeCount,
                             int starsPerNode,
                             int stageStars,
                             int litNodes,
                             String hint) {

    public StarMapPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readUtf(32), buf.readUtf(32), buf.readUtf(16),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(200));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(stageIndex);
        buf.writeUtf(elementName, 32);
        buf.writeUtf(stageName, 32);
        buf.writeUtf(formName, 16);
        buf.writeVarInt(nodeCount);
        buf.writeVarInt(starsPerNode);
        buf.writeVarInt(stageStars);
        buf.writeVarInt(litNodes);
        buf.writeUtf(hint, 200);
    }

    /** 现在最多能点亮到第几个节点（受星子数限制） */
    public int maxLit() {
        if (starsPerNode <= 0) {
            return 0;
        }

        return Math.min(nodeCount, stageStars / starsPerNode);
    }
}
