package com.thaumaturgicexploration;

import java.util.Locale;
import java.util.Optional;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The switches in thaumaturgicexploration-common.toml. It is a startup config, read before anything registers, so
 * every switch holds for the whole run and a change needs a restart. Every switch is on by default.
 */
public final class TXConfig {
    public static final String FILE = "thaumaturgicexploration-common.toml";
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue WAND_CORES;
    private static final ModConfigSpec.BooleanValue BAGUETTE_CORE;
    private static final ModConfigSpec.BooleanValue SOJOURNER_CAPS;
    private static final ModConfigSpec.BooleanValue MECHANIST_CAPS;
    private static final ModConfigSpec.BooleanValue TRINKETS;
    private static final ModConfigSpec.BooleanValue TALISMAN;
    private static final ModConfigSpec.BooleanValue BINDING_SEALS;
    private static final ModConfigSpec.BooleanValue THINK_TANK;
    private static final ModConfigSpec.BooleanValue REPLICATOR;
    private static final ModConfigSpec.BooleanValue SOUL_CRUCIBLE;
    private static final ModConfigSpec.BooleanValue EVERBURN_URN;
    private static final ModConfigSpec.BooleanValue EVERFULL_URN;
    private static final ModConfigSpec.BooleanValue BOOTS;
    private static final ModConfigSpec.BooleanValue TAINT_CHARMS;
    private static final ModConfigSpec.BooleanValue ENCHANTMENTS;
    private static final ModConfigSpec.BooleanValue SOUL_BRAZIER;
    private static final ModConfigSpec.BooleanValue JADE;
    private static final ModConfigSpec.BooleanValue JEI;
    private static final ModConfigSpec.BooleanValue CASTERS_GAUNTLET;
    private static final ModConfigSpec.BooleanValue COMET_ICE;
    private static final ModConfigSpec.BooleanValue BRAZIER_CHUNKS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Content groups. Read once when the game starts, so a change needs a restart.",
                "A switched-off group registers no blocks, items, entities or effects and runs none of its code.",
                "Its recipes, research, loot tables and data map entries are left out too, and so is anything from",
                "another group that needs one of its items.",
                "A server and every player joining it need the same switches.",
                "Numbers and lists (urn, brazier, crucible and Think Tank settings, replicable blocks, ward targets)",
                "are datapack JSON, so datapacks control those and they have no switch here.")
                .push("features");
        WAND_CORES = b.comment("Amber, Transmutative and Necromancer's wand and staff cores.")
                .define("wand_cores", true);
        BAGUETTE_CORE = b.comment("The bread wand core (\"Thaumic Frenchurgy\"). The original mod had it off by default;",
                        "it is on here so worlds that already have it keep it.")
                .define("baguette_core", true);
        SOJOURNER_CAPS = b.comment("Sojourner's wand caps.").define("sojourner_caps", true);
        MECHANIST_CAPS = b.comment("Mechanist's wand caps.").define("mechanist_caps", true);
        TRINKETS = b.comment("Primal rings, the Thaumostatic Stabilizer belt and floating candles.")
                .define("trinkets", true);
        TALISMAN = b.comment("Talisman of Nourishment.").define("talisman", true);
        BINDING_SEALS = b.comment("Binding seals, bound chests, bound jars and the Jar of Oblivion.")
                .define("binding_seals", true);
        THINK_TANK = b.comment("Think Tank.").define("think_tank", true);
        REPLICATOR = b.comment("Thaumic Replicator.").define("replicator", true);
        SOUL_CRUCIBLE = b.comment("Crucible of Souls.").define("soul_crucible", true);
        EVERBURN_URN = b.comment("Everburn Urn.").define("everburn_urn", true);
        EVERFULL_URN = b.comment("The original Everfull Urn behaviour on Thaumaturge's Everfull Urn (fills nearby",
                        "cauldrons, crucibles and tanks). Off gives Thaumaturge's own urn behaviour back.")
                .define("everfull_urn", true);
        BOOTS = b.comment("Boots of the Meteor and Boots of the Comet.").define("boots", true);
        TAINT_CHARMS = b.comment("Wispy Dreamcatcher and Ring of the Taintacle.").define("taint_charms", true);
        ENCHANTMENTS = b.comment("Binding, Disarming and Night Vision enchantments. A datapack can remove one of them.")
                .define("enchantments", true);
        SOUL_BRAZIER = b.comment("Soul Brazier.").define("soul_brazier", true);
        b.pop();
        b.comment("Single behaviours.").push("behaviour");
        COMET_ICE = b.comment("Boots of the Comet freeze still water under the wearer.")
                .define("comet_boots_ice", true);
        BRAZIER_CHUNKS = b.comment("A lit Soul Brazier keeps its own chunk loaded.")
                .define("soul_brazier_chunkloading", true);
        b.pop();
        b.comment("Support for other mods. Each one only loads when that mod is installed.").push("compat");
        JADE = b.comment("Jade: bound jar and Soul Brazier tooltips.").define("jade", true);
        JEI = b.comment("JEI: Think Tank and Thaumic Replicator pages and information pages.").define("jei", true);
        CASTERS_GAUNTLET = b.comment("Caster's Gauntlet: Sojourner's and Mechanist's finger caps and the amber circuit inlay.")
                .define("casters_gauntlet", true);
        b.pop();
        SPEC = b.build();
    }

    private TXConfig() {
    }

    private static boolean read(ModConfigSpec.BooleanValue value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    public static boolean cometIce() {
        return read(COMET_ICE);
    }

    public static boolean brazierChunkloading() {
        return read(BRAZIER_CHUNKS);
    }

    /** A switch, by the name the {@code thaumaturgicexploration:feature} data condition uses. */
    public enum Group {
        WAND_CORES("wand_cores"),
        BAGUETTE_CORE("baguette_core"),
        SOJOURNER_CAPS("sojourner_caps"),
        MECHANIST_CAPS("mechanist_caps"),
        TRINKETS("trinkets"),
        TALISMAN("talisman"),
        BINDING_SEALS("binding_seals"),
        THINK_TANK("think_tank"),
        REPLICATOR("replicator"),
        SOUL_CRUCIBLE("soul_crucible"),
        EVERBURN_URN("everburn_urn"),
        EVERFULL_URN("everfull_urn"),
        BOOTS("boots"),
        TAINT_CHARMS("taint_charms"),
        ENCHANTMENTS("enchantments"),
        SOUL_BRAZIER("soul_brazier"),
        JADE("jade"),
        JEI("jei"),
        CASTERS_GAUNTLET("casters_gauntlet");

        private final String key;

        Group(String key) {
            this.key = key;
        }

        public String key() {
            return this.key;
        }

        private ModConfigSpec.BooleanValue value() {
            return switch (this) {
                case WAND_CORES -> TXConfig.WAND_CORES;
                case BAGUETTE_CORE -> TXConfig.BAGUETTE_CORE;
                case SOJOURNER_CAPS -> TXConfig.SOJOURNER_CAPS;
                case MECHANIST_CAPS -> TXConfig.MECHANIST_CAPS;
                case TRINKETS -> TXConfig.TRINKETS;
                case TALISMAN -> TXConfig.TALISMAN;
                case BINDING_SEALS -> TXConfig.BINDING_SEALS;
                case THINK_TANK -> TXConfig.THINK_TANK;
                case REPLICATOR -> TXConfig.REPLICATOR;
                case SOUL_CRUCIBLE -> TXConfig.SOUL_CRUCIBLE;
                case EVERBURN_URN -> TXConfig.EVERBURN_URN;
                case EVERFULL_URN -> TXConfig.EVERFULL_URN;
                case BOOTS -> TXConfig.BOOTS;
                case TAINT_CHARMS -> TXConfig.TAINT_CHARMS;
                case ENCHANTMENTS -> TXConfig.ENCHANTMENTS;
                case SOUL_BRAZIER -> TXConfig.SOUL_BRAZIER;
                case JADE -> TXConfig.JADE;
                case JEI -> TXConfig.JEI;
                case CASTERS_GAUNTLET -> TXConfig.CASTERS_GAUNTLET;
            };
        }

        /** Whether the group is on. Falls back to the default (on) if the file has not been read. */
        public boolean on() {
            return read(this.value());
        }

        public static Optional<Group> byKey(String key) {
            String k = key.toLowerCase(Locale.ROOT);
            for (Group g : values()) {
                if (g.key.equals(k)) {
                    return Optional.of(g);
                }
            }
            return Optional.empty();
        }
    }
}
