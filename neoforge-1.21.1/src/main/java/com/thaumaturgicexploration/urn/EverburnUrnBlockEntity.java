package com.thaumaturgicexploration.urn;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.aura.VisRelayHelper;
import com.thaumaturgicexploration.TXDataMaps;
import com.thaumaturgicexploration.TXDataMaps.UrnSource;
import com.thaumaturgicexploration.TXRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * Turns vis into fluid: the Everburn Urn draws Ignis and fills itself with lava, which buckets and pipes take out of
 * the top. Which fluid, which aspect, and the rates all come from the urn_source data map on the block.
 */
public class EverburnUrnBlockEntity extends BlockEntity {
    private final Tank tank = new Tank();

    public EverburnUrnBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.EVERBURN_URN_BE.get(), pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    @Nullable UrnSource source() {
        return getBlockState().getBlock().builtInRegistryHolder().getData(TXDataMaps.URN_SOURCE);
    }

    /** Output only: nothing can be poured in, and the capacity follows the data map. */
    private final class Tank extends FluidTank {
        Tank() {
            super(Integer.MAX_VALUE);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public int getCapacity() {
            UrnSource source = source();
            return source == null ? 0 : source.capacity();
        }

        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EverburnUrnBlockEntity be) {
        UrnSource source = be.source();
        if (source == null || level.getGameTime() % source.interval() != 0) {
            return;
        }
        int stored = be.tank.getFluidAmount();
        if (stored + source.mbPerDrain() > source.capacity()) {
            return;
        }
        if (drain((ServerLevel) level, pos, source)) {
            be.tank.setFluid(new FluidStack(source.fluid(), stored + source.mbPerDrain()));
            be.setChanged();
        }
    }

    /** Takes the vis from a relay network if one reaches the urn, otherwise straight from the chunk's aura. */
    private static boolean drain(ServerLevel level, BlockPos pos, UrnSource source) {
        try (Transaction tx = Transaction.openRoot()) {
            int got = VisRelayHelper.drainCentivis(level, pos, source.aspect(), source.centivis(), tx);
            if (got < source.centivis()) {
                float want = (source.centivis() - got) / 100f;
                if (AuraHelper.drainVis(level, pos, want, tx) < want) {
                    return false;
                }
            }
            tx.commit();
            return true;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        super.saveAdditional(nbt, registries);
        nbt.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        super.loadAdditional(nbt, registries);
        tank.readFromNBT(registries, nbt.getCompound("tank"));
    }
}
