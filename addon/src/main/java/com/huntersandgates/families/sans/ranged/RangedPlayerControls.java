package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.power.PowerCombat;
import java.util.Comparator;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.solocraft.api.skill.*;

/** Actual native player intent dispatch. Unsupported actions remain explicit
 * refusals; they never fall back to a retired legacy shield/army/authority. */
public final class RangedPlayerControls {
    private record Notice(int tick,String reason){}
    private static final WeakHashMap<ServerPlayer,Notice> NOTICES=new WeakHashMap<>();
    private RangedPlayerControls(){}
    public static boolean editable(RangedWheelFields field){return field==RangedWheelFields.FORMATION||field==RangedWheelFields.FIRING||field==RangedWheelFields.BONES||field==RangedWheelFields.GRAVITY||field==RangedWheelFields.UTILITY||field==RangedWheelFields.AUTHORITY;}
    public static void feedback(ServerPlayer p,String reason){
        if(p==null||!p.server.isSameThread()||reason==null||reason.isBlank())return;
        int tick=p.server.getTickCount();var old=NOTICES.get(p);
        if(old!=null&&tick>=old.tick()&&tick-old.tick()<20&&old.reason().equals(reason))return;
        NOTICES.put(p,new Notice(tick,reason));p.displayClientMessage(Component.literal(reason),true);
    }
    public static void intent(ServerPlayer p,MonarchInputArbiter.Intent intent){
        var runtime=RangedCombatRuntime.current(p).orElse(null);if(runtime==null)return;
        switch(intent.action()){
            case PRIMARY_CAST->{
                if(intent.kind()!=MonarchInputArbiter.Kind.HOLD_BEGIN)return;
                if(RangedNativeCooldownMigration.currentGroupRemaining(p,"gaster_blaster")>0)return;
                var roots=new java.util.ArrayList<String>();roots.add("gaster_blaster");
                RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals("gaster_blaster")
                        &&RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION).sorted().forEach(roots::add);
                var ability=roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                if(ability==null){feedback(p,"Learn an available native Gaster skill before casting.");return;}
                HunterAbilityRegistry.cast(p,ability.name());
            }
            case PERSISTENT->{
                if(intent.kind()!=MonarchInputArbiter.Kind.PRESS)return;
                var existing=runtime.persistentGaster();
                if(existing!=null){existing.togglePause();feedback(p,existing.paused()?"Gaster deployment paused; paid charges finish.":"Gaster deployment resumed.");return;}
                var choices=RangedPreferencesStore.read(p).preferences().orElse(null);
                if(choices==null)return;
                if(RangedNativeCooldownMigration.currentGroupRemaining(p,"gaster_blaster")>0)return;
                var ability=learnedGaster(p);if(ability==null){feedback(p,"Learn an available native Gaster skill before deploying.");return;}
                RangedGasterIntent.invoke(p,()->HunterAbilityRegistry.cast(p,ability.name()));
            }
            case RECALL->{
                if(intent.kind()==MonarchInputArbiter.Kind.DISMISS_ALL){runtime.dismissGasters();feedback(p,"Gaster groups dismissed.");}
                else if(intent.kind()==MonarchInputArbiter.Kind.TAP){
                    var group=runtime.persistentGaster();if(group!=null&&group.recall())feedback(p,"Gaster recall requested; the paid charge finishes before return.");
                }
            }
            case SECONDARY_CAST->{
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP)return;
                var destination=RangedLegacyRoutes.Destination.BONE_DOMINION;String root=destination.canonicalRoot;
                if(RangedNativeCooldownMigration.currentGroupRemaining(p,root)>0)return;
                var roots=new java.util.ArrayList<String>();roots.add(root);
                RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(root)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==destination).sorted().forEach(roots::add);
                var ability=roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                if(ability==null){feedback(p,"Learn an available native Bone Dominion skill before casting.");return;}
                HunterAbilityRegistry.cast(p,ability.name());
            }
            case CONTROL->{
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP)return;
                var destination=RangedLegacyRoutes.Destination.SOUL_GRAVITY;String root=destination.canonicalRoot;
                if(RangedNativeCooldownMigration.currentGroupRemaining(p,root)>0)return;
                var roots=new java.util.ArrayList<String>();roots.add(root);
                RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(root)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==destination).sorted().forEach(roots::add);
                var ability=roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                if(ability==null){feedback(p,"Learn an available native soul/gravity skill before casting.");return;}
                HunterAbilityRegistry.cast(p,ability.name());
            }
            case MOBILITY->{
                if(intent.kind()==MonarchInputArbiter.Kind.BEGIN_PRECISION){feedback(p,"Aim at a safe loaded landing point, then release for personal Shortcut.");return;}
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP&&intent.kind()!=MonarchInputArbiter.Kind.COMMIT_PRECISION)return;
                var destination=RangedLegacyRoutes.Destination.SHORTCUT;String root=destination.canonicalRoot;
                if(RangedNativeCooldownMigration.currentGroupRemaining(p,root)>0)return;
                var roots=new java.util.ArrayList<String>();roots.add(root);
                RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(root)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==destination).sorted().forEach(roots::add);
                var ability=roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                if(ability==null){feedback(p,"Learn an available native personal Shortcut before moving.");return;}
                var mode=intent.kind()==MonarchInputArbiter.Kind.COMMIT_PRECISION?RangedMobilityIntent.Mode.PRECISE:RangedMobilityIntent.Mode.QUICK;
                RangedMobilityIntent.invoke(p,mode,()->HunterAbilityRegistry.cast(p,ability.name()));
            }
            case UTILITY->{
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP)return;
                var choices=RangedPreferencesStore.read(p).preferences().orElse(null);if(choices==null)return;
                if(choices.utility()==RangedPreferences.Utility.PRESENCE){
                    if(JudgmentAwakening.awakened(p))JudgmentControl.select(p,JudgmentControl.nextMode(JudgmentControl.mode(p)));
                    else feedback(p,RangedPresence.cycle(p));
                    return;
                }
                if(choices.utility()==RangedPreferences.Utility.RESISTANCE){
                    feedback(p,RangedSovereignResistance.active(p)
                            ?"Passive resistance reduces incoming Judgment gravity and Verdict. Paid Manifestation strengthens it."
                            :JudgmentAwakening.awakened(p)?"Earn Monarch mastery to unlock Sovereign Resistance. See /hunterjudgment status.":"Sovereign Resistance unlocks after Soul Warden Job Change.");return;
                }
                if(choices.utility()==RangedPreferences.Utility.EYE){
                    var existing=runtime.awakenedEye();
                    if(existing!=null){existing.discard();feedback(p,"Awakened Eye ended; passive warnings remain.");return;}
                    var ability=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.KARMA.canonicalRoot);
                    if(ability==null||!HunterSkills.hasLearned(p,ability.name())||!PowerEvolution.canUse(p,ability)){
                        feedback(p,"Passive Eye warnings are available. Learn and qualify for native Karmic Retribution to awaken the paid Eye.");return;
                    }
                    if(RangedEyeIntent.invoke(p,()->HunterAbilityRegistry.cast(p,ability.name()))&&RangedCombatRuntime.supportsPaidAwakenedEye(p))
                        feedback(p,"Awakened Eye active; surrounding warnings consume mana.");
                    else feedback(p,"Awakened Eye could not activate.");
                    return;
                }
                if(choices.utility()!=RangedPreferences.Utility.LEVITATION){feedback(p,"This Judgment utility is not available yet.");return;}
                var existing=runtime.personalFlight();
                if(existing!=null){existing.discard();feedback(p,"Personal levitation ended.");return;}
                var ability=PowerCatalog.get().abilities().get("sans_soul_levitation");
                if(ability==null||!HunterSkills.hasLearned(p,ability.name())||!PowerEvolution.canUse(p,ability)){
                    if(ability!=null&&!com.huntersandgates.families.sans.SansRoadmapRules.eligible(p,ability)){
                        int level=com.huntersandgates.families.sans.SansQualification.effectiveLevel(p,
                                com.huntersandgates.families.sans.SansRoadmapRules.level(ability.id()));
                        feedback(p,"Soul Levitation requires level "+level+" and Expert mastery.");return;
                    }
                    if(ability!=null&&!HunterSkills.hasLearned(p,ability.name())&&PowerEvolution.canUse(p,ability)){
                        runtime.requestLevitationStudy();
                        feedback(p,"Learning Soul Levitation. Wait one second, then tap Utility again to activate it.");return;
                    }
                    feedback(p,"Soul Levitation is unavailable in your current state.");return;
                }
                HunterAbilityRegistry.cast(p,ability.name());
            }
            case AUTHORITY->{
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP)return;
                var choices=RangedPreferencesStore.read(p).preferences().orElse(null);if(choices==null)return;
                if(choices.authority()==RangedPreferences.Authority.GATE){
                    if(!RangedGatePlanning.qualified(p)){feedback(p,JudgmentAwakening.awakened(p)?"Gate of Judgment needs Partial Authority. See /hunterjudgment status.":"Gate of Judgment requires earned Authority after the Last Judge.");return;}
                    if(runtime.gate()!=null){feedback(p,"Gate of Judgment is already firing.");return;}
                    var group=RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT;
                    if(RangedNativeCooldownMigration.currentGroupRemaining(p,group.canonicalRoot)>0){feedback(p,"Gate of Judgment is recovering.");return;}
                    var ability=java.util.stream.Stream.concat(java.util.stream.Stream.of(group.canonicalRoot),
                            RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(group.canonicalRoot)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==group).sorted())
                            .map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                    if(ability==null){feedback(p,"Learn Gate of Judgment first.");return;}
                    HunterAbilityRegistry.cast(p,ability.name());return;
                }
                if(choices.authority()==RangedPreferences.Authority.DOMAIN){
                    var active=runtime.hall();
                    if(active!=null){active.discard();feedback(p,"Judgment Hall ended.");return;}
                    if(!RangedManifestPlanning.hallQualified(p)){feedback(p,JudgmentAwakening.awakened(p)?"Judgment Hall needs Complete Authority. See /hunterjudgment status.":"Judgment Hall requires earned Judgment Authority after the Last Judge.");return;}
                    var group=RangedLegacyRoutes.Destination.JUDGMENT_HALL;
                    if(RangedNativeCooldownMigration.currentGroupRemaining(p,group.canonicalRoot)>0){feedback(p,"Judgment Hall is recovering.");return;}
                    var ability=java.util.stream.Stream.concat(java.util.stream.Stream.of(group.canonicalRoot),
                            RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(group.canonicalRoot)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==group).sorted())
                            .map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                    if(ability==null){feedback(p,"Learn Judgment Hall before activating it.");return;}
                    if(HunterAbilityRegistry.cast(p,ability.name())&&runtime.hall()!=null&&runtime.hall().paidHall(p)!=null)
                        feedback(p,"Judgment Hall anchored. Stay within 16 blocks. Tap again to end it.");
                    return;
                }
                if(choices.authority()==RangedPreferences.Authority.MANIFESTATION){
                    var active=runtime.manifestation();
                    if(active!=null){active.discard();feedback(p,"Manifestation ended.");return;}
                    if(!RangedSovereignResistance.active(p)){feedback(p,JudgmentAwakening.awakened(p)?"Earn Monarch mastery to unlock Manifestation. See /hunterjudgment status.":"Complete Soul Warden Job Change to unlock Manifestation.");return;}
                    var group=RangedLegacyRoutes.Destination.MANIFESTATION;
                    if(RangedNativeCooldownMigration.currentGroupRemaining(p,group.canonicalRoot)>0){feedback(p,"Manifestation is recovering.");return;}
                    var ability=java.util.stream.Stream.concat(java.util.stream.Stream.of(group.canonicalRoot),
                            RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(group.canonicalRoot)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==group).sorted())
                            .map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                    if(ability==null){feedback(p,"Learn Manifestation before activating it.");return;}
                    if(HunterAbilityRegistry.cast(p,ability.name())&&RangedCombatRuntime.paidManifestIntensity(p)>0)
                        feedback(p,"Manifestation active. Tap again to end it.");
                    return;
                }
                if(choices.authority()!=RangedPreferences.Authority.FINAL_VERDICT){feedback(p,"This selected Judgment Authority is not available yet.");return;}
                if(!RangedVerdictPlanning.qualified(p)){feedback(p,JudgmentAwakening.awakened(p)?"Final Verdict needs Complete Authority. See /hunterjudgment status.":"Final Verdict is not available yet. Its earned Complete Authority path is not ready; legacy skills do not grant it.");return;}
                var destination=RangedLegacyRoutes.Destination.FINAL_VERDICT;String root=destination.canonicalRoot;
                if(RangedNativeCooldownMigration.currentGroupRemaining(p,root)>0)return;
                var roots=new java.util.ArrayList<String>();roots.add(root);
                RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals(root)&&RangedLegacyRoutes.route(id).orElseThrow().destination()==destination).sorted().forEach(roots::add);
                var ability=roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
                if(ability==null){feedback(p,"Learn an available native Final Verdict skill before requesting Judgment.");return;}
                HunterAbilityRegistry.cast(p,ability.name());
            }
            case EMERGENCY->{
                if(intent.kind()!=MonarchInputArbiter.Kind.PRESS)return;
                var ability=learnedEvasion(p);
                if(ability!=null)HunterAbilityRegistry.cast(p,ability.name());
                else feedback(p,"Learn an available native evasion skill before requesting an emergency dodge.");
            }
            case FOCUS->focus(p,runtime);
            default->feedback(p,"This redesigned Sans action is not available yet.");
        }
    }
    private static PowerCatalog.Ability learnedGaster(ServerPlayer p){
        var roots=new java.util.ArrayList<String>();roots.add("gaster_blaster");
        RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals("gaster_blaster")&&RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION).sorted().forEach(roots::add);
        return roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
    }
    static PowerCatalog.Ability learnedEvasion(ServerPlayer p){
        var roots=new java.util.ArrayList<String>();roots.add("sans_emergency_shortcut");
        RangedLegacyRoutes.legacyIds().stream().filter(id->!id.equals("sans_emergency_shortcut")&&RangedLegacyRoutes.route(id).orElseThrow().destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION).sorted().forEach(roots::add);
        return roots.stream().map(id->PowerCatalog.get().abilities().get(id)).filter(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a)).findFirst().orElse(null);
    }
    private static void focus(ServerPlayer p,RangedCombatRuntime runtime){
        if(runtime.focus().isPresent()){runtime.focus(null);feedback(p,"Gaster focus cleared.");return;}
        var from=p.getEyePosition();var to=from.add(p.getLookAngle().scale(128));
        var query=RangedNativeEntities.query(p,new AABB(from,to).inflate(.2),128);
        if(query.denial()!=RangedNativeEntities.Denial.NONE){feedback(p,"A complete legal focus observation is unavailable.");return;}
        var target=query.entities().stream().filter(e->e instanceof LivingEntity).map(e->(LivingEntity)e)
                .filter(e->RangedHostility.allowed(p,e,true)&&PowerCombat.hasLoadedLineOfSight(p,e)
                        &&p.serverLevel().getWorldBorder().isWithinBounds(e.getBoundingBox())
                        &&RangedBeamGeometry.intersects(from,to,.35,e.getBoundingBox()))
                .min(Comparator.comparingDouble(e->RangedBeamGeometry.firstContact(from,to,.35,e.getBoundingBox()).orElse(2))).orElse(null);
        if(target==null){feedback(p,"Aim at a visible legal target to focus Gaster.");return;}
        runtime.focus(target);feedback(p,"Gaster focus set.");
    }
}
