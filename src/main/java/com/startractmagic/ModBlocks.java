package com.startractmagic;

import com.startractmagic.block.AwakeningAltarBlock;
import com.startractmagic.block.AwakeningAltarBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 方块注册表（M2 起）。
 *
 * 方块物品（BlockItem）也在这里注册：Forge 里方块和"能拿在手上的那个物品"
 * 是两个注册表，缺了 BlockItem 方块放下去也捡不回来。
 *
 * 觉醒台现在带方块实体（BlockEntity）：觉醒石是"放在台子上"的，
 * 放上去之后要能被存档、被右键读出来，这就需要方块实体来存这个 ItemStack。
 */
public class ModBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, StarTractMagic.MOD_ID);

    public static final DeferredRegister<Item> BLOCK_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, StarTractMagic.MOD_ID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, StarTractMagic.MOD_ID);

    /** 觉醒台 */
    public static final RegistryObject<Block> AWAKENING_ALTAR =
            BLOCKS.register("awakening_altar", AwakeningAltarBlock::new);

    public static final RegistryObject<Item> AWAKENING_ALTAR_ITEM =
            BLOCK_ITEMS.register("awakening_altar",
                    () -> new BlockItem(AWAKENING_ALTAR.get(), new Item.Properties()));

    /**
     * 觉醒台的方块实体类型。
     *
     * 1.20.1 的 BlockEntityType.Builder 需要把"哪些方块用这个实体"写死，
     * 后面再给觉醒台加别的形态（比如升级版台子），只要往 validBlocks 里加就行。
     */
    public static final RegistryObject<BlockEntityType<AwakeningAltarBlockEntity>> AWAKENING_ALTAR_BE =
            BLOCK_ENTITIES.register("awakening_altar",
                    () -> BlockEntityType.Builder
                            .of(AwakeningAltarBlockEntity::new, AWAKENING_ALTAR.get())
                            .build(null));

    private ModBlocks() {
    }
}
