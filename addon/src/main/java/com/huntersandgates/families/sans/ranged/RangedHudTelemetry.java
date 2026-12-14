package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterSkills;

/** Four bounded owner-only observations per native second. No world/entity
 * scan, request, migration, admission, payment, chunk loading or saved write. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedHudTelemetry {
    private static final IdentityHashMap<ServerPlayer,RangedHudSnapshot> SENT=new IdentityHashMap<>();
    private static final java.util.WeakHashMap<ServerPlayer,Integer> WARNED=new java.util.WeakHashMap<>();
    private RangedHudTelemetry(){}

    /** Private, on demand. Do not start a session, refresh a timer or infer
     * that a skill can be used merely because a cooldown has ended. */
    public static String gateCooldowns(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread()||owner.getAbilities().instabuild
                ||!RangedPlayerSessions.alreadyReady(owner)||!JudgmentAwakening.awakened(owner))return "";
        try {
            return com.huntersandgates.assessment.GateCombatReadiness.judgmentTimers(
                    learnedTicks(owner,RangedLegacyRoutes.Destination.GASTER_DOMINION),
                    learnedTicks(owner,RangedLegacyRoutes.Destination.BONE_DOMINION),
                    learnedTicks(owner,RangedLegacyRoutes.Destination.SOUL_GRAVITY),
                    learnedTicks(owner,RangedLegacyRoutes.Destination.SHORTCUT),
                    learnedTicks(owner,RangedLegacyRoutes.Destination.AUTOMATIC_EVASION));
        }catch(IllegalStateException|IllegalArgumentException unavailable){
            return "Judgment cooldowns could not be verified.";
        }
    }
    private static int learnedTicks(ServerPlayer owner,RangedLegacyRoutes.Destination group){
        for(String id:RangedLegacyRoutes.legacyIds()){
            if(RangedLegacyRoutes.route(id).orElseThrow().destination()!=group)continue;
            var ability=PowerCatalog.get().abilities().get(id);
            if(ability!=null&&HunterSkills.hasLearned(owner,ability.name()))
                return RangedNativeCooldownMigration.currentGroupRemaining(owner,group.canonicalRoot);
        }
        return 0;
    }
    static Optional<RangedHudSnapshot> observe(ServerPlayer owner){
        var session=com.huntersandgates.monarch.input.MonarchInputHost.rangedDisplaySession(owner);
        if(session.isEmpty())return Optional.empty();
        var runtime=RangedCombatRuntime.observed(owner).orElse(null);
        if(runtime==null)return Optional.empty();
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null)return Optional.empty();
        var occupied=runtime.capacity().occupied();
        var limits=RangedEarnedDevelopment.limits(owner,RangedEarnedDevelopment.current(owner));
        var recovery=RangedNativeRecovery.snapshot(owner).orElse(null);
        boolean recovered=recovery!=null&&recovery.current(owner)&&recovery.completeRecoveryWindow();
        var net=recovery==null?java.util.OptionalDouble.empty():recovery.observedManaChangeLastSecond();
        int dodgeTicks=RangedNativeCooldownMigration.currentGroupRemaining(owner,"sans_emergency_shortcut");
        boolean learned=RangedLegacyRoutes.legacyIds().stream()
                .filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION)
                .map(id->PowerCatalog.get().abilities().get(id)).anyMatch(a->a!=null&&HunterSkills.hasLearned(owner,a.name()));
        String dodge=!learned?"SKILL_REQUIRED":dodgeTicks>0?"COOLDOWN":!runtime.evasionAvailable()?"RECOVERING"
                :!RangedShortcutPlanning.motionReady(owner)?"ACTION_LOCK":"RECOVERY_READY";
        // Only an already selected, loaded and presently visible lawful body
        // is considered. Never send its name, UUID, job, species or location.
        UUID focus=runtime.observedFocus().orElse(null);LivingEntity target=null;
        if(focus!=null&&owner.serverLevel().getEntity(focus) instanceof LivingEntity body
                &&body.isAlive()&&!body.isRemoved()&&!body.isInvisible()&&owner.distanceToSqr(body)<=128*128
                &&owner.serverLevel().isPositionEntityTicking(body.blockPosition())
                &&RangedHostility.allowed(owner,body,true)&&PowerCombat.hasLoadedLineOfSight(owner,body))target=body;
        double karma=target==null?0:RangedKarma.observe(owner,target).map(RangedKarma.Observation::marks).orElse(0.0);
        var manifestation=RangedManifestationController.observe(owner).filter(RangedManifestationController.Observation::active).orElse(null);
        String intensity=manifestation==null?manifestationState(owner)
                :RangedManifestationController.observedIntensity(owner).map(Enum::name).orElse("UNOBSERVED");
        var trial=RangedLastJudgmentTrial.observe(owner).filter(s->s.step().equals("COMBAT")&&s.originalBodyPresent()).orElse(null);
        var gasters=runtime.observedGasters();
        return Optional.of(new RangedHudSnapshot(owner.getUUID(),session.orElseThrow(),owner.level().dimension().location().toString(),
                owner.server.getTickCount(),true,occupied.blasters(),limits.blasters(),occupied.bones(),limits.bones(),occupied.pending(),
                choices.gaster().formation().name(),choices.gaster().firing().name(),choices.gaster().type().name(),
                choices.bones().pattern().name(),choices.gravity().action().name(),runtime.spending().name(),
                combined(gasters,RangedGasterController.SelectionObservation::formation),combined(gasters,RangedGasterController.SelectionObservation::firing),
                combined(gasters,RangedGasterController.SelectionObservation::type),gasters.stream().mapToInt(RangedGasterController.SelectionObservation::quantity).sum(),
                net.isPresent(),net.orElse(0),recovered,recovered?recovery.baseRecoveredLastSecond():0,recovered?recovery.stageRecoveredLastSecond():0,
                dodge,dodgeTicks,choices.automaticDodge(),target!=null,karma,intensity,manifestation==null?null:manifestation.source(),
                authority(owner,RangedAuthorityRules.Mode.DOMAIN),authority(owner,RangedAuthorityRules.Mode.GATE),verdict(owner),trial==null?null:trial.attempt(),
                HunterMana.maximum(owner)));
    }
    private static String combined(List<RangedGasterController.SelectionObservation> rows,java.util.function.Function<RangedGasterController.SelectionObservation,String> field){
        if(rows.isEmpty())return "UNOBSERVED";String first=field.apply(rows.getFirst());return rows.stream().allMatch(row->first.equals(field.apply(row)))?first:"MIXED";
    }
    private static boolean learned(ServerPlayer owner,String root){
        var a=PowerCatalog.get().abilities().get(root);return a!=null&&HunterSkills.hasLearned(owner,a.name());
    }
    private static String manifestationState(ServerPlayer owner){
        if(!RangedManifestationEligibility.qualified(owner))
            return JudgmentAwakening.awakened(owner)?"UNAVAILABLE":"JOB_REQUIRED";
        var a=PowerCatalog.get().abilities().get(RangedManifestationRules.ROOT);
        if(!RangedManifestationEligibility.available(owner,a))return "UNAVAILABLE";
        return learned(owner,RangedManifestationRules.ROOT)?"IDLE":"SKILL_REQUIRED";
    }
    private static String authority(ServerPlayer owner,RangedAuthorityRules.Mode mode){
        if(RangedAuthorityController.observe(owner,mode).filter(RangedAuthorityController.Observation::active).isPresent()){
            if(mode==RangedAuthorityRules.Mode.DOMAIN)return switch(RangedAuthorityController.paidHallTier(owner)){
                case 1->"ACTIVE_I";case 2->"ACTIVE_II";case 3->"ACTIVE_III";default->"ACTIVE";
            };
            return "ACTIVE";
        }
        String root=mode.destination.canonicalRoot;var a=PowerCatalog.get().abilities().get(root);
        if(!RangedLastJudgmentQualification.permits(owner,mode)){
            if(JudgmentAwakening.awakened(owner))
                return mode==RangedAuthorityRules.Mode.DOMAIN?"COMPLETE_REQUIRED":"PARTIAL_REQUIRED";
            return "TRIAL_REQUIRED";
        }
        if(!RangedAuthorityEligibility.available(owner,a))return "UNAVAILABLE";
        if(!learned(owner,root))return "SKILL_REQUIRED";
        return RangedNativeCooldownMigration.currentGroupRemaining(owner,root)>0?"COOLDOWN":"IDLE";
    }
    private static String verdict(ServerPlayer owner){
        String root=RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot;var a=PowerCatalog.get().abilities().get(root);
        if(RangedLastJudgmentQualification.earnedStage(owner).filter(stage->stage==com.huntersandgates.policy.AuthorityLedger.Stage.COMPLETE).isEmpty())return "COMPLETE_REQUIRED";
        if(!RangedVerdictEligibility.available(owner,a))return "UNAVAILABLE";
        if(!learned(owner,root))return "SKILL_REQUIRED";
        return RangedNativeCooldownMigration.currentGroupRemaining(owner,root)>0?"COOLDOWN":"IDLE";
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();if(server.getTickCount()<0||server.getTickCount()%5!=0)return;
        for(var owner:server.getPlayerList().getPlayers()){
            if(!owner.connection.hasChannel(RangedHudPacket.TYPE.id()))continue;
            RangedHudSnapshot state=null;
            try{state=observe(owner).orElse(null);}
            catch(RuntimeException|LinkageError unavailable){
                // A display failure cannot take down native gameplay. Keep the
                // actual error once per minute and withdraw the stale readout.
                int now=server.getTickCount();var last=WARNED.get(owner);
                if(last==null||now<last||now-last>=1200){WARNED.put(owner,now);
                    System.getLogger(RangedHudTelemetry.class.getName()).log(System.Logger.Level.WARNING,"Sans HUD observation unavailable",unavailable);}
            }
            if(state!=null){PacketDistributor.sendToPlayer(owner,new RangedHudPacket(state));SENT.put(owner,state);}
            else{var previous=SENT.remove(owner);if(previous!=null)PacketDistributor.sendToPlayer(owner,new RangedHudPacket(
                    previous.unavailable(server.getTickCount(),owner.level().dimension().location().toString())));}
        }
        SENT.keySet().removeIf(owner->owner.server==server&&server.getPlayerList().getPlayer(owner.getUUID())!=owner);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer owner){SENT.remove(owner);WARNED.remove(owner);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){SENT.keySet().removeIf(owner->owner.server==event.getServer());WARNED.keySet().removeIf(owner->owner.server==event.getServer());}
}
