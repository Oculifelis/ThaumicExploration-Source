package com.thaumaturgicexploration.brain;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.thaumaturgicexploration.TXDataMaps;
import com.thaumaturgicexploration.TXDataMaps.Replicator;
import com.thaumaturgicexploration.TXRegistry;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Thaumic Replicator: holds a template of a plain building block (the replicable item tag). A redstone pulse starts
 * a copy; it draws the block's aspects, one point at a time, from any essentia storage (jars) in range, then forms
 * the copy. Range and pace are the replicator block data map; the costs are Thaumaturge's own item aspects.
 */
public class ReplicatorBlockEntity extends BlockEntity {
    public static final TagKey<Item> REPLICABLE = TagKey.create(Registries.ITEM, ThaumaturgicExploration.id("replicable"));

    /**
     * Idle, or crafting one copy. The aspects still required, the tick counter and the found sources belong to
     * {@link State#CRAFTING} only: every change of state goes through {@link #enter}, which sets them all, and they
     * are saved only while crafting. The finished copies ({@code made}) are output, not state.
     */
    enum State {
        IDLE, CRAFTING;

        String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        static State of(String id) {
            for (State s : values()) {
                if (s.id().equals(id)) {
                    return s;
                }
            }
            return IDLE;
        }
    }

    private ItemStack template = ItemStack.EMPTY;
    private int made;
    private State state = State.IDLE;
    private AspectList required = AspectList.EMPTY;
    private AspectList cost = AspectList.EMPTY;
    private int ticks;
    private final List<BlockPos> sources = new ArrayList<>();
    private final Output output = new Output();

