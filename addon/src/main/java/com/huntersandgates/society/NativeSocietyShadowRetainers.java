package com.huntersandgates.society;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchRetainers;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.solocraft.entity.HunterEntity;

/**
 * An NPC retainer is earned from a witnessed hostile defeat on the exact native character.
 * Records persist; deployment bodies belong exclusively to the ordinary paid summon runtime.
 * No player capability, native Ashborn entity tag or second resource ledger is used here.
 */
public final class NativeSocietyShadowRetainers {
    private static final int MAX_WITNESSES = 128, MAX_PENDING = 64, WORK_PER_TICK = 16;
    private record Witness(HunterEntity hunter, SocietyHunterProfile profile, LivingEntity victim,
                           NativeMonarchState.Retainer retainer, long tick) {}
    private record Pending(Witness witness, LivingDeathEvent event) {}
    private static final class World {
        final LinkedHashMap<UUID, Witness> witnesses = new LinkedHashMap<>();
        final LinkedHashMap<UUID, Pending> pending = new LinkedHashMap<>();
    }
    private static final Map<MinecraftServer, World> WORLDS = new IdentityHashMap<>();
    private NativeSocietyShadowRetainers() {}

    public static void beforeDamage(LivingDamageEvent.Pre event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || !(event.getSource().getEntity() instanceof HunterEntity hunter)
                || hunter.level() != level || !victim.isAlive() || victim.isRemoved()
                || level.getEntity(victim.getUUID()) != victim || !eligibleVictim(victim)
                || !NativeHunterAccess.isValidTarget(hunter, victim)) return;
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (!NativeSocietyMonarchAccess.retainerAllowed(hunter, profile)) return;
        var state = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
        if (state.retainers().stream().anyMatch(r -> r.id().equals(victim.getUUID()))) return;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
        var kind = kind(victim, type);
        String name = switch (kind) {
            case GUARD -> "Shadow Guard"; case ARCHER -> "Shadow Archer";
            case SPECTER -> "Shadow Specter"; case BEAST -> "Shadow Beast";
        };
        long now = level.getServer().overworld().getGameTime();
        var record = new NativeMonarchState.Retainer(victim.getUUID(), type,
                name + " " + victim.getUUID().toString().substring(0, 8), kind, now);
        var world = WORLDS.computeIfAbsent(level.getServer(), ignored -> new World());
        if (world.witnesses.size() >= MAX_WITNESSES && !world.witnesses.containsKey(victim.getUUID()))
            world.witnesses.pollFirstEntry();
        world.witnesses.put(victim.getUUID(), new Witness(hunter, profile, victim, record, now));
    }

    private static boolean eligibleVictim(LivingEntity victim) {
        var tags = victim.getPersistentData();
        return victim instanceof Enemy && !(victim instanceof HunterEntity)
                && !(victim instanceof com.huntersandgates.entity.PowerDecoyEntity)
                && !(victim instanceof com.huntersandgates.entity.PowerSummonEntity)
                && !tags.contains("huntersgates_summoner") && !tags.getBoolean("huntersgates_temporary_summon")
                && !tags.getBoolean("huntersgates_mastery_farm");
    }

    private static NativeMonarchState.RetainerKind kind(LivingEntity victim, String type) {
        if (type.equals("minecraft:phantom") || type.equals("minecraft:vex") || type.equals("minecraft:ghast"))
            return NativeMonarchState.RetainerKind.SPECTER;
        if (type.contains("spider") || type.contains("wolf") || type.contains("ant") || type.contains("beast"))
            return NativeMonarchState.RetainerKind.BEAST;
        return victim instanceof RangedAttackMob ? NativeMonarchState.RetainerKind.ARCHER : NativeMonarchState.RetainerKind.GUARD;
    }

    public static void deathPending(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var world = WORLDS.get(level.getServer()); if (world == null) return;
        var witness = world.witnesses.remove(event.getEntity().getUUID());
        if (witness == null || witness.victim() != event.getEntity() || event.getSource().getEntity() != witness.hunter()
                || witness.tick() != level.getServer().overworld().getGameTime() || world.pending.size() >= MAX_PENDING) return;
        world.pending.put(event.getEntity().getUUID(), new Pending(witness, event));
    }

    public static void tick(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return;
        var world = WORLDS.get(server); if (world == null) return;
        long now = server.overworld().getGameTime();
        for (int work = 0; work < WORK_PER_TICK && !world.pending.isEmpty(); work++) {
            var pending = world.pending.pollFirstEntry().getValue();
            var witness = pending.witness(); var event = pending.event();
            // Read cancellation after every native/addon subscriber had its opportunity to rescue the victim.
            if (event.isCanceled() || now < witness.tick() || now - witness.tick() > 20
                    || event.getEntity() != witness.victim() || !witness.victim().isDeadOrDying()
                    || witness.victim().getHealth() > 0 || witness.hunter().level() != witness.victim().level()
                    || !eligibleVictim(witness.victim())) continue;
            NativeSocietyMonarchAccess.recordRetainer(witness.hunter(), witness.profile(), witness.retainer());
        }
        for (int work = 0; work < WORK_PER_TICK && !world.witnesses.isEmpty(); work++) {
            var oldest = world.witnesses.firstEntry();
            if (oldest.getValue().tick() >= now - 1) break;
            world.witnesses.pollFirstEntry();
        }
        if (world.pending.isEmpty() && world.witnesses.isEmpty()) WORLDS.remove(server);
    }

    public static List<MonarchRetainers.Deployment> deployments(HunterEntity hunter, int maximum) {
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (profile == null || maximum < 1 || !NativeSocietyMonarchAccess.identity(hunter.getServer(), profile)
                .filter("shadow"::equals).isPresent()) return List.of();
        var result = new ArrayList<MonarchRetainers.Deployment>();
        for (var retainer : ((NativeGrowthCarrier) (Object) profile).hg$getMonarch().retainers()) {
            String entityType = switch (retainer.kind()) {
                case GUARD, ARCHER -> "minecraft:skeleton"; case SPECTER -> "minecraft:phantom"; case BEAST -> "minecraft:wolf";
            };
            result.add(new MonarchRetainers.Deployment(retainer.id(), entityType, retainer.name(),
                    retainer.kind() == NativeMonarchState.RetainerKind.ARCHER || retainer.kind() == NativeMonarchState.RetainerKind.SPECTER));
            if (result.size() >= Math.min(NativeMonarchState.MAX_RETAINERS, maximum)) break;
        }
        return List.copyOf(result);
    }

    public static void stopped(MinecraftServer server) { WORLDS.remove(server); }
}
