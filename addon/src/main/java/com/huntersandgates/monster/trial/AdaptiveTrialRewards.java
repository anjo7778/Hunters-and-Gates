package com.huntersandgates.monster.trial;

import com.huntersandgates.HuntersGates;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.solocraft.dungeon.runtime.DungeonEncounterRuntime;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

/** Exact practice denials. The original owners still run combat, costs, death, cleanup, completion, return and pruning. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class AdaptiveTrialRewards {
    private static final StackWalker CALLER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    public static boolean practicePlayer(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && AdaptiveTrialRuntime.boundInstance(player).filter(AdaptiveTrialRuntime::isTrial).isPresent();
    }

    /** Also works after native untracking/removal; requiring a live tracked set here would reopen reward paths at death. */
    public static boolean practiceTarget(Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof ServerPlayer
                || !(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return false;
        return AdaptiveTrialMobExclusion.identifies(entity.getPersistentData().get(AdaptiveTrialMobExclusion.KEY), entity.getUUID())
                || AdaptiveTrialRuntime.boundInstance(entity).filter(AdaptiveTrialRuntime::isTrial).isPresent();
    }

    public static boolean practiceParticipantOrTarget(LivingEntity entity) {
        return entity instanceof ServerPlayer player ? practicePlayer(player) : practiceTarget(entity);
    }

    /** Runs after the actual original activate -> trackMob call, never from a claimed death or a raw NBT receipt. */
    public static void tracked(ServerLevel level, DungeonInstanceSavedData.Instance instance,
                               DungeonInstanceSavedData.EncounterState encounter, Mob body, UUID tracked, boolean success) {
        if (!success || level == null || !level.getServer().isSameThread() || !AdaptiveTrialRuntime.isTrial(instance) || encounter == null
                || body == null || body.getType() != EntityType.VINDICATOR || !body.getUUID().equals(tracked)
                || level.getEntity(tracked) != body || body.level() != level
                || DungeonInstanceSavedData.get(level).getInstance(instance.id()).orElse(null) != instance
                || instance.encounter(encounter.key()).orElse(null) != encounter || !encounter.trackedMobs().contains(tracked)
                || !instance.id().toString().equals(body.getPersistentData().getString("slr_dungeon_instance"))
                || !encounter.key().equals(body.getPersistentData().getString("slr_dungeon_encounter"))
                || !body.getPersistentData().getBoolean("slr_dungeon_spawned")
                || !CALLER.walk(frames -> frames.limit(24).anyMatch(frame -> frame.getDeclaringClass() == DungeonEncounterRuntime.class
                    && frame.getMethodName().equals("activate")))) return;
        var tag = body.getPersistentData();
        if (!tag.contains(AdaptiveTrialMobExclusion.KEY))
            tag.put(AdaptiveTrialMobExclusion.KEY, new AdaptiveTrialMobExclusion(tracked, instance.id()).encode());
        tag.putBoolean("huntersgates_mastery_farm", true);
    }

    @SubscribeEvent public static void loaded(EntityJoinLevelEvent event) {
        if (practiceTarget(event.getEntity())) event.getEntity().getPersistentData().putBoolean("huntersgates_mastery_farm", true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void drops(LivingDropsEvent event) {
        if (practiceTarget(event.getEntity())) { event.getDrops().clear(); event.setCanceled(true); }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void experience(LivingExperienceDropEvent event) {
        if (practiceTarget(event.getEntity())) event.setDroppedExperience(0);
    }
    private AdaptiveTrialRewards() {}
}
