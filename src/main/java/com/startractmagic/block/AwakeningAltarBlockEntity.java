package com.startractmagic.block;

import com.startractmagic.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 觉醒台的方块实体：只存一样东西 —— 台子上放着的那颗觉醒石。
 *
 * 为什么必须要有它：
 * 玩家把石头"放"到台子上（不是拿在手上右键），这份数据得跟着世界存下来，
 * 退出重进、区块卸载再加载都不能丢，所以只能放在方块实体里走 NBT。
 */
public class AwakeningAltarBlockEntity extends BlockEntity {

    private static final String KEY_STONE = "Stone";

    /** 台子上的觉醒石，空 = 没放 */
    private ItemStack stone = ItemStack.EMPTY;

    public AwakeningAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.AWAKENING_ALTAR_BE.get(), pos, state);
    }

    public ItemStack getStone() {
        return stone;
    }

    /** 放石头 / 清空（传 ItemStack.EMPTY） */
    public void setStone(ItemStack stack) {
        this.stone = stack == null ? ItemStack.EMPTY : stack;
        setChanged();
    }

    public boolean hasStone() {
        return !stone.isEmpty();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

        if (!stone.isEmpty()) {
            CompoundTag stoneTag = new CompoundTag();
            stone.save(stoneTag);
            tag.put(KEY_STONE, stoneTag);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);

        if (tag.contains(KEY_STONE, Tag.TAG_COMPOUND)) {
            this.stone = ItemStack.of(tag.getCompound(KEY_STONE));
        } else {
            this.stone = ItemStack.EMPTY;
        }
    }
}
