package com.huntersandgates.platform;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;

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

    public static boolean borrowAllowed(LivingEntity actor,String sourceId){
        return borrowAllowed(actor,sourceId,currentAbility(actor));
    }
    public static boolean borrowAllowed(LivingEntity actor,String sourceId,String authorization){
        var source=PowerCatalog.get().abilities().get(sourceId);
        if(source==null||!source.tier().equals("awakening")||source.steps().stream().anyMatch(s->s.type()!=PowerCatalog.Operator.PROJECTILE&&s.type()!=PowerCatalog.Operator.BEAM&&s.type()!=PowerCatalog.Operator.CHAIN))return false;
        if(!com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.allowsFamily(actor,source.family()))return false;
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var holder=actor instanceof ServerPlayer p?com.huntersandgates.policy.PowerHolder.player(p.getUUID()):actor instanceof net.solocraft.entity.HunterEntity h?SocietyPowerAccess.holder(h):null;
        if(holder==null||!com.huntersandgates.policy.PowerPolicyServer.mayBorrow(level.getServer(),holder,source.family()))return false;
        var invocation=CURRENT.get();
        var originAbility=PowerCombat.operationAbility(authorization);
        String origin=originAbility!=null?originAbility.family():invocation!=null&&invocation.actor==actor?invocation.authorization.family():actor instanceof ServerPlayer p?PowerProfiles.family(p).map(PowerFamily::id).orElse(""):actor instanceof net.solocraft.entity.HunterEntity h?NpcPowerProfiles.family(h).map(PowerFamily::id).orElse(""):"";
        var earned=com.huntersandgates.progression.PowerProgression.effective(actor,origin);
        if(actor instanceof net.solocraft.entity.HunterEntity h)earned=com.huntersandgates.policy.PowerMastery.min(earned,SocietyPowerAccess.maximumMastery(h,source.family()).orElse(com.huntersandgates.policy.PowerMastery.BEGINNER));
        return earned.ordinal()>=source.requiredMastery().ordinal();
    }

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
    /** A copied technique keeps both the original authorization and its actual source-family restriction. */
    public static boolean suppressionAllowsStep(LivingEntity actor,String operationId,PowerCatalog.Step step){
        String authorized=authorizationId(actor,operationId,step);
        if(!com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.allowsAbility(actor,authorized))return false;
        var source=definition(actor,authorized);
        return source==null||com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.allowsFamily(actor,source.family());
    }
    /** A delayed operation keeps the exact validated step and its original actor/session; callers cannot forge leases. */
    public static final class StepLease {
        private final UUID owner,session,nativeHunterId,nativeCastIdentity;
        private final ServerLevel level;
        private final String abilityId,borrowedDefinition;
        private final LivingEntity originalActor;
        private final String sourceFamily;
        private final com.huntersandgates.dungeon.suppression.SuppressionGateRule.ObservedDenial suppression;
        private final PowerFamily family;
        private final PowerCatalog.Step step;
        private final java.util.function.BooleanSupplier scope;
        private final java.util.function.BooleanSupplier funding;
        private final com.huntersandgates.families.sans.SansBlasterProfiles.Quote blasters;
        private final com.huntersandgates.families.sans.SansSustainedProfiles.Quote refinement;
        private final java.util.function.BooleanSupplier pendingProfile;
        private final java.util.function.BooleanSupplier retainedProfilePayment;
        private StepLease(LivingEntity actor,String abilityId,PowerFamily family,PowerCatalog.Step step){
            owner=actor.getUUID();level=(ServerLevel)actor.level();session=PowerCombat.castSession(actor);
            nativeHunterId=actor instanceof net.solocraft.entity.HunterEntity hunter?SocietyPowerAccess.identity(hunter).orElse(null):null;
            this.abilityId=abilityId;this.family=family;this.step=step;
            blasters=NativeCastCommits.blasterQuote(actor,abilityId);
            refinement=NativeCastCommits.refinementQuote(actor,abilityId);
            pendingProfile=NativeCastCommits.pendingProfile(actor,abilityId);
            retainedProfilePayment=NativeCastCommits.retainedProfilePermission(actor,abilityId);
            nativeCastIdentity=NativeCastCommits.currentInvocationIdentity(actor,abilityId);
            var invocation=CURRENT.get();borrowedDefinition=invocation!=null&&invocation.actor==actor&&invocation.definition!=invocation.authorization?invocation.definition.id():"";
            originalActor=actor;sourceFamily=invocation!=null&&invocation.actor==actor?invocation.definition.family():family.id();
            suppression=new com.huntersandgates.dungeon.suppression.SuppressionGateRule.ObservedDenial();
            scope=null;
            funding=NativeCastCommits.effectPermission(actor,abilityId,step);
        }
        private StepLease(StepLease source,java.util.function.BooleanSupplier guard){
            owner=source.owner;session=source.session;nativeHunterId=source.nativeHunterId;level=source.level;
            nativeCastIdentity=source.nativeCastIdentity;
            blasters=source.blasters;refinement=source.refinement;pendingProfile=source.pendingProfile;retainedProfilePayment=source.retainedProfilePayment;
            abilityId=source.abilityId;borrowedDefinition=source.borrowedDefinition;family=source.family;step=source.step;
            originalActor=source.originalActor;sourceFamily=source.sourceFamily;suppression=source.suppression;
            var parent=source.scope;scope=()->(parent==null||parent.getAsBoolean())&&guard.getAsBoolean();
            funding=source.funding;
        }
        private StepLease(StepLease source,java.util.function.BooleanSupplier guard,NativeCastCommits.Funding token){
            owner=source.owner;session=source.session;nativeHunterId=source.nativeHunterId;level=source.level;
            nativeCastIdentity=source.nativeCastIdentity;
            blasters=source.blasters;refinement=source.refinement;pendingProfile=source.pendingProfile;retainedProfilePayment=source.retainedProfilePayment;
            abilityId=source.abilityId;borrowedDefinition=source.borrowedDefinition;family=source.family;step=source.step;
            originalActor=source.originalActor;sourceFamily=source.sourceFamily;suppression=source.suppression;
            var parent=source.scope;scope=()->(parent==null||parent.getAsBoolean())&&guard.getAsBoolean();
            funding=token::active;
        }
        /** Only an opaque exact-native-admission token can create a controller's dormant effect lease. */
        public StepLease narrowFunded(LivingEntity actor,java.util.function.BooleanSupplier guard,NativeCastCommits.Funding token){
            return guard!=null&&planningValid(actor)&&token!=null&&token.authorizes(actor,this)?new StepLease(this,guard,token):null;
        }
        /** A private-copy source may only add a lifecycle restriction, never widen permission. */
        public StepLease narrow(LivingEntity actor,java.util.function.BooleanSupplier guard){
            return guard!=null&&planningValid(actor)?new StepLease(this,guard):null;
        }
        public String abilityId(){return abilityId;}
        /** Exact native invocation observation; not a paid effect permission or a grant token. */
        public UUID nativeCastIdentity(){return nativeCastIdentity;}
        public PowerCatalog.Step step(){return step;}
        public com.huntersandgates.families.sans.SansBlasterProfiles.Quote blasters(){return blasters;}
        public com.huntersandgates.families.sans.SansSustainedProfiles.Quote refinement(){return refinement;}
        public boolean livePaidProfileSource(LivingEntity actor){return identity(actor)&&refinement.active()&&retainedProfilePayment.getAsBoolean();}
        public boolean profilePending(LivingEntity actor){return identity(actor)&&pendingProfile.getAsBoolean();}
        private boolean identity(LivingEntity actor){
            // Observe the same original actor before other eligibility can short-circuit.
            // Narrowed copies share the one-way denial; restoration permits a fresh cast only.
            if(actor==originalActor&&actor.level() instanceof ServerLevel current&&current.getServer().isSameThread())
                suppression.observe(com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.allowsFamily(actor,family.id())
                        &&com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.allowsFamily(actor,sourceFamily));
            return !suppression.denied()&&actor!=null&&actor.getUUID().equals(owner)&&actor.level()==level&&level.getServer().isSameThread()
                    &&!actor.isRemoved()&&PowerCombat.isCurrentSession(actor,session)&&(scope==null||scope.getAsBoolean())
                    &&(!(actor instanceof net.solocraft.entity.HunterEntity hunter)||java.util.Objects.equals(nativeHunterId,SocietyPowerAccess.identity(hunter).orElse(null)));
        }
        /** Read-only admission authorization; never accepted by effect/mutation owners. */
        public boolean planningValid(LivingEntity actor){
            var ability=abilityId==null?null:PowerCatalog.get().abilities().get(abilityId);
            return identity(actor)&&blasters.eligible(actor)&&refinement.eligible(actor)&&PowerCombat.eligible(actor,family)&&PowerCombat.canUseAbility(actor,abilityId)
                    &&(borrowedDefinition.isBlank()||borrowAllowed(actor,borrowedDefinition,abilityId))
                    &&(ability==null||PowerEvolution.canUse(actor,ability))
                    &&(!(actor instanceof net.solocraft.entity.HunterEntity hunter)
                        ||SocietyPowerAccess.permitsAuthorityStep(hunter,ability,step));
        }
        public boolean valid(LivingEntity actor){return planningValid(actor)&&funding.getAsBoolean();}
        public boolean validAtDeath(LivingEntity actor){
            return identity(actor)&&step.type()==PowerCatalog.Operator.REVIVE
                    &&PowerCombat.canUseAbilityAtDeath(actor,abilityId,family);
        }
        public boolean permits(LivingEntity actor,PowerCatalog.Step candidate){return candidate==step&&valid(actor);}
    }
    public static StepLease lease(LivingEntity actor,String operationId,PowerCatalog.Step step){
        if(actor==null||step==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!PowerCombat.canUseStep(actor,operationId,step))return null;
        String authorized=authorizationId(actor,operationId,step);var origin=PowerCombat.operationAbility(authorized);
        var family=origin!=null?PowerFamily.fromId(origin.family()).orElse(null):actor instanceof ServerPlayer player?PowerProfiles.family(player).orElse(null)
                :actor instanceof net.solocraft.entity.HunterEntity hunter?NpcPowerProfiles.family(hunter).orElse(null):null;
        if(!PowerCombat.eligible(actor,family))return null;
        return new StepLease(actor,authorizationId(actor,operationId,step),family,step);
    }
    public static boolean execute(LivingEntity caster,PowerCatalog.Ability ability) {
        if(caster==null||ability==null||!PowerCombat.canUseAbility(caster,ability.id())
                ||!com.huntersandgates.dungeon.suppression.SuppressionGateRuntime.allowsFamily(caster,ability.family())
                ||!com.huntersandgates.citylife.TrainingService.permits(caster,ability)
                ||!NativeCastCommits.allowsFundedExecution(caster,ability)
                ||(com.huntersandgates.tournament.TournamentSuppression.limited(caster)&&PowerCatalog.get().abilities().get(ability.id())!=ability)
                ||(caster instanceof net.solocraft.entity.HunterEntity&&PowerCatalog.get().abilities().get(ability.id())!=ability))return false;
        var family=PowerFamily.fromId(ability.family()).orElse(null);
        if(!(caster.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!PowerCombat.eligible(caster,family)||!PowerEvolution.canUse(caster,ability)||PowerOperations.suppressed(caster)
                ||!constructBudget(caster,ability))return false;
        var previous=CURRENT.get();CURRENT.set(new Invocation(caster,ability,ability));
        try{
            if(NativeCastCommits.refinementQuote(caster,ability.id()).active())
                return com.huntersandgates.entity.PowerFormationEntity.spawnRefinement(caster,ability.id(),ability.steps().getFirst());
            boolean changed=false,pendingDash=false;int index=0;
            for(var step:ability.steps()){
                if(!PowerCombat.eligible(caster,family)||!PowerCombat.canUseAbility(caster,ability.id()))break;
                String operationId=index++==0?ability.id():ability.id()+"_"+index;
                if(caster instanceof net.solocraft.entity.HunterEntity hunter
                        &&!SocietyPowerAccess.permitsAuthorityStep(hunter,ability,step))continue;
                if(pendingDash&&step.type()==PowerCatalog.Operator.AREA_ATTACK){changed|=PowerOperations.afterDash(caster,operationId,step);continue;}
                boolean performed=executeStep(caster,family,operationId,step);changed|=performed;
                if(performed&&step.type()==PowerCatalog.Operator.DASH)pendingDash=true;
            }
            boolean funded=com.huntersandgates.platform.extensions.FamilyModules.requiresFunding(ability);
            boolean committedLater=funded
                    ||com.huntersandgates.evolution.combat.SupernaturalCombatRuntime.pressure(ability.id())
                    ||com.huntersandgates.evolution.combat.ManaConcealmentRuntime.technique(ability.id())
                    ||com.huntersandgates.evolution.combat.SupernaturalCombatRuntime.limitBreak(ability.id());
            if(changed&&!committedLater&&!LEGACY.contains(ability.id())&&!ability.family().equals("sans"))FamilySounds.cast(caster,ability.family());
            if(changed&&!committedLater)com.huntersandgates.platform.extensions.FamilyModules.afterExecution(caster,ability);
            // Funded/profile plans are inert until their native commit; that owner
            // records their laboratory result only after the original payment succeeds.
            if(changed&&!committedLater&&!NativeCastCommits.pendingProfile(caster,ability.id()).getAsBoolean())
                com.huntersandgates.citylife.TrainingService.executed(caster,ability);
            return changed;
        }finally{if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
    }
    private static boolean constructBudget(LivingEntity actor,PowerCatalog.Ability ability){
        int requested=ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.EXTENSION||s.type()==PowerCatalog.Operator.PROJECTILE||s.type()==PowerCatalog.Operator.FORMATION||s.type()==PowerCatalog.Operator.BEAM||s.type()==PowerCatalog.Operator.BONE_FIELD||s.type()==PowerCatalog.Operator.FIELD)
                .mapToInt(s->s.type()==PowerCatalog.Operator.EXTENSION?com.huntersandgates.platform.extensions.FamilyModules.controllers(ability.family(),s):s.text("behavior","").equals("arsenal_recall")?0:
                        s.type()==PowerCatalog.Operator.BEAM||s.type()==PowerCatalog.Operator.BONE_FIELD||s.type()==PowerCatalog.Operator.FIELD
                        ||s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")?1:s.integer("count",1)).sum();
        return requested==0||PowerCombat.constructBudget(actor,requested);
    }
    /** A captured starter technique runs only inside its admitted COPY action, under that action's lease. */
    public static boolean replay(LivingEntity caster,PowerCatalog.Ability source){
        var parent=CURRENT.get();
        if(caster==null||source==null||parent==null||parent.actor!=caster
                ||!com.huntersandgates.citylife.TrainingService.permits(caster,source)
                ||!com.huntersandgates.tournament.TournamentSuppression.allowsAbility(caster,source)
                ||parent.definition.steps().stream().noneMatch(step->step.type()==PowerCatalog.Operator.COPY&&step.text("mode","").equals("replay"))
                ||PowerCatalog.get().abilities().get(source.id())!=source||!borrowAllowed(caster,source.id())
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
        if(caster==null||ability==null||PowerEvolution.playerOnly(ability))return false;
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
            case EXTENSION -> com.huntersandgates.platform.extensions.FamilyModules.execute(actor,abilityId,step);
            case PROJECTILE,FORMATION -> {
                if(step.type()==PowerCatalog.Operator.FORMATION&&Set.of("armament","arsenal_recall").contains(step.text("behavior","")))
                    yield com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity.activate(actor,abilityId,step);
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
            case BONE_FIELD -> com.huntersandgates.entity.PowerFormationEntity.spawn(actor,abilityId,step);
            case FIELD -> com.huntersandgates.families.fire.PowerFieldEntity.spawn(actor,abilityId,step);
            case FIELD_ACTION -> com.huntersandgates.families.fire.PowerFieldEntity.action(actor,abilityId,step);
            case BEAM -> {
                if(aim.lengthSqr()<.001)yield false;
                if(step.integer("node_count",0)>0)yield com.huntersandgates.entity.PowerFormationEntity.spawn(actor,abilityId,step);
                Vec3 side=new Vec3(-aim.z,0,aim.x).normalize().scale(.7);
                Vec3 origin=actor.getEyePosition().add(side).add(0,.35,0);
                if(PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin).distanceToSqr(origin)>.001)origin=actor.getEyePosition();
                int kind=family==PowerFamily.SANS||step.text("visual","").equals("gaster_blaster")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM;
                var construct=PowerConstructEntity.create(actor,family,abilityId,kind,origin,aim,damage(actor,step.number("damage",12)),0).configure(step);
                boolean spawned=!construct.isRemoved()&&level.addFreshEntity(construct);
                if(!spawned)construct.discard();
                yield spawned;
            }
            case TELEPORT -> {
                Vec3 departure=actor.position().add(0,1,0);boolean moved=PowerRuntime.teleport(actor,id,step);
                if(moved&&PowerFamily.SANS.equals(family)&&id.equals("shortcut")&&!(actor instanceof ServerPlayer&&step.number("range",6)==6))
                    com.huntersandgates.entity.PowerEffectEntity.spawnShortcut(actor,departure,actor.position().add(0,1,0),com.huntersandgates.appearance.AppearanceProfiles.snapshotForCast(actor));
                yield moved;
            }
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
