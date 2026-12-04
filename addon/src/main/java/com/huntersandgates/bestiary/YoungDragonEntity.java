package com.huntersandgates.bestiary;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Command-only A-class pilot. Native pathfinding, flying pursuit and one timed headbutt. */
public final class YoungDragonEntity extends TimedMeleeMonster {
    public YoungDragonEntity(EntityType<? extends Monster> type,Level level){
        super(type,level,"young_dragon",3.6);
        moveControl=new FlyingMoveControl(this,20,true);
        setNoGravity(true);
    }
    public static AttributeSupplier.Builder attributes(){
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,140)
            .add(Attributes.MOVEMENT_SPEED,.23).add(Attributes.FLYING_SPEED,.30)
            .add(Attributes.ATTACK_DAMAGE,12).add(Attributes.ARMOR,8)
            .add(Attributes.FOLLOW_RANGE,28).add(Attributes.KNOCKBACK_RESISTANCE,.55);
    }
    @Override protected PathNavigation createNavigation(Level level){
        return new FlyingPathNavigation(this,level);
    }
    @Override protected Goal roamingGoal(){return new WaterAvoidingRandomFlyingGoal(this,.8);}
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide&&isDeadOrDying())setNoGravity(false);
    }
}
