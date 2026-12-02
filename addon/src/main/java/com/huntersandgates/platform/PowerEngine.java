package com.huntersandgates.platform;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.power.*;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCooldowns;

/** Shared bounded operations. Player mana/cooldowns are charged only by SLR's native registry. */
public final class PowerEngine {
    private record Invocation(LivingEntity actor,PowerCatalog.Ability authorization,PowerCatalog.Ability definition) {}
    private static final ThreadLocal<Invocation> CURRENT=new ThreadLocal<>();
    private static final Set<String> LEGACY=Set.of("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release");
    private PowerEngine() {}
    public static String currentAbility(){var call=CURRENT.get();return call==null?"":call.authorization.id();}
    public static String currentAbility(LivingEntity actor){var call=CURRENT.get();return call!=null&&call.actor==actor?call.authorization.id():null;}

    /** Internal operation keys may differ; permission and lifecycle always belong to the canonical parent. */
    public static String authorizationId(LivingEntity actor,String operationId,PowerCatalog.Step step){
        var call=CURRENT.get();
        return call!=null&&call.actor==actor&&call.definition.steps().stream().anyMatch(candidate->candidate==step)
                ?call.authorization.id():operationId;
    }
    private static PowerCatalog.Ability definition(LivingEntity actor,String abilityId){
        var call=CURRENT.get();
        if(call!=null&&call.actor==actor&&call.authorization.id().equals(abilityId))return call.definition;
        return abilityId==null?null:PowerCatalog.get().abilities().get(abilityId);
    }
    public static boolean definesStep(LivingEntity actor,String abilityId,PowerCatalog.Step step){
        var definition=definition(actor,abilityId);
        return definition!=null&&definition.steps().stream().anyMatch(candidate->candidate==step);
    }
    public static boolean definesOperator(LivingEntity actor,String abilityId,PowerCatalog.Operator type){
        var definition=definition(actor,abilityId);
        return definition!=null&&definition.steps().stream().anyMatch(step->step.type()==type);
    }
    /** A delayed operation keeps the exact validated step and its original actor/session; callers cannot forge leases. */
    public static final class StepLease {
        private final UUID owner,session,nativeHunterId;
        private final ServerLevel level;
        private final String abilityId;
        private final PowerFamily family;
        private final PowerCatalog.Step step;
        private StepLease(LivingEntity actor,String abilityId,PowerFamily family,PowerCatalog.Step step){
            owner=actor.getUUID();level=(ServerLevel)actor.level();session=PowerCombat.castSession(actor);
            nativeHunterId=actor instanceof net.solocraft.entity.HunterEntity hunter?SocietyPowerAccess.identity(hunter).orElse(null):null;
            this.abilityId=abilityId;this.family=family;this.step=step;
        }
        public String abilityId(){return abilityId;}
        public PowerCatalog.Step step(){return step;}
        private boolean identity(LivingEntity actor){
            return actor!=null&&actor.getUUID().equals(owner)&&actor.level()==level&&level.getServer().isSameThread()
                    &&!actor.isRemoved()&&PowerCombat.isCurrentSession(actor,session)
                    &&(!(actor instanceof net.solocraft.entity.HunterEntity hunter)||java.util.Objects.equals(nativeHunterId,SocietyPowerAccess.identity(hunter).orElse(null)));
        }
        public boolean valid(LivingEntity actor){
            var ability=abilityId==null?null:PowerCatalog.get().abilities().get(abilityId);
            return identity(actor)&&PowerCombat.eligible(actor,family)&&PowerCombat.canUseAbility(actor,abilityId)
                    &&(ability==null||PowerEvolution.canUse(actor,ability));
        }
        public boolean validAtDeath(LivingEntity actor){
            return step.type()==PowerCatalog.Operator.REVIVE&&identity(actor)
                    &&PowerCombat.canUseAbilityAtDeath(actor,abilityId,family);
        }
        public boolean permits(LivingEntity actor,PowerCatalog.Step candidate){return candidate==step&&valid(actor);}
    }
    public static StepLease lease(LivingEntity actor,String operationId,PowerCatalog.Step step){
        if(actor==null||step==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!PowerCombat.canUseStep(actor,operationId,step))return null;
        var family=actor instanceof ServerPlayer player?PowerProfiles.family(player).orElse(null)
                :actor instanceof net.solocraft.entity.HunterEntity hunter?NpcPowerProfiles.family(hunter).orElse(null):null;
        if(!PowerCombat.eligible(actor,family))return null;
        return new StepLease(actor,authorizationId(actor,operationId,step),family,step);
    }
    public static boolean execute(LivingEntity caster,PowerCatalog.Ability ability) {
        if(caster==null||ability==null||!PowerCombat.canUseAbility(caster,ability.id())
                ||!com.huntersandgates.citylife.TrainingService.permits(caster,ability)
                ||(com.huntersandgates.tournament.TournamentSuppression.limited(caster)&&PowerCatalog.get().abilities().get(ability.id())!=ability)
                ||(caster instanceof net.solocraft.entity.HunterEntity&&PowerCatalog.get().abilities().get(ability.id())!=ability))return false;
        var family=PowerFamily.fromId(ability.family()).orElse(null);
        if(!(caster.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!PowerCombat.eligible(caster,family)||!PowerEvolution.canUse(caster,ability)||PowerOperations.suppressed(caster)
                ||!constructBudget(caster,ability))return false;
        var previous=CURRENT.get();CURRENT.set(new Invocation(caster,ability,ability));
        try{
            boolean changed=false;int index=0;
            for(var step:ability.steps()){
                if(!PowerCombat.eligible(caster,family)||!PowerCombat.canUseAbility(caster,ability.id()))break;
                String operationId=index++==0?ability.id():ability.id()+"_"+index;
                changed|=executeStep(caster,family,operationId,step);
            }
            if(changed&&!LEGACY.contains(ability.id())&&!ability.family().equals("sans"))FamilySounds.cast(caster,ability.family());
            if(changed)com.huntersandgates.citylife.TrainingService.executed(caster,ability);
            return changed;
        }finally{if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
    }
    private static boolean constructBudget(LivingEntity actor,PowerCatalog.Ability ability){
        int requested=ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.PROJECTILE||s.type()==PowerCatalog.Operator.FORMATION||s.type()==PowerCatalog.Operator.BEAM)
                .mapToInt(s->s.type()==PowerCatalog.Operator.BEAM?1:s.integer("count",1)).sum();
        return requested==0||(PowerCombat.activeConstructs(actor)+requested<=com.huntersandgates.tournament.TournamentSuppression.constructLimit(actor)
                &&actor.level().getEntitiesOfClass(PowerConstructEntity.class,actor.getBoundingBox().inflate(128)).size()+requested<=256);
    }
    /** A captured starter technique runs only inside its admitted COPY action, under that action's lease. */
    public static boolean replay(LivingEntity caster,PowerCatalog.Ability source){
        var parent=CURRENT.get();
        if(caster==null||source==null||parent==null||parent.actor!=caster
                ||!com.huntersandgates.citylife.TrainingService.permits(caster,source)
                ||!com.huntersandgates.tournament.TournamentSuppression.allowsAbility(caster,source)
                ||parent.definition.steps().stream().noneMatch(step->step.type()==PowerCatalog.Operator.COPY&&step.text("mode","").equals("replay"))
                ||PowerCatalog.get().abilities().get(source.id())!=source||source.tier().equals("authority")
                ||source.steps().stream().anyMatch(step->step.type()==PowerCatalog.Operator.COPY||step.type()==PowerCatalog.Operator.REVIVE)
                ||!PowerCombat.canUseAbility(caster,parent.authorization.id())||!PowerEvolution.canUse(caster,parent.authorization)
                ||!constructBudget(caster,source))return false;
        var family=PowerFamily.fromId(parent.authorization.family()).orElse(null);
        if(!PowerCombat.eligible(caster,family))return false;
        CURRENT.set(new Invocation(caster,parent.authorization,source));
        try{
            boolean result=false;int index=0;
            for(var step:source.steps()){
                if(!PowerCombat.eligible(caster,family)||!PowerCombat.canUseAbility(caster,parent.authorization.id()))break;
                result|=executeStep(caster,family,"echo_"+source.id()+"_"+index++,step);
            }
            return result;
        }finally{CURRENT.set(parent);}
    }
    /** Managed hunters use native fatigue/pacing; ordinary SLR NPCs retain their native cooldown-only contract. */
    public static boolean castNpc(net.solocraft.entity.HunterEntity caster,PowerCatalog.Ability ability) {
        if(caster==null||ability==null)return false;
        if(SocietyPowerAccess.isManaged(caster))return SocietyPowerAccess.tryCast(caster,ability);
        if(!PowerCombat.canUseAbility(caster,ability.id())||!PowerEvolution.canUse(caster,ability))return false;
        if(AbilityCooldowns.isOnCooldown(caster,"huntersgates",ability.id())||AbilityCooldowns.isOnCooldown(caster,"huntersgates","npc_cast_interval"))return false;
        boolean performed=execute(caster,ability);
        if(performed){AbilityCooldowns.set(caster,"huntersgates",ability.id(),ability.cooldown());AbilityCooldowns.set(caster,"huntersgates","npc_cast_interval",20);}
        return performed;
    }
    private static boolean executeStep(LivingEntity actor,PowerFamily family,String id,PowerCatalog.Step step) {
        ServerLevel level=(ServerLevel)actor.level();Vec3 aim=PowerCombat.aim(actor);
        String abilityId=authorizationId(actor,id,step);
        return switch(step.type()) {
            case PROJECTILE,FORMATION -> {
                if(aim.lengthSqr()<.001)yield false;
                int count=step.integer("count",1);
                int kind=step.type()==PowerCatalog.Operator.PROJECTILE?(family==PowerFamily.SANS||step.text("visual","").equals("sans_bone")?PowerConstructEntity.BONE:PowerConstructEntity.SPELL):PowerConstructEntity.SWORD;
                double selfCost=step.number("self_cost",0);if(selfCost>0&&actor.getHealth()<=selfCost+1)yield false;
                boolean spawned=false;
                for(int i=0;i<count;i++){
                    Vec3 direction=aim.yRot((float)((i-(count-1)/2.0)*step.number("spread",0)));
                    var construct=PowerConstructEntity.create(actor,family,abilityId,kind,actor.getEyePosition(),direction,damage(actor,step.number("damage",3)),i).configure(step);
                    if(!construct.isRemoved()&&level.addFreshEntity(construct))spawned=true;
                    else construct.discard();
                }
                if(spawned&&selfCost>0&&actor.isAlive())actor.setHealth((float)Math.max(1,actor.getHealth()-selfCost));
                yield spawned;
            }
            case BEAM -> {
                if(aim.lengthSqr()<.001)yield false;
                Vec3 side=new Vec3(-aim.z,0,aim.x).normalize().scale(.7);
                Vec3 origin=actor.getEyePosition().add(side).add(0,.35,0);
                if(PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin).distanceToSqr(origin)>.001)origin=actor.getEyePosition();
                int kind=family==PowerFamily.SANS||step.text("visual","").equals("gaster_blaster")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM;
                var construct=PowerConstructEntity.create(actor,family,abilityId,kind,origin,aim,damage(actor,step.number("damage",12)),0).configure(step);
                boolean spawned=!construct.isRemoved()&&level.addFreshEntity(construct);
                if(!spawned)construct.discard();
                yield spawned;
            }
            case TELEPORT -> PowerRuntime.teleport(actor,id,step);
            case BUFF -> {
                if(actor instanceof ServerPlayer player&&id.equals("lightning_mantle")){PowerCombat.lightningMantle(player,step);yield true;}
                yield PowerRuntime.buff(actor,id,step);
            }
            case CHAIN -> actor instanceof ServerPlayer player?PowerCombat.arcLightning(player,step):PowerRuntime.chain(actor,id,step);
            case KINETIC_RELEASE -> PowerCombat.releaseKinetic(actor,abilityId,step);
            case CONTROL,DASH,HEAL,REPAIR,ANCHOR,PORTAL,DECOY,COPY,COUNTER,REVIVE,PHASE -> PowerOperations.execute(actor,id,step);
            default -> PowerRuntime.activate(actor,id,step);
        };
    }
    public static float damage(LivingEntity actor,double base) {
        double intelligence=actor instanceof net.solocraft.entity.HunterEntity hunter
                ?(SocietyPowerAccess.isManaged(hunter)?SocietyPowerAccess.intelligence(hunter):hunter.getPersistentData().getDouble("int"))
                :net.solocraft.util.MageCombatHelper.intelligence(actor);
        if(!Double.isFinite(intelligence))intelligence=0;
        return com.huntersandgates.tournament.TournamentSuppression.limitDamage(actor,
                (float)Math.min(1024,base+Math.sqrt(Math.max(0,intelligence))*.65));
    }
}
