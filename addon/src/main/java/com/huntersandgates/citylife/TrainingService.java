package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.extensions.BoundedFamilyConstruct;
import com.huntersandgates.platform.extensions.FamilyModules;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Physical practice in reserved rooms; no gate loot, System XP, native raid clears, or duplicate mastery pool. */
public final class TrainingService {
    public record Encounter(String id,String label,Grade minimum){}
    private static final Map<String,EntityType<? extends Mob>> ENEMIES=Map.of("minecraft:husk",EntityType.HUSK,
            "minecraft:skeleton",EntityType.SKELETON,"minecraft:spider",EntityType.SPIDER,"minecraft:wither",EntityType.WITHER,"minecraft:warden",EntityType.WARDEN);
    public static final String SIMULATION = "huntersgates:training_simulation";
    public static final String OWNER = "huntersgates:training_owner";
    private static final String EFFECTS="huntersgates:training_effect_cleanup";
    private static final ResourceLocation GRAVITY = ResourceLocation.fromNamespaceAndPath("huntersgates","training_gravity");
    private static final Map<MinecraftServer, Map<UUID, Session>> ACTIVE = new WeakHashMap<>();
    private static final class Session {
        final TrainingReservation reservation;
        final AABB bounds;
        final BlockPos exit;
        final ServerLevel level;
        final Set<UUID> entities = new LinkedHashSet<>();
        final Map<UUID,Float> beforeHealth = new LinkedHashMap<>();
        final Map<Holder<MobEffect>,MobEffectInstance> priorEffects=new LinkedHashMap<>();
        final Set<Holder<MobEffect>> inducedEffects=new LinkedHashSet<>();
        final Set<String> experiments=new LinkedHashSet<>();
        final String encounter;
        final double initialMana;
        int hits, successes;
        double damage;
        Session(TrainingReservation reservation, AABB bounds, BlockPos exit, ServerLevel level, double mana,String encounter) {
            this.reservation=reservation;this.bounds=bounds;this.exit=exit;this.level=level;this.initialMana=mana;this.encounter=encounter;
        }
    }
    private TrainingService() {}

