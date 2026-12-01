package com.huntersandgates.bestiary;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** C-grade command-only humanoid pilot. No loot, XP, gate or natural spawns. */
public final class OrcWarriorEntity extends TimedMeleeMonster {
    public OrcWarriorEntity(EntityType<? extends Monster> type,Level level) {
        super(type,level,"orc_warrior",2.8);
    }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,48)
            .add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.ATTACK_DAMAGE,7)
            .add(Attributes.ARMOR,4).add(Attributes.FOLLOW_RANGE,20)
            .add(Attributes.KNOCKBACK_RESISTANCE,.35);
    }
}
