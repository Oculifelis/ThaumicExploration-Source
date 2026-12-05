package com.thaumaturgicexploration.util;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;

/** Small reader over a CompoundTag, keeping block entity load code the same on both game versions. */
public final class ValueInput {
    private final CompoundTag tag;
    private final RegistryOps<Tag> ops;

    public ValueInput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }

    public <T> Optional<T> read(String key, Codec<T> codec) {
        Tag t = tag.get(key);
        return t == null ? Optional.empty() : codec.parse(ops, t).result();
    }

    public int getIntOr(String key, int def) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : def;
    }

    public float getFloatOr(String key, float def) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(key) : def;
    }

    public boolean getBooleanOr(String key, boolean def) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : def;
    }

    public String getStringOr(String key, String def) {
        return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : def;
    }
}
