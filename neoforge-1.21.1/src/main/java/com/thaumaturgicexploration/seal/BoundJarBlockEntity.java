package com.thaumaturgicexploration.seal;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import com.leclowndu93150.thaumaturge.content.essentia.jar.BlockEntityJar;
import com.thaumaturgicexploration.TXRegistry;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.thaumaturgicexploration.util.ValueInput;
import com.thaumaturgicexploration.util.ValueOutput;
import com.leclowndu93150.thaumaturge.api.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * A bound jar: its essentia lives in the jar network, so every jar sealed with the same colour and seal name holds
 * the same essentia. Like a warded jar it draws from a tube above it; tubes and phials can fill and empty it on any
 * side. The client only sees a synced copy of the contents, for goggles and comparators.
 */
public class BoundJarBlockEntity extends BlockEntity implements IEssentiaTransport {
    /** The original's bound jar suction: above a warded jar's 32, so bound jars fill first on a tube network. */
    private static final int SUCTION = 40;

    private String name = "";
    private Optional<AspectInstance> shown = Optional.empty();
    private long seenRevision = -1;
    private @Nullable JarNetwork network;

    public BoundJarBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.BOUND_JAR_BE.get(), pos, state);
    }

    void bind(String name) {
        this.name = name;
        network = null;
        setChanged();
    }

    /** A jar seal tied to this jar's network: its colour, under its name. */
    ItemStack linkedSeal() {
        ItemStack seal = new ItemStack(TXRegistry.JAR_SEALS.get(getBlockState().getValue(BoundJarBlock.COLOR)).get());
        if (!name.isEmpty()) {
            seal.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        return seal;
    }

    public String key() {
        return SealNetworks.jarKey(getBlockState().getValue(BoundJarBlock.COLOR), name);
    }

    private @Nullable JarNetwork network() {
        if (network == null && level instanceof ServerLevel server) {
            network = SealNetworks.get(server.getServer()).jar(key());
        }
        return network;
    }

    /** What the network holds: the live amount on the server, the synced copy on the client. */
    public AspectList contents() {
        JarNetwork net = network();
        return net == null ? shownContents() : net.asList();
    }

    public AspectList shownContents() {
        return shown.map(AspectList::of).orElse(AspectList.EMPTY);
    }

    public int shownAmount() {
        return shown.map(AspectInstance::amount).orElse(0);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BoundJarBlockEntity jar) {
        JarNetwork net = jar.network();
        if (net == null) {
            return;
        }
        if (level.getGameTime() % 5 == 0) {
            jar.fillFromAbove(level, pos, net);
        }
        if (net.revision() != jar.seenRevision) {
            jar.seenRevision = net.revision();
            jar.shown = net.amount() > 0 ? Optional.of(new AspectInstance(net.aspect(), net.amount())) : Optional.empty();
            jar.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    /** One point at a time from a tube or container above with weaker suction, as warded jars do. */
    private void fillFromAbove(Level level, BlockPos pos, JarNetwork net) {
        if (net.amount() >= net.capacity()) {
            return;
        }
        IEssentiaTransport above = level.getCapability(EssentiaCapabilities.TRANSPORT, pos.above(), Direction.DOWN);
        if (above == null || !above.canOutputTo(Direction.DOWN) || above.getSuctionAmount(Direction.DOWN) >= SUCTION) {
            return;
        }
        Holder<IAspect> aspect = net.aspect() != null ? net.aspect() : above.getEssentiaType(Direction.DOWN);
        if (aspect != null && above.getEssentiaAmount(Direction.DOWN) > 0) {
            net.add(aspect, above.takeEssentia(aspect, 1, Direction.DOWN));
        }
    }

    // Essentia transport (tubes), server side.
    @Override
    public boolean isConnectable(Direction side) {
        return true;
    }

    @Override
    public boolean canInputFrom(Direction side) {
        return true;
    }

    @Override
    public boolean canOutputTo(Direction side) {
        return true;
    }

    @Override
    public void setSuction(Holder<IAspect> aspect, int amount) {
    }

    @Override
    public @Nullable Holder<IAspect> getSuctionType(Direction side) {
        JarNetwork net = network();
        return net == null ? null : net.aspect();
    }

    @Override
    public int getSuctionAmount(Direction side) {
        JarNetwork net = network();
        return net != null && net.amount() < net.capacity() ? SUCTION : 0;
    }

    @Override
    public int getMinimumSuction() {
        return SUCTION;
    }

    @Override
    public int takeEssentia(Holder<IAspect> aspect, int amount, Direction side) {
        JarNetwork net = network();
        return net == null ? 0 : net.take(aspect, amount);
    }

    @Override
    public int addEssentia(Holder<IAspect> aspect, int amount, Direction side) {
        JarNetwork net = network();
        return net == null ? 0 : net.add(aspect, amount);
    }

    @Override
    public int spaceFor(Holder<IAspect> aspect, Direction side) {
        JarNetwork net = network();
        if (net != null) {
            return net.room(aspect);
        }
        boolean other = shown.isPresent() && !JarNetwork.same(shown.get().aspect(), aspect);
        return other ? 0 : BlockEntityJar.CAPACITY - shownAmount();
    }

    @Override
    public @Nullable Holder<IAspect> getEssentiaType(Direction side) {
        JarNetwork net = network();
        return net == null ? null : net.aspect();
    }

    @Override
    public int getEssentiaAmount(Direction side) {
        JarNetwork net = network();
        return net == null ? 0 : net.amount();
    }

    /** Transactional view of the network for Thaumaturge's essentia storage capability. */
    public @Nullable IEssentiaStorage storage() {
        JarNetwork net = network();
        if (net == null) {
            return null;
        }
        return new IEssentiaStorage() {
            @Override
            public AspectList contents() {
                return net.asList();
            }

            @Override
            public int insert(Holder<IAspect> aspect, int amount, boolean simulate) {
                try (com.leclowndu93150.thaumaturge.api.transaction.Transaction tx = com.leclowndu93150.thaumaturge.api.transaction.Transaction.openRoot()) {
                    int put = net.insert(aspect, amount, tx);
                    if (!simulate) {
                        tx.commit();
                    }
                    return put;
                }
            }

            @Override
            public int extract(Holder<IAspect> aspect, int amount, boolean simulate) {
                try (com.leclowndu93150.thaumaturge.api.transaction.Transaction tx = com.leclowndu93150.thaumaturge.api.transaction.Transaction.openRoot()) {
                    int got = net.extract(aspect, amount, tx);
                    if (!simulate) {
                        tx.commit();
                    }
                    return got;
                }
            }

            @Override
            public int insert(Holder<IAspect> aspect, int amount, TransactionContext tx) {
                return net.insert(aspect, amount, tx);
            }

            @Override
            public int extract(Holder<IAspect> aspect, int amount, TransactionContext tx) {
                return net.extract(aspect, amount, tx);
            }

            @Override
            public long contentRevision() {
                return net.revision();
            }
        };
    }

    /** The network's name shows as the jar's own (pick block, tooltips). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!name.isEmpty()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueOutput out = new ValueOutput(nbt, registries);
        super.saveAdditional(nbt, registries);
        out.putString("network", name);
        shown.ifPresent(s -> out.store("shown", AspectInstance.CODEC, s));
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueInput in = new ValueInput(nbt, registries);
        super.loadAdditional(nbt, registries);
        name = in.getStringOr("network", "");
        network = null;
        shown = in.read("shown", AspectInstance.CODEC);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
