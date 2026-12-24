package com.thaumaturgicexploration;

import com.leclowndu93150.thaumaturge.api.aspect.AspectCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.mojang.serialization.Codec;
import com.thaumaturgicexploration.brain.ReplicatorBlock;
import com.thaumaturgicexploration.brain.ReplicatorBlockEntity;
import com.thaumaturgicexploration.brain.SoulCrucibleBlock;
import com.thaumaturgicexploration.brain.SoulCrucibleBlockEntity;
import com.thaumaturgicexploration.brain.ThinkTankBlock;
import com.thaumaturgicexploration.brain.ThinkTankBlockEntity;
import com.thaumaturgicexploration.brazier.SoulBrazierBlock;
import com.thaumaturgicexploration.brazier.SoulBrazierBlockEntity;
import com.thaumaturgicexploration.seal.BindingSealItem;
import com.thaumaturgicexploration.seal.BoundChestBlock;
import com.thaumaturgicexploration.seal.BoundChestBlockEntity;
import com.thaumaturgicexploration.seal.BoundJarBlock;
import com.thaumaturgicexploration.seal.BoundJarBlockEntity;
import com.thaumaturgicexploration.seal.BoundJarSource;
import com.thaumaturgicexploration.seal.LinkedChestSealItem;
import com.thaumaturgicexploration.seal.SealLink;
import com.thaumaturgicexploration.seal.SealNetworks;
import com.thaumaturgicexploration.seal.TrashJarBlock;
import com.thaumaturgicexploration.seal.TrashJarBlockEntity;
import com.thaumaturgicexploration.trinket.FloatingCandleBlock;
import com.thaumaturgicexploration.trinket.FloatingCandleBlockEntity;
import com.thaumaturgicexploration.trinket.TalismanItem;
import com.thaumaturgicexploration.urn.EverburnUrnBlock;
import com.thaumaturgicexploration.urn.EverburnUrnBlockEntity;
import com.thaumaturgicexploration.TXConfig.Group;
import com.thaumaturgicexploration.util.AspectDisplay;
import com.thaumaturgicexploration.wand.TXRods;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

public final class TXRegistry {
    private static final String MODID = ThaumaturgicExploration.MODID;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    private static final List<Supplier<? extends Item>> TAB_ITEMS = new ArrayList<>();

