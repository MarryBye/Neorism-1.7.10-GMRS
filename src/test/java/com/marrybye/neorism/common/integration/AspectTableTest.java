package com.marrybye.neorism.common.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class AspectTableTest {

    private static final Set<String> ASPECTS = new HashSet<String>(
        Arrays.asList(
            ("aer terra ignis aqua ordo perditio vacuos lux tempestas motus gelum vitreus victus venenum potentia "
                + "permutatio metallum mortuus volatus tenebrae spiritus sano iter alienis praecantatio auram vitium "
                + "limus herba arbor bestia corpus exanimis cognitio sensus humanus messis perfodio instrumentum "
                + "meto telum tutamen fames lucrum fabrico pannus machina vinculum").split(" ")));

    @Test
    public void namesAreThoseOfThaumcraft() {
        for (String name : AspectTable.getEntities()) check(name, AspectTable.forEntity(name));
        for (String name : AspectTable.getWords()) check(name, AspectTable.forItem(name));
        check("rest", AspectTable.forItem("something new"));
    }

    @Test
    public void exactNamesComeBeforeMaterials() {
        for (String name : AspectTable.getWords())
            assertEquals("a row above hides it", name, AspectTable.findWord(name));
    }

    private static void check(String name, Map<String, Integer> aspects) {
        assertFalse(name, aspects.isEmpty());
        for (String aspect : aspects.keySet()) assertTrue(name + ": " + aspect, ASPECTS.contains(aspect));
    }
}
