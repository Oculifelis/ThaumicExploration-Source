package com.thaumaturgicexploration.boots;

import com.thaumaturgicexploration.TXConfig.Group;
import com.thaumaturgicexploration.TXRegistry;
import com.thaumaturgicexploration.ThaumaturgicExploration;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import java.util.List;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Boots of the Meteor and of the Comet: infused traveller's boots, the same armour values as the original. */
public final class TXBoots {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ThaumaturgicExploration.MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<BootState>> STATE = ATTACHMENTS.register("boot_state",
            () -> AttachmentType.builder(BootState::new).build());

    private static final TagKey<Item> REPAIR = TagKey.create(Registries.ITEM, ThaumaturgicExploration.id("repairs_infused_boots"));

    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ThaumaturgicExploration.MODID);

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> material(String asset) {
        return MATERIALS.register(asset, () -> new ArmorMaterial(Map.of(ArmorItem.Type.BOOTS, 3), 25, SoundEvents.ARMOR_EQUIP_LEATHER,
                () -> Ingredient.of(REPAIR), List.of(new ArmorMaterial.Layer(ThaumaturgicExploration.id(asset))), 0, 0));
    }

    private static final DeferredHolder<ArmorMaterial, ArmorMaterial> METEOR_MATERIAL = material("meteor");
    private static final DeferredHolder<ArmorMaterial, ArmorMaterial> COMET_MATERIAL = material("comet");

    public static final DeferredItem<Item> METEOR = TXRegistry.item(Group.BOOTS, "meteor_boots",
            p -> new ArmorItem(METEOR_MATERIAL, ArmorItem.Type.BOOTS, p.durability(ArmorItem.Type.BOOTS.getDurability(25)).rarity(Rarity.RARE)));
    public static final DeferredItem<Item> COMET = TXRegistry.item(Group.BOOTS, "comet_boots",
            p -> new ArmorItem(COMET_MATERIAL, ArmorItem.Type.BOOTS, p.durability(ArmorItem.Type.BOOTS.getDurability(25)).rarity(Rarity.RARE)));

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        if (Group.BOOTS.on()) {
            MATERIALS.register(bus);
        }
    }

    private TXBoots() {
    }
}
