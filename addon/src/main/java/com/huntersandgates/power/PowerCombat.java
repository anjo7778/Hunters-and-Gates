package com.huntersandgates.power;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;
import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.society.SocietyPowerAccess;

/** Server-owned temporary combat state. No second mana pool or XP progression. */
public final class PowerCombat {
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    private static final java.util.Set<Entity> SHARED_CONSTRUCTS=java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private static final ResourceLocation MANTLE = ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "lightning_mantle");

    private PowerCombat() {}

    private static State state(LivingEntity player) {
        State existing=STATES.get(player);
        if(existing!=null&&player instanceof HunterEntity hunter
                &&(!Objects.equals(existing.npcFamily,NpcPowerProfiles.family(hunter).map(PowerFamily::id).orElse(null))
                    ||!Objects.equals(existing.nativeHunterId,SocietyPowerAccess.identity(hunter).orElse(null))))clear(player);
        return STATES.computeIfAbsent(player, State::new);
    }

    public static UUID castSession(LivingEntity player) { return state(player).session; }
    /** Family-only source lifetime, kept within the existing transient owner.
     * It carries no native payment, learning, Authority or migration readiness. */
    public static UUID familyCastSession(LivingEntity actor,PowerFamily family){
        if(actor==null||family==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())
            throw new IllegalStateException("Family source lifetime requires its owning server thread");
        var current=state(actor);
        return current.familyRetirements.containsKey(family)?null:current.familySessions.computeIfAbsent(family,key->UUID.randomUUID());
    }
    public static boolean familyAdmissionOpen(LivingEntity actor,PowerFamily family){
        if(actor==null||family==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var current=STATES.get(actor);return current==null||!current.familyRetirements.containsKey(family);
    }
    public static boolean isCurrentFamilySession(LivingEntity actor,PowerFamily family,UUID identity){
        if(identity==null||!familyAdmissionOpen(actor,family))return false;
        var current=STATES.get(actor);return current!=null&&identity.equals(current.familySessions.get(family));
    }
    /** Original actor/family lifetime retirement. Keep this scope open while
     * actual custody is pending; closing merely permits a fresh native request.
     * Neither close nor a fresh UUID revives an old source or certifies cutover.
     * Staged only: the migration owner still must clean original controllers,
     * recover equipment and enforce its persisted actor-readiness gate. */
    public static final class FamilyRetirement implements AutoCloseable {
        private final State original;
        private final java.lang.ref.WeakReference<LivingEntity> originalActor;
        private final PowerFamily family;
        private final MinecraftServer server;
        private FamilyRetirement(State original,LivingEntity actor,PowerFamily family,MinecraftServer server){
            this.original=original;this.originalActor=new java.lang.ref.WeakReference<>(actor);this.family=family;this.server=server;
        }
        @Override public void close(){
            if(!server.isSameThread())throw new IllegalStateException("Family source retirement closes on its owning server thread");
            original.familyRetirements.remove(family,this);
            var actor=originalActor.get();var current=actor==null?null:STATES.get(actor);
            if(current!=null)current.familyRetirements.remove(family,this);
        }
    }
    public static java.util.Optional<FamilyRetirement> retireFamilySession(LivingEntity actor,PowerFamily family){
        if(actor==null||family==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())
            throw new IllegalStateException("Family source retirement requires its owning server thread");
        var current=STATES.computeIfAbsent(actor,State::new);
        if(current.familyRetirements.containsKey(family))return java.util.Optional.empty();
        var retirement=new FamilyRetirement(current,actor,family,level.getServer());
        current.familyRetirements.put(family,retirement);current.familySessions.remove(family);
        return java.util.Optional.of(retirement);
    }
    /** Discard only this physical owner's indexed family sources, including
     * pending native entities. The original remove methods release their own
     * defenses, controls and funding. No global session, other-family index,
     * resource, cooldown or saved progression is cleared. Keep retirement held
     * until all other custody owners have completed too. */
    public static int retireTrackedFamily(LivingEntity actor,PowerFamily family){
        if(actor==null||family==null||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||familyAdmissionOpen(actor,family))
            throw new IllegalStateException("Tracked family cleanup requires its held retirement on the owning thread");
        var current=STATES.get(actor);if(current==null)return 0;
        var candidates=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Entity,Boolean>());
        for(var e:List.copyOf(current.constructs))if(e.ownedBy(actor)&&family.id().equals(e.family()))candidates.add(e);
        for(var e:List.copyOf(current.effects))if(e.ownedBy(actor)&&family.id().equals(e.family()))candidates.add(e);
        for(var e:List.copyOf(current.formations))if(e.ownedBy(actor)&&family.id().equals(e.family()))candidates.add(e);
        for(var e:List.copyOf(current.fields))if(e.ownedBy(actor)&&family.id().equals(e.family()))candidates.add(e);
        for(var e:List.copyOf(current.armaments))if(e.ownedBy(actor)&&family.id().equals(e.family()))candidates.add(e);
        for(var e:List.copyOf(current.decoys)){
            var definition=operationAbility(e.sourceAbility());
            if(e.ownerId().equals(actor.getUUID())&&definition!=null&&family.id().equals(definition.family()))candidates.add(e);
        }
        RuntimeException failure=null;int retired=0;
        for(var e:candidates)if(!e.isRemoved())try{e.discard();if(!e.isRemoved())throw new IllegalStateException("Native source refused retirement");retired++;}
            catch(RuntimeException ex){if(failure==null)failure=new IllegalStateException("Some original family sources remain pending");failure.addSuppressed(ex);}
        current.constructs.removeIf(Entity::isRemoved);current.effects.removeIf(Entity::isRemoved);
        current.formations.removeIf(Entity::isRemoved);current.fields.removeIf(Entity::isRemoved);
        current.armaments.removeIf(Entity::isRemoved);current.decoys.removeIf(Entity::isRemoved);
        if(failure!=null)throw failure;return retired;
    }
    public static void trackConstruct(LivingEntity owner,com.huntersandgates.entity.PowerConstructEntity construct){state(owner).constructs.add(construct);trackSharedConstruct(construct);}
    public static void trackEffect(LivingEntity owner,com.huntersandgates.entity.PowerEffectEntity effect){state(owner).effects.add(effect);}
    public static void trackFormation(LivingEntity owner,com.huntersandgates.entity.PowerFormationEntity formation){state(owner).formations.add(formation);trackSharedConstruct(formation);}
    public static void trackField(LivingEntity owner,com.huntersandgates.families.fire.PowerFieldEntity field){state(owner).fields.add(field);trackSharedConstruct(field);}
    public static void trackArmament(LivingEntity owner,com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity formation){state(owner).armaments.add(formation);trackSharedConstruct(formation);}
    public static void trackSharedConstruct(Entity construct){SHARED_CONSTRUCTS.add(construct);}
    /** Read-only live and in-flight construct inventory on the owning server thread. */
    public static java.util.List<Entity> sharedConstructs(LivingEntity owner){
        if(!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return java.util.List.of();
        SHARED_CONSTRUCTS.removeIf(Entity::isRemoved);
        return SHARED_CONSTRUCTS.stream().filter(e->e.level() instanceof ServerLevel source&&source.getServer()==level.getServer()).toList();
    }
    public static boolean constructBudget(LivingEntity owner,int requested){
        int limit=com.huntersandgates.tournament.TournamentSuppression.constructLimit(owner);
        if(requested<0||requested>limit)return false;SHARED_CONSTRUCTS.removeIf(Entity::isRemoved);
        var region=owner.getBoundingBox().inflate(128);
        return activeConstructs(owner)+requested<=limit&&SHARED_CONSTRUCTS.stream().filter(e->e.level()==owner.level()&&region.intersects(e.getBoundingBox())).count()+requested<=256;
    }
    public static void trackDecoy(LivingEntity owner,com.huntersandgates.entity.PowerDecoyEntity decoy){state(owner).decoys.add(decoy);trackSharedConstruct(decoy);}
    public static int activeConstructs(LivingEntity owner){
        var constructs=state(owner).constructs;
        constructs.removeIf(Entity::isRemoved);
        var formations=state(owner).formations;formations.removeIf(Entity::isRemoved);
        var fields=state(owner).fields;fields.removeIf(Entity::isRemoved);
        var armaments=state(owner).armaments;armaments.removeIf(Entity::isRemoved);
        var decoys=state(owner).decoys;decoys.removeIf(Entity::isRemoved);
        // Tracked in-flight admissions reserve capacity until joined or discarded.
        int frost=(int)SHARED_CONSTRUCTS.stream().filter(e->!e.isRemoved()
                &&e instanceof com.huntersandgates.entity.FrostConstructEntity body&&body.ownedBy(owner)).count();
        return constructs.size()+formations.size()+fields.size()+armaments.size()+decoys.size()
                +com.huntersandgates.platform.extensions.FamilyConstructs.count(owner)+frost
                +(int)SHARED_CONSTRUCTS.stream().filter(e->!e.isRemoved()&&e instanceof com.huntersandgates.families.sans.ranged.RangedPrisonCore core&&core.ownedBy(owner)).count();
    }

    public static boolean isCurrentSession(LivingEntity player, UUID session) {
        State state = STATES.get(player);
        return !EntityDepartureCleanup.pending(player) && state != null && !state.retiring && state.session.equals(session)
                &&(!(player instanceof HunterEntity hunter)||Objects.equals(state.nativeHunterId,SocietyPowerAccess.identity(hunter).orElse(null)));
    }

    public static boolean eligible(LivingEntity player, PowerFamily family) {
        if(family==null||EntityDepartureCleanup.pending(player)||!familyAdmissionOpen(player,family))return false;
        State current = STATES.get(player);
        if(current != null && current.retiring)return false;
        if(!(player instanceof ServerPlayer serverPlayer))return player instanceof net.solocraft.entity.HunterEntity hunter
                && player.isAlive()&&!player.isRemoved()
                &&(!SocietyPowerAccess.isManaged(hunter)||SocietyPowerAccess.eligible(hunter))
                &&com.huntersandgates.classes.HunterClassAccess.permitsFamily(hunter,family.id());
        return player.isAlive() && !player.isSpectator() && !player.isRemoved()
                && NativeHunterAccess.isAwakened(player)
                && com.huntersandgates.classes.HunterClassAccess.permitsFamily(serverPlayer,family.id());
    }

    /** NPC-only ability admission; the player's native progression and resource rules remain authoritative. */
    public static boolean canUseAbility(LivingEntity actor, String abilityId) {
        if (actor==null||com.huntersandgates.endgame.PrivateSanctuary.isSanctuary(actor.level())) return false;
        if (EntityDepartureCleanup.pending(actor)) return false;
        if (!com.huntersandgates.tournament.TournamentSuppression.allowsAbility(actor, abilityId)) return false;
        var permitted = operationAbility(abilityId);
        if (permitted == null || !com.huntersandgates.classes.HunterClassAccess.permits(actor, permitted.id())
                || !familyAdmissionOpen(actor, PowerFamily.fromId(permitted.family()).orElse(null))) return false;
        if (!(actor instanceof HunterEntity hunter)) return actor instanceof ServerPlayer player
                && eligible(player, PowerFamily.fromId(permitted.family()).orElse(null))
                && com.huntersandgates.platform.PowerEvolution.canUse(player, permitted);
        if (!(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return false;
        var ability = operationAbility(abilityId);
        if (ability == null || !eligible(hunter, PowerFamily.fromId(ability.family()).orElse(null))
                || !com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability)) return false;
        if (SocietyPowerAccess.isManaged(hunter)) return SocietyPowerAccess.canUseAbility(hunter, ability);
        // Unmanaged SLR hunters have no verified progression authority beyond this initial stage.
        return PowerPolicyServer.healthy(level.getServer())
                && ability.requiredMastery().ordinal() <= PowerPolicyServer.policy(level.getServer())
                    .npcMasteryFor(ability.family()).effective(PowerMastery.BEGINNER, 1).ordinal();
    }

    /** Only an already-issued REVIVE lease uses this during the native lethal-damage event. */
    public static boolean canUseAbilityAtDeath(LivingEntity actor,String abilityId,PowerFamily family){
        if(EntityDepartureCleanup.pending(actor)||!com.huntersandgates.classes.HunterClassAccess.permits(actor,abilityId))return false;
        if(com.huntersandgates.tournament.TournamentSuppression.limited(actor))return false;
        if(actor==null||family==null||!familyAdmissionOpen(actor,family)||actor.isRemoved()||!(actor.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return false;
        var ability=abilityId==null?null:PowerCatalog.get().abilities().get(abilityId);
        if(actor instanceof HunterEntity hunter){
            if(ability==null||!com.huntersandgates.progression.PowerProgression.owns(hunter,family.id())
                    ||!ability.family().equals(family.id())||!com.huntersandgates.platform.PowerEvolution.canUse(hunter,ability))return false;
            if(SocietyPowerAccess.isManaged(hunter))return SocietyPowerAccess.canUseAbilityAtDeath(hunter,ability);
            return PowerPolicyServer.healthy(level.getServer())&&ability.requiredMastery().ordinal()<=PowerPolicyServer.policy(level.getServer())
                    .npcMasteryFor(family.id()).effective(PowerMastery.BEGINNER,1).ordinal();
        }
        return actor instanceof ServerPlayer player&&!player.isSpectator()&&NativeHunterAccess.isAwakened(player)
                &&com.huntersandgates.progression.PowerProgression.owns(player,family.id())
                &&(ability==null||com.huntersandgates.platform.PowerEvolution.canUse(player,ability));
    }

    /** Public operation helpers cannot attach an unrelated operation to a permitted low-stage ability. */
    public static boolean canUseStep(LivingEntity actor, String abilityId, PowerCatalog.Step step) {
        if (actor==null||com.huntersandgates.endgame.PrivateSanctuary.isSanctuary(actor.level())) return false;
        if (!com.huntersandgates.tournament.TournamentSuppression.allowsStep(actor, step)) return false;
        if (com.huntersandgates.tournament.TournamentSuppression.limited(actor)) {
            String parent = com.huntersandgates.platform.PowerEngine.authorizationId(actor, abilityId, step);
            if (!com.huntersandgates.platform.PowerEngine.definesStep(actor, parent, step)
                    || !com.huntersandgates.tournament.TournamentSuppression.allowsAbility(actor, parent)) return false;
        }
        String parent=com.huntersandgates.platform.PowerEngine.authorizationId(actor,abilityId,step);
        return com.huntersandgates.platform.PowerEngine.definesStep(actor,parent,step)
                && canUseAbility(actor,parent);
    }

    /** Composition state IDs retain their own leases while sharing the original skill's policy. */
    public static PowerCatalog.Ability operationAbility(String operationId) {
        if(operationId==null)return null;
        var direct=PowerCatalog.get().abilities().get(operationId);
        if(direct!=null)return direct;
        int separator=operationId.lastIndexOf('_');
        if(separator<1||!operationId.substring(separator+1).matches("[2-8]"))return null;
        return PowerCatalog.get().abilities().get(operationId.substring(0,separator));
    }

    public static String abilityForStep(LivingEntity actor, PowerCatalog.Step step) {
        String current=com.huntersandgates.platform.PowerEngine.currentAbility(actor);
        if(current!=null&&com.huntersandgates.platform.PowerEngine.definesStep(actor,current,step))return current;
        if (!(actor instanceof HunterEntity hunter)) return null;
        return com.huntersandgates.classes.HunterClassAccess.skills(hunter).stream()
                .filter(ability -> canUseAbility(hunter,ability.id())
                        && ability.steps().stream().anyMatch(candidate -> candidate == step))
                .map(PowerCatalog.Ability::id).findFirst().orElse(null);
    }

    public static float damage(ServerPlayer player, float base) {
        // Uses SLR's effective stats, including its temporary stat adjustments.
        return com.huntersandgates.tournament.TournamentSuppression.limitDamage(player,
                (float) Math.min(1024.0, base + Math.sqrt(NativeHunterAccess.intelligence(player)) * 0.65));
    }

    /** Read-only output contribution, applied only by the original paid
     * ranged exposure path. Ordinary scaling never applies it a second time. */
    public static java.util.Optional<com.huntersandgates.families.sans.ranged.RangedManifestationController.DamageBoost> manifestationBoost(LivingEntity actor,double originalAllocation){
        return com.huntersandgates.families.sans.ranged.RangedManifestationController.damageBoost(actor,originalAllocation);
    }

    /** NPC constructs follow their validated combat target; player constructs retain live look aim. */
    public static Vec3 aim(LivingEntity actor) {
        if(actor instanceof HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)){
            LivingEntity target=hunter.getTarget();
            return target!=null&&NativeHunterAccess.isValidTarget(hunter,target)&&hasLoadedLineOfSight(hunter,target)
                    ?target.getEyePosition().subtract(hunter.getEyePosition()).normalize():Vec3.ZERO;
        }
        if(actor instanceof net.minecraft.world.entity.Mob mob&&mob.getTarget()!=null)
            return mob.getTarget().getEyePosition().subtract(actor.getEyePosition()).normalize();
        return actor.getLookAngle().normalize();
    }

    public static void recordGuard(ServerPlayer player, float blockedDamage) {
        recordGuard((LivingEntity) player, blockedDamage);
    }

    /** The native guard observer supplies the confirmed canceled portion of an incoming hit. */
    public static void recordGuard(LivingEntity actor, float blockedDamage) {
        if (!kineticActor(actor) || !Float.isFinite(blockedDamage) || blockedDamage <= 0) return;
        State state = state(actor);
        long now = actor.level().getGameTime();
        // A guard can surface through more than one integration hook. Never credit it twice,
        // including if the world clock moves backward before the last observed guard.
        if (now <= state.lastGuardTick) return;
        state.lastGuardTick = now;
        state.charge.absorb(blockedDamage, true, now);
        if (actor instanceof ServerPlayer player) {
            player.displayClientMessage(Component.literal("Kinetic energy: "
                    + Math.round(state.charge.amount(now)) + "/40"), true);
            player.serverLevel().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1,
                    player.getZ(), 8, .35, .45, .35, .05);
        }
        // SLR's NPC block already emits its own particles and shield-block sound.
    }

    private static boolean kineticActor(LivingEntity actor) {
        return actor != null && actor.level() instanceof ServerLevel level
                && level.getServer().isSameThread() && eligible(actor, PowerFamily.KINETIC)
                && (!(actor instanceof HunterEntity hunter) || canUseAbility(hunter, "kinetic_release"));
    }

    public static double kineticEnergy(ServerPlayer player) {
        return kineticEnergy((LivingEntity) player);
    }

    public static double kineticEnergy(LivingEntity actor) {
        if (!kineticActor(actor)) {
            if (actor != null && actor.level() instanceof ServerLevel level && level.getServer().isSameThread()) {
                State existing = STATES.get(actor);
                if (existing != null && PowerFamily.KINETIC.id().equals(existing.npcFamily)) clear(actor);
            }
            return 0;
        }
        State existing = STATES.get(actor);
        return existing == null ? 0 : state(actor).charge.amount(actor.level().getGameTime());
    }

    public static boolean releaseKinetic(ServerPlayer player) {
        return releaseKinetic(player, PowerCatalog.get().abilities().get("kinetic_release").steps().getFirst());
    }

    public static boolean releaseKinetic(ServerPlayer player, PowerCatalog.Step spec) {
        return releaseKinetic(player, "kinetic_release", spec);
    }
    public static boolean releaseKinetic(LivingEntity actor) {
        return releaseKinetic(actor,"kinetic_release",PowerCatalog.get().abilities().get("kinetic_release").steps().getFirst());
    }
    public static boolean releaseKinetic(LivingEntity actor,PowerCatalog.Step spec) {
        return releaseKinetic(actor,PowerEngineAbility.id(actor,spec),spec);
    }
    private static final class PowerEngineAbility {
        static String id(LivingEntity actor,PowerCatalog.Step spec){
            String current=com.huntersandgates.platform.PowerEngine.currentAbility();
            return current.isBlank()?actor instanceof ServerPlayer?"kinetic_release":abilityForStep(actor,spec):current;
        }
    }
    /** Shared world operation; the caller retains the player's mana or the NPC's native fatigue rules. */
    public static boolean releaseKinetic(LivingEntity actor, String abilityId, PowerCatalog.Step spec) {
        if (!kineticActor(actor) || !PowerCatalog.get().abilities().containsKey(abilityId)
                || spec == null || !canUseStep(actor, abilityId, spec)) return false;
        State state = state(actor);
        long now = actor.level().getGameTime();
        if (state.kineticReleasing || state.charge.amount(now) < 1) return false;
        Vec3 direction = aim(actor).multiply(1, 0, 1).normalize();
        if (direction.lengthSqr() < 1.0e-8) return false;
        double range = spec.number("range", 5.5);
        int targetLimit = spec.integer("target_limit", 8);
        if (!Double.isFinite(range) || range <= 0 || targetLimit <= 0) return false;
        ServerLevel level = (ServerLevel) actor.level();
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class,
                actor.getBoundingBox().inflate(range), target -> NativeHunterAccess.isValidTarget(actor, target)
                        && actor.distanceToSqr(target) <= range * range
                        && hasLoadedLineOfSight(actor, target)
                        && target.position().subtract(actor.position()).normalize().dot(direction) > .2)
                .stream().sorted(Comparator.comparingDouble((LivingEntity target) -> actor.distanceToSqr(target))
                        .thenComparing(Entity::getUUID)).limit(targetLimit).toList();
        if (targets.isEmpty()) return false;

        state.kineticReleasing = true;
        try {
            // Drain before outgoing damage callbacks. A real counterattack may earn fresh charge;
            // keep that new charge, while denying a recursive release before this action completes.
            double spent = state.charge.discharge(now);
            for (LivingEntity target : targets) {
                if(!kineticActor(actor)||!canUseAbility(actor,abilityId)||!isCurrentSession(actor,state.session))break;
                if (com.huntersandgates.platform.PowerTargets.hit(actor,target,(float)(3+spent*spec.number("damage_per_energy",.65)),spec,abilityId)) {
                    target.knockback(.7, actor.getX() - target.getX(), actor.getZ() - target.getZ());
                }
            }
            for (int i = -5; i <= 5; i++) {
                Vec3 edge = actor.position().add(0, .7, 0).add(direction.yRot(i * .12f).scale(Math.min(5, range)));
                particles(level, ParticleTypes.CRIT, actor.position().add(0, .7, 0), edge, 12);
            }
            level.playSound(null, actor.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                    actor instanceof ServerPlayer ? SoundSource.PLAYERS : SoundSource.NEUTRAL, .8f, 1.1f);
            com.huntersandgates.entity.PowerEffectEntity.spawn(actor, abilityId,
                    com.huntersandgates.entity.PowerEffectEntity.WAVE,
                    actor.position().add(0, .7, 0), actor.position().add(direction), (float) range, 12);
            return true;
        } finally {
            state.kineticReleasing = false;
        }
    }

    public static void lightningMantle(ServerPlayer player) {
        lightningMantle(player,com.huntersandgates.platform.PowerCatalog.get().abilities().get("lightning_mantle").steps().getFirst());
    }
    public static boolean mantleActive(LivingEntity actor){var existing=STATES.get(actor);return existing!=null&&existing.mantleUntil>actor.level().getGameTime()&&eligible(actor,PowerFamily.LIGHTNING);}
    public static void lightningMantle(ServerPlayer player,com.huntersandgates.platform.PowerCatalog.Step spec) {
        if(!canUseStep(player,"lightning_mantle",spec))return;
        clearMantle(player);
        player.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(
                new AttributeModifier(MANTLE, spec.number("movement_speed",.15), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        player.getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(
                new AttributeModifier(MANTLE, spec.number("attack_damage",.20), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        state(player).mantleUntil = player.level().getGameTime() + spec.integer("duration_ticks",160);
        com.huntersandgates.tournament.TournamentSuppression.maintain(player);
        sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, .45f);
    }

    public static boolean arcLightning(ServerPlayer player) {
        return arcLightning(player,com.huntersandgates.platform.PowerCatalog.get().abilities().get("arc_lightning").steps().getFirst());
    }
    public static boolean arcLightning(ServerPlayer player,com.huntersandgates.platform.PowerCatalog.Step spec) {
        if(!canUseStep(player,"arc_lightning",spec))return false;
        LivingEntity first = targetAlongLook(player, spec.number("range",18));
        if (first == null) return false;
        LivingEntity current = first;
        var hit = new java.util.HashSet<java.util.UUID>();
        Vec3 previous = player.getEyePosition();
        for (int chain = 0; chain < spec.integer("jumps",3) && current != null; chain++) {
            hit.add(current.getUUID());
            particles(player.serverLevel(), ParticleTypes.ELECTRIC_SPARK, previous, current.getEyePosition(), 22);
            com.huntersandgates.entity.PowerEffectEntity.spawn(player,com.huntersandgates.entity.PowerEffectEntity.ARC,previous,current.getEyePosition(),.08f,8);
            com.huntersandgates.platform.PowerTargets.hit(player,current,damage(player,(float)spec.number("damage",5))*(float)Math.max(0,1-chain*spec.number("falloff",.2)),spec,"arc_lightning");
            LivingEntity origin = current;
            previous = current.getEyePosition();
            current = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                            current.getBoundingBox().inflate(spec.number("jump_range",4)), target -> !hit.contains(target.getUUID())
                                    && NativeHunterAccess.isValidTarget(player, target) && hasLoadedLineOfSight(origin, target))
                    .stream().min(Comparator.comparingDouble(origin::distanceToSqr)).orElse(null);
        }
        sound(player, SoundEvents.LIGHTNING_BOLT_IMPACT, .5f);
        return true;
    }

    public static LivingEntity targetAlongLook(ServerPlayer player, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 end = blockedEnd(player.serverLevel(), player, start, start.add(player.getLookAngle().scale(range)));
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(start, end).inflate(.8), target -> NativeHunterAccess.isValidTarget(player, target)
                                && hasLoadedLineOfSight(player, target)
                                && target.getBoundingBox().inflate(.4).clip(start, end).isPresent())
                .stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    public static Vec3 blockedEnd(ServerLevel level, Entity context, Vec3 start, Vec3 end) {
        // Vanilla visits every crossed block, including a tiny diagonal sliver at
        // a chunk corner. Every lookup (including shape-neighbor queries) goes
        // through the loaded-only view, never Level.getBlockState/getChunk.
        return new LoadedTerrain(level).clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context)).getLocation();
    }

    /** Exact native collision shapes, with unavailable terrain treated as solid. */
    public static boolean hasLoadedLineOfSight(LivingEntity source, LivingEntity target) {
        if (!(source.level() instanceof ServerLevel level) || target.level() != level) return false;
        Vec3 start = source.getEyePosition();
        Vec3 end = target.getEyePosition();
        return start.distanceToSqr(end) <= 128 * 128
                && new LoadedTerrain(level).clip(new ClipContext(start, end,
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source)).getType() == HitResult.Type.MISS;
    }

    /** Shared read-only native collision view for bounded wide-beam queries.
     * Shape-neighbor reads retain the original loaded-only barrier policy.
     * No chunk requests, world writes, action lease or effects are exposed. */
    public static CollisionGetter loadedTerrainView(ServerLevel level) {
        if(level==null||!level.getServer().isSameThread())
            throw new IllegalStateException("Native terrain reads require the owning server thread");
        return new LoadedTerrain(level);
    }

    /** Whole-volume availability check for a temporary construct or destination. */
    public static boolean isLoadedAndUnobstructed(ServerLevel level, Entity context, AABB box) {
        LoadedTerrain terrain = new LoadedTerrain(level);
        return terrain.areaAvailable(box) && terrain.noCollision(context, box);
    }

    /** Actual block contact immediately below the feet, without changing native ground or movement state. */
    public static boolean hasLoadedBlockSupport(ServerLevel level, Entity context) {
        AABB body = context.getBoundingBox();
        AABB feet = new AABB(body.minX + 1.0e-4, body.minY - 1.0e-3, body.minZ + 1.0e-4,
                body.maxX - 1.0e-4, body.minY + 1.0e-5, body.maxZ - 1.0e-4);
        LoadedTerrain terrain = new LoadedTerrain(level);
        // Refuse embedded placement so an intersecting side wall cannot supply apparent foot support.
        return terrain.areaAvailable(body) && terrain.areaAvailable(feet)
                && !terrain.getBlockCollisions(context, body).iterator().hasNext()
                && terrain.getBlockCollisions(context, feet).iterator().hasNext();
    }

    /** Finds a loaded, supported, unobstructed destination; never generates chunks. */
    public static Vec3 shortcutDestination(ServerPlayer player) {
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (forward.lengthSqr() < .001) return null;
        forward = forward.normalize();
        Vec3 eye = player.getEyePosition();
        Vec3 allowed = blockedEnd(player.serverLevel(), player, eye, eye.add(forward.scale(6)));
        double maxDistance = Math.min(6, eye.distanceTo(allowed) - .4);
        LoadedTerrain terrain = new LoadedTerrain(player.serverLevel());
        for (double distance = maxDistance; distance >= 1; distance -= .5) {
            Vec3 destination = player.position().add(forward.scale(distance));
            BlockPos feet = BlockPos.containing(destination);
            AABB body = player.getBoundingBox().move(destination.subtract(player.position()));
            AABB box = body.deflate(.01);
            if (terrain.areaAvailable(body) && terrain.available(feet.below())
                    && terrain.noCollision(player, box)
                    && !terrain.containsLiquid(box)
                    && terrain.getBlockState(feet.below()).isFaceSturdy(terrain, feet.below(), Direction.UP)) {
                return destination;
            }
        }
        return null;
    }

    public static boolean shortcut(ServerPlayer player) {
        return shortcut(player,null);
    }
    public static boolean shortcut(ServerPlayer player,com.huntersandgates.platform.PowerEngine.StepLease lease) {
        Vec3 destination = shortcutDestination(player);
        if (destination == null) return false;
        if(com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(player,player,destination,lease))return false;
        Vec3 departure=player.position().add(0,1,0);
        player.connection.teleport(destination.x, destination.y, destination.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        // Preserve the original destination, velocity and sound. Use the saved
        // Sans cosmetic only after successful destination validation.
        boolean styled=com.huntersandgates.appearance.AppearanceProfiles.canCustomize(player)
                &&com.huntersandgates.entity.PowerEffectEntity.spawnShortcut(player,departure,
                        destination.add(0,1,0),com.huntersandgates.appearance.AppearanceProfiles.snapshotForCast(player));
        if(!styled)particles(player.serverLevel(),ParticleTypes.PORTAL,departure,destination.add(0,1,0),18);
        sound(player, SoundEvents.ENDERMAN_TELEPORT, .5f);
        return true;
    }

    public static void particles(ServerLevel level, ParticleOptions type, Vec3 start, Vec3 end, int count) {
        for (int i = 0; i <= count; i++) {
            Vec3 point = start.lerp(end, i / (double) count);
            level.sendParticles(type, point.x, point.y, point.z, 1, .015, .015, .015, .01);
        }
    }

    public static void sound(LivingEntity player, net.minecraft.sounds.SoundEvent sound, float volume) {
        ((ServerLevel)player.level()).playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, 1.1f);
    }

    /** Invalidate a non-player cast session and promptly remove its temporary combat effects. */
    public static void clear(LivingEntity actor) {
        com.huntersandgates.platform.extensions.FamilyModules.clearFeedback(actor);
        com.huntersandgates.platform.extensions.FamilyConstructs.clear(actor);
        com.huntersandgates.entity.PowerFormationEntity.clearDefenses(actor);
        com.huntersandgates.families.fire.PowerFieldEntity.clear(actor);
        com.huntersandgates.platform.PowerRuntime.clear(actor);
        if(actor instanceof ServerPlayer player)clearMantle(player);
        State state=STATES.remove(actor);
        // Native/global cleanup invalidates its session but must not reopen a
        // migration pause during source-removal callbacks on this same body.
        // Preserve only the held handles, never the old session or effects.
        if(state!=null&&!state.familyRetirements.isEmpty()){
            var replacement=new State(actor);replacement.familyRetirements.putAll(state.familyRetirements);
            STATES.put(actor,replacement);
        }
        if(state!=null){List.copyOf(state.constructs).forEach(Entity::discard);List.copyOf(state.effects).forEach(Entity::discard);List.copyOf(state.formations).forEach(Entity::discard);List.copyOf(state.fields).forEach(Entity::discard);List.copyOf(state.armaments).forEach(Entity::discard);List.copyOf(state.decoys).forEach(Entity::discard);}
    }

    /** Revoke only skills the current native class/job no longer admits.
     * A valid earned-job source keeps its original session, payment and lifetime
     * when the ordinary class changes. Logout/death/explicit clear still revoke all. */
    public static void refreshClassSkills(ServerPlayer player) {
        if(player==null||!player.server.isSameThread())return;
        com.huntersandgates.platform.extensions.FamilyConstructs.refresh(player);
        com.huntersandgates.platform.PowerRuntime.refreshClassSkills(player);
        State state=STATES.get(player);
        if(state==null)return;
        List.copyOf(state.constructs).stream().filter(e->!canUseAbility(player,e.abilityId())).forEach(Entity::discard);
        List.copyOf(state.effects).stream().filter(e->!canUseAbility(player,e.abilityId())).forEach(Entity::discard);
        List.copyOf(state.formations).stream().filter(e->!canUseAbility(player,e.sourceAbility())).forEach(Entity::discard);
        List.copyOf(state.fields).stream().filter(e->!canUseAbility(player,e.sourceAbility())).forEach(Entity::discard);
        List.copyOf(state.armaments).stream().filter(e->!canUseAbility(player,e.sourceAbility())).forEach(Entity::discard);
        List.copyOf(state.decoys).stream().filter(e->!canUseAbility(player,e.sourceAbility())).forEach(Entity::discard);
        state.constructs.removeIf(Entity::isRemoved);state.effects.removeIf(Entity::isRemoved);
        state.formations.removeIf(Entity::isRemoved);state.fields.removeIf(Entity::isRemoved);
        state.armaments.removeIf(Entity::isRemoved);state.decoys.removeIf(Entity::isRemoved);
        if(state.mantleUntil>0&&!canUseAbility(player,"lightning_mantle"))clearMantle(player);
    }

    /** Called after a committed world-policy update; retain lower-stage effects from the same family. */
    public static void refreshNpcPolicy(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return;
        for (LivingEntity actor : List.copyOf(STATES.keySet())) {
            if(actor.getServer()==server)com.huntersandgates.platform.extensions.FamilyConstructs.refresh(actor);
            if (actor instanceof HunterEntity hunter && hunter.getServer() == server) refreshNpc(hunter);
        }
        com.huntersandgates.platform.PowerRuntime.refreshNpcPolicy(server);
    }

    private static void refreshNpc(HunterEntity hunter) {
        State state = STATES.get(hunter);
        if (state == null) return;
        if (!Objects.equals(state.nativeHunterId,SocietyPowerAccess.identity(hunter).orElse(null))
                || !eligible(hunter, PowerFamily.fromId(state.npcFamily).orElse(null))
                || PowerFamily.KINETIC.id().equals(state.npcFamily) && !canUseAbility(hunter, "kinetic_release")) {
            clear(hunter);
            return;
        }
        List.copyOf(state.constructs).stream().filter(construct -> !canUseAbility(hunter, construct.abilityId()))
                .forEach(Entity::discard);
        List.copyOf(state.effects).stream().filter(effect -> !canUseAbility(hunter, effect.abilityId()))
                .forEach(Entity::discard);
        List.copyOf(state.formations).stream().filter(formation->!canUseAbility(hunter,formation.sourceAbility())).forEach(Entity::discard);
        state.constructs.removeIf(Entity::isRemoved);
        state.effects.removeIf(Entity::isRemoved);
        state.formations.removeIf(Entity::isRemoved);
        List.copyOf(state.fields).stream().filter(field->!canUseAbility(hunter,field.sourceAbility())).forEach(Entity::discard);state.fields.removeIf(Entity::isRemoved);
        List.copyOf(state.armaments).stream().filter(formation->!canUseAbility(hunter,formation.sourceAbility())).forEach(Entity::discard);state.armaments.removeIf(Entity::isRemoved);
        List.copyOf(state.decoys).stream().filter(decoy -> !canUseAbility(hunter, decoy.sourceAbility()))
                .forEach(Entity::discard);
        state.decoys.removeIf(Entity::isRemoved);
    }

    @SubscribeEvent public static void npcTick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof HunterEntity hunter)||hunter.level().isClientSide||EntityDepartureCleanup.pending(hunter))return;
        SocietyPowerAccess.tickNativeDefense(hunter);
        refreshNpc(hunter);
    }

    @SubscribeEvent public static void npcLeaves(EntityLeaveLevelEvent event) {
        if(!event.getLevel().isClientSide && event.getEntity() instanceof HunterEntity hunter) {
            if(hunter.isAlwaysTicking()){clear(hunter);return;}
            // Visibility loss runs inside the native section iterator. Removing a sibling
            // construct here mutates that iterator. Revoke admission now; retire bodies
            // through the shared native departure fence after that iteration has returned.
            State departing = STATES.get(hunter);
            if(departing!=null)departing.retiring = true;
            EntityDepartureCleanup.defer(hunter,EntityDepartureCleanup.Owner.COMBAT,()->{
                // The shared queue coalesces repeated departures of this exact body.
                // Preserve a newer live State, but retire it if a second actual leave
                // marked that newer State before this queued callback could drain.
                State current = STATES.get(hunter);
                if(current!=null&&current.retiring)clear(hunter);
            });
        }
    }

    private static void clearMantle(ServerPlayer player) {
        player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(MANTLE);
        player.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(MANTLE);
        State state = STATES.get(player);
        if (state != null) state.mantleUntil = 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void shieldBlock(LivingShieldBlockEvent event) {
        if (!event.isCanceled() && event.getBlocked() && event.getEntity() instanceof ServerPlayer player) {
            recordGuard(player, event.getBlockedDamage());
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State state = STATES.get(player);
        if (state == null) return;
        if (!player.isAlive() || player.isSpectator()) { clear(player); return; }
        if (state.mantleUntil > 0) {
            if (state.mantleUntil <= player.level().getGameTime() || !eligible(player, PowerFamily.LIGHTNING)) {
                clearMantle(player);
            } else if (player.tickCount % 8 == 0) {
                com.huntersandgates.entity.PowerEffectEntity.spawn(player,com.huntersandgates.entity.PowerEffectEntity.AURA,player.position().add(0,1,0),player.getEyePosition(),1,10);
                player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1,
                        player.getZ(), 5, .3, .65, .3, .02);
            }
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original) clear(original);
        if (event.getEntity() instanceof ServerPlayer replacement) clear(replacement);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { STATES.clear(); }

    /**
     * A read-only terrain view. Collision shapes may inspect neighboring blocks,
     * fluids or block entities, so guarding only the initial ray/feet positions
     * is insufficient. Missing cells are solid and never request generation.
     */
    private static final class LoadedTerrain implements CollisionGetter {
        private final ServerLevel level;

        LoadedTerrain(ServerLevel level) { this.level = level; }

        private LevelChunk chunk(BlockPos position) {
            if (level.isOutsideBuildHeight(position) || !level.getWorldBorder().isWithinBounds(position)) return null;
            return level.getChunkSource().getChunkNow(
                    SectionPos.blockToSectionCoord(position.getX()), SectionPos.blockToSectionCoord(position.getZ()));
        }

        boolean available(BlockPos position) { return chunk(position) != null; }

        boolean areaAvailable(AABB box) {
            if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                    || !level.getWorldBorder().isWithinBounds(box)) return false;
            int minX = SectionPos.blockToSectionCoord((int) Math.floor(box.minX));
            int maxX = SectionPos.blockToSectionCoord((int) Math.floor(Math.nextDown(box.maxX)));
            int minZ = SectionPos.blockToSectionCoord((int) Math.floor(box.minZ));
            int maxZ = SectionPos.blockToSectionCoord((int) Math.floor(Math.nextDown(box.maxZ)));
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (level.getChunkSource().getChunkNow(x, z) == null) return false;
                }
            }
            return true;
        }

        boolean containsLiquid(AABB box) {
            BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
            BlockPos max = BlockPos.containing(Math.nextDown(box.maxX), Math.nextDown(box.maxY), Math.nextDown(box.maxZ));
            for (BlockPos position : BlockPos.betweenClosed(min, max)) {
                if (!getFluidState(position).isEmpty()) return true;
            }
            return false;
        }

        @Override public BlockState getBlockState(BlockPos position) {
            LevelChunk chunk = chunk(position);
            return chunk == null ? Blocks.BARRIER.defaultBlockState() : chunk.getBlockState(position);
        }
        @Override public FluidState getFluidState(BlockPos position) {
            LevelChunk chunk = chunk(position);
            return chunk == null ? Fluids.EMPTY.defaultFluidState() : chunk.getFluidState(position);
        }
        @Override public BlockEntity getBlockEntity(BlockPos position) {
            LevelChunk chunk = chunk(position);
            return chunk == null ? null : chunk.getBlockEntity(position);
        }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
        @Override public WorldBorder getWorldBorder() { return level.getWorldBorder(); }
        @Override public BlockGetter getChunkForCollisions(int chunkX, int chunkZ) {
            // Keep shape-neighbor reads inside this view. Returning a raw chunk
            // would let shapes query Level again at its unloaded boundary.
            return this;
        }
        @Override public List<VoxelShape> getEntityCollisions(Entity context, AABB box) {
            return level.getEntityCollisions(context, box);
        }
    }

    private static final class State {
        final UUID session = UUID.randomUUID();
        final java.util.Map<PowerFamily,UUID> familySessions=new java.util.HashMap<>();
        final java.util.Map<PowerFamily,FamilyRetirement> familyRetirements=new java.util.HashMap<>();
        final java.util.Set<com.huntersandgates.entity.PowerConstructEntity> constructs=java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final java.util.Set<com.huntersandgates.entity.PowerEffectEntity> effects=java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final java.util.Set<com.huntersandgates.entity.PowerFormationEntity> formations=java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final java.util.Set<com.huntersandgates.families.fire.PowerFieldEntity> fields=java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final java.util.Set<com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity> armaments=java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final java.util.Set<com.huntersandgates.entity.PowerDecoyEntity> decoys=java.util.Collections.newSetFromMap(new WeakHashMap<>());
        final KineticCharge charge;
        final String npcFamily;
        final UUID nativeHunterId;
        long mantleUntil;
        long lastGuardTick = Long.MIN_VALUE;
        boolean kineticReleasing;
        boolean retiring;
        State(LivingEntity actor) {
            charge = KineticCharge.standard(actor.level().getGameTime());
            npcFamily=actor instanceof HunterEntity hunter?NpcPowerProfiles.family(hunter).map(PowerFamily::id).orElse(null):null;
            nativeHunterId=actor instanceof HunterEntity hunter?SocietyPowerAccess.identity(hunter).orElse(null):null;
        }
    }
}
