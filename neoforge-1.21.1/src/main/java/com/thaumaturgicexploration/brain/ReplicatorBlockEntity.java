package com.thaumaturgicexploration.brain;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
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
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.thaumaturgicexploration.util.ValueInput;
import com.thaumaturgicexploration.util.ValueOutput;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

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
        ticks = 0;
        sources.clear();
        setChanged();
    }

    void setTemplate(ItemStack stack) {
        template = stack.copyWithCount(1);
        made = 0;
        setChanged();
    }

    /** Hands out every finished copy, keeping the template. */
    ItemStack takeMade() {
        ItemStack out = template.copyWithCount(made);
        made = 0;
        setChanged();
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
            IEssentiaStorage storage = storageAt(level, source);
            if (storage == null) {
                continue;
            }
            for (AspectInstance need : required.entries()) {
                {
                    if (storage.extract(need.aspect(), 1, false) == 1) {
                        required = required.reduce(need.aspect(), 1);
                        level.sendParticles(ParticleTypes.WITCH, source.getX() + 0.5, source.getY() + 1, source.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0);
                        setChanged();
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
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-range, -range, -range), worldPosition.offset(range, range, range))) {
            if (!p.equals(worldPosition) && level.getBlockEntity(p) != null
                    && storageAt(level, p) != null) {
                sources.add(p.immutable());
            }
        }
    }

    public IItemHandler output() {
        return output;
    }

    /** Hoppers can pull the finished copies (never the template). */
    private final class Output implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return made > 0 ? template.copyWithCount(made) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (made <= 0 || amount <= 0) {
                return ItemStack.EMPTY;
            }
            int got = Math.min(amount, made);
            ItemStack out = template.copyWithCount(got);
            if (!simulate) {
                made -= got;
                setChanged();
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return template.isEmpty() ? 64 : template.getMaxStackSize();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueOutput out = new ValueOutput(nbt, registries);
        super.saveAdditional(nbt, registries);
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
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueInput in = new ValueInput(nbt, registries);
        super.loadAdditional(nbt, registries);
        template = in.read("template", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        made = in.getIntOr("made", 0);
        state = State.of(in.getStringOr("state", ""));
        boolean on = state == State.CRAFTING;
        required = on ? in.read("required", AspectList.CODEC).orElse(AspectList.EMPTY) : AspectList.EMPTY;
        ticks = on ? in.getIntOr("ticks", 0) : 0;
        sources.clear();
    }

    /** Called by the block when it is broken: drops the finished copies, never the template. */
    public void dropMade() {
        if (level != null && made > 0) {
            net.minecraft.world.level.block.Block.popResource(level, worldPosition, template.copyWithCount(made));
            made = 0;
        }
    }
}
