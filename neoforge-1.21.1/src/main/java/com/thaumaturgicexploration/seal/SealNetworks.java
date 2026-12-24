package com.thaumaturgicexploration.seal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.util.SafeCodec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import com.thaumaturgicexploration.util.CodecSavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/**
 * Server-wide contents of every bound chest and bound jar network, saved with the world. A chest network is keyed
 * "colour/number" (a new number each time a chest is sealed); a jar network is keyed "colour/name", the name being
 * the jar seal's custom name or empty.
 */
public final class SealNetworks extends SavedData {
    public static final int CHEST_SLOTS = 27;

    private static final Codec<SimpleContainer> CONTAINER_CODEC = new SafeCodec<>(ItemStack.OPTIONAL_CODEC, "bound chest item", () -> ItemStack.EMPTY)
            .listOf().xmap(
            items -> {
                SimpleContainer container = new SimpleContainer(CHEST_SLOTS);
                for (int i = 0; i < Math.min(items.size(), CHEST_SLOTS); i++) {
                    container.setItem(i, items.get(i));
                }
                return container;
            },
            container -> List.copyOf(container.getItems()));

    private static final Codec<JarNetwork> JAR_CODEC = new SafeCodec<>(JarNetwork.CODEC, "bound jar network", () -> new JarNetwork(Optional.empty()));

    public static final Codec<SealNetworks> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, CONTAINER_CODEC).optionalFieldOf("chests", Map.of()).forGetter(d -> Map.copyOf(d.chests)),
            Codec.unboundedMap(Codec.STRING, JAR_CODEC).optionalFieldOf("jars", Map.of()).forGetter(d -> d.jars),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("next_ids", Map.of()).forGetter(d -> d.nextIds)
    ).apply(i, SealNetworks::new));

    private final Map<String, ChestNetwork> chests = new HashMap<>();
    private final Map<String, JarNetwork> jars = new HashMap<>();
    private final Map<String, Integer> nextIds = new HashMap<>();

    private SealNetworks() {
    }

    private SealNetworks(Map<String, SimpleContainer> chests, Map<String, JarNetwork> jars, Map<String, Integer> nextIds) {
        chests.forEach((k, v) -> this.chests.put(k, new ChestNetwork(v)));
        jars.forEach((k, v) -> this.jars.put(k, v.attach(this)));
        this.nextIds.putAll(nextIds);
    }

    public static SealNetworks get(MinecraftServer server) {
        return CodecSavedData.get(server, "thaumaturgicexploration_seal_networks", SealNetworks::new, CODEC);
    }

    public static String chestKey(DyeColor color, int id) {
        return color.getSerializedName() + "/" + id;
    }

    public static String jarKey(DyeColor color, String name) {
        return color.getSerializedName() + "/" + name;
    }

    /** A fresh chest network number for this colour, never one that already holds items. */
    public int newChestId(DyeColor color) {
        int id = nextIds.getOrDefault(color.getSerializedName(), 0) + 1;
        while (chests.containsKey(chestKey(color, id))) {
            id++;
        }
        nextIds.put(color.getSerializedName(), id);
        setDirty();
        return id;
    }

    public ChestNetwork chest(String key) {
        return chests.computeIfAbsent(key, k -> {
            setDirty();
            return new ChestNetwork(new SimpleContainer(CHEST_SLOTS));
        });
    }

    public JarNetwork jar(String key) {
        return jars.computeIfAbsent(key, k -> {
            setDirty();
            return new JarNetwork(Optional.empty()).attach(this);
        });
    }

    /** The shared slots of one chest network. A change marks the saved data dirty and moves the revision on. */
    public final class ChestNetwork extends SimpleContainer {
        private int revision;

        private ChestNetwork(SimpleContainer from) {
            super(from.getContainerSize());
            for (int i = 0; i < from.getContainerSize(); i++) {
                setItem(i, from.getItem(i));
            }
        }

        /** Grows with every change, so each bound chest can tell when its comparators need another look. */
        public int revision() {
            return revision;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            revision++;
            SealNetworks.this.setDirty();
        }
    }

    /** Copies a list of stacks into a network's container, returning whatever did not fit. */
    public static NonNullList<ItemStack> fill(SimpleContainer container, List<ItemStack> stacks) {
        NonNullList<ItemStack> leftover = NonNullList.create();
        for (ItemStack stack : stacks) {
            ItemStack rest = container.addItem(stack);
            if (!rest.isEmpty()) {
                leftover.add(rest);
            }
        }
        return leftover;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return CodecSavedData.save(CODEC, this, tag, registries);
    }
}
