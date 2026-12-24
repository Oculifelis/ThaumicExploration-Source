package com.thaumaturgicexploration.seal;

import com.thaumaturgicexploration.seal.SealNetworks.ChestNetwork;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.thaumaturgicexploration.TXRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import com.thaumaturgicexploration.util.ValueInput;
import com.thaumaturgicexploration.util.ValueOutput;
import org.jetbrains.annotations.Nullable;

/** Remembers which network number this bound chest is on; the colour is in the block state. */
public class BoundChestBlockEntity extends BlockEntity {
    private int id;
    private @Nullable ChestNetwork network;
    private int seenRevision = -1;

    // The lid, client side: it moves a tenth of the way each tick, as the original's did.
    private boolean opened;
    private float lid;
    private float lastLid;
    /** Who has this very chest open; another chest of the network keeps its own lid. */
    private final ContainerOpenersCounter openers = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int before, int now) {
            level.blockEvent(pos, state.getBlock(), 1, now);
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof ChestMenu menu && menu.getContainer() instanceof BoundChestView view && view.chest() == BoundChestBlockEntity.this;
        }
    };

    public BoundChestBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.BOUND_CHEST_BE.get(), pos, state);
    }

    void bind(int id) {
        this.id = id;
        network = null;
        setChanged();
    }

    /** The shared slots this chest opens; null on the client. */
    public @Nullable ChestNetwork network() {
        if (network == null && level instanceof ServerLevel server) {
            network = SealNetworks.get(server.getServer()).chest(link().key());
        }
        return network;
    }

    void startOpen(Player player) {
        if (!isRemoved() && !player.isSpectator()) {
            openers.incrementOpeners(player, level, worldPosition, getBlockState());
        }
    }

    void stopOpen(Player player) {
        if (!isRemoved() && !player.isSpectator()) {
            openers.decrementOpeners(player, level, worldPosition, getBlockState());
        }
    }

    void recheckOpeners() {
        if (!isRemoved()) {
            openers.recheckOpeners(level, worldPosition, getBlockState());
        }
    }

    @Override
    public boolean triggerEvent(int event, int count) {
        if (event == 1) {
            opened = count > 0;
            return true;
        }
        return super.triggerEvent(event, count);
    }

    /** How far the lid is up, 0 to 1. */
    public float lid(float partialTick) {
        return Mth.lerp(partialTick, lastLid, lid);
    }

    /** Moves the lid. The chest sounds as it starts to open and when it is half shut, both from the original. */
    public static void clientTick(Level level, BlockPos pos, BlockState state, BoundChestBlockEntity chest) {
        chest.lastLid = chest.lid;
        if (chest.opened && chest.lid < 1) {
            if (chest.lid == 0) {
                chest.lidSound(level, SoundEvents.CHEST_OPEN);
            }
            chest.lid = Math.min(1, chest.lid + 0.1f);
        } else if (!chest.opened && chest.lid > 0) {
            chest.lid = Math.max(0, chest.lid - 0.1f);
            if (chest.lid < 0.5f && chest.lastLid >= 0.5f) {
                chest.lidSound(level, SoundEvents.CHEST_CLOSE);
            }
        }
    }

    private void lidSound(Level level, SoundEvent sound) {
        level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, sound, SoundSource.BLOCKS,
                0.5f, level.getRandom().nextFloat() * 0.1f + 0.9f, false);
    }

    /** Another chest of the network, or a hopper far away, may have changed the slots: tell the comparators here. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, BoundChestBlockEntity chest) {
        ChestNetwork net = chest.network();
        if (net != null && net.revision() != chest.seenRevision) {
            chest.seenRevision = net.revision();
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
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
        network = null;
    }
}
