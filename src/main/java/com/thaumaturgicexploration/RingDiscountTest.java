package com.thaumaturgicexploration;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/**
 * Worn primal rings against Thaumaturge's wand cost through Fundamentum's per-aspect discount: for each ring, the wand cost
 * factor for its aspect must fall by 0.03 and the factor for every other aspect must not move. Server selftest runs only.
 * Logs one {@code RINGTEST PASS} or {@code RINGTEST FAIL} line per check and a {@code RINGTEST RESULT} line.
 */
final class RingDiscountTest {
    private RingDiscountTest() {
    }

    private static boolean failed;

    private static void check(boolean ok, String what) {
        if (!ok) {
            failed = true;
        }
        if (ok) {
            ThaumaturgicExploration.LOG.info("RINGTEST PASS {}", what);
        } else {
            ThaumaturgicExploration.LOG.error("RINGTEST FAIL {}", what);
        }
    }

    private static ResourceKey<IAspect> aspect(String name) {
        return ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", name));
    }

    static void run(MinecraftServer server) {
        try {
            if (!ModList.get().isLoaded("fundamentum") || !ModList.get().isLoaded("thaumaturge")) {
                ThaumaturgicExploration.LOG.error("RINGTEST FAIL fundamentum or thaumaturge not loaded");
                ThaumaturgicExploration.LOG.error("RINGTEST RESULT FAIL");
                return;
            }
            ItemStack wand = ItemStack.EMPTY;
            List<String> seen = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                if (id.getNamespace().equals("thaumaturge") && id.getPath().contains("wand")) {
                    seen.add(id.getPath());
                    if (wand.isEmpty()) {
                        wand = new ItemStack(item);
                    }
                }
            }
            check(!wand.isEmpty(), "a Thaumaturge wand item exists " + seen);
            Player player = FakePlayerFactory.getMinecraft(server.overworld());
            ICuriosItemHandler inv = CuriosApi.getCuriosInventory(player).orElse(null);
            if (inv != null && inv.getCurios().isEmpty()) {
                inv.reset();
            }
            ICurioStacksHandler slot = null;
            if (inv != null) {
                for (ICurioStacksHandler h : inv.getCurios().values()) {
                    if (h.getStacks().getSlots() > 0 && slot == null) {
                        slot = h;
                    }
                }
            }
            check(slot != null, "the test player has a Curios slot");
            if (slot == null || wand.isEmpty()) {
                ThaumaturgicExploration.LOG.error("RINGTEST RESULT FAIL");
                return;
            }
            String[] primals = {"aer", "terra", "ignis", "aqua", "ordo", "perditio"};
            slot.getStacks().setStackInSlot(0, ItemStack.EMPTY);
            float[] base = new float[primals.length];
            for (int i = 0; i < primals.length; i++) {
                base[i] = WandVisHelper.getConsumptionModifier(wand, player, aspect(primals[i]), false);
            }
            for (int r = 0; r < primals.length; r++) {
                Item ring = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturgicexploration", "ring_" + primals[r]));
                slot.getStacks().setStackInSlot(0, new ItemStack(ring));
                for (int i = 0; i < primals.length; i++) {
                    float now = WandVisHelper.getConsumptionModifier(wand, player, aspect(primals[i]), false);
                    float expect = i == r ? Math.max(0.1F, base[i] - 0.03F) : base[i];
                    check(Math.abs(now - expect) < 1.0E-4F, "ring_" + primals[r] + " worn, " + primals[i] + " cost factor "
                            + base[i] + " -> " + now + " (expected " + expect + ")");
                }
            }
            slot.getStacks().setStackInSlot(0, ItemStack.EMPTY);
            check(Math.abs(WandVisHelper.getConsumptionModifier(wand, player, aspect("ignis"), false) - base[2]) < 1.0E-4F, "ring removed, cost back to base");
        } catch (Throwable t) {
            ThaumaturgicExploration.LOG.error("RINGTEST FAIL crashed", t);
            failed = true;
        }
        ThaumaturgicExploration.LOG.info("RINGTEST RESULT {}", failed ? "FAIL" : "PASS");
    }
}
