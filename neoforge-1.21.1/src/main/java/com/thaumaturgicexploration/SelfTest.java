package com.thaumaturgicexploration;

import com.leclowndu93150.thaumaturge.api.aspect.AspectCapabilities;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectSource;
import com.leclowndu93150.thaumaturge.api.wands.WandVis;
import com.leclowndu93150.thaumaturge.content.device.BlockEntityEverfullUrn;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.thaumaturgicexploration.TXDataMaps.BootEffects;
import com.thaumaturgicexploration.TXDataMaps.UrnSpring;
import com.thaumaturgicexploration.boots.TXBoots;
import com.thaumaturgicexploration.brain.ReplicatorBlockEntity;
import com.thaumaturgicexploration.brain.SoulCrucibleBlockEntity;
import com.thaumaturgicexploration.brazier.SoulBrazierBlock;
import com.thaumaturgicexploration.brazier.SoulBrazierBlockEntity;
import com.thaumaturgicexploration.util.SafeCodec;
import com.thaumaturgicexploration.seal.BoundChestBlockEntity;
import com.thaumaturgicexploration.seal.BoundJarBlockEntity;
import com.thaumaturgicexploration.seal.SealNetworks;
import com.thaumaturgicexploration.trinket.FloatingCandleBlock;
import com.thaumaturgicexploration.trinket.FloatingCandleBlockEntity;
import com.thaumaturgicexploration.trinket.TalismanItem;
import com.thaumaturgicexploration.urn.EverfullSpring;
import com.thaumaturgicexploration.wand.RodBehaviour;
import com.thaumaturgicexploration.wand.TXRods;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Save/load round trips and headless regression checks, run once the dev server has started when the JVM has
 * {@code -Dthaumaturgicexploration.selftest=true} (only the Gradle server run sets it). Logs one
 * {@code SELFTEST PASS} or {@code SELFTEST FAIL} line each.
 */
final class SelfTest {
    private SelfTest() {
    }

