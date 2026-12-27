package com.marrybye.neorism.common.integration;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thaumcraft aspects of everything in the mod, by registered names without the mod's id. The first row whose word is in
 * the name counts, so exact names stand above the materials.
 */
public final class AspectTable {

    /** For things that no row knows. */
    private static final String REST = "praecantatio 1 mortuus 1";

    private static final Map<String, String> ITEMS = new LinkedHashMap<String, String>();
    private static final Map<String, String> ENTITIES = new LinkedHashMap<String, String>();

    static {
        // Blood and body parts
        item("sovereign_blood", "victus 8 praecantatio 6 potentia 4 mortuus 2");
        item("pure_blood", "victus 6 praecantatio 3 mortuus 1");
        item("vampire_blood", "victus 3 mortuus 3 vitreus 1");
        item("blood_infused", "metallum 12 victus 4 praecantatio 2");
        item("blood_infuser", "victus 4 praecantatio 3 machina 3 metallum 3");
        item("blood_bottle", "victus 2 aqua 1 vitreus 1");
        item("blood_flask", "victus 3 vacuos 2 vitreus 3");
        item("blood_bucket", "metallum 8 victus 8 aqua 2");
        item("bucket", "metallum 8 vacuos 1 aqua 2");
        item("blood_container", "victus 2 vacuos 4 vitreus 6");
        item("blood_pedestal", "victus 3 lucrum 2 terra 3 metallum 3");
        item("blood_grinder", "machina 4 victus 2 metallum 4 perditio 2");
        item("blood_sieve", "machina 2 victus 2 metallum 3 permutatio 2");
        item("blood_finder", "sensus 4 victus 2 machina 1");
        item("human_heart", "victus 4 humanus 4 mortuus 2");
        item("vampire_fang", "mortuus 2 telum 1 fames 1");
        item("vampire_soul_lantern", "lux 4 spiritus 6 metallum 2");
        item("soul", "spiritus 8 mortuus 3 praecantatio 2");
        item("mother_core", "victus 6 spiritus 6 mortuus 4 praecantatio 6");
        item("mother_trophy", "mortuus 6 exanimis 6 lucrum 8");
        // Garlic, salt and what hunters brew
        item("garlic_diffuser_core", "venenum 3 aer 3 herba 2 vitreus 2");
        item("garlic_diffuser", "venenum 4 aer 4 herba 3 metallum 3");
        item("garlic_finder", "sensus 4 herba 2 machina 1");
        item("garlic_bread", "messis 3 fames 2 herba 1");
        item("purified_garlic", "herba 2 sano 2 praecantatio 1");
        item("garlic", "herba 2 messis 1 venenum 1");
        item("holy_water", "aqua 2 sano 2 praecantatio 2 vitreus 1");
        item("pure_salt", "terra 1 ordo 3 sano 1");
        item("alchemical_fire", "ignis 4 potentia 2 vitreus 1");
        item("alchemical_cauldron", "metallum 12 praecantatio 3 aqua 2 permutatio 2");
        item("alchemy_table", "praecantatio 3 arbor 3 permutatio 3 cognitio 2");
        item("vapor_still", "machina 3 aqua 2 vitreus 3 permutatio 2");
        item("oil", "potentia 2 limus 1 vitreus 1");
        item("oblivion", "cognitio 3 perditio 3 aqua 1 vitreus 1");
        item("syringe", "instrumentum 2 metallum 1 vitreus 1");
        item("serum", "sano 3 vitreus 1 venenum 1");
        item("injection_chair", "metallum 6 machina 3 sano 3 instrumentum 2");
        item("injection", "venenum 2 sano 2 vitreus 1 metallum 1");
        item("sunscreen_beacon", "tutamen 6 lux 6 vitreus 4 auram 4");
        item("beacon", "lux 6 auram 6 praecantatio 6 vitreus 4");
        item("blood_fluid", "victus 4 aqua 2");
        item("minion_binding", "vinculum 6 spiritus 3 praecantatio 3");
        item("minion_equipment", "vinculum 3 humanus 2 tutamen 3");
        item("vampire_minion_upgrade", "vinculum 3 mortuus 2 victus 3");
        item("hunter_minion_upgrade", "vinculum 3 humanus 2 cognitio 3");
        // Weapons and tools
        item("quarrel_pouch", "pannus 4 vacuos 3");
        item("quarrel_clip", "metallum 2 telum 1 machina 1");
        item("quarrel", "telum 1 volatus 1 arbor 1");
        item("crossbow", "telum 4 arbor 3 metallum 3 volatus 2");
        item("stake", "arbor 2 telum 2");
        item("crucifix", "metallum 4 praecantatio 3 tutamen 3 arbor 1");
        item("pitchfork", "metallum 3 arbor 1 messis 2 telum 1");
        item("hunter_axe", "metallum 6 telum 4 instrumentum 2 arbor 1");
        item("ritual_knife", "metallum 3 telum 2 victus 1 praecantatio 1");
        item("heart_seeker", "metallum 4 telum 5 victus 3 praecantatio 2");
        item("heart_striker", "metallum 5 telum 6 victus 3 praecantatio 2");
        item("sword", "metallum 4 telum 5");
        // Clothes
        item("hunter_hat", "pannus 4 tutamen 1");
        item("hunter_coat", "metallum 4 pannus 4 tutamen 4");
        item("swiftness", "pannus 4 iter 3 tutamen 2");
        item("vampire_clothing_crown", "metallum 6 lucrum 5 tutamen 1");
        item("vampire_clothing", "pannus 5 tutamen 1 tenebrae 1");
        item("vampire_cloak", "pannus 6 tenebrae 2 tutamen 2");
        item("umbrella", "pannus 4 tutamen 3 tenebrae 2 arbor 1");
        item("amulet", "metallum 3 lucrum 3 praecantatio 3 victus 1");
        item("ring", "metallum 3 lucrum 3 praecantatio 3");
        item("obi_belt", "pannus 4 praecantatio 3 iter 1");
        // Other items
        item("book", "cognitio 6 tenebrae 2 pannus 2");
        item("case_file", "cognitio 6 lucrum 1");
        item("intel", "cognitio 4 humanus 1 telum 1");
        item("spawn_egg", "victus 4 bestia 2 praecantatio 2");
        item("fabric_filter", "pannus 2 ordo 1");
        item("feeding_adapter", "machina 2 fames 2 vitreus 1");
        item("boat", "arbor 4 aqua 3 iter 3");
        item("tent", "pannus 6 tutamen 2 arbor 2 iter 1");
        // Machines, altars and furniture
        item("altar", "praecantatio 5 terra 4 victus 2 tenebrae 2");
        item("totem", "terra 6 praecantatio 6 permutatio 3 tutamen 2");
        item("portal", "alienis 6 iter 6 tenebrae 4");
        item("fog_diffuser", "tenebrae 4 aer 4 aqua 2 machina 2");
        item("hunter_table", "arbor 4 cognitio 2 telum 1 instrumentum 2");
        item("weapon_table", "metallum 8 telum 2 fabrico 4");
        item("coffin", "arbor 4 pannus 3 mortuus 4");
        item("throne", "arbor 3 pannus 3 lucrum 4 tenebrae 1");
        item("chalice", "metallum 6 lucrum 4 vacuos 1");
        item("candel", "lux 3 metallum 3 ignis 1");
        item("candle", "lux 2 ignis 1 metallum 1");
        item("chandelier", "lux 5 metallum 4 ignis 1");
        item("tombstone", "terra 3 mortuus 3 spiritus 1");
        item("grave", "metallum 4 mortuus 3 vinculum 3");
        item("cage", "metallum 4 vinculum 4 bestia 1");
        item("rack", "arbor 3 vacuos 2");
        item("cross", "terra 2 arbor 1 praecantatio 1");
        // Plants and materials
        item("orchid", "herba 2 sensus 1 mortuus 1");
        item("sapling", "arbor 1 herba 2 tenebrae 1");
        item("leaves", "herba 2 tenebrae 1");
        item("roots", "herba 1 mortuus 1");
        item("bark", "arbor 1 mortuus 1");
        item("cursed_earth", "terra 2 mortuus 1");
        item("cursed_grass", "terra 1 herba 1 mortuus 1");
        item("dark_spruce_log", "arbor 4 tenebrae 1");
        item("cursed_spruce_log", "arbor 4 mortuus 1");
        item("spruce_wood", "arbor 4 tenebrae 1");
        item("spruce_door", "arbor 4 motus 1 machina 1");
        item("spruce", "arbor 1 tenebrae 1");
        item("stone", "terra 2 tenebrae 1");

        entity("vampire", "exanimis 2 victus 2 fames 2 tenebrae 1");
        entity("advanced_vampire", "exanimis 4 victus 2 fames 3 tenebrae 2");
        entity("vampire_baron", "exanimis 6 victus 4 fames 4 tenebrae 4 praecantatio 3");
        entity("vampire_baroness", "exanimis 6 victus 4 fames 4 tenebrae 4 praecantatio 3");
        entity("vampire_mother", "exanimis 10 victus 8 tenebrae 8 vinculum 6 praecantatio 8");
        entity("dracula", "exanimis 15 victus 10 tenebrae 10 potentia 8 praecantatio 10");
        entity("vampire_taskmaster", "exanimis 3 cognitio 3 fames 2 tenebrae 1");
        entity("vampire_minion", "exanimis 2 victus 2 fames 2 vinculum 1");
        entity("blood_bat", "bestia 1 volatus 2 victus 1 tenebrae 1");
        entity("hunter", "humanus 4 telum 2");
        entity("advanced_hunter", "humanus 4 telum 4 tutamen 2");
        entity("hunter_trainer", "humanus 4 telum 2 cognitio 3");
        entity("hunter_taskmaster", "humanus 4 cognitio 3 lucrum 1");
        entity("hunter_minion", "humanus 4 telum 2 vinculum 1");
        entity("neutral_mercenary", "humanus 4 telum 3 lucrum 2");
        entity("converted_cow", "bestia 3 exanimis 2 terra 3");
        entity("converted_sheep", "bestia 2 exanimis 2 terra 2");
        entity("converted_horse", "bestia 4 exanimis 2 terra 1 aer 1");
        entity("converted_villager", "humanus 3 exanimis 2 fames 2");
    }

    private AspectTable() {}

    private static void item(String word, String aspects) {
        ITEMS.put(word, aspects);
    }

    private static void entity(String name, String aspects) {
        ENTITIES.put(name, aspects);
    }

    public static Map<String, Integer> forItem(String name) {
        String word = findWord(name);
        return parse(word == null ? REST : ITEMS.get(word));
    }

    /** @return the word of the row that counts, null for the rest */
    static String findWord(String name) {
        for (String word : ITEMS.keySet()) if (name.contains(word)) return word;
        return null;
    }

    static Iterable<String> getWords() {
        return ITEMS.keySet();
    }

    public static Map<String, Integer> forEntity(String name) {
        String aspects = ENTITIES.get(name);
        return aspects == null ? Collections.<String, Integer>emptyMap() : parse(aspects);
    }

    public static Iterable<String> getEntities() {
        return ENTITIES.keySet();
    }

    private static Map<String, Integer> parse(String text) {
        Map<String, Integer> aspects = new LinkedHashMap<String, Integer>();
        String[] words = text.split(" ");
        for (int i = 0; i < words.length; i += 2) aspects.put(words[i], Integer.valueOf(words[i + 1]));
        return aspects;
    }
}
