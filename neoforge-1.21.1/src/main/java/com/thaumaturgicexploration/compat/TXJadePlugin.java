package com.thaumaturgicexploration.compat;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.thaumaturgicexploration.TXConfig;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import com.thaumaturgicexploration.brazier.SoulBrazierBlock;
import com.thaumaturgicexploration.brazier.SoulBrazierBlockEntity;
import com.thaumaturgicexploration.seal.BoundJarBlock;
import com.thaumaturgicexploration.seal.BoundJarBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade tooltips: a bound jar's network and contents, a Soul Brazier's state and the warp it holds. Loaded only with
 * Jade, and only while the jade switch is on.
 */
@WailaPlugin
public final class TXJadePlugin implements IWailaPlugin {
    private static final ResourceLocation JAR = ThaumaturgicExploration.id("bound_jar");
    private static final ResourceLocation BRAZIER = ThaumaturgicExploration.id("soul_brazier");

    @Override
    public void register(IWailaCommonRegistration registration) {
        if (!TXConfig.Group.JADE.on() || !TXConfig.Group.SOUL_BRAZIER.on()) {
            return;
        }
        registration.registerBlockDataProvider(BrazierData.INSTANCE, SoulBrazierBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (!TXConfig.Group.JADE.on()) {
            return;
        }
        if (TXConfig.Group.BINDING_SEALS.on()) {
            registration.registerBlockComponent(JarTooltip.INSTANCE, BoundJarBlock.class);
        }
        if (TXConfig.Group.SOUL_BRAZIER.on()) {
            registration.registerBlockComponent(BrazierTooltip.INSTANCE, SoulBrazierBlock.class);
        }
    }

    /** The jar's network name and contents are already synced to the client with the block entity. */
    enum JarTooltip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof BoundJarBlockEntity jar)) {
                return;
            }
            String key = jar.key();
            int slash = key.indexOf('/');
            Component label = Component.translatable("color.minecraft." + (slash >= 0 ? key.substring(0, slash) : key));
            String name = slash >= 0 ? key.substring(slash + 1) : "";
            if (!name.isEmpty()) {
                label = label.copy().append(" - ").append(name);
            }
            tooltip.add(Component.translatable("jade.thaumaturgicexploration.network", label));
            for (AspectInstance aspect : jar.shownContents().entries()) {
                aspect.aspect().unwrapKey().ifPresent(k -> tooltip.add(Component.translatable("jade.thaumaturgicexploration.essentia",
                        Component.translatable("aspect." + k.location().getNamespace() + "." + k.location().getPath()), aspect.amount())));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return JAR;
        }
    }

    record BrazierInfo(boolean active, int warp) {
        static final StreamCodec<ByteBuf, BrazierInfo> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, BrazierInfo::active, ByteBufCodecs.VAR_INT, BrazierInfo::warp, BrazierInfo::new);
    }

    /** Stored warp lives only on the server, so it travels with Jade's own data request. The tooltip half is separate. */
    enum BrazierData implements StreamServerDataProvider<BlockAccessor, BrazierInfo> {
        INSTANCE;

        @Override
        public BrazierInfo streamData(BlockAccessor accessor) {
            SoulBrazierBlockEntity be = (SoulBrazierBlockEntity) accessor.getBlockEntity();
            return new BrazierInfo(be.active(), be.storedWarp());
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BrazierInfo> streamCodec() {
            return BrazierInfo.CODEC.cast();
        }

        @Override
        public ResourceLocation getUid() {
            return BRAZIER;
        }
    }

    /** Client half of the brazier tooltip; shares the uid of {@link BrazierData}. */
    enum BrazierTooltip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            BrazierData.INSTANCE.decodeFromData(accessor).ifPresent(info -> {
                tooltip.add(Component.translatable(info.active() ? "jade.thaumaturgicexploration.brazier.lit" : "jade.thaumaturgicexploration.brazier.out"));
                if (info.warp() > 0) {
                    tooltip.add(Component.translatable("jade.thaumaturgicexploration.brazier.warp", info.warp()));
                }
            });
        }

        @Override
        public ResourceLocation getUid() {
            return BRAZIER;
        }
    }
}