    public ReplicatorBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.REPLICATOR_BE.get(), pos, state);
    }

    public static boolean canReplicate(ItemStack stack) {
        return !stack.isEmpty() && stack.is(REPLICABLE) && !AspectIndexAccess.of(stack.copyWithCount(1)).isEmpty();
    }

    private @Nullable Replicator settings() {
        return getBlockState().getBlock().builtInRegistryHolder().getData(TXDataMaps.REPLICATOR);
    }

    public ItemStack template() {
        return template;
    }

    public int made() {
        return made;
    }

    public boolean crafting() {
        return state == State.CRAFTING;
    }

    /** The one place the state changes; a new craft needs the template's aspects, idle needs nothing. */
    private void enter(State next) {
        state = next;
        required = next == State.CRAFTING ? AspectIndexAccess.of(template.copyWithCount(1)) : AspectList.EMPTY;
        cost = required;
        ticks = 0;
        sources.clear();
        sync();
    }

    /** The client shows the template above the block, and what is still needed to goggles. */
    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /**
     * How large the template shows above the block: full while idle, nothing while essentia is drawn, then growing as
     * the copy forms, as in the original.
     */
    public float shownSize(float partialTick) {
        if (template.isEmpty()) {
            return 0;
        }
        if (state != State.CRAFTING) {
            return 1;
        }
        Replicator settings = required.isEmpty() ? settings() : null;
        return settings == null ? 0 : Math.min(1, (ticks + partialTick) / settings.finishTicks());
    }

    /** What the whole copy costs. The client asks for it every frame of a craft, so it is kept until the craft changes. */
    public AspectList cost() {
        if (cost.isEmpty() && state == State.CRAFTING) {
            cost = AspectIndexAccess.of(template.copyWithCount(1));
        }
        return cost;
    }

    /** The client counts the forming time itself between updates. */
    public static void clientTick(Level level, BlockPos pos, BlockState state, ReplicatorBlockEntity rep) {
        if (rep.state == State.CRAFTING && rep.required.isEmpty()) {
            rep.ticks++;
        }
    }

    /** The essentia this copy still needs; empty while idle. */
    public AspectList required() {
        return required;
    }

    void setTemplate(ItemStack stack) {
        template = stack.copyWithCount(1);
        made = 0;
        sync();
    }

    /** Hands out every finished copy, keeping the template. */
    ItemStack takeMade() {
        ItemStack out = template.copyWithCount(made);
        made = 0;
        sync();
        return out;
    }

    void start() {
        if (state == State.CRAFTING || template.isEmpty() || made >= template.getMaxStackSize()
                || AspectIndexAccess.of(template.copyWithCount(1)).isEmpty()) {
            return;
        }
        enter(State.CRAFTING);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.4f, 1.6f);
    }

    void cancel() {
        enter(State.IDLE);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ReplicatorBlockEntity rep) {
        Replicator settings = rep.settings();
        if (rep.state != State.CRAFTING || settings == null) {
            return;
        }
        rep.ticks++;
        if (!rep.required.isEmpty()) {
            if (rep.ticks >= settings.essentiaInterval()) {
                rep.ticks = 0;
                rep.drainOne((ServerLevel) level, settings.range());
            }
            return;
        }
        if (level instanceof ServerLevel server && rep.ticks % 4 == 0) {
            server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 4, 0.4, 0.3, 0.4, 0.2);
        }
        if (rep.ticks >= settings.finishTicks()) {
            rep.made++;
            rep.enter(State.IDLE);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
    }

    /** Takes one point of any still-needed aspect from the first storage in range that has it. */
    private void drainOne(ServerLevel level, int range) {
        if (sources.isEmpty()) {
            findSources(level, range);
        }
        for (BlockPos source : sources) {
            if (!level.isLoaded(source)) {
                continue;
            }
            IEssentiaStorage storage = storageAt(level, source);
            if (storage == null) {
                continue;
            }
            for (AspectInstance need : required.entries()) {
                try (Transaction tx = Transaction.openRoot()) {
                    if (storage.extract(need.aspect(), 1, tx) == 1) {
                        tx.commit();
                        required = required.reduce(need.aspect(), 1);
                        level.sendParticles(ParticleTypes.WITCH, source.getX() + 0.5, source.getY() + 1, source.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0);
                        sync();
                        return;
                    }
                }
            }
        }
        sources.clear(); // nothing had what we need: look again next time
    }

    /** Thaumaturge jars only expose their storage on a connectable face (the top), never sideless, so try each face. */
    private static @Nullable IEssentiaStorage storageAt(ServerLevel level, BlockPos pos) {
        IEssentiaStorage storage = level.getCapability(EssentiaCapabilities.STORAGE, pos, null);
        if (storage != null) {
            return storage;
        }
        for (Direction side : FACES) {
            storage = level.getCapability(EssentiaCapabilities.STORAGE, pos, side);
            if (storage != null) {
                return storage;
            }
        }
        return null;
    }

    private static final Direction[] FACES = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private void findSources(ServerLevel level, int range) {
        // Only blocks with a block entity can hold essentia, so the chunks' own lists are read rather than every block.
        for (int x = SectionPos.blockToSectionCoord(worldPosition.getX() - range); x <= SectionPos.blockToSectionCoord(worldPosition.getX() + range); x++) {
            for (int z = SectionPos.blockToSectionCoord(worldPosition.getZ() - range); z <= SectionPos.blockToSectionCoord(worldPosition.getZ() + range); z++) {
                if (!level.hasChunk(x, z)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(x, z);
                for (BlockPos p : chunk.getBlockEntitiesPos()) {
                    if (!p.equals(worldPosition) && Math.abs(p.getX() - worldPosition.getX()) <= range && Math.abs(p.getY() - worldPosition.getY()) <= range
                            && Math.abs(p.getZ() - worldPosition.getZ()) <= range && storageAt(level, p) != null) {
                        sources.add(p.immutable());
                    }
                }
            }
        }
        sources.sort(Comparator.comparingDouble(p -> p.distSqr(worldPosition)));
    }

    public ResourceHandler<ItemResource> output() {
        return output;
    }

    /** Hoppers can pull the finished copies (never the template). */
    private final class Output extends SnapshotJournal<Integer> implements ResourceHandler<ItemResource> {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public ItemResource getResource(int index) {
            return made > 0 ? ItemResource.of(template) : ItemResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return made;
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return template.getMaxStackSize();
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return false;
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
            if (made <= 0 || !resource.matches(template)) {
                return 0;
            }
            int got = Math.min(amount, made);
            updateSnapshots(tx);
            made -= got;
            return got;
        }

        @Override
        protected Integer createSnapshot() {
            return made;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            made = snapshot;
        }

        @Override
        protected void onRootCommit(Integer original) {
            sync();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!template.isEmpty()) {
            out.store("template", ItemStack.CODEC, template);
        }
        out.putInt("made", made);
        out.putString("state", state.id());
        if (state == State.CRAFTING) {
            out.store("required", AspectList.CODEC, required);
            out.putInt("ticks", ticks);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        template = in.read("template", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        made = in.getIntOr("made", 0);
        state = State.of(in.getStringOr("state", ""));
        boolean on = state == State.CRAFTING;
        Optional<AspectList> needed = on ? in.read("required", AspectList.CODEC) : Optional.empty();
        if (on && needed.isEmpty()) { // the cost cannot be read: stop, rather than finish the copy for nothing
            state = State.IDLE;
            on = false;
        }
        required = needed.orElse(AspectList.EMPTY);
        cost = AspectList.EMPTY;
        ticks = on ? in.getIntOr("ticks", 0) : 0;
        sources.clear();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && made > 0) {
            net.minecraft.world.level.block.Block.popResource(level, pos, template.copyWithCount(made));
        }
    }
}