    public static Outcome start(ServerPlayer actor,String facilityId,Equipment scenario,Grade grade) {
        String selected=scenario==Equipment.SIMULATION?discoveredEncounters(actor).stream().filter(e->e.minimum.ordinal()<=grade.ordinal()).map(Encounter::id).findFirst().orElse(""):"minecraft:husk";
        return start(actor,facilityId,scenario,grade,selected);
    }
    public static Outcome replay(ServerPlayer actor,String facilityId,String encounter,Grade grade){
        return start(actor,facilityId,Equipment.SIMULATION,grade,encounter);
    }
    private static Outcome start(ServerPlayer actor,String facilityId,Equipment scenario,Grade grade,String encounter) {
        CityLifeState state=CityLifeService.state(actor.server); Property property=state==null?null:state.property(facilityId);
        var facility=InfrastructureServer.facility(actor.serverLevel(),facilityId).orElse(null);
        if(property==null||facility==null||!actor.level().dimension().equals(Level.OVERWORLD)
                ||!InfrastructureServer.isReady(actor.serverLevel(),facilityId)||!property.mayEnter(actor.getUUID(),CityLifeService.cycle(actor.server)))
            return CityLifeService.fail("Enter an available training facility you are permitted to use.");
        if(!property.equipment.contains(scenario)||grade.ordinal()>property.grade.ordinal())
            return CityLifeService.fail("The facility lacks that equipment or containment grade.");
        var arena=facility.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElse(null);
        if(arena==null||!loaded(actor.serverLevel(),arena.bounds())||!safe(actor.serverLevel(),arena.center()))
            return CityLifeService.fail("The reserved combat room must be fully generated, loaded and clear.");
        if(actor.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>16*16&&!facility.usableBounds().contains(actor.position())&&!arena.bounds().contains(actor.position()))
            return CityLifeService.fail("Use the installed terminal at the facility.");
        Map<UUID,Session> sessions=ACTIVE.computeIfAbsent(actor.server,k->new LinkedHashMap<>());
        if(sessions.containsKey(actor.getUUID())||state.trainingSessions.containsKey(actor.getUUID())||sessions.size()>=16
                ||sessions.values().stream().anyMatch(s->s.reservation.facility().equals(facilityId)))
            return CityLifeService.fail("This room or participant already has an active session.");
        if(scenario==Equipment.SIMULATION&&discoveredEncounters(actor).stream().noneMatch(e->e.id.equals(encounter)&&e.minimum.ordinal()<=grade.ordinal()))
            return CityLifeService.fail("Replay requires a personally defeated supported enemy, native gate experience and its minimum containment grade.");
        long cycle=CityLifeService.cycle(actor.server);
        if(scenario==Equipment.RECOVERY&&(state.recoveryUsedCycle.getOrDefault(actor.getUUID(),-1L)>=cycle||actor.getHealth()>=actor.getMaxHealth()))
            return CityLifeService.fail("Recovery is limited to one paid treatment per society day and requires an actual injury.");
        long fee=property.mayManage(actor.getUUID())?0:20+grade.ordinal()*10L;
        if(state.publicBalance(property.country)>CityLifeState.MAX_MONEY-fee||state.externalInflow>CityLifeState.MAX_MONEY-fee
                ||!PlayerGuildFunds.spend(actor,fee))return CityLifeService.fail("This supervised session costs "+fee+" native gold.");
        if(fee>0)state.creditPublic(property.country,fee);
        TrainingReservation reservation=new TrainingReservation(UUID.randomUUID(),actor.getUUID(),facilityId,scenario,grade,actor.level().getGameTime());
        Session session=new Session(reservation,arena.bounds().deflate(.25,0,.25),facility.entrance(),actor.serverLevel(),NativeHunterAccess.mana(actor),encounter);
        for(MobEffectInstance effect:actor.getActiveEffects())session.priorEffects.put(effect.getEffect(),MobEffectInstance.load((net.minecraft.nbt.CompoundTag)effect.save()));
        state.trainingSessions.put(actor.getUUID(),reservation);sessions.put(actor.getUUID(),session);
        PowerCombat.clear(actor);
        BlockPos center=arena.center(); actor.connection.teleport(center.getX()+.5,center.getY(),center.getZ()+.5,0,0);actor.fallDistance=0;
        if(scenario==Equipment.GRAVITY&&actor.getAttribute(Attributes.GRAVITY)!=null){
            actor.getAttribute(Attributes.GRAVITY).removeModifier(GRAVITY);
            actor.getAttribute(Attributes.GRAVITY).addTransientModifier(new AttributeModifier(GRAVITY,.25*(grade.ordinal()+1),AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if(scenario==Equipment.RECOVERY){
            state.recoveryUsedCycle.entrySet().removeIf(e->e.getValue()<cycle-30);
            if(state.recoveryUsedCycle.size()>=4_096){stop(actor,false,"Recovery ledger capacity reached");return CityLifeService.fail("Recovery records are at capacity.");}
            state.recoveryUsedCycle.put(actor.getUUID(),cycle); actor.heal(Math.min(4,actor.getMaxHealth()-actor.getHealth()));
        } else if(Set.of(Equipment.DUMMY,Equipment.REFLEX,Equipment.PRECISION,Equipment.SIMULATION,Equipment.POWER_TEST,Equipment.BARRIER,Equipment.LABORATORY).contains(scenario)) {
            if(!spawnTarget(actor,session)){stop(actor,false,"The target could not be safely placed");return CityLifeService.fail("The arena target area is obstructed.");}
        }
        state.changed();SocietyServices.changed(actor.server);
        return CityLifeService.ok("Training started: "+scenario.name().toLowerCase(java.util.Locale.ROOT)+" / "+grade+". Use the emergency stop to leave safely.",facilityId);
    }
    public static java.util.List<Encounter> discoveredEncounters(ServerPlayer player) {
        var profile=SocietyServices.nativeData(player.server).getPlayerProfile(player.getUUID());
        if(profile==null||profile.soloGateClears==0&&profile.partyGateClears==0&&profile.rankerRaidSuccesses==0)return java.util.List.of();
        return ENEMIES.entrySet().stream().filter(e->player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,e.getValue())>0)
                .map(e->new Encounter(e.getKey(),e.getValue().getDescription().getString(),e.getValue()==EntityType.WARDEN?Grade.SS:e.getValue()==EntityType.WITHER?Grade.S:Grade.E))
                .sorted(java.util.Comparator.comparing(Encounter::minimum).thenComparing(Encounter::id)).toList();
    }
    private static boolean spawnTarget(ServerPlayer player,Session session) {
        double x=session.bounds.minX+3,z=session.bounds.minZ+3,y=session.bounds.minY+.25;
        if(session.reservation.scenario()==Equipment.PRECISION){x=session.bounds.maxX-3;z=session.bounds.maxZ-3;}
        BlockPos pos=BlockPos.containing(x,y,z);if(!safe(session.level,pos))return false;
        Mob target=ENEMIES.getOrDefault(session.encounter,EntityType.HUSK).create(session.level);if(target==null)return false;
        target.getPersistentData().putBoolean(SIMULATION,true);target.getPersistentData().putUUID(OWNER,player.getUUID());
        target.setNoAi(session.reservation.scenario()!=Equipment.SIMULATION);target.setCanPickUpLoot(false);target.setPersistenceRequired();
        if(target instanceof net.minecraft.world.entity.monster.Zombie zombie)zombie.setBaby(false);
        target.setCustomName(Component.literal("Training "+session.reservation.grade()+" · "+target.getType().getDescription().getString()+" · no loot"));target.setCustomNameVisible(true);
        double health=20*(session.reservation.grade().ordinal()+1L);
        if(target.getAttribute(Attributes.MAX_HEALTH)!=null)target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        target.setHealth((float)health);
        if(target.getAttribute(Attributes.ATTACK_DAMAGE)!=null)target.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.min(4,1+session.reservation.grade().ordinal()*.3));
        if(target.getAttribute(Attributes.ARMOR)!=null)target.getAttribute(Attributes.ARMOR).setBaseValue(session.reservation.grade().ordinal()*2);
        target.moveTo(x,y,z,0,0);if(session.reservation.scenario()==Equipment.SIMULATION)target.setTarget(player);
        if(!session.level.addFreshEntity(target))return false;session.entities.add(target.getUUID());return true;
    }
    public static void tick(MinecraftServer server,CityLifeState state) {
        Map<UUID,Session> sessions=ACTIVE.computeIfAbsent(server,k->new LinkedHashMap<>());
        // A crash/reopen cannot resume a half-materialized opponent or a gravity modifier.
        for(TrainingReservation reservation:ListCopy.values(state.trainingSessions))if(!sessions.containsKey(reservation.actor())){
            state.trainingReport(new TrainingReport(reservation.id(),reservation.actor(),reservation.facility(),reservation.scenario(),reservation.grade(),reservation.startedTick(),Math.max(reservation.startedTick(),server.overworld().getGameTime()),0,0,0,false,"Interrupted by world closure; no rewards issued"));
            state.trainingSessions.remove(reservation.actor());state.changed();
        }
        for(Session session:new ArrayList<>(sessions.values())){
            ServerPlayer actor=server.getPlayerList().getPlayer(session.reservation.actor());
            long elapsed=server.overworld().getGameTime()-session.reservation.startedTick();
            if(actor==null||!actor.isAlive()||actor.level()!=session.level||!session.bounds.contains(actor.position())||!loaded(session.level,session.bounds)){
                finish(server,state,session,false,"Session left or participant unavailable",actor);continue;
            }
            if(actor.getHealth()<=4){finish(server,state,session,false,"Safety stop: low health",actor);continue;}
            session.entities.removeIf(id->{Entity entity=session.level.getEntity(id);if(entity==null)return true;if(!session.bounds.contains(entity.position())){entity.discard();return true;}return false;});
            if(session.reservation.scenario()==Equipment.REFLEX&&elapsed%80<16){
                session.entities.forEach(id->{Entity target=session.level.getEntity(id);if(target!=null)target.setGlowingTag(true);});
            }else if(session.reservation.scenario()==Equipment.REFLEX)session.entities.forEach(id->{Entity target=session.level.getEntity(id);if(target!=null)target.setGlowingTag(false);});
            if(session.reservation.scenario()==Equipment.ENDURANCE)session.successes=(int)Math.min(10_000,Math.max(0,session.initialMana-NativeHunterAccess.mana(actor))/10);
            if(elapsed>=600)finish(server,state,session,true,"Completed bounded practice",actor);
        }
    }
    public static Outcome stop(ServerPlayer player,boolean completed,String reason) {
        var sessions=ACTIVE.get(player.server);Session session=sessions==null?null:sessions.get(player.getUUID());
        if(session==null)return CityLifeService.fail("There is no active training session.");
        CityLifeState state=CityLifeService.state(player.server);if(state==null)return CityLifeService.fail("Training records are unavailable.");
        finish(player.server,state,session,completed,reason,player);return CityLifeService.ok("Training stopped safely. Results are recorded without gate loot or raid rewards.",session.reservation.facility());
    }
    private static void finish(MinecraftServer server,CityLifeState state,Session session,boolean completed,String reason,ServerPlayer actor) {
        var sessions=ACTIVE.get(server);if(sessions!=null)sessions.remove(session.reservation.actor());
        for(UUID id:session.entities){Entity entity=session.level.getEntity(id);if(entity!=null)entity.discard();}
        if(actor!=null){
            PowerCombat.clear(actor);if(actor.getAttribute(Attributes.GRAVITY)!=null)actor.getAttribute(Attributes.GRAVITY).removeModifier(GRAVITY);
            cleanupInduced(actor);
            actor.setDeltaMovement(Vec3.ZERO);actor.fallDistance=0;
            if(actor.level()==session.level&&safe(session.level,session.exit))actor.connection.teleport(session.exit.getX()+.5,session.exit.getY(),session.exit.getZ()+.5,actor.getYRot(),actor.getXRot());
        }
        state.trainingSessions.remove(session.reservation.actor());
        String evidence=reason;
        if(session.reservation.scenario()==Equipment.SIMULATION)evidence+=" · "+session.encounter;
        if(session.reservation.scenario()==Equipment.LABORATORY&&!session.experiments.isEmpty())evidence+=" · tested "+String.join(",",session.experiments);
        if(evidence.length()>160)evidence=evidence.substring(0,160);
        state.trainingReport(new TrainingReport(session.reservation.id(),session.reservation.actor(),session.reservation.facility(),session.reservation.scenario(),session.reservation.grade(),session.reservation.startedTick(),Math.max(session.reservation.startedTick(),server.overworld().getGameTime()),session.hits,session.damage,session.successes,completed,evidence));
        state.changed();SocietyServices.changed(server);
    }
    public static boolean active(Entity actor) { return session(actor)!=null; }
    /** Native commit evidence only; a retained receipt cannot cross a room or cast-session restart. */
    public static void committed(LivingEntity actor,NativeCastCommits.Receipt receipt){
        if(!(actor instanceof ServerPlayer player)||receipt==null||!player.server.isSameThread()
                ||receipt.level()!=player.serverLevel()||!receipt.actorId().equals(player.getUUID())
                ||receipt.tick()!=player.level().getGameTime()||!PowerCombat.isCurrentSession(player,receipt.castSession())
                ||receipt.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||receipt.paidAmount()<=0
                ||PowerCatalog.get().abilities().get(receipt.abilityId())!=receipt.ability())return;
        Session session=session(actor);
        if(session!=null&&session.level==receipt.level()&&session.bounds.contains(actor.position())
                &&session.reservation.scenario()==Equipment.LABORATORY&&session.experiments.size()<4)
            session.experiments.add(receipt.abilityId());
    }
    public static void inducedEffect(LivingEntity target,Entity source,MobEffectInstance effect){
        Session session=session(target);if(session!=null&&source!=null&&source.getPersistentData().getBoolean(SIMULATION)
                &&allowedTarget(source,target)&&session.inducedEffects.size()<32&&session.inducedEffects.add(effect.getEffect())){
            var cleanup=target.getPersistentData().getCompound(EFFECTS);cleanup.putLong("started",session.reservation.startedTick());
            MobEffectInstance prior=session.priorEffects.get(effect.getEffect());
            cleanup.put(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()).toString(),
                    prior==null?new net.minecraft.nbt.CompoundTag():prior.save());target.getPersistentData().put(EFFECTS,cleanup);
        }
    }
    private static void cleanupInduced(LivingEntity actor){
        if(!actor.getPersistentData().contains(EFFECTS,net.minecraft.nbt.Tag.TAG_COMPOUND))return;
        var cleanup=actor.getPersistentData().getCompound(EFFECTS);actor.getPersistentData().remove(EFFECTS);
        int elapsed=(int)Math.min(Integer.MAX_VALUE,Math.max(0,actor.level().getGameTime()-cleanup.getLong("started")));
        for(String key:cleanup.getAllKeys().stream().limit(33).toList()){
            if(key.equals("started"))continue;ResourceLocation id=ResourceLocation.tryParse(key);if(id==null)continue;
            var holder=net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(id).orElse(null);if(holder==null)continue;
            actor.removeEffect(holder);var previous=cleanup.getCompound(key);
            if(!previous.isEmpty()){var aged=ageEffect(previous,elapsed,0);if(aged!=null){MobEffectInstance effect=MobEffectInstance.load(aged);if(effect!=null)actor.addEffect(effect);}}
        }
    }
    private static net.minecraft.nbt.CompoundTag ageEffect(net.minecraft.nbt.CompoundTag saved,int elapsed,int depth){
        if(depth>256)return null;var aged=saved.copy();
        var hidden=aged.contains("hidden_effect",net.minecraft.nbt.Tag.TAG_COMPOUND)?ageEffect(aged.getCompound("hidden_effect"),elapsed,depth+1):null;
        int duration=aged.getInt("duration");if(duration>=0)duration=Math.max(0,duration-elapsed);
        if(duration==0){if(hidden!=null&&aged.contains("id"))hidden.put("id",aged.get("id").copy());return hidden;}
        aged.putInt("duration",duration);if(hidden==null)aged.remove("hidden_effect");else aged.put("hidden_effect",hidden);return aged;
    }
    private static Session session(Entity actor) {
        if(actor==null||!(actor.level() instanceof ServerLevel level))return null;var map=ACTIVE.get(level.getServer());return map==null?null:map.get(actor.getUUID());
    }
    public static boolean permits(LivingEntity actor,PowerCatalog.Ability ability) {
        Session session=session(actor);if(session==null)return true;
        if(ability==null||!session.bounds.contains(actor.position()))return false;
        double safeRadius=Math.min(Math.min(actor.getX()-session.bounds.minX,session.bounds.maxX-actor.getX()),Math.min(actor.getZ()-session.bounds.minZ,session.bounds.maxZ-actor.getZ()));
        if(NativeCastCommits.refinementQuote(actor,ability.id()).nodes()>4)return false;
        for(var step:ability.steps()){
            if(step.number("radius",0)>safeRadius||step.number("count",1)>4||step.number("node_count",1)>4||step.number("target_limit",1)>4
                    ||step.type()==PowerCatalog.Operator.REVIVE||step.type()==PowerCatalog.Operator.PHASE||step.type()==PowerCatalog.Operator.PORTAL
                    ||step.type()==PowerCatalog.Operator.COPY||step.type()==PowerCatalog.Operator.HEAL)return false;
            if(step.type()==PowerCatalog.Operator.EXTENSION){
                var entry=FamilyModules.registry().find(ability.family(),step).orElse(null);
                // Extension geometry lives in its reviewed handler rather than catalogue
                // radius/count alone. Keep the same small-room and movement restrictions.
                if(entry==null||entry.handler().limits().nodes()>4||entry.handler().limits().range()>safeRadius
                        ||entry.handler().nativeMovement())return false;
            }
        }
        return true;
    }
    public static boolean allowedTarget(Entity actor,Entity target) {
        Session session=session(actor);
        if(session!=null)return target!=null&&session.bounds.contains(target.position())&&target.getPersistentData().getBoolean(SIMULATION)
                &&target.getPersistentData().hasUUID(OWNER)&&actor.getUUID().equals(target.getPersistentData().getUUID(OWNER));
        if(target!=null&&target.getPersistentData().getBoolean(SIMULATION))return false;
        if(actor!=null&&actor.getPersistentData().getBoolean(SIMULATION)){
            if(!actor.getPersistentData().hasUUID(OWNER)||target==null||!target.getUUID().equals(actor.getPersistentData().getUUID(OWNER)))return false;
            Session owner=session(target);return owner!=null&&owner.bounds.contains(actor.position())&&owner.bounds.contains(target.position());
        }
        return true;
    }
    public static boolean blocksAt(ServerLevel level,BlockPos position) {
        var sessions=ACTIVE.get(level.getServer());return sessions!=null&&sessions.values().stream().anyMatch(s->s.level==level&&s.bounds.inflate(1).contains(Vec3.atCenterOf(position)));
    }
    public static void observedHit(LivingEntity target,Entity source,float damage) {
        if(source==null||!target.getPersistentData().getBoolean(SIMULATION))return;
        Session session=session(source);if(session==null||!allowedTarget(source,target)||!Float.isFinite(damage)||damage<=0)return;
        Float before=session.beforeHealth.remove(target.getUUID());
        double actual=before==null?0:Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());
        if(actual<=0)return;
        session.hits=Math.min(10_000,session.hits+1);session.damage=Math.min(1_000_000_000,session.damage+actual);
        if(session.reservation.scenario()!=Equipment.REFLEX||(source.level().getGameTime()-session.reservation.startedTick())%80<16)
            session.successes=Math.min(10_000,session.successes+1);
    }
    public static void beforeHit(LivingEntity target,Entity source){Session session=session(source);if(session!=null&&target.getPersistentData().getBoolean(SIMULATION)&&allowedTarget(source,target))session.beforeHealth.put(target.getUUID(),target.getHealth()+target.getAbsorptionAmount());}
    public static void defeated(LivingEntity target) {
        if(!(target.level() instanceof ServerLevel level)||!target.getPersistentData().hasUUID(OWNER))return;
        var sessions=ACTIVE.get(level.getServer());Session session=sessions==null?null:sessions.get(target.getPersistentData().getUUID(OWNER));
        if(session!=null)session.successes=Math.min(10_000,session.successes+1);
        target.discard();
    }
    public static void contain(Entity entity) {
        if(!(entity.level() instanceof ServerLevel level))return;
        if(entity.getPersistentData().getBoolean(SIMULATION)){
            if(!entity.getPersistentData().hasUUID(OWNER)){entity.discard();return;}
            var map=ACTIVE.get(level.getServer());Session s=map==null?null:map.get(entity.getPersistentData().getUUID(OWNER));
            if(s==null||!s.bounds.contains(entity.position()))entity.discard();return;
        }
        Entity owner=entity instanceof net.minecraft.world.entity.projectile.Projectile projectile?projectile.getOwner():null;
        Session s=session(owner);
        if(owner!=null&&owner.getPersistentData().getBoolean(SIMULATION)){
            var sessions=ACTIVE.get(level.getServer());s=sessions==null||!owner.getPersistentData().hasUUID(OWNER)?null:sessions.get(owner.getPersistentData().getUUID(OWNER));
            if(s==null||!s.bounds.contains(entity.position())){entity.discard();return;}
        }
        if(s==null&&(entity instanceof BoundedFamilyConstruct||entity instanceof com.huntersandgates.entity.PowerEffectEntity
                ||entity instanceof com.huntersandgates.entity.PowerSummonEntity||entity instanceof com.huntersandgates.entity.PowerDecoyEntity
                ||entity instanceof LivingEntity&&entity.getPersistentData().getBoolean("huntersgates_temporary_summon"))){
            var sessions=ACTIVE.get(level.getServer());if(sessions!=null)for(Session candidate:sessions.values()){
                var player=level.getServer().getPlayerList().getPlayer(candidate.reservation.actor());
                if(candidate.level==level&&player!=null&&player.level()==level&&ownedPower(entity,player)){s=candidate;break;}
            }
        }
        if(s!=null){if(s.level!=level||!s.bounds.contains(entity.position())||!s.entities.contains(entity.getUUID())&&s.entities.size()>=16)entity.discard();else s.entities.add(entity.getUUID());}
    }
    private static boolean ownedPower(Entity entity,LivingEntity actor){
        return entity instanceof com.huntersandgates.entity.PowerConstructEntity construct&&construct.ownedBy(actor)
                ||entity instanceof com.huntersandgates.entity.PowerFormationEntity formation&&formation.ownedBy(actor)
                ||entity instanceof com.huntersandgates.families.fire.PowerFieldEntity field&&field.ownedBy(actor)
                ||entity instanceof com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity armament&&armament.ownedBy(actor)
                ||entity instanceof LeasedFamilyController controller&&controller.ownedBy(actor)
                ||entity instanceof com.huntersandgates.entity.PowerEffectEntity effect&&effect.ownedBy(actor)
                ||entity instanceof com.huntersandgates.entity.PowerSummonEntity summon&&summon.ownedBy(actor)
                ||entity instanceof com.huntersandgates.entity.PowerDecoyEntity decoy&&decoy.ownerId().equals(actor.getUUID())
                // Tags are only a scan hint. The native runtime must still own the exact live body.
                ||entity instanceof LivingEntity&&PowerRuntime.liveOwnedSummons(actor).contains(entity);
    }
    public static boolean healingAllowed(LivingEntity actor) { Session session=session(actor);return session==null||session.reservation.scenario()==Equipment.RECOVERY; }
    public static void joined(LivingEntity actor) {
        if(actor.getAttribute(Attributes.GRAVITY)!=null&&!active(actor))actor.getAttribute(Attributes.GRAVITY).removeModifier(GRAVITY);
        if(!active(actor))cleanupInduced(actor);
        contain(actor);
    }
    public static void stopped(MinecraftServer server) {
        var sessions=ACTIVE.get(server);if(sessions==null)return;
        CityLifeState state=CityLifeService.state(server);
        if(state!=null)for(Session session:new ArrayList<>(sessions.values()))finish(server,state,session,false,"World closed",server.getPlayerList().getPlayer(session.reservation.actor()));
        ACTIVE.remove(server);
    }
    private static boolean loaded(ServerLevel level,AABB box) {
        for(int x=Math.floorDiv((int)Math.floor(box.minX),16);x<=Math.floorDiv((int)Math.floor(box.maxX),16);x++)
            for(int z=Math.floorDiv((int)Math.floor(box.minZ),16);z<=Math.floorDiv((int)Math.floor(box.maxZ),16);z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static boolean safe(ServerLevel level,BlockPos pos){return level.hasChunkAt(pos)&&level.hasChunkAt(pos.above())&&level.hasChunkAt(pos.below())
            &&level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
            &&level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()&&level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty();}
    private static final class ListCopy {static <T>java.util.List<T> values(Map<?,T> map){return java.util.List.copyOf(map.values());}}
}
