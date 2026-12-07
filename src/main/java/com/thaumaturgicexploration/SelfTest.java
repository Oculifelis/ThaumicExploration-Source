package com.thaumaturgicexploration;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.WandVis;
import com.leclowndu93150.thaumaturge.content.device.BlockEntityEverfullUrn;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.thaumaturgicexploration.TXDataMaps.UrnSpring;
import com.thaumaturgicexploration.brain.ReplicatorBlockEntity;
import com.thaumaturgicexploration.brain.SoulCrucibleBlockEntity;
import com.thaumaturgicexploration.brazier.SoulBrazierBlock;
import com.thaumaturgicexploration.brazier.SoulBrazierBlockEntity;
import com.thaumaturgicexploration.urn.EverfullSpring;
import com.thaumaturgicexploration.wand.RodBehaviour;
import com.thaumaturgicexploration.wand.TXRods;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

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
                RingDiscountTest.run(e.getServer());
            });
        }
    }

    private static void run(MinecraftServer server) {
        HolderLookup.Provider reg = server.registryAccess();
        try {
            Supplier<BlockEntity> rep = () -> new ReplicatorBlockEntity(BlockPos.ZERO, TXRegistry.REPLICATOR.get().defaultBlockState());
            check(reg, "replicator crafting keeps ticks", rep, tag("state", "crafting", "ticks", 37, "made", 3),
                    tag("state", "crafting", "ticks", 37, "made", 3));
            check(reg, "replicator idle drops ticks + required", rep, tag("state", "idle", "ticks", 37, "made", 3),
                    tag("state", "idle", "made", 3), "ticks", "required");
            check(reg, "replicator default idle", rep, tag(), tag("state", "idle"), "ticks", "required");

            // Regression checks for audit fixes
            ServerLevel level = server.overworld();
            checkEverfullUrnRefill(level);
            checkSoulBrazierBreak(level, reg);
            checkSoulCrucibleTopFace();
            checkTransmutativeNoOscillation(level);
        } catch (Exception ex) {
            ThaumaturgicExploration.LOG.error("SELFTEST FAIL crashed", ex);
        }
    }

    private static void checkEverfullUrnRefill(ServerLevel level) {
        Block urnBlock = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("thaumaturge", "everfull_urn"));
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
                be.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, reg, tag("active", true, "stored_warp", 0)));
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
        Item wandItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("thaumaturge", "wand"));
        ItemStack wand = new ItemStack(wandItem);
        WandParts parts = new WandParts(TTWandParts.caps().getValue(Identifier.fromNamespaceAndPath("thaumaturge", "iron")), TXRods.TRANSMUTATIVE.get(), false);
        wand.set(TTDataComponents.WAND_PARTS.get(), parts);
        int max = parts.maxCentivis();
        int threshold = (int) (max * 0.9f);
        Map<ResourceKey<IAspect>, Integer> atBoundary = new LinkedHashMap<>();
        for (String p : TXRegistry.PRIMALS) {
            atBoundary.put(ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.fromNamespaceAndPath("thaumaturge", p)),
                    p.equals("ignis") ? max : threshold);
        }
        WandVisHelper.writeCharge(wand, new WandVis(atBoundary));
        Player fake = FakePlayerFactory.getMinecraft(level);
        fake.tickCount = 20;
        RodBehaviour.update(wand, fake);
        WandVis after = WandVisHelper.chargeOf(wand);
        ResourceKey<IAspect> ignis = ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.fromNamespaceAndPath("thaumaturge", "ignis"));
        ResourceKey<IAspect> aer = ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.fromNamespaceAndPath("thaumaturge", "aer"));
        boolean noLoss = after.amount(ignis) == max && after.amount(aer) == threshold;

        // Now set aer below threshold and ensure transfer happens without overshooting threshold
        Map<ResourceKey<IAspect>, Integer> oneLow = new LinkedHashMap<>(atBoundary);
        oneLow.put(aer, threshold - 50);
        WandVisHelper.writeCharge(wand, new WandVis(oneLow));
        RodBehaviour.update(wand, fake);
        WandVis afterLow = WandVisHelper.chargeOf(wand);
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
        a.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, reg, in));
        CompoundTag first = a.saveCustomOnly(reg);
        BlockEntity b = make.get();
        b.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, reg, first));
        CompoundTag second = b.saveCustomOnly(reg);
        boolean ok = first.equals(second);
        for (String k : expect.keySet()) {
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
