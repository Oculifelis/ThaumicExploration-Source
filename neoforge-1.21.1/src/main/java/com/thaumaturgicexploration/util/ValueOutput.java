package com.thaumaturgicexploration.util;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** Small writer over a CompoundTag, keeping block entity save code the same on both game versions. */
public final class ValueOutput {
    private static final Logger LOG = LogUtils.getLogger();

    private final CompoundTag tag;
    private final RegistryOps<Tag> ops;

    public ValueOutput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }

    public <T> void store(String key, Codec<T> codec, T value) {
        codec.encodeStart(ops, value).resultOrPartial(e -> LOG.error("Could not save all of '{}': {}", key, e))
                .ifPresent(t -> tag.put(key, t));
    }

    public <T> void storeNullable(String key, Codec<T> codec, @Nullable T value) {
        if (value != null) {
            store(key, codec, value);
        }
    }

    public void putInt(String key, int v) {
        tag.putInt(key, v);
    }

    public void putString(String key, String v) {
        tag.putString(key, v);
    }

    public void putBoolean(String key, boolean v) {
        tag.putBoolean(key, v);
    }

    public void putFloat(String key, float v) {
        tag.putFloat(key, v);
    }
}
