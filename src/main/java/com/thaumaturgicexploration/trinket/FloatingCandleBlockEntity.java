package com.thaumaturgicexploration.trinket;

import com.thaumaturgicexploration.TXRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Holds nothing and never ticks: it is there so the candle can be drawn moving. */
public class FloatingCandleBlockEntity extends BlockEntity {
    public FloatingCandleBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.FLOATING_CANDLE_BE.get(), pos, state);
    }

    /** The original's drift: a fifth of a block up and down in about nine seconds, each candle at its own point. */
    public static float drift(BlockPos pos, float time) {
        return 0.2f * (float) Math.sin(((pos.getX() + pos.getY() + pos.getZ()) * 10L + (double) time) / 30);
    }

    /** The time {@link #drift} runs on; cut at a whole number of its swings, so it stays exact in an old world. */
    public static float time(Level level, float partialTick) {
        return (float) (level.getGameTime() % (60 * Math.PI)) + partialTick;
    }

    /** Candles from before they had a block entity get one as their chunk loads, before any client sees it. */
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getChunk() instanceof LevelChunk chunk) || chunk.getLevel().isClientSide()) {
            return;
        }
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof FloatingCandleBlock)) {
                continue;
            }
            int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int cell = 0; cell < 4096; cell++) {
                int x = cell & 15, z = cell >> 4 & 15, y = cell >> 8;
                if (section.getBlockState(x, y, z).getBlock() instanceof FloatingCandleBlock) {
                    chunk.getBlockEntity(chunk.getPos().getBlockAt(x, bottom + y, z), LevelChunk.EntityCreationType.IMMEDIATE);
                }
            }
        }
    }
}
