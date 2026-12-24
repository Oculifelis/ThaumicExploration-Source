package com.thaumaturgicexploration.seal;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.essentia.item.ComponentEssentia;
import com.leclowndu93150.thaumaturge.content.essentia.jar.BlockEntityJar;
import com.leclowndu93150.thaumaturge.content.essentia.jar.BlockJar;
import com.leclowndu93150.thaumaturge.content.item.PhialItem;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTSounds;
import com.mojang.serialization.MapCodec;
import com.thaumaturgicexploration.TXRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A warded jar under a jar binding seal. Breaking it gives back the warded jar and a blank seal of its colour, as the original did; the essentia stays. */
public class BoundJarBlock extends BaseEntityBlock {
    public static final EnumProperty<DyeColor> COLOR = BoundChestBlock.COLOR;

    public BoundJarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COLOR, DyeColor.WHITE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(BoundJarBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLOR);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BlockJar.SHAPE;
    }

    /** Blocks with a block entity draw nothing on this version unless they ask for their model. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoundJarBlockEntity(pos, state);
    }

    @Override
    public <E extends BlockEntity> @Nullable BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TXRegistry.BOUND_JAR_BE.get(), BoundJarBlockEntity::serverTick);
    }

    /** Thaumaturge's phial only knows its own jars, so a bound jar fills and empties one itself, as the original's did. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(TTItems.PHIAL.get()) || !(level.getBlockEntity(pos) instanceof BoundJarBlockEntity jar)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        AspectList phial = ComponentEssentia.phial(stack).getAspects();
        AspectInstance move = (phial.isEmpty() ? jar.contents() : phial).entries().stream().findFirst().orElse(null);
        ItemStack result;
        if (move == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        } else if (phial.isEmpty()) {
            if (move.amount() < PhialItem.BASE_AMOUNT) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            result = PhialItem.makeFilled(move.aspect());
        } else {
            if (jar.spaceFor(move.aspect(), Direction.UP) < move.amount()) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            result = new ItemStack(TTItems.PHIAL.get());
        }
        if (!level.isClientSide()) {
            if (phial.isEmpty()) {
                jar.takeEssentia(move.aspect(), PhialItem.BASE_AMOUNT, Direction.UP);
            } else {
                jar.addEssentia(move.aspect(), move.amount(), Direction.UP);
            }
            if (phial.isEmpty() || !player.hasInfiniteMaterials()) {
                stack.consume(1, player);
                if (!player.getInventory().add(result)) {
                    player.drop(result, false);
                }
            }
            level.playSound(null, pos, TTSounds.JAR.get(), SoundSource.BLOCKS, 0.25f, 1.0f);
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof BoundJarBlockEntity jar) {
            int amount = jar.shownAmount();
            return amount == 0 ? 0 : 1 + amount * 14 / BlockEntityJar.CAPACITY;
        }
        return 0;
    }
}
