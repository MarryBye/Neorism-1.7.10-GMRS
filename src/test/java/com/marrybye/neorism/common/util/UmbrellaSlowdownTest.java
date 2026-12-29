package com.marrybye.neorism.common.util;

import static org.junit.Assert.assertEquals;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.ServersideAttributeMap;

import org.junit.Test;

import com.marrybye.neorism.common.items.ItemUmbrella;

public class UmbrellaSlowdownTest {

    @Test
    public void savedSlowdownsGoAwayAndOthersStay() {
        IAttributeInstance speed = new ServersideAttributeMap()
            .registerAttribute(SharedMonsterAttributes.movementSpeed);
        double base = speed.getAttributeValue();
        for (UUID id : ItemUmbrella.OLD_SPEED_UUIDS) speed.applyModifier(new AttributeModifier(id, "old", -0.35D, 2));
        speed.applyModifier(new AttributeModifier(UUID.randomUUID(), "other", 1.0D, 2));

        Helper.removeUmbrellaSlowdown(speed);

        assertEquals(base * 2, speed.getAttributeValue(), 1.0E-6D);
    }
}
