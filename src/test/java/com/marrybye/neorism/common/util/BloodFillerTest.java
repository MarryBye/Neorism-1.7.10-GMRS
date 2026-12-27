package com.marrybye.neorism.common.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.junit.BeforeClass;
import org.junit.Test;

import com.marrybye.neorism.common.items.ItemBloodBottle;
import com.marrybye.neorism.common.items.ItemBloodFlask;

public class BloodFillerTest {

    private static Item bottle;
    private static Item flask;

    @BeforeClass
    public static void createItems() throws ReflectiveOperationException {
        // The items of the game need a running mod loader; without them its fields are empty.
        for (Field field : Bootstrap.class.getDeclaredFields()) if (field.getType() == boolean.class) {
            field.setAccessible(true);
            field.setBoolean(null, true);
        }
        bottle = new ItemBloodBottle();
        flask = new ItemBloodFlask();
    }

    @Test
    public void startedBottlesComeFirst() {
        List<ItemStack> slots = slots(new ItemStack(bottle), null, new ItemStack(bottle, 1, 3));
        List<ItemStack> homeless = new ArrayList<ItemStack>();
        int left = BloodFiller.fill(slots, 4, true, homeless);
        assertEquals(2, left);
        assertEquals(5, ItemBloodBottle.getBlood(slots.get(2)));
        assertEquals(0, ItemBloodBottle.getBlood(slots.get(0)));
        assertEquals(0, BloodFiller.fill(slots, left, false, homeless));
        assertEquals(2, ItemBloodBottle.getBlood(slots.get(0)));
        assertNull(slots.get(1));
        assertEquals(0, homeless.size());
    }

    @Test
    public void takesOneBottleOutOfAStack() {
        List<ItemStack> slots = slots(new ItemStack(bottle, 3, 0));
        List<ItemStack> homeless = new ArrayList<ItemStack>();
        assertEquals(0, BloodFiller.fill(slots, 7, false, homeless));
        assertEquals(1, slots.get(0).stackSize);
        assertEquals(2, homeless.size());
        assertEquals(5, ItemBloodBottle.getBlood(homeless.get(0)));
        assertEquals(2, ItemBloodBottle.getBlood(homeless.get(1)));
    }

    @Test
    public void fullOnesTakeNothing() {
        ItemStack full = new ItemStack(flask);
        ItemBloodFlask.setBlood(full, ItemBloodFlask.CAPACITY);
        List<ItemStack> slots = slots(full, new ItemStack(bottle, 2, 5));
        assertEquals(3, BloodFiller.fill(slots, 3, true, new ArrayList<ItemStack>()));
        assertEquals(3, BloodFiller.fill(slots, 3, false, new ArrayList<ItemStack>()));
    }

    private static List<ItemStack> slots(ItemStack... stacks) {
        return new ArrayList<ItemStack>(Arrays.asList(stacks));
    }
}
