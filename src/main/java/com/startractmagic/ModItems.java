package com.startractmagic;

import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStoneSpec;
import com.startractmagic.core.MagicStoneTier;
import com.startractmagic.item.MagicStoneItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 物品注册表。
 *
 * Forge 用 DeferredRegister 延迟注册：类加载时不直接往注册表里塞，
 * 等 modBus 事件触发时统一交给 Forge，顺序和安全都有保证。
 */
public class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, StarTractMagic.MOD_ID);

    /** 星尘碎片 */
    public static final RegistryObject<Item> STAR_DUST =
            ITEMS.register("star_dust", () -> new StarDustItem(new Item.Properties()));

    /**
     * 普通觉醒石（M2）。
     *
     * 作用只有一个：让"觉醒仪式"能开起来。
     * 不带任何系加成，也就是完全按当前境界的裸概率摇；
     * 之所以必须有它，是因为按系的觉醒石（76 种）都偏稀有，
     * 没有这个兜底材料的话，玩家抽不到想要的系就会直接卡死流程。
     */
    public static final RegistryObject<Item> COMMON_STONE =
            ITEMS.register("common_stone", () -> new Item(new Item.Properties()));

    /** 是不是"能放到觉醒台上"的觉醒石（普通觉醒石或 76 种按系觉醒石） */
    public static boolean isAwakeningStone(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }

        return stack.getItem() instanceof MagicStoneItem || stack.is(COMMON_STONE.get());
    }

    // =================================================================
    // 觉醒石：19 个系 × 4 个品阶 = 76 种，全部用循环批量注册
    // 物品 id 规则见 MagicStoneSpec#itemId()，例如 fire_stone_spirit
    // =================================================================

    /** 系 → 品阶 → 物品，方便按"火系四档"一次拿全 */
    private static final Map<MagicElement, Map<MagicStoneTier, RegistryObject<Item>>> STONES =
            new EnumMap<>(MagicElement.class);

    /** 按注册顺序排好的全部觉醒石（创造页、语言文件核对都按这个顺序） */
    private static final List<MagicStoneSpec> ALL_STONES = new ArrayList<>();

    static {
        for (MagicElement element : MagicElement.values()) {
            // 恶魔系暂不开放，也就不给石头
            if (element == MagicElement.DEMON) {
                continue;
            }

            Map<MagicStoneTier, RegistryObject<Item>> perTier = new EnumMap<>(MagicStoneTier.class);

            for (MagicStoneTier tier : MagicStoneTier.values()) {
                MagicStoneSpec spec = new MagicStoneSpec(element, tier);
                perTier.put(tier, ITEMS.register(spec.itemId(),
                        () -> new MagicStoneItem(spec, new Item.Properties())));
                ALL_STONES.add(spec);
            }

            STONES.put(element, perTier);
        }
    }

    /** 全部觉醒石（不可变，按"系优先、品阶递增"排列） */
    public static List<MagicStoneSpec> allStones() {
        return Collections.unmodifiableList(ALL_STONES);
    }

    /** 取某个"系 + 品阶"的物品 */
    public static Item stoneItem(MagicStoneSpec spec) {
        if (spec == null) {
            return null;
        }

        Map<MagicStoneTier, RegistryObject<Item>> perTier = STONES.get(spec.element());
        if (perTier == null) {
            return null;
        }

        RegistryObject<Item> item = perTier.get(spec.tier());
        return item == null ? null : item.get();
    }

    /** 取某个系某一档的物品（给指令、掉落表、调试用） */
    public static Item stoneItem(MagicElement element, MagicStoneTier tier) {
        return stoneItem(new MagicStoneSpec(element, tier));
    }

    /**
     * 把一叠物品翻译成觉醒石身份（不是觉醒石就返回 null）。
     * 觉醒台判断"副手放的是哪个系的哪一档"就走这里。
     */
    public static MagicStoneSpec stoneSpecOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }

        if (stack.getItem() instanceof MagicStoneItem stoneItem) {
            return stoneItem.getSpec();
        }

        return null;
    }

    /** 创造模式标签页：魔法材料 */
    public static class Tabs {

        public static final DeferredRegister<CreativeModeTab> TABS =
                DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StarTractMagic.MOD_ID);

        public static final RegistryObject<CreativeModeTab> MAGIC_MATERIALS =
                TABS.register("star_tract_magic", () -> CreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.star_tract_magic"))
                        .icon(() -> new ItemStack(ModItems.STAR_DUST.get()))
                        .displayItems((parameters, output) -> {
                            output.accept(ModItems.STAR_DUST.get());
                            output.accept(ModItems.COMMON_STONE.get());

                            // 19 系 × 4 档，按"系优先、品阶递增"排列
                            for (MagicStoneSpec spec : ALL_STONES) {
                                Item stone = stoneItem(spec);
                                if (stone != null) {
                                    output.accept(stone);
                                }
                            }

                            output.accept(ModBlocks.AWAKENING_ALTAR_ITEM.get());
                        })
                        .build());

        private Tabs() {
        }
    }

    private ModItems() {
    }
}