    public static final DeferredBlock<EverburnUrnBlock> EVERBURN_URN = block(Group.EVERBURN_URN, "everburn_urn", EverburnUrnBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).strength(2.0f).sound(SoundType.DECORATED_POT).noOcclusion().lightLevel(s -> 9));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EverburnUrnBlockEntity>> EVERBURN_URN_BE = blockEntity(Group.EVERBURN_URN, "everburn_urn",
            () -> BlockEntityType.Builder.of(EverburnUrnBlockEntity::new, EVERBURN_URN.get()).build(null));

    /** Nourishment points stored in a Talisman of Nourishment. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> NOURISHMENT = COMPONENTS.registerComponentType("nourishment",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    // Trinkets (Curios) and floating candles.
    public static final List<String> PRIMALS = List.of("aer", "terra", "ignis", "aqua", "ordo", "perditio");
    public static final Map<String, DeferredItem<Item>> DISCOUNT_RINGS = new java.util.LinkedHashMap<>();
    static {
        for (String primal : PRIMALS) {
            DISCOUNT_RINGS.put(primal, item(Group.TRINKETS, "ring_" + primal, p -> new Item(p.stacksTo(1))));
        }
    }
    public static final DeferredItem<Item> STABILIZER_BELT = item(Group.TRINKETS, "stabilizer_belt", p -> new Item(p.stacksTo(1)));
    public static final DeferredItem<TalismanItem> TALISMAN_FOOD = item(Group.TALISMAN, "talisman_food", TalismanItem::new);
    public static final Map<DyeColor, DeferredBlock<FloatingCandleBlock>> FLOATING_CANDLES = new EnumMap<>(DyeColor.class);
    static {
        for (DyeColor color : DyeColor.values()) {
            FLOATING_CANDLES.put(color, block(Group.TRINKETS, "floating_candle_" + color.getSerializedName(), p -> new FloatingCandleBlock(color, p),
                    p -> p.mapColor(color.getMapColor()).strength(0.1f).sound(SoundType.CANDLE).noOcclusion().noCollission().lightLevel(s -> 14)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FloatingCandleBlockEntity>> FLOATING_CANDLE_BE = blockEntity(Group.TRINKETS, "floating_candle",
            () -> BlockEntityType.Builder.of(FloatingCandleBlockEntity::new, FLOATING_CANDLES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    // Binding seals, bound chests and jars, Jar of Oblivion.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SealLink>> SEAL_LINK = COMPONENTS.registerComponentType("seal_link",
            b -> b.persistent(SealLink.CODEC).networkSynchronized(SealLink.STREAM_CODEC));
    public static final Map<DyeColor, DeferredItem<Item>> BLANK_SEALS = new EnumMap<>(DyeColor.class);
    public static final Map<DyeColor, DeferredItem<BindingSealItem>> CHEST_SEALS = new EnumMap<>(DyeColor.class);
    public static final Map<DyeColor, DeferredItem<BindingSealItem>> JAR_SEALS = new EnumMap<>(DyeColor.class);
    static {
        for (DyeColor color : DyeColor.values()) {
            BLANK_SEALS.put(color, item(Group.BINDING_SEALS, "blank_seal_" + color.getSerializedName(), Item::new));
        }
        for (DyeColor color : DyeColor.values()) {
            CHEST_SEALS.put(color, item(Group.BINDING_SEALS, "chest_seal_" + color.getSerializedName(), p -> new BindingSealItem(color, BindingSealItem.Kind.CHEST, p)));
        }
        for (DyeColor color : DyeColor.values()) {
            JAR_SEALS.put(color, item(Group.BINDING_SEALS, "jar_seal_" + color.getSerializedName(), p -> new BindingSealItem(color, BindingSealItem.Kind.JAR, p)));
        }
    }
    /** Only made by using a chest seal on a bound chest, so it stays out of the creative tab. */
    public static final DeferredItem<LinkedChestSealItem> LINKED_CHEST_SEAL = hiddenItem(Group.BINDING_SEALS, "linked_chest_seal", LinkedChestSealItem::new);
    public static final DeferredBlock<BoundChestBlock> BOUND_CHEST = hiddenBlock(Group.BINDING_SEALS, "bound_chest", BoundChestBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoundChestBlockEntity>> BOUND_CHEST_BE = blockEntity(Group.BINDING_SEALS, "bound_chest",
            () -> BlockEntityType.Builder.of(BoundChestBlockEntity::new, BOUND_CHEST.get()).build(null));
    public static final DeferredBlock<BoundJarBlock> BOUND_JAR = hiddenBlock(Group.BINDING_SEALS, "bound_jar", BoundJarBlock::new,
            p -> p.mapColor(MapColor.NONE).strength(0.3f).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoundJarBlockEntity>> BOUND_JAR_BE = blockEntity(Group.BINDING_SEALS, "bound_jar",
            () -> BlockEntityType.Builder.of(BoundJarBlockEntity::new, BOUND_JAR.get()).build(null));
    public static final DeferredBlock<TrashJarBlock> TRASH_JAR = block(Group.BINDING_SEALS, "trash_jar", TrashJarBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(0.3f).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrashJarBlockEntity>> TRASH_JAR_BE = blockEntity(Group.BINDING_SEALS, "trash_jar",
            () -> BlockEntityType.Builder.of(TrashJarBlockEntity::new, TRASH_JAR.get()).build(null));
    /** Takes any item and keeps none. */
    private static final IItemHandler VOID_ITEMS = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    };

    // Purified brain (always on: other groups use it), Think Tank, Thaumic Replicator, Crucible of Souls.
    public static final DeferredItem<Item> PURE_BRAIN = item(null, "pure_brain", Item::new);
    public static final DeferredBlock<ThinkTankBlock> THINK_TANK = block(Group.THINK_TANK, "think_tank", ThinkTankBlock::new,
            p -> p.mapColor(MapColor.NONE).strength(0.3f).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> s.getValue(ThinkTankBlock.LIT) ? 7 : 0));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThinkTankBlockEntity>> THINK_TANK_BE = blockEntity(Group.THINK_TANK, "think_tank",
            () -> BlockEntityType.Builder.of(ThinkTankBlockEntity::new, THINK_TANK.get()).build(null));
    public static final DeferredBlock<ReplicatorBlock> REPLICATOR = block(Group.REPLICATOR, "replicator", ReplicatorBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReplicatorBlockEntity>> REPLICATOR_BE = blockEntity(Group.REPLICATOR, "replicator",
            () -> BlockEntityType.Builder.of(ReplicatorBlockEntity::new, REPLICATOR.get()).build(null));
    public static final DeferredBlock<SoulCrucibleBlock> SOUL_CRUCIBLE = block(Group.SOUL_CRUCIBLE, "soul_crucible", SoulCrucibleBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(3.0f).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulCrucibleBlockEntity>> SOUL_CRUCIBLE_BE = blockEntity(Group.SOUL_CRUCIBLE, "soul_crucible",
            () -> BlockEntityType.Builder.of(SoulCrucibleBlockEntity::new, SOUL_CRUCIBLE.get()).build(null));

    // Soul Brazier.
    public static final DeferredBlock<SoulBrazierBlock> SOUL_BRAZIER = block(Group.SOUL_BRAZIER, "soul_brazier", SoulBrazierBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(3.0f).sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(SoulBrazierBlock.LIT) ? 10 : 0));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulBrazierBlockEntity>> SOUL_BRAZIER_BE = blockEntity(Group.SOUL_BRAZIER, "soul_brazier",
            () -> BlockEntityType.Builder.of(SoulBrazierBlockEntity::new, SOUL_BRAZIER.get()).build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.thaumaturgicexploration"))
            .icon(() -> new ItemStack(TXRods.AMBER_ITEM.isBound() ? TXRods.AMBER_ITEM.get() : PURE_BRAIN.get()))
            .displayItems((params, out) -> TAB_ITEMS.forEach(i -> out.accept(i.get())))
            .build());

    private TXRegistry() {
    }

    /** A block of a content group, with its item in the creative tab. A switched-off group's block is never registered. */
    private static <B extends Block> DeferredBlock<B> block(Group group, String name, Function<Block.Properties, B> factory,
                                                           UnaryOperator<Block.Properties> props) {
        DeferredBlock<B> block = hiddenBlock(group, name, factory, props);
        if (on(group)) {
            TAB_ITEMS.add(ITEMS.registerSimpleBlockItem(block));
        }
        return block;
    }

    /** A block with no item of its own. */
    private static <B extends Block> DeferredBlock<B> hiddenBlock(Group group, String name, Function<Block.Properties, B> factory,
                                                                 UnaryOperator<Block.Properties> props) {
        if (!on(group)) {
            return DeferredBlock.createBlock(ThaumaturgicExploration.id(name));
        }
        return BLOCKS.registerBlock(name, factory, props.apply(Block.Properties.of()));
    }

    /** An item of a content group (null: always on), in the creative tab. */
    public static <I extends Item> DeferredItem<I> item(@Nullable Group group, String name, Function<Item.Properties, I> factory) {
        DeferredItem<I> item = hiddenItem(group, name, factory);
        if (on(group)) {
            TAB_ITEMS.add(item);
        }
        return item;
    }

    /** An item that stays out of the creative tab. */
    public static <I extends Item> DeferredItem<I> hiddenItem(@Nullable Group group, String name, Function<Item.Properties, I> factory) {
        if (!on(group)) {
            return DeferredItem.createItem(ThaumaturgicExploration.id(name));
        }
        return ITEMS.registerItem(name, factory);
    }

    private static <T extends BlockEntityType<?>> DeferredHolder<BlockEntityType<?>, T> blockEntity(Group group, String name, Supplier<T> factory) {
        if (!on(group)) {
            return DeferredHolder.create(Registries.BLOCK_ENTITY_TYPE, ThaumaturgicExploration.id(name));
        }
        return BLOCK_ENTITIES.register(name, factory);
    }

    private static boolean on(@Nullable Group group) {
        return group == null || group.on();
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        COMPONENTS.register(bus);
        bus.addListener(TXRegistry::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (EVERBURN_URN_BE.isBound()) {
            // Like the original, the urn only gives its fluid up through the top.
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, EVERBURN_URN_BE.get(),
                    (be, side) -> side == null || side == Direction.UP ? be.tank() : null);
        }
        if (BOUND_CHEST_BE.isBound()) {
            // Every bound chest of a network is the same 27 slots to hoppers and pipes.
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BOUND_CHEST_BE.get(),
                    (be, side) -> be.network() instanceof SealNetworks.ChestNetwork net ? new InvWrapper(net) : null);
        }
        if (BOUND_JAR_BE.isBound()) {
            event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, BOUND_JAR_BE.get(), (be, side) -> be);
            event.registerBlockEntity(EssentiaCapabilities.STORAGE, BOUND_JAR_BE.get(), (be, side) -> be.storage());
            event.registerBlockEntity(EssentiaCapabilities.ASPECT_QUERY, BOUND_JAR_BE.get(), (be, side) -> be::shownContents);
            // Infusions look for this one, and goggles read the amount from it.
            event.registerBlockEntity(AspectCapabilities.CONTAINER, BOUND_JAR_BE.get(), (be, side) -> new BoundJarSource(be));
        }
        if (TRASH_JAR_BE.isBound()) {
            event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, TRASH_JAR_BE.get(), (be, side) -> be);
            event.registerBlockEntity(EssentiaCapabilities.STORAGE, TRASH_JAR_BE.get(), (be, side) -> TrashJarBlockEntity.VOID_STORAGE);
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TRASH_JAR_BE.get(), (be, side) -> VOID_ITEMS);
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TRASH_JAR_BE.get(), (be, side) -> com.thaumaturgicexploration.seal.VoidTank.INSTANCE);
        }
        if (SOUL_BRAZIER_BE.isBound()) {
            event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, SOUL_BRAZIER_BE.get(), (be, side) -> be);
        }
        if (THINK_TANK_BE.isBound()) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, THINK_TANK_BE.get(), (be, side) -> be.slots());
        }
        if (REPLICATOR_BE.isBound()) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, REPLICATOR_BE.get(), (be, side) -> be.output());
            // Goggles show what the copy still needs, as in the original.
            event.registerBlockEntity(AspectCapabilities.CONTAINER, REPLICATOR_BE.get(), (be, side) -> new AspectDisplay(be::required));
        }
        if (SOUL_CRUCIBLE_BE.isBound()) {
            event.registerBlockEntity(EssentiaCapabilities.TRANSPORT, SOUL_CRUCIBLE_BE.get(), (be, side) -> be);
            event.registerBlockEntity(EssentiaCapabilities.ASPECT_QUERY, SOUL_CRUCIBLE_BE.get(), (be, side) -> be::contents);
            event.registerBlockEntity(AspectCapabilities.CONTAINER, SOUL_CRUCIBLE_BE.get(), (be, side) -> new AspectDisplay(be::contents));
        }
    }
}
