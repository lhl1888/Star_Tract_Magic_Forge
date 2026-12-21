package com.startractmagic.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端 → 客户端：法师面板内容。
 *
 * 面板上的文字和"按钮亮不亮"都在服务端算好（见 MagePanel），
 * 客户端只负责画，避免两边各算一遍出现不一致。
 *
 * @param title   面板标题
 * @param lines   中间的信息行（境界、星子、魔力、加点……）
 * @param actions 五个按钮的文字（顺序固定 0~4）
 * @param mask    按钮可用标记，第 n 位为 1 表示第 n 个按钮可点
 * @param hint    底部提示语
 * @param element 当前操作的系（枚举名，如 "FIRE"）：客户端拿它选背景图、给按钮描边上色
 */
public record MagePanelPayload(String title,
                               List<String> lines,
                               List<String> actions,
                               int mask,
                               String hint,
                               String element) {

    /** 0 凝练星子 / 点亮星子 */
    public static final int ACTION_CONDENSE = 0;
    /** 1 解锁下一阶魔法 */
    public static final int ACTION_UNLOCK_TIER = 1;
    /** 2 突破到下一个大境界 */
    public static final int ACTION_ADVANCE = 2;
    /** 3 加 1 点 */
    public static final int ACTION_ADD_POINT = 3;
    /** 4 觉醒概率预览 */
    public static final int ACTION_AWAKEN_PREVIEW = 4;
    /** 5 切到上一个已觉醒的系 */
    public static final int ACTION_ELEMENT_PREV = 5;
    /** 6 切到下一个已觉醒的系 */
    public static final int ACTION_ELEMENT_NEXT = 6;
    /** 7 打开星图（点亮星子） */
    public static final int ACTION_STAR_MAP = 7;
    /** 8 打开成神之球（只在禁咒境界出现，占"突破"那一行） */
    public static final int ACTION_GOD_ORB = 8;

    /** 按钮总数（0~8） */
    public static final int ACTION_COUNT = 9;

    public MagePanelPayload(FriendlyByteBuf buf) {
        this(buf.readUtf(64), readLines(buf), readLines(buf), buf.readVarInt(), buf.readUtf(256),
                buf.readUtf(32));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(title, 64);
        writeLines(buf, lines);
        writeLines(buf, actions);
        buf.writeVarInt(mask);
        buf.writeUtf(hint, 256);
        buf.writeUtf(element == null ? "" : element, 32);
    }

    /** 第 action 个按钮能不能点 */
    public boolean isEnabled(int action) {
        return (mask & (1 << action)) != 0;
    }

    public String actionLabel(int action) {
        return action >= 0 && action < actions.size() ? actions.get(action) : "";
    }

    private static void writeLines(FriendlyByteBuf buf, List<String> values) {
        buf.writeVarInt(values.size());

        for (String value : values) {
            buf.writeUtf(value, 128);
        }
    }

    private static List<String> readLines(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<String> values = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            values.add(buf.readUtf(128));
        }

        return values;
    }
}
