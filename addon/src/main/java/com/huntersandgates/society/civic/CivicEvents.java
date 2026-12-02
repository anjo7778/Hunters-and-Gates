package com.huntersandgates.society.civic;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState.Offense;
import com.huntersandgates.society.civic.CivicState.Source;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.GuildPermission;
import com.nexshey.huntersociety.guild.GuildPermissionManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildSavedData;

/** Observation only: never cancels damage, creates offenses from traits, or reveals an unseen/private power. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class CivicEvents {
    private record PendingBreak(ResourceKey<Level> dimension, BlockPos position, BlockState previous,
                                UUID actor, UUID event, int country, long tick, List<UUID> witnesses) {}
    private static final Map<MinecraftServer, List<PendingBreak>> BREAKS = new WeakHashMap<>();
    private CivicEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void construct(EntityJoinLevelEvent event) {
        if (!ModList.get().isLoaded("hunter_society") || !(event.getLevel() instanceof ServerLevel level)
                || !level.dimension().equals(Level.OVERWORLD)) return;
        Entity effect = event.getEntity();
        if (!(effect instanceof PowerConstructEntity) && !(effect instanceof PowerDecoyEntity)) return;
        var services = SocietyServices.state(level.getServer());
        var countries = CountryServer.data(level.getServer());
        if (services == null || services.civic().crimeIntensity() == 0 || !countries.healthy()) return;
        int country = countries.state().countryAt(effect.getX(), effect.getZ()); if (country < 0) return;
        LivingEntity owner = null;
        if (effect instanceof PowerDecoyEntity decoy && level.getEntity(decoy.ownerId()) instanceof LivingEntity living) owner = living;
        if (effect instanceof PowerConstructEntity construct) {
            // Only nearby visible casters are discoverable; remote/unobserved ownership is not queried globally.
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, effect.getBoundingBox().inflate(32))) {
                if (construct.ownedBy(candidate)) { owner = candidate; break; }
            }
        }
        if (owner == null) return;
        if (com.huntersandgates.tournament.TournamentService.participating(owner)) return;
        UUID subject = identity(level, owner); if (subject == null) return;
        boolean emergency = nearbyHostile(level, owner);
        // One coordinated wall/formation is one public incident, not one charge per spawned construct.
        UUID incident = CivicState.derived(subject, "public_power", level.getGameTime() / 100);
        for (UUID witness : witnesses(level, owner, effect.position()))
            CivicService.observedPublicPower(level.getServer(), incident, subject, witness, country, emergency);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void breakBlock(BlockDropsEvent event) {
        if (!ModList.get().isLoaded("hunter_society") || !(event.getBreaker() instanceof ServerPlayer player)) return;
        ServerLevel level=event.getLevel();if(!level.dimension().equals(Level.OVERWORLD))return;
        var server = level.getServer(); var services = SocietyServices.state(server); var countries = CountryServer.data(server);
        if (services == null || services.civic().crimeIntensity() == 0 || !countries.healthy()) return;
        int country = countries.state().countryAt(event.getPos().getX(), event.getPos().getZ());
        if (country < 0 || !services.civic().law(country).protectProperty()) return;
        HunterSocietySavedData data = SocietyServices.nativeData(server);
        boolean unauthorizedProperty = false;
        for (var hq : data.allHeadquarters()) {
            // A real explicitly surveyed native HQ territory is ownership evidence. General country terrain is not.
            if (!hq.hasTerritory() || !level.dimension().location().toString().equals(hq.dimension) || !hq.containsTerritory(event.getPos())) continue;
            var guild = GuildSavedData.get(server.overworld()).getGuild(hq.guildId);
            if (guild == null || guild.canAccess(player.getUUID())
                    || GuildPermissionManager.can(player, guild, data.getPlayerProfile(player.getUUID()), GuildPermission.MANAGE_HQ)) continue;
            unauthorizedProperty = true; break;
        }
        if (!unauthorizedProperty) return;
        List<UUID> witnesses = witnesses(level, player, Vec3.atCenterOf(event.getPos())); if (witnesses.isEmpty()) return;
        List<PendingBreak> pending = BREAKS.computeIfAbsent(server, ignored -> new ArrayList<>());
        if (pending.size() >= 256) return;
        UUID eventId = CivicState.derived(player.getUUID(), "property:" + event.getPos().asLong(), level.getGameTime());
        pending.add(new PendingBreak(level.dimension(), event.getPos().immutable(), event.getState(), player.getUUID(),
                eventId, country, level.getGameTime(), witnesses));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void committedBreaks(ServerTickEvent.Post event) {
        var server = event.getServer(); List<PendingBreak> pending = BREAKS.get(server); if (pending == null) return;
        for (var iterator = pending.iterator(); iterator.hasNext();) {
            PendingBreak damage = iterator.next(); ServerLevel level = server.getLevel(damage.dimension());
            if (level == null || level.getGameTime() > damage.tick() + 20) { iterator.remove(); continue; }
            if (level.getGameTime() <= damage.tick()) continue;
            iterator.remove();
            // Actual breaker comes from the committed drop event, not an earlier cancellable break attempt.
            // No forced chunk loading, no offense for a failed removal or unchanged block.
            if (!level.hasChunkAt(damage.position()) || level.getBlockState(damage.position()).equals(damage.previous())) continue;
            for (UUID witness : damage.witnesses()) CivicService.observedOffense(server, damage.event(), damage.actor(), witness,
                    damage.country(), Offense.PROPERTY_DAMAGE, Source.WITNESS);
        }
        if (pending.isEmpty()) BREAKS.remove(server);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { BREAKS.remove(event.getServer()); }

    static UUID identity(ServerLevel level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) return player.getUUID();
        if (entity instanceof HunterEntity hunter && HunterPresenceManager.isSocietyCombatant(hunter)) {
            var profile = HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()), hunter);
            return profile == null ? null : profile.hunterId;
        }
        return null;
    }
    static List<UUID> witnesses(ServerLevel level, LivingEntity actor, Vec3 occurrence) {
        var observed = new ArrayList<UUID>();
        for (LivingEntity witness : level.getEntitiesOfClass(LivingEntity.class, actor.getBoundingBox().inflate(24))) {
            if (observed.size() >= 8) break;
            if (witness == actor || !witness.isAlive() || witness.distanceToSqr(occurrence) > 24 * 24 || !witness.hasLineOfSight(actor)) continue;
            var hit = level.clip(new ClipContext(witness.getEyePosition(), occurrence, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, witness));
            if (hit.getLocation().distanceToSqr(occurrence) > 2.5) continue;
            UUID id = identity(level, witness); if (id != null && !observed.contains(id)) observed.add(id);
        }
        return List.copyOf(observed);
    }
    private static boolean nearbyHostile(ServerLevel level, LivingEntity actor) {
        LivingEntity recent=actor.getLastHurtByMob();
        if(recent!=null&&recent.isAlive()&&actor.tickCount-actor.getLastHurtByMobTimestamp()>=0
                &&actor.tickCount-actor.getLastHurtByMobTimestamp()<=100&&recent.distanceToSqr(actor)<=32*32)return true;
        for (Mob threat : level.getEntitiesOfClass(Mob.class, actor.getBoundingBox().inflate(16)))
            if (threat.isAlive() && threat.getTarget() == actor && actor.hasLineOfSight(threat)) return true;
        return false;
    }
}
