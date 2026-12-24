package com.thaumaturgicexploration.boots;

import com.thaumaturgicexploration.TXConfig;
import com.thaumaturgicexploration.TXDataMaps;
import com.thaumaturgicexploration.TXDataMaps.BootEffects;
import com.thaumaturgicexploration.TXDataMaps.WornAttribute;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Boots of the Meteor and of the Comet. Their stats are the worn_attributes item data map; what they do is the
 * boot_effects data map: a crouch-jump dash, the midair crouch slam that bursts on landing, freezing water underfoot,
 * and a speed that builds while you keep moving.
 */
public final class BootEvents {
    /** The original's run counter stops at 100 ticks. */
    private static final int RAMP_TICKS_CAP = 100;
    /** Standing still this many ticks in a row ends the run. */
    private static final int RAMP_STOP_TICKS = 5;
    private static final ResourceLocation RAMP_ID = ThaumaturgicExploration.id("boot_ramp");

    private static @Nullable BootEffects effects(ItemStack boots) {
        return boots.isEmpty() ? null : boots.getItem().builtInRegistryHolder().getData(TXDataMaps.BOOT_EFFECTS);
    }

    /** Worn stats (speed, step height, fall protection) come from data, so packs can retune them. */
    public static void onAttributes(ItemAttributeModifierEvent event) {
        List<WornAttribute> worn = event.getItemStack().getItem().builtInRegistryHolder().getData(TXDataMaps.WORN_ATTRIBUTES);
        if (worn != null) {
            for (WornAttribute w : worn) {
                event.addModifier(w.attribute(), w.modifier(), w.slot());
            }
        }
    }

    /**
     * Crouch-jump with dash boots: you are flung the way you are looking. The player's own client moves the player, so
     * the dash is added there only; adding it on the server too made the server send back its own stale motion.
     */
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.isShiftKeyDown() || !player.level().isClientSide()) {
            return;
        }
        BootEffects fx = effects(player.getItemBySlot(EquipmentSlot.FEET));
        if (fx == null || fx.dash() <= 0) {
            return;
        }
        Vec3 look = player.getLookAngle();
        double up = Math.max(look.y, Math.hypot(look.x, look.z));
        player.setDeltaMovement(player.getDeltaMovement().add(look.x * fx.dash() * 4, up * fx.dash() / 1.5, look.z * fx.dash() * 4));
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        BootState state = player.getData(TXBoots.STATE);
        BootEffects fx = effects(player.getItemBySlot(EquipmentSlot.FEET));
        double moved = Double.isNaN(state.lastX) ? 0
                : Math.abs(player.getX() - state.lastX) + Math.abs(player.getY() - state.lastY) + Math.abs(player.getZ() - state.lastZ);
        state.lastX = player.getX();
        state.lastY = player.getY();
        state.lastZ = player.getZ();
        if (fx == null) {
            state.reset();
            state.runTicks = 0;
            ramp(player, 0);
            return;
        }
        if (fx.smash()) {
            smash(player, state, fx);
        } else {
            state.reset();
        }
        if (fx.rampMax() > 0) {
            // As in the original: the speed builds while moving at all, or while off the ground, and drops once you stop.
            boolean moving = moved > 0.1 || !player.onGround() || player.onClimbable();
            state.stillTicks = moving ? 0 : state.stillTicks + 1;
            state.runTicks = state.stillTicks < RAMP_STOP_TICKS && (moving || state.runTicks > 0)
                    ? Math.min(state.runTicks + 1, RAMP_TICKS_CAP) : 0;
            ramp(player, Math.min(fx.rampMax(), state.runTicks / 20f * fx.rampPerSecond()));
        } else {
            state.runTicks = 0;
            ramp(player, 0);
        }
        if (fx.frostWalk() > 0 && !player.level().isClientSide() && !player.isSpectator() && !player.isInWater() && TXConfig.cometIce()) {
            freeze(player.level(), player.blockPosition(), fx.frostWalk(), player);
        }
    }

    /** Midair crouch: dive; landing after a long enough dive bursts like a small, harmless-to-blocks explosion. */
    private static void smash(Player player, BootState state, BootEffects fx) {
        if (player.getAbilities().flying || player.isInWater()) {
            state.reset();
            return;
        }
        if (player.onGround() || player.onClimbable()) {
            float size = fx.smashPower(state.smashTicks);
            if (size > 0 && player.level() instanceof ServerLevel level) {
                level.explode(player, null, noSelf(player), player.getX(), player.getY(), player.getZ(), size, false, Level.ExplosionInteraction.NONE);
            }
            state.reset();
            return;
        }
        if (!player.isShiftKeyDown()) {
            state.airTicks++;
        } else if (state.airTicks > 5) {
            state.smashing = true;
        }
        if (state.smashing) {
            state.smashTicks++;
            player.setDeltaMovement(player.getDeltaMovement().add(0, -0.1, 0));
            player.fallDistance = 0;
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY(), player.getZ(), 2, 0.3, 0.3, 0.3, 0);
                level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(), player.getZ(), 1, 0.3, 0.3, 0.3, 0);
            }
        }
    }

    private static ExplosionDamageCalculator noSelf(Player player) {
        return new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return entity != player;
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return entity == player ? 0.0F : 1.0F;
            }
        };
    }

    /** The speed that builds while moving is a transient modifier, updated only when the value changes. */
    private static void ramp(Player player, float amount) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        AttributeModifier current = speed.getModifier(RAMP_ID);
        if (amount <= 0) {
            if (current != null) {
                speed.removeModifier(RAMP_ID);
            }
        } else if (current == null || Math.abs(current.amount() - amount) > 1.0e-5) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(RAMP_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /**
     * Still water under and around you turns to frosted ice, which melts back on its own. The area is the original's: a
     * square of the given radius with its corners cut (|x| + |z| at most 1.5 times the radius, so 5 gives the old 11-wide
     * diamond-cut square), checked every tick you are out of the water, jumps included.
     */
    private static void freeze(Level level, BlockPos pos, int radius, Player player) {
        BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
        int corner = radius * 3 / 2;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-radius, -1, -radius), pos.offset(radius, -1, radius))) {
            if (Math.abs(p.getX() - pos.getX()) + Math.abs(p.getZ() - pos.getZ()) <= corner && level.getBlockState(p.above()).isAir()) {
                BlockState here = level.getBlockState(p);
                if (here.getBlock() instanceof LiquidBlock && here.getFluidState().is(Fluids.WATER) && here.getFluidState().isSource()
                        && ice.canSurvive(level, p) && level.isUnobstructed(ice, p, CollisionContext.empty())
                        && level.mayInteract(player, p)) {
                    // Asks as frost walking always did, so spawn protection and land claims keep their water.
                    BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, p);
                    level.setBlockAndUpdate(p, ice);
                    if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
                        level.setBlockAndUpdate(p, here);
                        continue;
                    }
                    level.scheduleTick(p, Blocks.FROSTED_ICE, Mth.nextInt(player.getRandom(), 60, 120));
                }
            }
        }
    }

    private BootEvents() {
    }
}
