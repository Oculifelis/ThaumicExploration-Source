package com.thaumaturgicexploration.compat.castersgauntlet;

import com.bocha.castersgauntlet.item.GauntletCapItem;
import com.bocha.castersgauntlet.item.GauntletRodItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandEconomy;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Serves a Caster's Gauntlet recipe for every finger caps and circuit inlay pair that Caster's Gauntlet does not
 * ship itself, so parts added by any mod combine with every other mod's parts. The same class ships in several mods;
 * each one serves identical files under identical ids, so duplicates override each other harmlessly.
 * The pack sits at the bottom of the list, so a datapack can replace or remove any of these recipes.
 * Loaded only when Caster's Gauntlet is installed.
 */
public final class GauntletAssemblyPack implements PackResources {
    private static final String CG = "casters_gauntlet";
    private static final String FINGER_CAPS = "finger_caps_";
    private static final String FOCUS_SETTING = "focus_setting_";
    private static final String INLAY = "magic_circuit_inlay_";

    private final PackLocationInfo location;
    private @Nullable Map<Identifier, byte[]> entries;

    private GauntletAssemblyPack(PackLocationInfo location) {
        this.location = location;
    }

    /** Adds the runtime-built pack for this mod. Call from the mod bus only when Caster's Gauntlet is loaded. */
    public static void addPackFinder(AddPackFindersEvent event, String modid) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        event.addRepositorySource(consumer -> {
            PackLocationInfo info = new PackLocationInfo(modid + "_gauntlet_assembly", Component.literal("Gauntlet Assembly"), PackSource.BUILT_IN, Optional.empty());
            Pack.Metadata metadata = new Pack.Metadata(Component.literal("Caster's Gauntlet recipes for parts from other mods"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of(), true);
            consumer.accept(new Pack(info, new Pack.ResourcesSupplier() {
                @Override
                public PackResources openPrimary(PackLocationInfo i) {
                    return new GauntletAssemblyPack(i);
                }

                @Override
                public PackResources openFull(PackLocationInfo i, Pack.Metadata m) {
                    return new GauntletAssemblyPack(i);
                }
            }, metadata, new PackSelectionConfig(true, Pack.Position.BOTTOM, false)));
        });
    }

    private synchronized Map<Identifier, byte[]> entries() {
        if (entries == null) {
            entries = generate();
        }
        return entries;
    }

