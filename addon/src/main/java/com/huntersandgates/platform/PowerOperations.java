package com.huntersandgates.platform;

import com.huntersandgates.entity.*;
import com.huntersandgates.families.sans.SansAdvancedTechniqueRules;
import com.huntersandgates.families.sans.SansReconstruction;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.*;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** Bounded control, movement, reactive and technique operations shared across families. */
public final class PowerOperations {
    private static final Map<LivingEntity,List<State>> STATES=new WeakHashMap<>();
    private static final Map<LivingEntity,Control> CONTROLS=new WeakHashMap<>();
    private static final Map<LivingEntity,Control> RETRIBUTIONS=new WeakHashMap<>();
    private static final Map<LivingEntity,Echo> ECHOES=new WeakHashMap<>();
    private record ChargedHit(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease,float healthBefore,float added,long tick){}
    // The native container identifies one damage sequence even when a callback
    // reuses its DamageSource for a nested hit. Aborted sequences expire this tick.
    private static final Map<net.neoforged.neoforge.common.damagesource.DamageContainer,ChargedHit> CHARGED_HITS=new IdentityHashMap<>();
    private static final StackWalker NATIVE_DAMAGE_CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final Set<String> EXTERNAL_MOTION_CONTROLS=Set.of("root","stasis","soul_lock","suppress","tether","pull","metal_pull","lift","blue_soul","soul_slam","gravity_reverse");
    private static final ResourceLocation BINDING_CONTROL=ResourceLocation.fromNamespaceAndPath("huntersgates","binding_control");
    private static final ResourceLocation DOMINION_CONTROL=ResourceLocation.fromNamespaceAndPath("huntersgates","sans_dominion_control");
    private record Echo(PowerCatalog.Ability ability,long until,PowerEngine.StepLease lease) {}
    private static final class Control {
        final LivingEntity owner;final String mode;final long until;final ServerLevel level;final Vec3 anchor;final boolean noAi;final PowerEngine.StepLease lease;
        final PowerEffectEntity marker;long lastPulse=-100;
        Control(LivingEntity owner,LivingEntity target,String mode,int ticks,PowerEngine.StepLease lease){
            this.owner=owner;this.mode=mode;this.level=(ServerLevel)owner.level();this.until=level.getGameTime()+ticks;this.anchor=target.position();
            this.noAi=target instanceof Mob mob&&mob.isNoAi();this.lease=lease;
            marker=Set.of("blue_soul","soul_slam","gravity_reverse","soul_lock","karma","soul_dominion").contains(mode)?PowerEffectEntity.soulState(owner,target,lease.abilityId(),mode,ticks):null;
        }
    }
    private static final class State {
        final String id;final PowerCatalog.Step spec;final long until;final ServerLevel level;final boolean noPhysics,noGravity;final PowerEngine.StepLease lease;
        Vec3 origin,destination;PowerEffectEntity effect;long lastTrigger=-100;int hits;double travelled;boolean used,leftPortal;
        PowerCatalog.Step impact;PowerEngine.StepLease impactLease;
        State(LivingEntity actor,String id,PowerCatalog.Step spec,PowerEngine.StepLease lease){this.id=id;this.spec=spec;this.lease=lease;level=(ServerLevel)actor.level();origin=actor.position();until=level.getGameTime()+spec.integer("duration_ticks",100);noPhysics=actor.noPhysics;noGravity=actor.isNoGravity();}
    }
    private PowerOperations() {}
    public static int activeCount(LivingEntity actor){return STATES.getOrDefault(actor,List.of()).size();}
    public static boolean phasing(LivingEntity actor){
        if(!actor.level().isClientSide)return has(actor,PowerCatalog.Operator.PHASE);
        return !actor.level().getEntitiesOfClass(PowerEffectEntity.class,actor.getBoundingBox().inflate(4),e->e.actor()==actor&&e.mode().equals("phase")).isEmpty();
    }
    public static boolean suppressed(LivingEntity actor){var c=CONTROLS.get(actor);return c!=null&&c.mode.equals("suppress")&&valid(actor,c);}
    /** Read-only arbitration query, never permission to move a target or bypass its source lease. */
    public static boolean externalMotionBlocked(LivingEntity target){
        if(target==null||!(target.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||target.isRemoved()||!target.isAlive())return true;
        // Source-owned remnants stay blocked until their owner repairs them. Natural NoAI alone is irrelevant.
        var data=target.getPersistentData();
        if(data.contains("huntersgates_controlled_no_ai")||data.contains("huntersgates_original_no_ai"))return true;
        var speed=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if(speed!=null&&speed.getModifier(BINDING_CONTROL)!=null)return true;
        var control=CONTROLS.get(target);
        if(control!=null&&EXTERNAL_MOTION_CONTROLS.contains(control.mode)&&valid(target,control))return true;
        // A lingering portal or return anchor does not own ordinary movement and grants no force immunity.
        return STATES.getOrDefault(target,List.of()).stream().anyMatch(state->
                (state.spec.type()==PowerCatalog.Operator.DASH||state.spec.type()==PowerCatalog.Operator.PHASE)
                        &&!expired(target,state));
    }
    /** Read-only movement ownership for native AI; intelligence cannot override an active control lease. */
    public static boolean movementControlled(LivingEntity actor){
        if(externalMotionBlocked(actor))return true;
        var control=CONTROLS.get(actor);
        return control!=null&&valid(actor,control)&&Set.of("root","stasis","tether","suppress","pull","metal_pull","lift","confuse","interrupt").contains(control.mode);
    }
    private static boolean add(LivingEntity actor,String id,PowerCatalog.Step spec){
        var lease=PowerEngine.lease(actor,id,spec);if(lease==null||STATES.size()>=256)return false;
        if(spec.type()==PowerCatalog.Operator.DASH&&dashDirection(actor,lease.abilityId()).isEmpty()
                ||spec.type()==PowerCatalog.Operator.PORTAL&&!mayAdvance(actor))return false;
        var states=STATES.computeIfAbsent(actor,k->new ArrayList<>());if(states.size()+PowerRuntime.activeCount(actor)>=4||states.stream().anyMatch(s->s.id.equals(id)))return false;
        var state=new State(actor,id,spec,lease);states.add(state);
        int style=spec.type()==PowerCatalog.Operator.PHASE?PowerEffectEntity.FORM:PowerEffectEntity.SIGIL;
        state.effect=PowerEffectEntity.spawn(actor,lease.abilityId(),style,actor.position(),actor.getEyePosition(),1,spec.integer("duration_ticks",100));if(state.effect!=null)state.effect.follow().mode(spec.type()==PowerCatalog.Operator.PHASE?"phase":spec.text("mode",""));
        return true;
    }
    public static boolean execute(LivingEntity actor,String id,PowerCatalog.Step spec){
        var lease=PowerEngine.lease(actor,id,spec);if(lease==null)return false;
        return switch(spec.type()){
            case CONTROL -> control(actor,spec,lease);
            case DASH -> add(actor,id,spec);
            case HEAL -> heal(actor,spec,lease);
            case REPAIR -> repair(actor,spec);
            case ANCHOR -> anchor(actor,id,spec);
            case PORTAL -> portal(actor,id,spec);
            case DECOY -> decoys(actor,spec,lease);
            case COPY -> copy(actor,spec,lease);
            case COUNTER,REVIVE -> add(actor,id,spec);
            case PHASE -> phase(actor,id,spec);
            default -> false;
        };
    }
    public static boolean reactive(LivingEntity actor,String id,PowerCatalog.Step spec){return spec!=null&&spec.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE&&add(actor,id,spec);}
    /** A composed area strike belongs to its admitted dash and resolves once at the actual destination. */
    public static boolean afterDash(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(spec.type()!=PowerCatalog.Operator.AREA_ATTACK)return false;var lease=PowerEngine.lease(actor,id,spec);if(lease==null)return false;
        var states=STATES.getOrDefault(actor,List.of());
        for(int i=states.size()-1;i>=0;i--){var state=states.get(i);
            if(state.spec.type()==PowerCatalog.Operator.DASH&&state.lease.abilityId().equals(lease.abilityId())&&!expired(actor,state)&&state.impact==null){state.impact=spec;state.impactLease=lease;return true;}
        }
        return false;
    }
    private static void finishDash(LivingEntity actor,State state){
        var impact=state.impact;var lease=state.impactLease;state.impact=null;state.impactLease=null;state.used=true;
        if(state.travelled>.01&&impact!=null&&lease!=null&&lease.valid(actor))PowerRuntime.deferredArea(actor,impact,actor.position(),lease);
    }
    public static boolean control(LivingEntity actor,PowerCatalog.Step spec){
        return control(actor,spec,PowerEngine.lease(actor,PowerCombat.abilityForStep(actor,spec),spec));
    }
    private static boolean control(LivingEntity actor,PowerCatalog.Step spec,PowerEngine.StepLease lease){
        if(lease==null||!lease.permits(actor,spec)||spec.type()!=PowerCatalog.Operator.CONTROL)return false;
        String mode=spec.text("mode","root");
        if(mode.equals("blink_strike")&&!mayAdvance(actor))return false;
        if(mode.equals("sense")){
            var targets=PowerTargets.hostiles(actor,spec.number("radius",16),8);
            targets.forEach(t->{boolean changed=PowerRuntime.applyStatus(actor,t,new MobEffectInstance(MobEffects.GLOWING,spec.integer("duration_ticks",100)),lease);com.huntersandgates.progression.PowerMasteryEvents.control(actor,t,lease,changed);});
            show(actor,PowerEffectEntity.SIGIL,actor.position(),actor.getEyePosition(),(float)spec.number("radius",3),30);
            return !targets.isEmpty();
        }
        LivingEntity target=PowerTargets.aimed(actor,spec.number("range",14));if(target==null)return false;
        if(mode.equals("metal_pull")&&!metal(target))return false;
        show(actor,PowerEffectEntity.TETHER,actor.getEyePosition(),target.getEyePosition(),.1f,20);
        if(mode.equals("blink_strike")){
            Vec3 behind=target.position().subtract(PowerTargets.aim(actor).multiply(1,0,1).normalize().scale(1.5));
            if(!PowerTargets.safeTeleport(actor,behind,lease))return false;
            return PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",7)),spec,lease);
        }
        if(mode.equals("throw")){target.setDeltaMovement(PowerTargets.aim(actor).scale(spec.number("strength",1)).add(0,.25,0));target.hurtMarked=true;}
        if(mode.equals("mana_drain"))transferMana(actor,target,spec.number("drain",20));
        if(mode.equals("drain"))PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",3)),spec,lease);
        else if(spec.number("damage",0)>0)PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",0)),spec,lease);
        PowerTargets.effects(actor,target,spec,lease);
        if(Set.of("root","stasis","suppress","pull","metal_pull","lift","tether","confuse","interrupt","mark","blue_soul","soul_slam","gravity_reverse","soul_lock","karma").contains(mode)){
            applyControl(actor,target,mode,spec.integer("duration_ticks",80),lease);
            if(mode.equals("soul_slam"))target.setDeltaMovement(target.getDeltaMovement().multiply(.4,0,.4).add(0,-1.1,0));
            if(mode.equals("gravity_reverse"))target.setDeltaMovement(target.getDeltaMovement().multiply(.5,0,.5).add(0,.3,0));
        }
        if(mode.equals("mark"))PowerRuntime.applyStatus(actor,target,new MobEffectInstance(MobEffects.GLOWING,spec.integer("duration_ticks",100)),lease);
        return true;
    }
    public static void applyControl(LivingEntity owner,LivingEntity target,String mode,int ticks){
        if(owner instanceof net.solocraft.entity.HunterEntity){
            for(var ability:PowerCatalog.get().abilities().values())for(var step:ability.steps()){
                if((step.type()==PowerCatalog.Operator.CONTROL||step.type()==PowerCatalog.Operator.DOMAIN||step.type()==PowerCatalog.Operator.AREA_ATTACK)
                        &&step.text("mode","").equals(mode)&&ticks<=step.integer("duration_ticks",100)){
                    var lease=PowerEngine.lease(owner,ability.id(),step);
                    if(lease!=null){applyControl(owner,target,mode,ticks,lease);return;}
                }
            }
            return;
        }
        var spec=new PowerCatalog.Step(PowerCatalog.Operator.CONTROL,Map.of("mode",new com.google.gson.JsonPrimitive(mode),"duration_ticks",new com.google.gson.JsonPrimitive(Math.max(1,Math.min(200,ticks)))));
        applyControl(owner,target,mode,ticks,PowerEngine.lease(owner,null,spec));
    }
    public static void applyControl(LivingEntity owner,LivingEntity target,String mode,int ticks,PowerEngine.StepLease lease){
        if(lease==null||!lease.valid(owner)||ticks<=0||CONTROLS.size()+RETRIBUTIONS.size()>=256||!NativeHunterAccess.isValidTarget(owner,target))return;
        ticks=com.huntersandgates.families.sans.SansNativePassives.incomingControl(target,mode,ticks);
        var spec=lease.step();
        boolean supported=(spec.type()==PowerCatalog.Operator.CONTROL||spec.type()==PowerCatalog.Operator.DOMAIN||spec.type()==PowerCatalog.Operator.AREA_ATTACK
                ||spec.type()==PowerCatalog.Operator.BONE_FIELD&&Set.of("prison","wall").contains(spec.text("bone_pattern","")))&&spec.text("mode","").equals(mode)
                ||spec.type()==PowerCatalog.Operator.COPY&&spec.text("mode","").equals("steal")&&mode.equals("suppress")
                ||spec.type()==PowerCatalog.Operator.DOMAIN&&spec.text("mode","").equals("judgment")&&mode.equals("blue_soul")
                ||spec.type()==PowerCatalog.Operator.FORMATION&&spec.text("behavior","").equals("armament")
                    &&spec.text("mode","").equals("pinning")&&mode.equals("root")
                ||com.huntersandgates.platform.extensions.FamilyModules.permitsControl(lease,mode);
        double range=spec.type()==PowerCatalog.Operator.DOMAIN||spec.type()==PowerCatalog.Operator.AREA_ATTACK?spec.number("radius",5):spec.number("range",16);
        if(!supported||ticks>spec.integer("duration_ticks",100)||owner.distanceToSqr(target)>range*range||!PowerCombat.hasLoadedLineOfSight(owner,target))return;
        var storage=mode.equals("karma")?RETRIBUTIONS:CONTROLS;
        var previous=storage.get(target);
        if(mode.equals("soul_dominion")){
            if(!SansAdvancedTechniqueRules.DOMINION.equals(lease.abilityId())||spec.type()!=PowerCatalog.Operator.DOMAIN
                    ||!PowerRuntime.ownsPaidDominion(owner,lease)
                    ||SansAdvancedTechniqueRules.slow(dominionResistance(target))<=0
                    ||previous!=null&&valid(target,previous)&&previous.lease!=lease)return;
        }
        if(previous!=null)restore(target,previous);
        var control=new Control(owner,target,mode,Math.min(200,ticks),lease);
        storage.put(target,control);
        com.huntersandgates.platform.extensions.NewControlAdmission.observe(target,control,mode,Math.min(200,ticks));
        com.huntersandgates.progression.PowerMasteryEvents.control(owner,target,lease,previous==null||!valid(target,previous)||!previous.mode.equals(mode));
        if(previous==null||!valid(target,previous)||!previous.mode.equals(mode))com.huntersandgates.families.sans.SansSoulRefinements.outcome(owner,target,lease);
        if(target instanceof Mob mob&&Set.of("stasis","confuse","interrupt").contains(mode)){
            mob.getPersistentData().putBoolean("huntersgates_controlled_no_ai",true);mob.getPersistentData().putBoolean("huntersgates_original_no_ai",control.noAi);mob.setNoAi(true);mob.setTarget(null);
        }
        if(Set.of("root","stasis","tether","soul_lock").contains(mode)&&target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)!=null){
            var speed=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);var key=ResourceLocation.fromNamespaceAndPath("huntersgates","binding_control");speed.removeModifier(key);speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(key,-1,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if(mode.equals("soul_dominion")){
            var speed=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if(speed!=null){
                speed.removeModifier(DOMINION_CONTROL);
                speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(DOMINION_CONTROL,
                        -SansAdvancedTechniqueRules.slow(dominionResistance(target)),net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }
    private static double dominionResistance(LivingEntity target){
        var attribute=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        return attribute==null?0:attribute.getValue();
    }
    private static boolean metal(LivingEntity target){
        for(ItemStack stack:target.getAllSlots()){
            var key=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if(!stack.isEmpty()&&(key.contains("iron")||key.contains("gold")||key.contains("netherite")||key.contains("chainmail")||stack.is(net.minecraft.tags.ItemTags.create(ResourceLocation.fromNamespaceAndPath("huntersgates","magnetic_equipment")))))return true;
        }
        return target.getType()==EntityType.IRON_GOLEM;
    }
    private static boolean heal(LivingEntity actor,PowerCatalog.Step spec,PowerEngine.StepLease lease){
        if(SansAdvancedTechniqueRules.RECONSTRUCTION.equals(lease.abilityId()))return SansReconstruction.request(actor,lease);
        // This player-only heal is a paid percentage of real max health, not a
        // fixed eight-point legacy heal. Only the canonical committed cast may heal.
        if("sans_soul_restoration".equals(lease.abilityId())){
            if(!(actor instanceof ServerPlayer)||!lease.valid(actor)||!actor.isAlive()
                    ||com.huntersandgates.families.sans.SansTechniqueRules.restoration(actor.getHealth(),actor.getMaxHealth())<=0)return false;
            return com.huntersandgates.power.NativeCastCommits.afterCommit(actor,lease,receipt->{
                if(receipt.paymentKind()!=com.huntersandgates.power.NativeCastCommits.PaymentKind.PLAYER_MANA
                        ||receipt.paidAmount()<=0||!lease.valid(actor)||!actor.isAlive())return;
                float before=actor.getHealth();
                float amount=com.huntersandgates.families.sans.SansTechniqueRules.restoration(before,actor.getMaxHealth());
                if(amount<=0)return;
                actor.heal(amount);
                com.huntersandgates.progression.PowerMasteryEvents.healed(actor,actor,lease,actor.getHealth()-before);
                show(actor,lease.abilityId(),PowerEffectEntity.BURST,actor.position().add(0,1,0),actor.getEyePosition(),2,25);
            });
        }
        boolean changed=false;for(var ally:PowerTargets.allies(actor,spec.number("radius",0))){
            if(!lease.valid(actor))break;
            float before=ally.getHealth();ally.heal((float)Math.min(8,spec.number("heal",4)));changed|=ally.getHealth()>before;
            com.huntersandgates.progression.PowerMasteryEvents.healed(actor,ally,lease,ally.getHealth()-before);
            if(spec.integer("cleanse",0)>0)changed|=PowerTargets.cleanse(ally);
        }
        show(actor,PowerEffectEntity.BURST,actor.position().add(0,1,0),actor.getEyePosition(),2,25);return changed;
    }
    private static boolean repair(LivingEntity actor,PowerCatalog.Step spec){
        boolean changed=false;int restored=0;for(ItemStack stack:actor.getAllSlots())if(stack.isDamageableItem()&&stack.getDamageValue()>0){int before=stack.getDamageValue();stack.setDamageValue(Math.max(0,stack.getDamageValue()-Math.min(160,spec.integer("amount",80))));restored+=before-stack.getDamageValue();changed=true;}
        com.huntersandgates.progression.PowerMasteryEvents.repaired(actor,PowerEngine.currentAbility(actor),restored);
        show(actor,PowerEffectEntity.SIGIL,actor.position(),actor.getEyePosition(),1.5f,25);return changed;
    }
    private static boolean anchor(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(com.huntersandgates.monarch.MonarchTechniques.VOID_ROUTE.equals(PowerEngine.authorizationId(actor,id,spec)))
            return com.huntersandgates.monarch.VoidRoutes.activate(actor,PowerEngine.lease(actor,id,spec));
        var states=STATES.getOrDefault(actor,List.of());var existing=states.stream().filter(s->s.id.equals(id)).findFirst().orElse(null);
        if(existing!=null){if(expired(actor,existing)||existing.level!=actor.level()||!PowerTargets.safeTeleport(actor,existing.origin,existing.lease))return false;existing.used=true;return true;}
        return add(actor,id,spec);
    }
    private static boolean portal(LivingEntity actor,String id,PowerCatalog.Step spec){
        Vec3 before=actor.position();if(!add(actor,id,spec))return false;
        State state=STATES.get(actor).getLast();
        if(!PowerRuntime.teleport(actor,state.lease)){STATES.get(actor).remove(state);cleanup(actor,state);return false;}
        Vec3 destination=actor.position();state.origin=destination;state.destination=before;
        show(actor,PowerEffectEntity.PORTAL,destination,destination.add(0,2,0),1.2f,spec.integer("duration_ticks",140));
        show(actor,PowerEffectEntity.PORTAL,before,before.add(0,2,0),1.2f,spec.integer("duration_ticks",140));
        return true;
    }
    private static boolean phase(LivingEntity actor,String id,PowerCatalog.Step spec){
        // Players keep their game mode and native abilities. Server/client use
        // the same transient phase visual entity, and expiry returns to safe air.
        if(!PowerTargets.standable(actor,actor.position())||!add(actor,id,spec))return false;actor.noPhysics=true;actor.setNoGravity(true);actor.fallDistance=0;return true;
    }
    private static boolean decoys(LivingEntity actor,PowerCatalog.Step spec,PowerEngine.StepLease lease){
        int count=Math.min(3,spec.integer("count",2));boolean created=false;
        if(!PowerCombat.constructBudget(actor,count))return false;
        if(actor.level().getEntitiesOfClass(PowerDecoyEntity.class,actor.getBoundingBox().inflate(96),e->e.ownerId().equals(actor.getUUID())).size()+count>6)return false;
        for(int i=0;i<count;i++){
            Vec3 offset=new Vec3(Math.cos(i*Math.PI*2/count)*2,0,Math.sin(i*Math.PI*2/count)*2);
            Vec3 pos=actor.position().add(offset);
            if(!PowerCombat.isLoadedAndUnobstructed((ServerLevel)actor.level(),actor,actor.getBoundingBox().move(offset)))continue;
            PowerDecoyEntity decoy=PowerDecoyEntity.create(actor,pos,spec.integer("duration_ticks",100),lease);
            if(!decoy.isRemoved()&&actor.level().addFreshEntity(decoy)&&!decoy.isRemoved()&&lease.valid(actor)){
                created=true;for(var target:PowerTargets.hostiles(actor,12,4))if(target instanceof Mob mob){
                    if(decoy.isRemoved()||!lease.valid(actor))break;
                    mob.setTarget(decoy);
                    if(decoy.isRemoved()||!lease.valid(actor))break;
                    com.huntersandgates.progression.PowerMasteryEvents.control(actor,target,lease,mob.getTarget()==decoy);
                }
            }else decoy.discard();
        }
        return created;
    }
    private static boolean copy(LivingEntity actor,PowerCatalog.Step spec,PowerEngine.StepLease lease){
        String mode=spec.text("mode","copy");
        if(mode.equals("replay")){
            var echo=ECHOES.get(actor);if(echo==null||!echo.lease.valid(actor)||actor.level().getGameTime()>=echo.until)return false;
            ECHOES.remove(actor);return PowerEngine.replay(actor,echo.ability);
        }
        LivingEntity target=PowerTargets.aimed(actor,spec.number("range",16));if(target==null)return false;
        Optional<PowerFamily> family=target instanceof ServerPlayer p?PowerProfiles.family(p):target instanceof net.solocraft.entity.HunterEntity h?NpcPowerProfiles.family(h):Optional.empty();
        if(family.isEmpty())return false;
        var ability=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(family.get().id())&&PowerEngine.borrowAllowed(actor,a.id())).findFirst().orElse(null);
        if(ability==null)return false;
        ECHOES.put(actor,new Echo(ability,actor.level().getGameTime()+spec.integer("duration_ticks",200),lease));
        com.huntersandgates.progression.PowerMasteryEvents.control(actor,target,lease,true);
        if(mode.equals("steal"))applyControl(actor,target,"suppress",Math.min(100,spec.integer("duration_ticks",100)),lease);
        show(actor,PowerEffectEntity.TETHER,actor.getEyePosition(),target.getEyePosition(),.15f,30);return true;
    }
    public static boolean hasCapturedTechnique(LivingEntity actor){var echo=ECHOES.get(actor);return echo!=null&&actor.level().getGameTime()<echo.until&&echo.lease.valid(actor)&&PowerEngine.borrowAllowed(actor,echo.ability.id(),echo.lease.abilityId());}
    private static void transferMana(LivingEntity actor,LivingEntity target,double amount){
        if(!(actor instanceof ServerPlayer)||!(target instanceof ServerPlayer))return;
        var a=actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);var b=target.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(a==null||b==null||a.isEmpty()||b.isEmpty())return;
        double moved=Math.min(Math.min(amount,b.get().MP),Math.max(0,HunterMana.maximum(actor)-a.get().MP));
        if(moved<=0)return;b.get().MP-=moved;a.get().MP+=moved;
        com.huntersandgates.tournament.TournamentSuppression.clampMana(actor);
        a.get().syncPlayerVariables(actor);b.get().syncPlayerVariables(target);
    }
    public static void restoreMana(LivingEntity actor,double amount){
        if(!(actor instanceof ServerPlayer))return;
        var a=actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);if(a==null||a.isEmpty())return;
        a.get().MP=Math.min(HunterMana.maximum(actor),a.get().MP+Math.max(0,Math.min(8,amount)));
        com.huntersandgates.tournament.TournamentSuppression.clampMana(actor);
        a.get().syncPlayerVariables(actor);
    }
    public static void show(LivingEntity actor,int style,Vec3 from,Vec3 to,float radius,int ticks){PowerEffectEntity.spawn(actor,style,from,to,radius,ticks);}
    private static void show(LivingEntity actor,String abilityId,int style,Vec3 from,Vec3 to,float radius,int ticks){PowerEffectEntity.spawn(actor,abilityId,style,from,to,radius,ticks);}
    @SubscribeEvent(priority=EventPriority.HIGH) public static void incoming(LivingIncomingDamageEvent event){
        if(!(event.getEntity().level() instanceof ServerLevel)||event.isCanceled()||!Float.isFinite(event.getAmount())||event.getAmount()<=0)return;
        LivingEntity actor=event.getEntity();
        if(event.getSource().getEntity() instanceof LivingEntity attacker&&has(actor,PowerCatalog.Operator.PHASE)||event.getSource().getEntity() instanceof LivingEntity source&&has(source,PowerCatalog.Operator.PHASE)){event.setAmount(0);return;}
        for(State state:STATES.getOrDefault(actor,List.of())){
            if(expired(actor,state)||state.spec.type()!=PowerCatalog.Operator.AUTOMATIC_DEFENSE)continue;
            String mode=state.spec.text("mode","chance");
            if(Set.of("sans_dodge","emergency_shortcut").contains(mode)){
                if(!(event.getSource().getEntity() instanceof LivingEntity attacker)||!NativeHunterAccess.isValidTarget(actor,attacker)
                        ||actor instanceof ServerPlayer player&&com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(player)
                        ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||actor.isPassenger()
                        ||actor.level().getGameTime()-state.lastTrigger<20||state.hits>=state.spec.integer("count",1))continue;
                if(mode.equals("emergency_shortcut")&&event.getAmount()<actor.getHealth()+actor.getAbsorptionAmount()
                        &&actor.getHealth()>actor.getMaxHealth()*.25)continue;
                Vec3 before=actor.position();double range=state.spec.number("range",mode.equals("sans_dodge")?1.5:6);
                Vec3 away=attacker.position().subtract(before).multiply(1,0,1).normalize();if(away.lengthSqr()<.5)away=new Vec3(0,0,1);
                Vec3 side=new Vec3(-away.z,0,away.x);boolean moved=false;
                for(Vec3 direction:List.of(side,side.scale(-1),away.scale(-1),side.subtract(away).normalize(),side.scale(-1).subtract(away).normalize())){
                    if(PowerTargets.safeTeleport(actor,before.add(direction.scale(range)),state.lease)){moved=true;break;}
                }
                if(!moved)continue;
                state.hits++;state.lastTrigger=actor.level().getGameTime();if(state.hits>=state.spec.integer("count",1))state.used=true;
                float blocked=(float)Math.min(event.getAmount(),state.spec.number("capacity",12));event.setAmount(event.getAmount()-blocked);
                com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,state.lease,com.huntersandgates.progression.MasteryEvidence.Kind.DODGE,blocked);
                PowerEffectEntity.spawnShortcut(actor,state.lease.abilityId(),before.add(0,1,0),actor.position().add(0,1,0),com.huntersandgates.appearance.AppearanceProfiles.snapshotForCast(actor));
                break;
            }
            if(mode.equals("infinity")&&event.getSource().getDirectEntity() instanceof Projectile){if(event.getSource().getEntity() instanceof LivingEntity attacker)com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,state.lease,com.huntersandgates.progression.MasteryEvidence.Kind.INTERCEPT,event.getAmount());event.setAmount(0);break;}
            if(Set.of("chance","dodge").contains(mode)&&actor.level().getGameTime()-state.lastTrigger>=8&&actor.getRandom().nextFloat()<state.spec.number("chance",.5)){
                if(mode.equals("dodge")){
                    Vec3 side=PowerTargets.aim(actor).cross(new Vec3(0,1,0)).normalize().scale(1.5);
                    if(!PowerTargets.safeTeleport(actor,actor.position().add(side),state.lease)&&!PowerTargets.safeTeleport(actor,actor.position().subtract(side),state.lease))continue;
                }
                float before=event.getAmount();event.setAmount(Math.max(0,event.getAmount()-(float)state.spec.number("capacity",8)));state.lastTrigger=actor.level().getGameTime();
                if(event.getSource().getEntity() instanceof LivingEntity attacker)com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,state.lease,mode.equals("dodge")?com.huntersandgates.progression.MasteryEvidence.Kind.DODGE:com.huntersandgates.progression.MasteryEvidence.Kind.GUARD,before-event.getAmount());
                show(actor,state.lease.abilityId(),PowerEffectEntity.BURST,actor.getEyePosition(),actor.getEyePosition(),1.5f,12);break;
            }
        }
        // A charged melee technique augments one real, native-valid melee hit.
        if(event.getSource().getEntity() instanceof LivingEntity attacker&&event.getSource().getDirectEntity()==attacker&&NativeHunterAccess.isValidTarget(attacker,actor)
                &&(event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)||event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK))){
            for(State state:STATES.getOrDefault(attacker,List.of()))if(state.spec.type()==PowerCatalog.Operator.COUNTER&&!expired(attacker,state)&&!state.used){
                float before=event.getAmount(),after=Math.max(before,Math.min(1024,before+PowerEngine.damage(attacker,state.spec.number("damage",8))));
                if(after<=before)continue;
                event.setAmount(after);state.used=true;
                if(CHARGED_HITS.size()<512)CHARGED_HITS.put(event.getContainer(),new ChargedHit(attacker,actor,state.lease,actor.getHealth(),after-before,actor.level().getGameTime()));
                show(attacker,state.lease.abilityId(),PowerEffectEntity.SLASH,actor.position().add(0,1,0),actor.getEyePosition(),1.5f,18);break;
            }
        }
    }
    /** Native post-health adapter only. A consumed charge is not yet an outcome. */
    public static void confirmChargedHit(LivingEntity target,net.neoforged.neoforge.common.damagesource.DamageContainer damage){
        if(NATIVE_DAMAGE_CALLER.getCallerClass()!=net.neoforged.neoforge.common.CommonHooks.class)return;
        var hit=CHARGED_HITS.remove(damage);
        if(hit==null||hit.target()!=target||!(target.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||level.getGameTime()!=hit.tick()||!hit.lease().valid(hit.actor())
                ||damage.getSource().getEntity()!=hit.actor()||damage.getSource().getDirectEntity()!=hit.actor())return;
        double actual=Math.min(hit.added(),Math.min(damage.getNewDamage(),Math.max(0,hit.healthBefore()-target.getHealth())));
        if(Double.isFinite(actual)&&actual>0)com.huntersandgates.progression.PowerMasteryEvents.damage(hit.actor(),target,hit.lease().step(),hit.lease(),actual,true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent event){
        LivingEntity actor=event.getEntity();if(!(actor.level() instanceof ServerLevel))return;
        // Health is already zero here; the live-actor expiry predicate would
        // reject every resurrection. Validate the lease without isAlive().
        for(State state:STATES.getOrDefault(actor,List.of()))if(state.spec.type()==PowerCatalog.Operator.REVIVE&&!state.used&&state.level==actor.level()&&actor.level().getGameTime()<state.until&&state.lease.validAtDeath(actor)){
            state.used=true;event.setCanceled(true);actor.setHealth(Math.min(actor.getMaxHealth(),(float)state.spec.number("heal",8)));actor.invulnerableTime=20;PowerTargets.cleanse(actor);
            show(actor,state.lease.abilityId(),PowerEffectEntity.FORM,actor.position(),actor.getEyePosition(),2,35);return;
        }
    }
    public static boolean has(LivingEntity actor,PowerCatalog.Operator type){return STATES.getOrDefault(actor,List.of()).stream().anyMatch(s->s.spec.type()==type&&!expired(actor,s));}
    private static boolean expired(LivingEntity actor,State state){return state.used||state.level!=actor.level()||actor.level().getGameTime()>=state.until||!state.lease.valid(actor);}
    @SubscribeEvent public static void beforeTick(EntityTickEvent.Pre event){
        if(event.getEntity().level().isClientSide)return;
        if(event.getEntity() instanceof LivingEntity living){var c=CONTROLS.get(living);if(c!=null&&c.mode.equals("stasis")&&valid(living,c)&&living instanceof Mob)event.setCanceled(true);}
        if(event.getEntity() instanceof Projectile projectile&&projectile.level().getGameTime()%4!=0){
            for(var entry:STATES.entrySet())if(entry.getKey().level()==projectile.level()&&entry.getKey().distanceToSqr(projectile)<36&&entry.getValue().stream().anyMatch(s->!expired(entry.getKey(),s)&&s.spec.text("mode","").equals("infinity"))){
                if(projectile.getOwner()!=entry.getKey()&&(!(projectile.getOwner() instanceof LivingEntity owner)||NativeHunterAccess.isValidTarget(entry.getKey(),owner)))event.setCanceled(true);break;
            }
        }
    }
    private static boolean valid(LivingEntity target,Control control){
        return target.level()==control.level&&target.isAlive()&&control.lease.valid(control.owner)&&NativeHunterAccess.isValidTarget(control.owner,target)&&control.level.getGameTime()<control.until
                &&(!control.mode.equals("soul_dominion")||PowerRuntime.ownsPaidDominion(control.owner,control.lease)
                    &&SansAdvancedTechniqueRules.slow(dominionResistance(target))>0
                    &&PowerCombat.hasLoadedLineOfSight(control.owner,target))
                &&(control.lease.step().type()!=PowerCatalog.Operator.DOMAIN||target.distanceToSqr(control.owner)<=Math.pow(control.lease.step().number("radius",5),2));
    }
    public static boolean controlled(LivingEntity target,String mode){var c=(mode.equals("karma")?RETRIBUTIONS:CONTROLS).get(target);return c!=null&&c.mode.equals(mode)&&valid(target,c);}
    public static boolean controlledBy(LivingEntity owner,LivingEntity target,String mode,PowerEngine.StepLease lease){
        var c=(mode.equals("karma")?RETRIBUTIONS:CONTROLS).get(target);return c!=null&&c.owner==owner&&c.lease==lease&&c.mode.equals(mode)&&valid(target,c);
    }
    public static boolean cleanseRetribution(LivingEntity target){var c=RETRIBUTIONS.remove(target);if(c==null)return false;restore(target,c);return true;}
    private static void restore(LivingEntity target,Control control){
        com.huntersandgates.platform.extensions.NewControlAdmission.ended(target,control);
        if(control.marker!=null)control.marker.discard();
        if(control.mode.equals("karma"))return;
        if(target instanceof Mob mob&&Set.of("stasis","confuse","interrupt").contains(control.mode)){mob.setNoAi(control.noAi);mob.getPersistentData().remove("huntersgates_controlled_no_ai");mob.getPersistentData().remove("huntersgates_original_no_ai");}
        var speed=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if(speed!=null)speed.removeModifier(control.mode.equals("soul_dominion")?DOMINION_CONTROL:BINDING_CONTROL);
    }
    @SubscribeEvent public static void joined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide&&event.loadedFromDisk()&&event.getEntity() instanceof Mob mob&&mob.getPersistentData().getBoolean("huntersgates_controlled_no_ai")){
            mob.setNoAi(mob.getPersistentData().getBoolean("huntersgates_original_no_ai"));mob.getPersistentData().remove("huntersgates_controlled_no_ai");mob.getPersistentData().remove("huntersgates_original_no_ai");
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var entry:List.copyOf(CONTROLS.entrySet())){
            var target=entry.getKey();var c=entry.getValue();if(CONTROLS.get(target)!=c)continue;
            if(!valid(target,c)){restore(target,c);CONTROLS.remove(target,c);continue;}
            if(Set.of("root","stasis","tether","suppress","soul_lock").contains(c.mode)){target.setDeltaMovement(target.getDeltaMovement().multiply(0,1,0));target.hurtMarked=true;}
            if(Set.of("pull","metal_pull").contains(c.mode)){target.setDeltaMovement(c.owner.position().subtract(target.position()).normalize().scale(.2));target.hurtMarked=true;}
            if(c.mode.equals("lift")){target.setDeltaMovement(0,target.getY()<c.anchor.y+1.8?.1:0,0);target.fallDistance=0;target.hurtMarked=true;}
            if(c.mode.equals("blue_soul")||c.mode.equals("soul_slam")){
                Vec3 motion=target.getDeltaMovement();target.setDeltaMovement(motion.x*.98,Math.max(-1.1,Math.min(.25,motion.y)-.12),motion.z*.98);target.hurtMarked=true;
            }
            if(c.mode.equals("soul_dominion")){
                Vec3 motion=target.getDeltaMovement();
                if(motion.y>0){
                    target.setDeltaMovement(motion.x,SansAdvancedTechniqueRules.vertical(motion.y,dominionResistance(target)),motion.z);
                    target.hurtMarked=true;
                }
            }
            if(c.mode.equals("gravity_reverse")){
                double rise=target.getY()-c.anchor.y;
                double lift=Math.max(0,Math.min(.24,3-rise));
                if(lift>0&&PowerCombat.isLoadedAndUnobstructed(c.level,target,target.getBoundingBox().move(0,lift,0)))target.setDeltaMovement(target.getDeltaMovement().multiply(.98,0,.98).add(0,lift,0));
                else target.setDeltaMovement(target.getDeltaMovement().multiply(.98,0,.98));
                target.fallDistance=0;target.hurtMarked=true;
            }
        }
        for(var entry:List.copyOf(RETRIBUTIONS.entrySet())){
            var target=entry.getKey();var c=entry.getValue();if(RETRIBUTIONS.get(target)!=c)continue;
            if(!valid(target,c)){restore(target,c);RETRIBUTIONS.remove(target,c);continue;}
            if(c.level.getGameTime()-c.lastPulse>=20){
                c.lastPulse=c.level.getGameTime();float damage=Math.min(2,Math.max(0,target.getHealth()-1));
                if(damage>0)PowerTargets.hit(c.owner,target,damage,c.lease.step(),c.lease);
            }
        }
        for(var entry:List.copyOf(STATES.entrySet())){
            var actor=entry.getKey();var states=entry.getValue();
            for(var state:List.copyOf(states)){
                if(STATES.get(actor)!=states)break;
                if(tickState(actor,state))states.remove(state);
            }
            if(states.isEmpty())STATES.remove(actor,states);
        }
        ECHOES.entrySet().removeIf(e->!e.getValue().lease.valid(e.getKey())||e.getKey().level().getGameTime()>=e.getValue().until);
        CHARGED_HITS.clear();
    }
    private static boolean tickState(LivingEntity actor,State state){
                if(expired(actor,state)){
                    if(state.spec.type()==PowerCatalog.Operator.DASH&&!state.used&&state.level==actor.level()&&actor.level().getGameTime()>=state.until&&state.lease.valid(actor))finishDash(actor,state);
                    cleanup(actor,state);return true;
                }
                if(state.spec.type()==PowerCatalog.Operator.DASH){
                    var direction=dashDirection(actor,state.lease.abilityId());
                    if(direction.isEmpty()){cleanup(actor,state);return true;}
                    double remaining=Math.max(0,Math.min(64,state.spec.number("range",7))-state.travelled);
                    if(remaining<.01){finishDash(actor,state);return false;}
                    Vec3 delta=direction.get().scale(Math.min(remaining,Math.min(1.5,state.spec.number("speed",1.2))));
                    if(PowerCombat.isLoadedAndUnobstructed(state.level,actor,actor.getBoundingBox().move(delta))){
                        if(actor instanceof ServerPlayer player)player.connection.teleport(actor.getX()+delta.x,actor.getY(),actor.getZ()+delta.z,actor.getYRot(),actor.getXRot());else actor.move(MoverType.SELF,delta);
                        actor.fallDistance=0;
                        state.travelled+=delta.length();
                        if(state.travelled>=2)com.huntersandgates.progression.PowerMasteryEvents.teleported(actor,state.origin,actor.position(),state.lease);
                        if(state.spec.number("damage",0)>0)for(var target:PowerTargets.hostiles(actor,2,2))if(state.hits++==0)PowerTargets.hit(actor,target,PowerEngine.damage(actor,state.spec.number("damage",5)),state.spec,state.lease);
                    }else finishDash(actor,state);
                    if(actor.tickCount%2==0)show(actor,state.lease.abilityId(),PowerEffectEntity.BURST,actor.position().add(0,1,0),actor.getEyePosition(),.7f,12);
                }
                if(state.spec.type()==PowerCatalog.Operator.PHASE){
                    actor.noPhysics=true;actor.setNoGravity(true);actor.fallDistance=0;
                    if(PowerTargets.standable(actor,actor.position()))state.destination=actor.position();
                }
                if(state.spec.type()==PowerCatalog.Operator.PORTAL&&actor.distanceToSqr(state.origin)>2)state.leftPortal=true;
                if(state.spec.type()==PowerCatalog.Operator.PORTAL&&state.destination!=null&&state.leftPortal&&actor.distanceToSqr(state.origin)<.5){
                    if(PowerTargets.safeTeleport(actor,state.destination,state.lease))state.used=true;
                }
                if(state.spec.text("mode","").equals("reflect_projectiles")&&actor.tickCount%2==0){
                    for(var projectile:state.level.getEntitiesOfClass(Projectile.class,actor.getBoundingBox().inflate(3)).stream().limit(8).toList()){
                        if(projectile.getOwner()==actor||projectile.getOwner() instanceof LivingEntity owner&&!NativeHunterAccess.isValidTarget(actor,owner))continue;
                        Vec3 velocity=projectile.getDeltaMovement();if(velocity.dot(actor.getEyePosition().subtract(projectile.position()))<=0)continue;
                        var originalOwner=projectile.getOwner();projectile.setOwner(actor);projectile.setDeltaMovement(velocity.scale(-1));projectile.hurtMarked=true;
                        if(originalOwner instanceof LivingEntity attacker)com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,state.lease,com.huntersandgates.progression.MasteryEvidence.Kind.INTERCEPT,1);
                        show(actor,state.lease.abilityId(),PowerEffectEntity.SLASH,projectile.position(),projectile.position().add(velocity.scale(-1)),1,12);
                    }
                }
                return false;
    }
    private static Optional<Vec3> dashDirection(LivingEntity actor,String ability){
        if(actor instanceof net.solocraft.entity.HunterEntity hunter&&"wind_2".equals(ability)
                &&com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)
                &&com.huntersandgates.classes.HunterClassAccess.role(hunter).filter(r->r==com.huntersandgates.classes.HunterRole.RANGER).isPresent())
            return com.huntersandgates.society.SocietyPowerAccess.classDashMotion(hunter,ability);
        return mayAdvance(actor)?Optional.of(PowerTargets.aim(actor).multiply(1,0,1).normalize()):Optional.empty();
    }
    private static boolean mayAdvance(LivingEntity actor){
        return !(actor instanceof net.solocraft.entity.HunterEntity hunter)||!com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)
                ||com.huntersandgates.society.SocietyPowerAccess.mayAdvance(hunter);
    }
    public static void refreshClassSkills(ServerPlayer actor){
        if(actor==null||!actor.server.isSameThread())return;
        var states=STATES.get(actor);
        if(states!=null){
            for(var state:List.copyOf(states))if(expired(actor,state)){states.remove(state);cleanup(actor,state);}
            if(states.isEmpty())STATES.remove(actor,states);
        }
        CONTROLS.entrySet().removeIf(entry->{var control=entry.getValue();if(control.owner==actor&&!valid(entry.getKey(),control)){restore(entry.getKey(),control);return true;}return false;});
        RETRIBUTIONS.entrySet().removeIf(entry->{var control=entry.getValue();if(control.owner==actor&&!valid(entry.getKey(),control)){restore(entry.getKey(),control);return true;}return false;});
        var echo=ECHOES.get(actor);if(echo!=null&&!echo.lease.valid(actor))ECHOES.remove(actor,echo);
        CHARGED_HITS.entrySet().removeIf(entry->entry.getValue().actor()==actor&&!entry.getValue().lease().valid(actor));
    }
    public static void refreshNpcPolicy(net.minecraft.server.MinecraftServer server){
        for(var entry:List.copyOf(STATES.entrySet())){
            var actor=entry.getKey();var states=entry.getValue();
            if(!(actor instanceof net.solocraft.entity.HunterEntity)||actor.getServer()!=server)continue;
            for(var state:List.copyOf(states))if(expired(actor,state)){states.remove(state);cleanup(actor,state);}
            if(states.isEmpty())STATES.remove(actor,states);
        }
        CONTROLS.entrySet().removeIf(entry->{var control=entry.getValue();if(control.owner instanceof net.solocraft.entity.HunterEntity&&control.owner.getServer()==server&&!valid(entry.getKey(),control)){restore(entry.getKey(),control);return true;}return false;});
        ECHOES.entrySet().removeIf(entry->entry.getKey() instanceof net.solocraft.entity.HunterEntity&&entry.getKey().getServer()==server&&!entry.getValue().lease.valid(entry.getKey()));
    }
    private static void cleanup(LivingEntity actor,State state){
        if(state.effect!=null)state.effect.discard();
        if(state.spec.type()==PowerCatalog.Operator.PHASE){
            actor.noPhysics=state.noPhysics;actor.setNoGravity(state.noGravity);Vec3 safe=state.destination==null?state.origin:state.destination;
            if(actor.level()==state.level&&!PowerTargets.standable(actor,actor.position())){
                // Collision recovery must still work after expiry/revocation; this is not a new leased power action.
                boolean returned=PowerTargets.safeTeleport(actor,safe);
                for(int y=0;y<=3&&!returned;y++)for(int x=-2;x<=2&&!returned;x++)for(int z=-2;z<=2&&!returned;z++)returned=PowerTargets.safeTeleport(actor,state.origin.add(x,y,z));
            }
        }
    }
    /** Release one blade's pin without clearing another target's binding or another source. */
    public static void releaseControl(LivingEntity owner,LivingEntity target,PowerEngine.StepLease lease){
        if(owner==null||target==null||lease==null||owner.level().isClientSide)return;
        var control=CONTROLS.get(target);
        if(control!=null&&control.owner==owner&&control.lease==lease&&CONTROLS.remove(target,control))restore(target,control);
    }
    public static void releaseControls(LivingEntity owner,PowerEngine.StepLease lease){
        if(owner==null||lease==null||owner.level().isClientSide)return;
        CONTROLS.entrySet().removeIf(e->{var control=e.getValue();if(control.owner==owner&&control.lease==lease){restore(e.getKey(),control);return true;}return false;});
        RETRIBUTIONS.entrySet().removeIf(e->{var control=e.getValue();if(control.owner==owner&&control.lease==lease){restore(e.getKey(),control);return true;}return false;});
    }
    /** One observed native control, not permission to cleanse an actor. The
     * private paid utility request is required to release the exact source. */
    public static final class ResistedRelease {
        private final net.minecraft.server.level.ServerPlayer target;private final Control original;
        private final int tick,work;private final double pressure,resistance;
        private ResistedRelease(net.minecraft.server.level.ServerPlayer target,Control original){
            this.target=target;this.original=original;tick=target.server.getTickCount();
            pressure=sourcePressure(original);resistance=nativeResistance(target);
            work=com.huntersandgates.families.sans.ranged.RangedUtilityRules.releaseWork(original.until-original.level.getGameTime());
        }
        public int work(){return work;}
        public String mode(){return original.mode;}
        public boolean current(net.minecraft.server.level.ServerPlayer actor){return actor==target&&actor.server.isSameThread()
                &&actor.server.getTickCount()==tick&&actor.serverLevel()==original.level
                &&actor.server.getPlayerList().getPlayer(actor.getUUID())==actor&&original.level.getEntity(actor.getUUID())==actor
                &&CONTROLS.get(actor)==original&&valid(actor,original)&&!suppressed(actor)
                &&original.owner.isAlive()&&!original.owner.isRemoved()&&original.level.getEntity(original.owner.getUUID())==original.owner
                &&com.huntersandgates.families.sans.ranged.RangedUtilityRules.supportedControl(original.mode)&&work>0
                &&Double.compare(pressure,sourcePressure(original))==0&&Double.compare(resistance,nativeResistance(actor))==0;}
        public boolean resistedBy(double selectedSoul){return current(target)
                &&com.huntersandgates.families.sans.ranged.RangedUtilityRules.overcomes(selectedSoul,pressure,resistance);}
        public boolean release(com.huntersandgates.families.sans.ranged.RangedUtilityController.ReleaseRequest request){
            if(request==null||!request.current(target,this)||!resistedBy(request.selectedSoul())||!CONTROLS.remove(target,original))return false;
            restore(target,original);return true;
        }
    }
    private static double sourcePressure(Control original){return Math.max(NativeHunterAccess.intelligence(original.owner),NativeHunterAccess.strength(original.owner)*.5);}
    private static double nativeResistance(LivingEntity target){var attribute=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);return attribute==null?0:attribute.getValue();}
    public static java.util.Optional<ResistedRelease> observeResistedRelease(net.minecraft.server.level.ServerPlayer target){
        if(target==null||!target.server.isSameThread()||!target.isAlive()||target.isRemoved()||target.isCreative()||target.isSpectator()
                ||suppressed(target)||target.noPhysics||target.isInvulnerable())return java.util.Optional.empty();
        var control=CONTROLS.get(target);
        if(control==null||control.owner==target||!valid(target,control)
                ||!com.huntersandgates.families.sans.ranged.RangedUtilityRules.supportedControl(control.mode))return java.util.Optional.empty();
        var observed=new ResistedRelease(target,control);
        return observed.current(target)?java.util.Optional.of(observed):java.util.Optional.empty();
    }
    /** Clears only this engine's eligible movement restraint; native immunity and unrelated states remain owned by their source. */
    public static boolean cleanseMovement(LivingEntity target){
        if(target==null||target.level().isClientSide)return false;
        var control=CONTROLS.get(target);
        if(control==null||!Set.of("root","tether","soul_lock","pull","metal_pull","lift","blue_soul","soul_slam","gravity_reverse").contains(control.mode)
                ||!CONTROLS.remove(target,control))return false;
        restore(target,control);return true;
    }
    /** Release only operations authored by this owner and canonical family.
     * Incoming restraints from another owner remain intact. Restore uses the
     * original source cleanup, including saved NoAI and collision recovery. */
    public static int retireFamily(LivingEntity actor,PowerFamily family){
        if(actor==null||family==null||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||PowerCombat.familyAdmissionOpen(actor,family))
            throw new IllegalStateException("Operation cleanup requires held family retirement");
        RuntimeException failure=null;int retired=0;
        var states=STATES.get(actor);
        if(states!=null)for(var state:List.copyOf(states))if(state.lease.family().equals(family))try{
            cleanup(actor,state);states.remove(state);retired++;
        }catch(RuntimeException ex){if(failure==null)failure=new IllegalStateException("Original operation cleanup remains pending");failure.addSuppressed(ex);}
        if(states!=null&&states.isEmpty())STATES.remove(actor,states);
        var echo=ECHOES.get(actor);if(echo!=null&&echo.lease.family().equals(family)){ECHOES.remove(actor,echo);retired++;}
        CHARGED_HITS.entrySet().removeIf(e->e.getValue().actor()==actor&&e.getValue().lease().family().equals(family));
        for(var map:List.of(CONTROLS,RETRIBUTIONS))for(var entry:List.copyOf(map.entrySet())){
            var control=entry.getValue();
            if(control.owner==actor&&control.lease.family().equals(family)&&map.get(entry.getKey())==control)try{
                restore(entry.getKey(),control);map.remove(entry.getKey(),control);retired++;
            }catch(RuntimeException ex){if(failure==null)failure=new IllegalStateException("Original control recovery remains pending");failure.addSuppressed(ex);}
        }
        if(failure!=null)throw failure;return retired;
    }
    public static void clear(LivingEntity actor){
        var states=STATES.remove(actor);if(states!=null)states.forEach(s->cleanup(actor,s));ECHOES.remove(actor);
        CHARGED_HITS.entrySet().removeIf(entry->entry.getValue().actor()==actor||entry.getValue().target()==actor);
        CONTROLS.entrySet().removeIf(e->{if(e.getValue().owner==actor||e.getKey()==actor){restore(e.getKey(),e.getValue());return true;}return false;});
        RETRIBUTIONS.entrySet().removeIf(e->{if(e.getValue().owner==actor||e.getKey()==actor){restore(e.getKey(),e.getValue());return true;}return false;});
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){new ArrayList<>(STATES.keySet()).forEach(PowerOperations::clear);CONTROLS.forEach(PowerOperations::restore);CONTROLS.clear();RETRIBUTIONS.forEach(PowerOperations::restore);RETRIBUTIONS.clear();ECHOES.clear();CHARGED_HITS.clear();}
}
