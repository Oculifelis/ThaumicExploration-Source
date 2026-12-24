package com.thaumaturgicexploration.brain;

import com.leclowndu93150.thaumaturge.api.aspect.AspectDataMaps;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import com.thaumaturgicexploration.TXDataMaps;
import com.thaumaturgicexploration.TXDataMaps.SoulCrucible;
import com.thaumaturgicexploration.TXRegistry;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.thaumaturgicexploration.util.ValueInput;
import com.thaumaturgicexploration.util.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Crucible of Souls: latches on to the nearest creature in range and slowly drains it; when it dies the crucible
 * keeps essentia from Thaumaturge's entity_aspects data map. Each point survives whole, breaks down into one of its
 * components, or turns to flux that pollutes the aura. Tubes take the essentia out. Range, pace and the odds are the
 * soul_crucible block data map; creatures it will not touch are the soul_crucible_immune entity tag.
 */
public class SoulCrucibleBlockEntity extends BlockEntity implements IEssentiaTransport {
    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE, ThaumaturgicExploration.id("soul_crucible_immune"));
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ThaumaturgicExploration.id("soul_crucible"));

    private AspectList contents = AspectList.EMPTY;
    private float flux;
    private @Nullable UUID target;
    private int drainTicks;
    // The liquid as drawn: the flux not yet let out. NaN until the first tick, so it does not rise when a chunk loads.
    private float liquid = Float.NaN;
    private float lastLiquid = Float.NaN;

    public SoulCrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(TXRegistry.SOUL_CRUCIBLE_BE.get(), pos, state);
    }

    public AspectList contents() {
        return contents;
    }

    private @Nullable SoulCrucible settings() {
        return getBlockState().getBlock().builtInRegistryHolder().getData(TXDataMaps.SOUL_CRUCIBLE);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SoulCrucibleBlockEntity crucible) {
        float target = Math.min(crucible.flux, 1);
        crucible.lastLiquid = Float.isNaN(crucible.liquid) ? target : crucible.liquid;
        crucible.liquid = crucible.lastLiquid + Mth.clamp(target - crucible.lastLiquid, -0.1f, 0.1f);
    }

    /** How full of flux it looks, 0 to 1. */
    public float liquid(float partialTick) {
        return Float.isNaN(liquid) ? 0 : Mth.lerp(partialTick, lastLiquid, liquid);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SoulCrucibleBlockEntity crucible) {
        work(level, pos, crucible);
        boolean draining = crucible.target != null;
        if (state.getValue(SoulCrucibleBlock.LIT) != draining) {
            level.setBlock(pos, state.setValue(SoulCrucibleBlock.LIT, draining), 2);
        }
    }

    private static void work(Level level, BlockPos pos, SoulCrucibleBlockEntity crucible) {
        SoulCrucible settings = crucible.settings();
        if (settings == null || !(level instanceof ServerLevel server)) {
            return;
        }
        if (!level.getBlockState(pos.above()).isAir()) { // like the original, it only works open to the air
            crucible.target = null;
            return;
        }
        if (crucible.flux >= 1) {
            AuraHelper.polluteAura(level, pos.above(), 1, true);
            crucible.flux -= 1;
            crucible.syncToClient();
        }
        LivingEntity mob = crucible.target == null ? null : server.getEntity(crucible.target) instanceof LivingEntity l ? l : null;
        if (mob == null || !mob.isAlive() || mob.isInvulnerable() || mob.distanceToSqr(pos.getCenter()) > (double) settings.range() * settings.range()) {
            crucible.target = null;
            if (level.getGameTime() % 5 == 0) {
                crucible.findTarget(server, pos, settings.range());
            }
            return;
        }
        if (level.getGameTime() % 2 == 0) {
            soulWisp(server, mob, pos);
        }
        if (++crucible.drainTicks % settings.drainInterval() != 0) {
            return;
        }
        float dmg = mob.getHealth() <= 1 ? Float.MAX_VALUE : settings.damage();
        mob.hurt(level.damageSources().source(DAMAGE), dmg);
        if (mob.isDeadOrDying()) {
            crucible.harvest(mob.getType(), settings, level.getRandom());
            crucible.target = null;
            crucible.syncToClient();
        } else if (dmg == Float.MAX_VALUE) {
            crucible.target = null;
            crucible.syncToClient();
        }
    }

    /** A wisp of soul drifts from the victim towards the crucible. */
    private static void soulWisp(ServerLevel server, LivingEntity mob, BlockPos pos) {
        double t = server.getRandom().nextDouble();
        double x = mob.getX() + (pos.getX() + 0.5 - mob.getX()) * t;
        double y = mob.getEyeY() + (pos.getY() + 0.9 - mob.getEyeY()) * t;
        double z = mob.getZ() + (pos.getZ() + 0.5 - mob.getZ()) * t;
        server.sendParticles(ParticleTypes.SOUL, x, y, z, 1, 0.05, 0.05, 0.05, 0.01);
    }

    private void findTarget(ServerLevel level, BlockPos pos, int range) {
        List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(range),
                e -> e.isAlive() && !(e instanceof Player) && !e.isInvulnerable() && !e.getType().builtInRegistryHolder().is(IMMUNE));
        LivingEntity nearest = null;
        double best = (double) range * range;
        for (LivingEntity e : mobs) {
            double d = e.distanceToSqr(pos.getCenter());
            if (d < best) {
                best = d;
                nearest = e;
            }
        }
        if (nearest != null) {
            target = nearest.getUUID();
            drainTicks = 0;
        }
    }

    private void harvest(EntityType<?> type, SoulCrucible settings, RandomSource random) {
        AspectList souls = type.builtInRegistryHolder().getData(AspectDataMaps.ENTITY_ASPECTS);
        if (souls == null) {
            return;
        }
        for (AspectInstance part : souls.entries()) {
            for (int i = 0; i < part.amount(); i++) {
                float roll = random.nextFloat();
                if (roll < settings.keepChance()) {
                    contents = contents.add(part.aspect(), 1);
                } else if (roll < settings.keepChance() + settings.splitChance()) {
                    List<Holder<IAspect>> parts = part.aspect().value().components();
                    contents = contents.add(parts.isEmpty() ? part.aspect() : parts.get(random.nextInt(parts.size())), 1);
                } else {
                    flux += settings.fluxPerPoint();
                }
            }
        }
        setChanged();
    }

    private void syncToClient() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // Essentia transport: output only, to tubes on any side except the open top.
    @Override
    public boolean isConnectable(Direction side) {
        return side != Direction.UP;
    }

    @Override
    public boolean canInputFrom(Direction side) {
        return false;
    }

    @Override
    public boolean canOutputTo(Direction side) {
        return side != Direction.UP;
    }

    @Override
    public void setSuction(Holder<IAspect> aspect, int amount) {
    }

    @Override
    public @Nullable Holder<IAspect> getSuctionType(Direction side) {
        return null;
    }

    @Override
    public int getSuctionAmount(Direction side) {
        return 0;
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public int takeEssentia(Holder<IAspect> aspect, int amount, Direction side) {
        int got = side == Direction.UP ? 0 : Math.min(amount, contents.amountOf(aspect));
        if (got > 0) {
            contents = contents.reduce(aspect, got);
            syncToClient();
        }
        return Math.max(got, 0);
    }

    /** Several aspects lie in it at once, so the rehearsal counts the one asked for. */
    @Override
    public int takeEssentia(Holder<IAspect> aspect, int amount, Direction side, boolean simulate) {
        return simulate ? side == Direction.UP ? 0 : Math.max(0, Math.min(amount, contents.amountOf(aspect))) : takeEssentia(aspect, amount, side);
    }

    @Override
    public int addEssentia(Holder<IAspect> aspect, int amount, Direction side) {
        return 0;
    }

    @Override
    public int spaceFor(Holder<IAspect> aspect, Direction side) {
        return 0;
    }

    /**
     * A different one each time it is asked, as in the original. A tube that wants one aspect skips a store offering
     * another, so always naming the first would leave the rest stuck behind it.
     */
    @Override
    public @Nullable Holder<IAspect> getEssentiaType(@Nullable Direction side) {
        List<AspectInstance> held = contents.entries();
        if (held.isEmpty()) {
            return null;
        }
        return held.get(level == null ? 0 : level.getRandom().nextInt(held.size())).aspect();
    }

    @Override
    public int getEssentiaAmount(@Nullable Direction side) {
        return contents.totalAmount();
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueOutput out = new ValueOutput(nbt, registries);
        super.saveAdditional(nbt, registries);
        out.store("contents", AspectList.CODEC, contents);
        out.putFloat("flux", flux);
        if (target != null) {
            out.store("target", UUIDUtil.CODEC, target);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        ValueInput in = new ValueInput(nbt, registries);
        super.loadAdditional(nbt, registries);
        contents = in.read("contents", AspectList.CODEC).orElse(AspectList.EMPTY);
        flux = in.getFloatOr("flux", 0);
        target = in.read("target", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
