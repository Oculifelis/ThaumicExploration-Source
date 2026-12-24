package com.thaumaturgicexploration.util;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import java.util.function.Supplier;
import org.slf4j.Logger;

/**
 * An entry of saved data that cannot be read or written is logged and replaced by an empty one, so it never takes the
 * rest of the file with it (or, on save, stops the world from saving).
 */
public record SafeCodec<A>(Codec<A> inner, String what, Supplier<A> empty) implements Codec<A> {
    private static final Logger LOG = LogUtils.getLogger();
    /** Set only while the self-test feeds in bad entries on purpose. */
    public static volatile boolean expectingBadEntries;

    @Override
    public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
        DataResult<Pair<A, T>> read = inner.decode(ops, input);
        if (read.result().isPresent()) {
            return read;
        }
        read.error().filter(e -> !expectingBadEntries).ifPresent(e -> LOG.error("Left out a {} that could not be read: {}", what, e.message()));
        return DataResult.success(Pair.of(empty.get(), ops.empty()));
    }

    @Override
    public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
        DataResult<T> written = inner.encode(value, ops, prefix);
        if (written.result().isPresent()) {
            return written;
        }
        written.error().filter(e -> !expectingBadEntries).ifPresent(e -> LOG.error("Left out a {} that could not be saved: {}", what, e.message()));
        return inner.encode(empty.get(), ops, prefix);
    }
}