    private static Map<Identifier, byte[]> generate() {
        Map<Identifier, Identifier> fingerCaps = new LinkedHashMap<>();
        Map<Identifier, Identifier> settings = new LinkedHashMap<>();
        Map<Identifier, Identifier> inlays = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            String path = itemId.getPath();
            if (item instanceof GauntletCapItem && !path.endsWith("_inert")) {
                WandCap cap = part(item, "cap");
                Identifier capId = cap == null ? null : TTWandParts.caps().getKey(cap);
                if (capId == null) {
                    continue;
                }
                if (path.startsWith(FINGER_CAPS)) {
                    fingerCaps.putIfAbsent(capId, itemId);
                } else if (path.startsWith(FOCUS_SETTING)) {
                    settings.putIfAbsent(capId, itemId);
                }
            } else if (item instanceof GauntletRodItem && path.startsWith(INLAY)) {
                WandRod rod = part(item, "rod");
                Identifier rodId = rod == null ? null : TTWandParts.rods().getKey(rod);
                if (rodId != null) {
                    inlays.putIfAbsent(rodId, itemId);
                }
            }
        }
        Map<Identifier, byte[]> out = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Identifier> capEntry : fingerCaps.entrySet()) {
            WandCap cap = TTWandParts.caps().getValue(capEntry.getKey());
            for (Map.Entry<Identifier, Identifier> rodEntry : inlays.entrySet()) {
                if (capEntry.getKey().getNamespace().equals(CG) && rodEntry.getKey().getNamespace().equals(CG)) {
                    continue;
                }
                WandRod rod = TTWandParts.rods().getValue(rodEntry.getKey());
                if (cap == null || rod == null) {
                    continue;
                }
                Identifier capId = capEntry.getKey();
                Identifier rodId = rodEntry.getKey();
                String name = capId.getNamespace() + "_" + capId.getPath() + "_" + rodId.getNamespace() + "_" + rodId.getPath();
                Identifier file = Identifier.fromNamespaceAndPath(CG, "recipe/gauntlet/compat/" + name + ".json");
                Identifier setting = settings.get(capId);
                out.put(file, recipe(capId, rodId, capEntry.getValue(), setting, rodEntry.getValue(), gate(rodId, rod), WandEconomy.PRIMAL_COUNT * cap.craftCost() * rod.craftCost()));
            }
        }
        return out;
    }

    /** The research that unlocks a gauntlet with this inlay: the rod's own assembly research, else Caster's Gauntlet's inlay entry. */
    private static String gate(Identifier rodId, WandRod rod) {
        if (rod.assemblyResearch() != null) {
            return rod.assemblyResearch().toString();
        }
        if (rodId.getNamespace().equals(CG)) {
            return rodId.getPath().equals("wood") ? CG + ":base_casters_gauntlet" : CG + ":inlay_" + rodId.getPath();
        }
        return rodId.getNamespace() + ":inlay_" + rodId.getPath();
    }

    private static byte[] recipe(Identifier capId, Identifier rodId, Identifier fingerCaps, @Nullable Identifier setting, Identifier inlay, String gate, int vis) {
        JsonArray ingredients = new JsonArray();
        ingredients.add(setting != null ? setting.toString() : "#" + CG + ":focus_setting");
        ingredients.add(fingerCaps.toString());
        ingredients.add(inlay.toString());
        ingredients.add("minecraft:leather");
        JsonObject research = new JsonObject();
        research.addProperty("entry", gate);
        JsonObject parts = new JsonObject();
        parts.addProperty("cap", capId.toString());
        parts.addProperty("rod", rodId.toString());
        JsonObject components = new JsonObject();
        components.add("thaumaturge:wand_parts", parts);
        JsonObject result = new JsonObject();
        result.addProperty("id", CG + ":casters_gauntlet_basic");
        result.addProperty("count", 1);
        result.add("components", components);
        JsonObject json = new JsonObject();
        json.addProperty("type", "thaumaturge:arcane_workbench_shapeless");
        json.add("crystals", new JsonArray());
        json.add("ingredients", ingredients);
        json.add("research", research);
        json.add("result", result);
        json.addProperty("vis", vis);
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static <T> @Nullable T part(Item item, String field) {
        try {
            Field f = item.getClass().getSuperclass() == Item.class ? item.getClass().getDeclaredField(field) : findField(item.getClass(), field);
            f.setAccessible(true);
            Object value = f.get(item);
            return value instanceof Supplier<?> supplier ? (T) supplier.get() : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String field) throws NoSuchFieldException {
        for (Class<?> c = type; c != null && c != Item.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(field);
            } catch (NoSuchFieldException ignored) {
                // keep looking up the hierarchy
            }
        }
        throw new NoSuchFieldException(field);
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        if (type != PackType.SERVER_DATA) {
            return null;
        }
        byte[] data = entries().get(id);
        return data == null ? null : () -> new ByteArrayInputStream(data);
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        if (type != PackType.SERVER_DATA || !namespace.equals(CG)) {
            return;
        }
        for (Map.Entry<Identifier, byte[]> entry : entries().entrySet()) {
            if (entry.getKey().getPath().startsWith(directory)) {
                byte[] data = entry.getValue();
                output.accept(entry.getKey(), () -> new ByteArrayInputStream(data));
            }
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of(CG) : Set.of();
    }

    @Override
    public <T> @Nullable T getMetadataSection(MetadataSectionType<T> serializer) {
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public void close() {}
}
