package com.huntersandgates.platform;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.*;
import com.huntersandgates.society.SocietyPowerAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Shared bounded operations. Player mana/cooldowns are charged only by SLR's native registry. */
public final class PowerEngine {
    private static final ThreadLocal<String> CURRENT=ThreadLocal.withInitial(()->"");
    private record Borrow(LivingEntity actor,PowerCatalog.Ability source){}
    private static final ThreadLocal<Borrow> BORROW=new ThreadLocal<>();
    public static String currentAbility(){return CURRENT.get();}
    public static String borrowedSource(LivingEntity actor){var b=BORROW.get();return b!=null&&b.actor()==actor?b.source().id():"";}
    public static boolean permitsBorrow(LivingEntity actor,PowerCatalog.Step step){
        var b=BORROW.get();return b!=null&&b.actor()==actor&&b.source().steps().stream().anyMatch(s->s==step)&&borrowAllowed(actor,b.source().id());
    }
    public static boolean borrowedOperator(LivingEntity actor,PowerCatalog.Operator type){
        var b=BORROW.get();return b!=null&&b.actor()==actor&&b.source().steps().stream().anyMatch(s->s.type()==type)&&borrowAllowed(actor,b.source().id());
    }
    public static boolean borrowAllowed(LivingEntity actor,String sourceId){
        var source=PowerCatalog.get().abilities().get(sourceId);
        if(source==null||!source.tier().equals("awakening")||source.steps().stream().anyMatch(s->s.type()!=PowerCatalog.Operator.PROJECTILE&&s.type()!=PowerCatalog.Operator.BEAM&&s.type()!=PowerCatalog.Operator.CHAIN))return false;
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var holder=actor instanceof ServerPlayer p?com.huntersandgates.policy.PowerHolder.player(p.getUUID()):actor instanceof net.solocraft.entity.HunterEntity h?SocietyPowerAccess.holder(h):null;
        if(holder==null||!com.huntersandgates.policy.PowerPolicyServer.mayBorrow(level.getServer(),holder,source.family()))return false;
        return !(actor instanceof net.solocraft.entity.HunterEntity h)||SocietyPowerAccess.masteryForBorrow(h,source.family())
                .filter(stage->stage.ordinal()>=source.requiredMastery().ordinal()).isPresent();
    }
    private PowerEngine() {}
    public static boolean execute(LivingEntity caster,PowerCatalog.Ability ability) {
        if(caster==null||ability==null||!PowerCombat.canUseAbility(caster,ability.id())
                ||(caster instanceof net.solocraft.entity.HunterEntity&&PowerCatalog.get().abilities().get(ability.id())!=ability))return false;
        var family=PowerFamily.fromId(ability.family()).orElse(null);
        if(!(caster.level() instanceof ServerLevel level)||!PowerCombat.eligible(caster,family)||!PowerEvolution.canUse(caster,ability)||PowerOperations.suppressed(caster))return false;
        int requested=ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.PROJECTILE||s.type()==PowerCatalog.Operator.FORMATION||s.type()==PowerCatalog.Operator.BEAM)
                .mapToInt(s->s.type()==PowerCatalog.Operator.BEAM?1:s.integer("count",1)).sum();
        if(requested>0&&(PowerCombat.activeConstructs(caster)+requested>12
                ||level.getEntitiesOfClass(PowerConstructEntity.class,caster.getBoundingBox().inflate(128)).size()
                    +level.getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,caster.getBoundingBox().inflate(128)).size()+requested>256))return false;
        String previous=CURRENT.get();CURRENT.set(ability.id());
        try{boolean changed=false;int index=0;for(var step:ability.steps())changed|=executeStep(caster,family,index++==0?ability.id():ability.id()+"_"+index,step);
            if(changed&&!SetHolder.LEGACY.contains(ability.id())&&!ability.family().equals("sans"))FamilySounds.cast(caster,ability.family());return changed;}
        finally{CURRENT.set(previous);}
    }
    private static final class SetHolder {private static final java.util.Set<String> LEGACY=java.util.Set.of("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release");}
    public static boolean replay(LivingEntity caster,PowerCatalog.Ability source){
        var family=caster instanceof ServerPlayer p?PowerProfiles.family(p).orElse(null):caster instanceof net.solocraft.entity.HunterEntity h?NpcPowerProfiles.family(h).orElse(null):null;
        if(family==null||!PowerCombat.eligible(caster,family)||!borrowAllowed(caster,source.id()))return false;
        int requested=source.steps().stream().filter(s->s.type()==PowerCatalog.Operator.PROJECTILE||s.type()==PowerCatalog.Operator.BEAM||s.type()==PowerCatalog.Operator.FORMATION).mapToInt(s->s.type()==PowerCatalog.Operator.BEAM?1:s.integer("count",1)).sum();
        if(PowerCombat.activeConstructs(caster)+requested>12||caster.level().getEntitiesOfClass(PowerConstructEntity.class,caster.getBoundingBox().inflate(128)).size()+requested>256)return false;
        var prior=BORROW.get();BORROW.set(new Borrow(caster,source));
        try{boolean result=false;int index=0;for(var step:source.steps())result|=executeStep(caster,family,index++==0?currentAbility():currentAbility()+"_"+index,step);return result;}
        finally{if(prior==null)BORROW.remove();else BORROW.set(prior);}
    }
    /** Managed hunters use native society resources; other NPCs still require their existing native mana. */
    public static boolean castNpc(net.solocraft.entity.HunterEntity caster,PowerCatalog.Ability ability) {
        if(caster==null||ability==null)return false;
        if(SocietyPowerAccess.isManaged(caster))return SocietyPowerAccess.tryCast(caster,ability);
        if(!PowerCombat.canUseAbility(caster,ability.id()))return false;
        var nativeState=caster.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(nativeState==null||nativeState.isEmpty())return false;
        int cost=HunterMana.cost(caster,AbilityCost.valueOf(ability.cost()));
        if(AbilityCooldowns.isOnCooldown(caster,"huntersgates",ability.id())||!HunterMana.canAfford(caster,cost))return false;
        boolean performed=execute(caster,ability);
        if(performed){HunterMana.spend(caster,cost);AbilityCooldowns.set(caster,"huntersgates",ability.id(),ability.cooldown());AbilityCooldowns.set(caster,"huntersgates","npc_cast_interval",20);}
        return performed;
    }
    private static boolean executeStep(LivingEntity actor,PowerFamily family,String id,PowerCatalog.Step step) {
        ServerLevel level=(ServerLevel)actor.level();Vec3 aim=PowerCombat.aim(actor);
        return switch(step.type()) {
            case PROJECTILE,FORMATION -> {
                if(aim.lengthSqr()<.001)yield false;
                int count=step.integer("count",1);int kind=step.type()==PowerCatalog.Operator.PROJECTILE?(family==PowerFamily.SANS||step.text("visual","").equals("sans_bone")?PowerConstructEntity.BONE:PowerConstructEntity.SPELL):PowerConstructEntity.SWORD;
                double selfCost=step.number("self_cost",0);if(selfCost>0){if(actor.getHealth()<=selfCost+1)yield false;actor.setHealth((float)(actor.getHealth()-selfCost));}
                boolean spawned=false;
                for(int i=0;i<count;i++){
                    Vec3 direction=aim.yRot((float)((i-(count-1)/2.0)*step.number("spread",0)));
                    var construct=PowerConstructEntity.create(actor,family,id,kind,actor.getEyePosition(),direction,damage(actor,step.number("damage",3)),i).configure(step);
                    if(level.addFreshEntity(construct))spawned=true;
                    else construct.discard();
                }
                yield spawned;
            }
            case BEAM -> {
                if(aim.lengthSqr()<.001)yield false;
                if(step.integer("node_count",0)>0)yield com.huntersandgates.entity.PowerFormationEntity.spawn(actor,id,step);
                Vec3 side=new Vec3(-aim.z,0,aim.x).normalize().scale(.7);
                Vec3 origin=actor.getEyePosition().add(side).add(0,.35,0);
                if(PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin).distanceToSqr(origin)>.001)origin=actor.getEyePosition();
                int kind=family==PowerFamily.SANS||step.text("visual","").equals("gaster_blaster")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM;
                var construct=PowerConstructEntity.create(actor,family,id,kind,origin,aim,damage(actor,step.number("damage",12)),0).configure(step);
                boolean spawned=level.addFreshEntity(construct);
                if(!spawned)construct.discard();
                yield spawned;
            }
            case TELEPORT -> {
                double range=step.number("range",6);
                Vec3 departure=actor.position().add(0,1,0);
                boolean moved=PowerRuntime.teleport(actor,id,step);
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
            case CHAIN -> actor instanceof ServerPlayer player?PowerCombat.arcLightning(player,step):PowerRuntime.chain(actor,id,step);
            case KINETIC_RELEASE -> PowerCombat.releaseKinetic(actor,id,step);
            case CONTROL,DASH,HEAL,REPAIR,ANCHOR,PORTAL,DECOY,COPY,COUNTER,REVIVE,PHASE -> PowerOperations.execute(actor,id,step);
            default -> PowerRuntime.activate(actor,id,step);
        };
    }
    public static float damage(LivingEntity actor,double base) {
        double intelligence=actor instanceof net.solocraft.entity.HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)
                ?SocietyPowerAccess.intelligence(hunter):net.solocraft.util.MageCombatHelper.intelligence(actor);
        if(!Double.isFinite(intelligence))intelligence=0;
        return (float)Math.min(1024,base+Math.sqrt(Math.max(0,intelligence))*.65);
    }
}
