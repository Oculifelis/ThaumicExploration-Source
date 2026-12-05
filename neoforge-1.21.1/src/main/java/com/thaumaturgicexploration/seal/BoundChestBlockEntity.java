package com.thaumaturgicexploration.seal;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.thaumaturgicexploration.TXRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.thaumaturgicexploration.util.ValueInput;
import com.thaumaturgicexploration.util.ValueOutput;

/** Remembers which network number this bound chest is on; the colour is in the block state. */
public class BoundChestBlockEntity extends BlockEntity {
    private int id;

    public BoundChestBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.BOUND_CHEST_BE.get(), pos, state);
    }

    void bind(int id) {
        this.id = id;
        setChanged();
    }

    public SealLink link() {
        return new SealLink(getBlockState().getValue(BoundChestBlock.COLOR), id);
    }

    /** The loot table copies these onto the linked seal it drops, so the chest can be bound again elsewhere. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(TXRegistry.SEAL_LINK.get(), link());
        components.set(DataComponents.BASE_COLOR, link().color());
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueOutput out = new ValueOutput(nbt, registries);
        super.saveAdditional(nbt, registries);
        out.putInt("network_id", id);
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueInput in = new ValueInput(nbt, registries);
        super.loadAdditional(nbt, registries);
        id = in.getIntOr("network_id", 0);
    }
}