    static void register() {
        if (Boolean.getBoolean("thaumaturgicexploration.selftest")) {
            NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
                run(e.getServer());
                if (TXConfig.Group.TRINKETS.on()) {
                    RingDiscountTest.run(e.getServer());
                }
            });
        }
    }

    private static void run(MinecraftServer server) {
        HolderLookup.Provider reg = server.registryAccess();
        try {
            checkBlocksHaveModels();
            checkFoods();
            checkHeldItemsAreWands();
            if (TXRegistry.BOUND_CHEST.isBound()) {
                checkBadSealEntries(reg);
                checkBoundChestComparator(server.overworld());
                checkBoundJar(server.overworld());
            }
            if (TXRegistry.FLOATING_CANDLE_BE.isBound()) {
                checkCandles(server.overworld());
            }
            if (TXBoots.METEOR.isBound()) {
                checkSmashLevels();
            }
            if (TXRegistry.SOUL_CRUCIBLE.isBound()) {
                checkSoulCrucibleTopFace();
                checkSoulCrucibleOffersEverything(reg);
                checkSoulCrucibleSpares();
            }
            if (TXRegistry.REPLICATOR.isBound()) {
                checkReplicator(reg);
            }
            if (TXConfig.Group.EVERFULL_URN.on()) {
                checkEverfullUrnRefill(server.overworld());
            }
            if (TXRegistry.SOUL_BRAZIER.isBound()) {
                checkSoulBrazierBreak(server.overworld(), reg);
            }
            if (TXRods.TRANSMUTATIVE.isBound()) {
                checkTransmutativeNoOscillation(server.overworld());
            }
        } catch (Exception ex) {
            ThaumaturgicExploration.LOG.error("SELFTEST FAIL crashed", ex);
        }
    }

    private static ResourceLocation tt(String path) {
        return ResourceLocation.fromNamespaceAndPath("thaumaturge", path);
    }

    private static Holder<IAspect> aspect(HolderLookup.Provider reg, String name) {
        return reg.lookupOrThrow(IAspect.REGISTRY_KEY).getOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, tt(name)));
    }

    /** A block with a block entity that keeps the invisible default draws nothing at all. Candles are drawn by their renderer. */
    private static void checkBlocksHaveModels() {
        List<String> invisible = new ArrayList<>();
        TXRegistry.BLOCKS.getEntries().forEach(b -> {
            if (b.get().defaultBlockState().getRenderShape() != RenderShape.MODEL && !(b.get() instanceof FloatingCandleBlock)) {
                invisible.add(b.getId().getPath());
            }
        });
        report("every block draws its model", invisible.isEmpty(), "invisible=" + invisible);
    }

    private static void checkFoods() {
        boolean ok = TalismanItem.harmful(stew()) && !TalismanItem.harmful(new ItemStack(Items.BREAD));
        report("talisman leaves suspicious stew alone", ok, "stew=" + TalismanItem.harmful(stew()));
    }

    private static ItemStack stew() {
        ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
        stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, SuspiciousStewEffects.EMPTY);
        return stew;
    }

    private static void checkHeldItemsAreWands() {
        boolean ok = RodBehaviour.isWand(new ItemStack(BuiltInRegistries.ITEM.get(tt("wand")))) && !RodBehaviour.isWand(new ItemStack(Items.STICK));
        report("only wands count as wands", ok, "stick=" + RodBehaviour.isWand(new ItemStack(Items.STICK)));
    }

    /** One item that no longer exists, one jar that cannot be read and one stack that cannot be written: the rest stays. */
    private static void checkBadSealEntries(HolderLookup.Provider reg) {
        ListTag items = new ListTag();
        items.add(tag("id", "minecraft:stone", "count", 5));
        items.add(tag("id", "nosuchmod:gone", "count", 1));
        items.add(tag("id", "minecraft:dirt", "count", 7));
        CompoundTag chests = new CompoundTag();
        chests.put("red/1", items);
        CompoundTag jar = new CompoundTag();
        jar.putString("contents", "nonsense");
        CompoundTag jars = new CompoundTag();
        jars.put("blue/", jar);
        CompoundTag all = new CompoundTag();
        all.put("chests", chests);
        all.put("jars", jars);
        var ops = reg.createSerializationContext(NbtOps.INSTANCE);
        boolean read;
        boolean written = false;
        int fresh = 0;
        SafeCodec.expectingBadEntries = true;
        try {
            SealNetworks networks = SealNetworks.CODEC.parse(ops, all).result().orElse(null);
            read = networks != null && networks.chest("red/1").getItem(0).getCount() == 5 && networks.chest("red/1").getItem(1).isEmpty()
                    && networks.chest("red/1").getItem(2).is(Items.DIRT);
            if (read) {
                fresh = networks.newChestId(DyeColor.RED);
                networks.chest("red/1").getItem(0).setCount(1000);
                SealNetworks again = SealNetworks.CODEC.encodeStart(ops, networks).result().flatMap(t -> SealNetworks.CODEC.parse(ops, t).result()).orElse(null);
                written = again != null && again.chest("red/1").getItem(2).getCount() == 7;
            }
        } finally {
            SafeCodec.expectingBadEntries = false;
        }
        report("one bad bound chest item keeps the rest", read && written, "read=" + read + " written=" + written);
        report("new chest network never reuses a filled one", fresh == 2, "id=" + fresh);
    }

    private static void checkBoundChestComparator(ServerLevel level) {
        BlockPos pos = new BlockPos(4, 200, 0);
        BlockState prev = level.getBlockState(pos);
        try {
            level.setBlock(pos, TXRegistry.BOUND_CHEST.get().defaultBlockState(), 3);
            if (!(level.getBlockEntity(pos) instanceof BoundChestBlockEntity chest) || chest.network() == null) {
                report("bound chest feeds a comparator", false, "missing chest BE");
                return;
            }
            ItemStack kept = chest.network().getItem(26);
            int revision = chest.network().revision();
            chest.network().setItem(26, new ItemStack(Items.STONE, 64));
            BlockState state = level.getBlockState(pos);
            int signal = state.getAnalogOutputSignal(level, pos);
            boolean moved = chest.network().revision() > revision;
            chest.network().setItem(26, kept);
            report("bound chest feeds a comparator", signal > 0 && moved, "signal=" + signal + " moved=" + moved);
        } finally {
            level.setBlock(pos, prev, 3);
        }
    }

    private static void checkBoundJar(ServerLevel level) {
        BlockPos pos = new BlockPos(6, 200, 0);
        BlockState prev = level.getBlockState(pos);
        HolderLookup.Provider reg = level.registryAccess();
        try {
            level.setBlock(pos, TXRegistry.BOUND_JAR.get().defaultBlockState(), 3);
            if (!(level.getBlockEntity(pos) instanceof BoundJarBlockEntity jar)) {
                report("bound jar feeds infusions", false, "missing jar BE");
                return;
            }
            jar.loadCustomOnly(tag("network", "selftest"), reg);
            Holder<IAspect> ignis = aspect(reg, "ignis");
            Holder<IAspect> aqua = aspect(reg, "aqua");
            boolean source = level.getCapability(AspectCapabilities.CONTAINER, pos, null) instanceof IAspectSource s
                    && s.fill(ignis, 5) == 0 && s.amountOf(ignis) == 5 && !s.accepts(aqua) && !s.drain(ignis, 6) && s.drain(ignis, 5) && s.getAspects().isEmpty();
            report("bound jar feeds infusions", source, "left=" + jar.contents());
        } finally {
            level.setBlock(pos, prev, 3);
        }
    }

    /** Every colour needs its block entity, or it is not drawn. */
    private static void checkCandles(ServerLevel level) {
        BlockPos pos = new BlockPos(8, 200, 0);
        BlockState prev = level.getBlockState(pos);
        List<String> bare = new ArrayList<>();
        try {
            TXRegistry.FLOATING_CANDLES.forEach((color, block) -> {
                level.setBlock(pos, block.get().defaultBlockState(), 3);
                if (!(level.getBlockEntity(pos) instanceof FloatingCandleBlockEntity)) {
                    bare.add(color.getSerializedName());
                }
            });
            // A candle saved before it had a block entity gets one as its chunk loads.
            LevelChunk chunk = level.getChunkAt(pos);
            chunk.removeBlockEntity(pos);
            FloatingCandleBlockEntity.onChunkLoad(new ChunkEvent.Load(chunk, false));
            boolean old = chunk.getBlockEntities().containsKey(pos);
            float swing = Math.abs(FloatingCandleBlockEntity.drift(BlockPos.ZERO, (float) (15 * Math.PI)) - 0.2f);
            report("floating candles can be drawn", bare.isEmpty() && old && swing < 1e-4, "without=" + bare + " old=" + old);
        } finally {
            level.setBlock(pos, prev, 3);
        }
    }

    private static void checkSmashLevels() {
        BootEffects fx = TXBoots.METEOR.get().builtInRegistryHolder().getData(TXDataMaps.BOOT_EFFECTS);
        boolean ok = fx != null && fx.smashPower(5) == 0 && fx.smashPower(6) == 1 && fx.smashPower(11) == 2 && fx.smashPower(60) == 3;
        report("meteor slam follows its data", ok, String.valueOf(fx));
    }

    /** A tube asking for one aspect skips a store that names another, so each one has to come up. */
    private static void checkSoulCrucibleOffersEverything(HolderLookup.Provider reg) {
        SoulCrucibleBlockEntity be = new SoulCrucibleBlockEntity(BlockPos.ZERO, TXRegistry.SOUL_CRUCIBLE.get().defaultBlockState());
        be.setLevel(ServerLifecycleHooks.getCurrentServer().overworld());
        AspectList two = AspectList.EMPTY.add(aspect(reg, "ignis"), 3).add(aspect(reg, "aqua"), 2);
        CompoundTag in = new CompoundTag();
        in.put("contents", AspectList.CODEC.encodeStart(reg.createSerializationContext(NbtOps.INSTANCE), two).getOrThrow());
        be.loadCustomOnly(in, reg);
        Set<Holder<IAspect>> offered = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            offered.add(be.getEssentiaType(Direction.NORTH));
        }
        report("soul crucible offers every aspect", offered.size() == 2 && be.getEssentiaAmount(Direction.NORTH) == 5
                && be.takeEssentia(aspect(reg, "aqua"), 9, Direction.NORTH, true) == 2, "offered=" + offered.size());
    }

    private static void checkSoulCrucibleSpares() {
        boolean ok = BuiltInRegistries.ENTITY_TYPE.get(tt("golem")).builtInRegistryHolder().is(SoulCrucibleBlockEntity.IMMUNE)
                && BuiltInRegistries.ENTITY_TYPE.get(tt("thaumic_slime")).builtInRegistryHolder().is(SoulCrucibleBlockEntity.IMMUNE)
                && !net.minecraft.world.entity.EntityType.PIG.builtInRegistryHolder().is(SoulCrucibleBlockEntity.IMMUNE);
        report("soul crucible spares golems", ok, "ok=" + ok);
    }

    private static void checkReplicator(HolderLookup.Provider reg) {
        try {
            Supplier<BlockEntity> rep = () -> new ReplicatorBlockEntity(BlockPos.ZERO, TXRegistry.REPLICATOR.get().defaultBlockState());
            CompoundTag forming = tag("state", "crafting", "ticks", 37, "made", 3);
            forming.put("required", AspectList.CODEC.encodeStart(reg.createSerializationContext(NbtOps.INSTANCE), AspectList.EMPTY).getOrThrow());
            check(reg, "replicator without a cost stops", rep, tag("state", "crafting", "ticks", 37, "made", 3),
                    tag("state", "idle", "made", 3), "ticks", "required");
            check(reg, "replicator crafting keeps ticks", rep, forming,
                    tag("state", "crafting", "ticks", 37, "made", 3));
            check(reg, "replicator idle drops ticks + required", rep, tag("state", "idle", "ticks", 37, "made", 3),
                    tag("state", "idle", "made", 3), "ticks", "required");
            check(reg, "replicator default idle", rep, tag(), tag("state", "idle"), "ticks", "required");

            boolean magical = BuiltInRegistries.ITEM.stream().map(ItemStack::new)
                    .anyMatch(s -> s.is(TagKey.create(Registries.ITEM, tt("greatwood_logs"))) && s.is(ReplicatorBlockEntity.REPLICABLE));
            boolean leaves = new ItemStack(Items.OAK_LEAVES).is(ReplicatorBlockEntity.REPLICABLE);
            report("replicator copies leaves, not greatwood logs", leaves && !magical, "leaves=" + leaves + " greatwood=" + magical);
        } catch (Exception ex) {
            ThaumaturgicExploration.LOG.error("SELFTEST FAIL crashed", ex);
        }
    }

    private static void checkEverfullUrnRefill(ServerLevel level) {
        Block urnBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "everfull_urn"));
        UrnSpring spring = urnBlock.builtInRegistryHolder().getData(TXDataMaps.URN_SPRING);
        BlockPos pos = new BlockPos(0, 200, 0);
        BlockState prev = level.getBlockState(pos);
        BlockState prevAbove = level.getBlockState(pos.above());
        try {
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, urnBlock.defaultBlockState(), 3);
            if (level.getBlockEntity(pos) instanceof BlockEntityEverfullUrn urn && spring != null) {
                EverfullSpring.tick(level, pos, urn, spring, new EverfullSpring.State());
                report("everfull urn refills tank", urn.waterAmount() == BlockEntityEverfullUrn.CAPACITY,
                        "water=" + urn.waterAmount());
            } else {
                report("everfull urn refills tank", false, "missing urn BE or urn_spring data map");
            }
        } finally {
            level.setBlock(pos, prev, 3);
            level.setBlock(pos.above(), prevAbove, 3);
        }
    }

    private static void checkSoulBrazierBreak(ServerLevel level, HolderLookup.Provider reg) {
        BlockPos pos = new BlockPos(2, 200, 0);
        BlockState prev = level.getBlockState(pos);
        try {
            level.setBlock(pos, TXRegistry.SOUL_BRAZIER.get().defaultBlockState().setValue(SoulBrazierBlock.LIT, true), 3);
            if (level.getBlockEntity(pos) instanceof SoulBrazierBlockEntity be) {
                be.loadCustomOnly(tag("active", true, "stored_warp", 0), reg);
                level.removeBlock(pos, false);
                report("lit soul brazier stays removed on break", level.getBlockState(pos).isAir(),
                        "after=" + level.getBlockState(pos));
            } else {
                report("lit soul brazier stays removed on break", false, "missing brazier BE");
            }
        } finally {
            level.setBlock(pos, prev, 3);
        }
    }

    private static void checkSoulCrucibleTopFace() {
        SoulCrucibleBlockEntity crucible = new SoulCrucibleBlockEntity(BlockPos.ZERO, TXRegistry.SOUL_CRUCIBLE.get().defaultBlockState());
        boolean ok = !crucible.isConnectable(Direction.UP) && !crucible.canOutputTo(Direction.UP)
                && crucible.isConnectable(Direction.NORTH) && crucible.canOutputTo(Direction.NORTH);
        report("soul crucible blocks top tube connection", ok, "up=" + crucible.isConnectable(Direction.UP));
    }

    private static void checkTransmutativeNoOscillation(ServerLevel level) {
        Item wandItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "wand"));
        ItemStack wand = new ItemStack(wandItem);
        WandParts parts = new WandParts(TTWandParts.caps().get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "iron")), TXRods.TRANSMUTATIVE.get(), false);
        wand.set(TTDataComponents.WAND_PARTS.get(), parts);
        int max = parts.maxCentivis();
        int threshold = (int) (max * 0.9f);
        Map<ResourceKey<IAspect>, Integer> atBoundary = new LinkedHashMap<>();
        for (String p : TXRegistry.PRIMALS) {
            atBoundary.put(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", p)),
                    p.equals("ignis") ? max : threshold);
        }
        WandVisHelper.setAllVis(wand, new WandVis(atBoundary));
        Player fake = FakePlayerFactory.getMinecraft(level);
        fake.tickCount = 20;
        RodBehaviour.update(wand, fake);
        WandVis after = WandVisHelper.getAllVis(wand);
        ResourceKey<IAspect> ignis = ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", "ignis"));
        ResourceKey<IAspect> aer = ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", "aer"));
        boolean noLoss = after.amount(ignis) == max && after.amount(aer) == threshold;

        // Now set aer below threshold and ensure transfer happens without overshooting threshold
        Map<ResourceKey<IAspect>, Integer> oneLow = new LinkedHashMap<>(atBoundary);
        oneLow.put(aer, threshold - 50);
        WandVisHelper.setAllVis(wand, new WandVis(oneLow));
        RodBehaviour.update(wand, fake);
        WandVis afterLow = WandVisHelper.getAllVis(wand);
        boolean capped = afterLow.amount(aer) == threshold && afterLow.amount(ignis) == threshold;
        report("transmutative balance no oscillation", noLoss && capped,
                "boundaryIgnis=" + after.amount(ignis) + " cappedAer=" + afterLow.amount(aer));
    }

    private static void report(String name, boolean ok, String detail) {
        ThaumaturgicExploration.LOG.info("SELFTEST {} {}: {}", ok ? "PASS" : "FAIL", name, detail);
    }

    /** Loads {@code in}, saves, loads that save into a fresh one and saves again; both saves must match. */
    private static void check(HolderLookup.Provider reg, String name, Supplier<BlockEntity> make, CompoundTag in, CompoundTag expect,
            String... absent) {
        BlockEntity a = make.get();
        a.loadCustomOnly(in, reg);
        CompoundTag first = a.saveCustomOnly(reg);
        BlockEntity b = make.get();
        b.loadCustomOnly(first, reg);
        CompoundTag second = b.saveCustomOnly(reg);
        boolean ok = first.equals(second);
        for (String k : expect.getAllKeys()) {
            ok &= expect.get(k).equals(first.get(k));
        }
        for (String k : absent) {
            ok &= !first.contains(k);
        }
        ThaumaturgicExploration.LOG.info("SELFTEST {} {}: {}", ok ? "PASS" : "FAIL", name, second);
    }

    private static CompoundTag tag(Object... kv) {
        CompoundTag t = new CompoundTag();
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i];
            switch (kv[i + 1]) {
                case String s -> t.putString(k, s);
                case Integer n -> t.putInt(k, n);
                case Boolean z -> t.putBoolean(k, z);
                default -> throw new IllegalArgumentException(k);
            }
        }
        return t;
    }
}
