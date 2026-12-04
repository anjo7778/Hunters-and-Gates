package com.huntersandgates.bestiary;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Original slime identity; shared server-side combat does not alter its renderer. */
public final class GreenSlimeEntity extends TimedMeleeMonster {
    public GreenSlimeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, "green_slime", 1.6);
    }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,16)
            .add(Attributes.MOVEMENT_SPEED,.22).add(Attributes.ATTACK_DAMAGE,3)
            .add(Attributes.FOLLOW_RANGE,12).add(Attributes.KNOCKBACK_RESISTANCE,.15);
    }
}
