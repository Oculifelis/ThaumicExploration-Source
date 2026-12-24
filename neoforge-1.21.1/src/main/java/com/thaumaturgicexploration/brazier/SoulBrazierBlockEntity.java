package com.thaumaturgicexploration.brazier;

import com.thaumaturgicexploration.ThaumaturgicExploration;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.aura.VisRelayHelper;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import com.leclowndu93150.thaumaturge.api.taint.TaintApi;
import com.leclowndu93150.thaumaturge.api.warp.IPlayerWarp;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.thaumaturgicexploration.TXDataMaps;
import com.thaumaturgicexploration.TXDataMaps.Brazier;
import com.thaumaturgicexploration.TXRegistry;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.thaumaturgicexploration.util.ValueInput;
import com.thaumaturgicexploration.util.ValueOutput;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * Soul Brazier: holds its owner's permanent warp while it burns. It burns on vis drawn from a relay (or the aura) and
 * essentia piped in from below; while lit it keeps its chunk loaded and the land around it slowly sickens with taint.
 * When it goes out or is broken the warp goes back to its owner, at once if online or at their next login.
 * All numbers are the soul_brazier block data map.
 */
public final class SoulBrazierBlockEntity extends BlockEntity implements IEssentiaTransport {
    private static final int SUCTION = 128;
    private static boolean warnedAspect;

    private @Nullable UUID owner;
    private int storedWarp;
    private int vis;
    private int essentia;
    private boolean active;
    private int tick;

