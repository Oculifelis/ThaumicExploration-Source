package com.thaumaturgicexploration.util;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/** Saves world data through a codec, under one "data" key. */
public final class CodecSavedData {
    private static final Logger LOG = LogUtils.getLogger();

    private CodecSavedData() {
    }

    public static <T extends SavedData> T get(MinecraftServer server, String name, Supplier<T> fresh, Codec<T> codec) {
        SavedData.Factory<T> factory = new SavedData.Factory<>(fresh, (tag, registries) -> {
            Tag data = tag.get("data");
            if (data == null) {
                return fresh.get();
            }
            return codec.parse(registries.createSerializationContext(NbtOps.INSTANCE), data)
                    .resultOrPartial(e -> LOG.error("Could not read {}: {}", name, e)).orElseGet(fresh);
        }, null);
        return server.overworld().getDataStorage().computeIfAbsent(factory, name);
    }

    public static <T> CompoundTag save(Codec<T> codec, T value, CompoundTag tag, HolderLookup.Provider registries) {
        codec.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), value)
                .resultOrPartial(e -> LOG.error("Could not save world data: {}", e)).ifPresent(t -> tag.put("data", t));
        return tag;
    }
}
