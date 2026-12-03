package com.huntersandgates.destruction;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monster.MonsterGuardEntity;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.solocraft.entity.HunterEntity;

/** Contact damage is restricted to supported anatomy and actual escaped monsters. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class DestructionMonsters {
    public static final TagKey<EntityType<?>> BRUTES=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"destruction_brutes"));
    public static final TagKey<EntityType<?>> FRAGILE_BREACH=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"destruction_fragile_breach"));
    private static final String LAST_BREACH="hg_destruction_breach_tick";
    private DestructionMonsters(){}

    public static DestructionProfile profile(Mob mob) {
        if(mob instanceof HunterEntity||mob.getPersistentData().getBoolean("hs_gate_break_responder"))return null;
        if(mob instanceof MonsterGuardEntity guard) {
            if(guard.lease()==null||guard.retreating())return null;
            return switch(guard.species()) {
                case ORC,DRAGON -> DestructionProfile.HEAVY_IMPACT;
                case GOBLIN,BEAST,INSECTOID -> DestructionProfile.FRAIL_BREACH;
                default -> null;
            };
        }
        if(!mob.getPersistentData().hasUUID("hs_gate_break_id"))return null;
        if(mob.getType().is(BRUTES))return DestructionProfile.HEAVY_IMPACT;
        return mob.getType().is(FRAGILE_BREACH)?DestructionProfile.FRAIL_BREACH:null;
    }

    @SubscribeEvent
    public static void melee(LivingDamageEvent.Post event) {
        if(event.getNewDamage()<=0||!(event.getSource().getEntity() instanceof Mob mob)
                ||mob instanceof MonsterGuardEntity||event.getSource().getDirectEntity()!=mob
                ||!event.getSource().is(DamageTypes.MOB_ATTACK)
                ||!(mob.level() instanceof ServerLevel level)||level.dimension()!=Level.OVERWORLD)return;
        DestructionProfile profile=profile(mob);if(profile==null)return;
        UUID attack=UUID.nameUUIDFromBytes(("hg-native-melee:"+mob.getUUID()+":"+event.getEntity().getUUID()+":"+level.getGameTime()).getBytes(StandardCharsets.UTF_8));
        DestructionService.impact(mob,attack,event.getEntity().position().add(0,.65,0),profile,
                profile==DestructionProfile.FRAIL_BREACH?.8:1.3,event.getNewDamage());
    }

    @SubscribeEvent
    public static void blockedBreach(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof Mob mob)||!mob.isAlive()||mob.isNoAi()
                ||!(mob.level() instanceof ServerLevel level)||level.dimension()!=Level.OVERWORLD
                ||!mob.horizontalCollision||mob.tickCount%10!=0)return;
        var target=mob.getTarget();
        if(target==null||!target.isAlive()||mob.distanceToSqr(target)>256)return;
        DestructionProfile profile=profile(mob);if(profile==null)return;
        var saved=DestructionService.data(level.getServer());
        if(!saved.healthy(level.getServer().overworld().getSeed())
                ||!saved.ledger().policy().admits(DestructionPolicy.Source.MONSTER))return;
        long now=level.getGameTime(),last=mob.getPersistentData().getLong(LAST_BREACH);
        if(now-last<40)return;
        Vec3 delta=target.position().subtract(mob.position()).multiply(1,0,1);
        if(delta.lengthSqr()<.0001)return;
        Vec3 direction=delta.normalize();
        BlockPos contact=BlockPos.containing(mob.position().add(direction.scale(mob.getBbWidth()*.5+.55)).add(0,.75,0));
        if(!DestructionService.loaded(level,contact)||level.getBlockState(contact).isAir())return;
        mob.getPersistentData().putLong(LAST_BREACH,now);
        mob.swing(InteractionHand.MAIN_HAND);
        UUID attack=UUID.nameUUIDFromBytes(("hg-native-breach:"+mob.getUUID()+":"+now).getBytes(StandardCharsets.UTF_8));
        double damage=Math.max(4,mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
        DestructionService.impact(mob,attack,Vec3.atCenterOf(contact),profile,
                profile==DestructionProfile.FRAIL_BREACH?.9:1.35,damage);
    }
}