    public SoulBrazierBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.SOUL_BRAZIER_BE.get(), pos, state);
    }

    private @Nullable Brazier settings() {
        return getBlockState().getBlock().builtInRegistryHolder().getData(TXDataMaps.SOUL_BRAZIER);
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public boolean active() {
        return active;
    }

    public int storedWarp() {
        return storedWarp;
    }

    /** The owner hands over their permanent warp. */
    void light(ServerPlayer player) {
        Brazier b = settings();
        if (b == null) {
            return;
        }
        if (owner != null && !owner.equals(player.getUUID())) {
            player.displayClientMessage(Component.translatable("block.thaumaturgicexploration.soul_brazier.not_owner"), true);
        } else if (!powered(b)) {
            player.displayClientMessage(Component.translatable("block.thaumaturgicexploration.soul_brazier.no_power"), true);
        } else {
            IPlayerWarp warp = WarpHelper.getWarp(player);
            int permanent = warp == null ? 0 : warp.get(WarpType.PERMANENT);
            if (permanent <= 0) {
                player.displayClientMessage(Component.translatable("block.thaumaturgicexploration.soul_brazier.no_warp"), true);
                return;
            }
            owner = player.getUUID();
            WarpHelper.addWarp(player, -permanent, WarpType.PERMANENT);
            storedWarp += permanent;
            setActive(true);
            player.displayClientMessage(Component.translatable("block.thaumaturgicexploration.soul_brazier.stored", permanent), true);
        }
    }

    private boolean powered(Brazier b) {
        return vis >= b.visPerCycle() && essentia >= b.essentiaPerCycle();
    }

    private void setActive(boolean on) {
        active = on;
        if (level instanceof ServerLevel server) {
            BrazierTickets.force(server, worldPosition, on);
            server.setBlockAndUpdate(worldPosition, getBlockState().setValue(SoulBrazierBlock.LIT, on));
        }
        setChanged();
    }

    /** Gives the stored warp back to the owner and goes out. */
    void returnWarp(ServerLevel level) {
        returnWarp(level, false);
    }

    private void returnWarp(ServerLevel level, boolean removing) {
        if (owner != null && storedWarp > 0) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
            if (player != null) {
                WarpHelper.addWarp(player, storedWarp, WarpType.PERMANENT);
                player.sendSystemMessage(Component.translatable("block.thaumaturgicexploration.soul_brazier.returned", storedWarp));
            } else {
                PendingWarp.get(level.getServer()).add(owner, storedWarp);
            }
        }
        storedWarp = 0;
        if (active) {
            if (removing) {
                active = false;
                BrazierTickets.force(level, worldPosition, false);
            } else {
                setActive(false);
            }
        }
    }

    static void serverTick(net.minecraft.world.level.Level lvl, BlockPos pos, BlockState state, SoulBrazierBlockEntity be) {
        if (lvl instanceof ServerLevel level) {
            be.tick(level);
        }
    }

    private void tick(ServerLevel level) {
        Brazier b = settings();
        if (b == null) {
            return;
        }
        tick++;
        if (tick % 5 == 0) {
            refuel(level, b);
        }
        if (!active) {
            return;
        }
        if (tick % 10 == 0) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
                    worldPosition.getZ() + 0.5, 3, 0.15, 0.1, 0.15, 0.01);
        }
        if (tick % b.taintInterval() == 0) {
            sicken(level, b);
        }
        if (tick % b.cycle() == 0) {
            if (!powered(b)) {
                returnWarp(level);
                return;
            }
            vis -= b.visPerCycle();
            essentia -= b.essentiaPerCycle();
            setChanged();
        }
    }

    private void refuel(ServerLevel level, Brazier b) {
        boolean dirty = false;
        if (vis < b.visCapacity()) {
            int want = Math.min(100, b.visCapacity() - vis);
            try (Transaction tx = Transaction.openRoot()) {
                int got = VisRelayHelper.drainCentivis(level, worldPosition, b.vis(), want, tx);
                if (got <= 0) {
                    got = Math.round(AuraHelper.drainVis(level, worldPosition, want / 100f, tx) * 100);
                }
                tx.commit();
                if (got > 0) {
                    vis += got;
                    dirty = true;
                }
            }
        }
        Holder<IAspect> aspect = essentia < b.essentiaCapacity() ? aspect(level, b) : null;
        if (aspect != null) {
            IEssentiaTransport below = level.getCapability(EssentiaCapabilities.TRANSPORT, worldPosition.below(), Direction.UP);
            if (below != null && below.canOutputTo(Direction.UP) && below.getSuctionAmount(Direction.UP) < SUCTION) {
                int took = below.takeEssentia(aspect, 1, Direction.UP);
                if (took > 0) {
                    essentia += took;
                    dirty = true;
                }
            }
        }
        if (dirty) {
            setChanged();
        }
    }

    /** Warp released into the land: taint fibres creep in at a random spot around the brazier. */
    private void sicken(ServerLevel level, Brazier b) {
        int r = b.taintRadius();
        BlockPos at = worldPosition.offset(level.getRandom().nextInt(2 * r + 1) - r, 0, level.getRandom().nextInt(2 * r + 1) - r);
        if (!level.isLoaded(at)) {
            return;
        }
        at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        TaintApi.addEcologicalPressure(level, at, b.taintPressure());
        TaintApi.spreadFibres(level, at, false);
    }

    /** Called by the block when it is broken. */
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            returnWarp(server, true);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueOutput output = new ValueOutput(nbt, registries);
        super.saveAdditional(nbt, registries);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putInt("stored_warp", storedWarp);
        output.putInt("vis", vis);
        output.putInt("essentia", essentia);
        output.putBoolean("active", active);
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueInput input = new ValueInput(nbt, registries);
        super.loadAdditional(nbt, registries);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        storedWarp = input.getIntOr("stored_warp", 0);
        vis = input.getIntOr("vis", 0);
        essentia = input.getIntOr("essentia", 0);
        active = input.getBooleanOr("active", false);
    }

    /** The essentia it burns; null, with one line in the log, when a datapack names an aspect that does not exist. */
    private static @Nullable Holder<IAspect> aspect(net.minecraft.world.level.Level level, Brazier b) {
        Holder<IAspect> aspect = level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).get(b.essentia()).orElse(null);
        if (aspect == null && !warnedAspect) {
            warnedAspect = true;
            ThaumaturgicExploration.LOG.warn("The soul_brazier data map names an unknown essentia aspect: {}", b.essentia());
        }
        return aspect;
    }

    // Essentia comes in from a tube underneath only, so tubes route its aspect toward the brazier.
    @Override
    public boolean isConnectable(Direction side) {
        return side == Direction.DOWN;
    }

    @Override
    public boolean canInputFrom(Direction side) {
        return side == Direction.DOWN;
    }

    @Override
    public boolean canOutputTo(Direction side) {
        return false;
    }

    @Override
    public void setSuction(Holder<IAspect> aspect, int amount) {
    }

    @Override
    public @Nullable Holder<IAspect> getSuctionType(Direction side) {
        Brazier b = settings();
        return side != null && side != Direction.DOWN || b == null || level == null ? null : aspect(level, b);
    }

    @Override
    public int getSuctionAmount(Direction side) {
        Brazier b = settings();
        return (side == null || side == Direction.DOWN) && b != null && essentia < b.essentiaCapacity()
                && level != null && aspect(level, b) != null ? SUCTION : 0;
    }

    @Override
    public int takeEssentia(Holder<IAspect> aspect, int amount, Direction side) {
        return 0;
    }

    @Override
    public int spaceFor(Holder<IAspect> aspect, Direction side) {
        Brazier b = settings();
        return b == null || side != Direction.DOWN || !aspect.is(b.essentia()) ? 0 : Math.max(0, b.essentiaCapacity() - essentia);
    }

    @Override
    public int addEssentia(Holder<IAspect> aspect, int amount, Direction side) {
        Brazier b = settings();
        if (b == null || side != Direction.DOWN || !aspect.is(b.essentia())) {
            return 0;
        }
        int added = Math.min(amount, b.essentiaCapacity() - essentia);
        if (added > 0) {
            essentia += added;
            setChanged();
        }
        return added;
    }

    @Override
    public @Nullable Holder<IAspect> getEssentiaType(Direction side) {
        return null;
    }

    @Override
    public int getEssentiaAmount(Direction side) {
        return 0;
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    boolean ownedBy(Player player) {
        return owner == null || owner.equals(player.getUUID());
    }

    Optional<UUID> owner() {
        return Optional.ofNullable(owner);
    }
}
