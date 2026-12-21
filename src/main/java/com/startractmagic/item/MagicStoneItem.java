package com.startractmagic.item;

import com.startractmagic.core.MagicStoneSpec;
import com.startractmagic.core.MagicStoneTier;
import com.startractmagic.core.MagicElement;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 觉醒石物品（M2）。
 *
 * 所有"系 × 品阶"的觉醒石共用这一个类，身份存在 {@link MagicStoneSpec} 里：
 * 火系觉醒石只提高火系，雷系觉醒石只提高雷系，互不干扰。
 */
public class MagicStoneItem extends Item {

    private final MagicStoneSpec spec;

    public MagicStoneItem(MagicStoneSpec spec, Properties properties) {
        super(properties);
        this.spec = spec;
    }

    public MagicStoneSpec getSpec() {
        return spec;
    }

    public MagicElement getElement() {
        return spec.element();
    }

    public MagicStoneTier getTier() {
        return spec.tier();
    }

    /** 物品提示：这石头是哪个系的、能把这个系的觉醒概率提到多少 */
    @Override
    public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.literal("觉醒台材料：放在副手，配合星尘碎片觉醒新系")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("只提高「" + spec.element().getFullName() + "」的觉醒概率：×"
                        + String.format("%.1f", spec.tier().getMultiplier()))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("其它系概率不受影响")
                .withStyle(ChatFormatting.DARK_GRAY));

        super.appendHoverText(stack, level, tooltip, flag);
    }
}
