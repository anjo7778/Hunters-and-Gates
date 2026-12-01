package com.huntersandgates.platform;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Shared bounded operations. Player mana/cooldowns are charged only by SLR's native registry. */
public final class PowerEngine {
    private PowerEngine() {}
    public static boolean execute(LivingEntity caster,PowerCatalog.Ability ability) {
        var family=PowerFamily.fromId(ability.family()).orElse(null);
        if(!(caster.level() instanceof ServerLevel level)||!PowerCombat.eligible(caster,family))return false;
        int requested=ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.PROJECTILE||s.type()==PowerCatalog.Operator.FORMATION||s.type()==PowerCatalog.Operator.BEAM)
                .mapToInt(s->s.type()==PowerCatalog.Operator.BEAM?1:s.integer("count",1)).sum();
        if(requested>0&&(PowerCombat.activeConstructs(caster)+requested>12
                ||level.getEntitiesOfClass(PowerConstructEntity.class,caster.getBoundingBox().inflate(128)).size()+requested>256))return false;
        boolean changed=false;
        for(var step:ability.steps())changed|=executeStep(caster,family,ability.id(),step);
        return changed;
    }
    /** NPCs use the same native resource helpers; missing native mana fails closed. */
    public static boolean castNpc(net.solocraft.entity.HunterEntity caster,PowerCatalog.Ability ability) {
        if(!PowerCombat.eligible(caster,PowerFamily.fromId(ability.family()).orElse(null)))return false;
        var nativeState=caster.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(nativeState==null||nativeState.isEmpty())return false;
        int cost=HunterMana.cost(caster,AbilityCost.valueOf(ability.cost()));
        if(AbilityCooldowns.isOnCooldown(caster,"huntersgates",ability.id())||!HunterMana.canAfford(caster,cost))return false;
        boolean performed=execute(caster,ability);
        if(performed){HunterMana.spend(caster,cost);AbilityCooldowns.set(caster,"huntersgates",ability.id(),ability.cooldown());}
        return performed;
    }
    private static boolean executeStep(LivingEntity actor,PowerFamily family,String id,PowerCatalog.Step step) {
        ServerLevel level=(ServerLevel)actor.level();Vec3 aim=actor instanceof net.minecraft.world.entity.Mob mob&&mob.getTarget()!=null
                ?mob.getTarget().getEyePosition().subtract(actor.getEyePosition()).normalize():actor.getLookAngle().normalize();
        return switch(step.type()) {
            case PROJECTILE,FORMATION -> {
                int count=step.integer("count",1);int kind=step.type()==PowerCatalog.Operator.PROJECTILE?PowerConstructEntity.BONE:PowerConstructEntity.SWORD;
                for(int i=0;i<count;i++){
                    Vec3 direction=aim.yRot((float)((i-(count-1)/2.0)*step.number("spread",0)));
                    level.addFreshEntity(PowerConstructEntity.create(actor,family,kind,actor.getEyePosition(),direction,damage(actor,step.number("damage",3)),i).configure(step));
                }
                yield true;
            }
            case BEAM -> {
                Vec3 side=new Vec3(-aim.z,0,aim.x).normalize().scale(.7);
                Vec3 origin=actor.getEyePosition().add(side).add(0,.35,0);
                if(PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin).distanceToSqr(origin)>.001)origin=actor.getEyePosition();
                level.addFreshEntity(PowerConstructEntity.create(actor,family,PowerConstructEntity.BLASTER,origin,aim,damage(actor,step.number("damage",12)),0).configure(step));
                yield true;
            }
            case TELEPORT -> {
                double range=step.number("range",6);
                Vec3 departure=actor.position().add(0,1,0);
                boolean moved=PowerRuntime.teleport(actor,range);
                // The existing six-block player shortcut already emits its
                // cosmetic. Other validated Sans Shortcut paths use endpoints too.
                if(moved&&PowerFamily.SANS.equals(family)&&id.equals("shortcut")
                        &&!(actor instanceof ServerPlayer&&range==6))
                    com.huntersandgates.entity.PowerEffectEntity.spawnShortcut(actor,departure,
                            actor.position().add(0,1,0),
                            com.huntersandgates.appearance.AppearanceProfiles.snapshotForCast(actor));
                yield moved;
            }
            case BUFF -> {
                if(actor instanceof ServerPlayer player&&id.equals("lightning_mantle")){PowerCombat.lightningMantle(player,step);yield true;}
                yield PowerRuntime.buff(actor,id,step);
            }
            case CHAIN -> actor instanceof ServerPlayer player?PowerCombat.arcLightning(player,step):PowerRuntime.chain(actor,step);
            case KINETIC_RELEASE -> actor instanceof ServerPlayer player&&PowerCombat.releaseKinetic(player,step);
            default -> PowerRuntime.activate(actor,id,step);
        };
    }
    public static float damage(LivingEntity actor,double base) {
        return (float)Math.min(1024,base+Math.sqrt(Math.max(0,net.solocraft.util.MageCombatHelper.intelligence(actor)))*.65);
    }
}
