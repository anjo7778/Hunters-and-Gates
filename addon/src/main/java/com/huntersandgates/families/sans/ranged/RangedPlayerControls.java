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
            case EMERGENCY->{
                if(intent.kind()!=MonarchInputArbiter.Kind.PRESS)return;
                var ability=learnedEvasion(p);
                if(ability!=null)HunterAbilityRegistry.cast(p,ability.name());
                else feedback(p,"Learn an available native evasion skill before requesting an emergency dodge.");
            }
            case FOCUS->focus(p,runtime);
            case UTILITY->{
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP)return;
                var choices=RangedPreferencesStore.read(p).preferences().orElse(null);if(choices==null)return;
                if(choices.utility()==RangedPreferences.Utility.MANA_SENSE){
                    var result=com.huntersandgates.immersion.ManaPerceptionService.sense(p);feedback(p,result.message());return;
                }
                if(choices.utility()==RangedPreferences.Utility.EYE){
                    if(RangedUtilityController.dismissEye(p)){feedback(p,"Awakened Eye ended.");return;}
                    var ability=PowerCatalog.get().abilities().get(RangedUtilityRules.EYE);
                    if(!RangedUtilityPlanning.available(p,ability)||!HunterSkills.hasLearned(p,ability.name())){
                        feedback(p,"Earn Intermediate Association mastery or complete the original Judgment Job, then learn Awakened Eye. Ordinary Mana Sense remains available without mana payment.");return;
                    }
                    HunterAbilityRegistry.cast(p,ability.name());return;
                }
                if(choices.utility()==RangedPreferences.Utility.PRESENCE){
                    if(JudgmentAwakening.awakened(p)){RangedPresence.cycle(p);return;}
                    var mode=RangedPresence.cycle(p).orElse(null);
                    feedback(p,mode==null?"Complete the Judgment Job before choosing presence; unreadable saved settings are preserved."
                            :switch(mode){case CONCEALED->"Mana presence concealed. Visible attacks and existing witnesses still count.";
                                case NATURAL->"Mana presence concealed at rest, readable during actual combat or Manifestation.";
                                case UNRESTRICTED->"Mana presence openly readable by nearby visible observers. Your identity remains private.";});return;
                }
                if(choices.utility()==RangedPreferences.Utility.RESISTANCE){
                    if(!RangedManifestationEligibility.qualified(p)){
                        feedback(p,JudgmentAwakening.awakened(p)
                                ?"Earn Monarch mastery for passive control resistance. Check /hunterjudgment status."
                                :"Complete the Judgment Job to earn passive control resistance.");return;
                    }
                    var ability=PowerCatalog.get().abilities().get(RangedUtilityRules.BREAK_FREE);
                    if(!RangedUtilityPlanning.available(p,ability)||!HunterSkills.hasLearned(p,ability.name())){
                        feedback(p,"Learn Sovereign Break-Free before requesting a paid control release.");return;
                    }
                    if(com.huntersandgates.platform.PowerOperations.observeResistedRelease(p).isEmpty()){
                        var intensity=RangedManifestationController.observedIntensity(p).orElse(null);
                        int retained=RangedManifestationRules.resistedControl(100,intensity);
                        feedback(p,"Passive control resistance: "+(100-retained)+"% shorter supported control effects. No supported original control is available to release.");return;
                    }
                    HunterAbilityRegistry.cast(p,ability.name());return;
                }
                if(RangedFlightController.dismiss(p)){feedback(p,"Personal flight ended.");return;}
                var ability=PowerCatalog.get().abilities().get(RangedFlightRules.ROOT);
                if(!RangedFlightPlanning.available(p,ability)||!HunterSkills.hasLearned(p,ability.name())){
                    feedback(p,"Earn Expert Association mastery or complete the original Judgment Job, then learn personal flight.");return;
                }
                HunterAbilityRegistry.cast(p,ability.name());
            }
            case AUTHORITY->{
                if(intent.kind()!=MonarchInputArbiter.Kind.TAP)return;
                var choices=RangedPreferencesStore.read(p).preferences().orElse(null);
                if(choices==null)return;
                if(choices.authority()==RangedPreferences.Authority.FINAL_VERDICT){
                    var ability=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot);
                    if(!RangedVerdictEligibility.available(p,ability)||!HunterSkills.hasLearned(p,ability.name())){
                        feedback(p,"Earn Complete Authority and learn Final Verdict before using it.");return;
                    }
                    HunterAbilityRegistry.cast(p,ability.name());return;
                }
                if(choices.authority()!=RangedPreferences.Authority.MANIFESTATION){
                    var mode=switch(choices.authority()){
                        case DOMAIN->RangedAuthorityRules.Mode.DOMAIN;case GATE->RangedAuthorityRules.Mode.GATE;default->null;
                    };
                    if(mode==null)return;
                    if(RangedAuthorityController.dismiss(p,mode)){feedback(p,mode==RangedAuthorityRules.Mode.DOMAIN?"Judgment Hall ended.":"Gate of Judgment ended.");return;}
                    var ability=PowerCatalog.get().abilities().get(mode.destination.canonicalRoot);
                    if(!RangedAuthorityEligibility.available(p,ability)||!HunterSkills.hasLearned(p,ability.name())){
                        feedback(p,JudgmentAwakening.awakened(p)
                                ?(mode==RangedAuthorityRules.Mode.GATE?"Earn Partial Authority and learn Gate of Judgment."
                                    :"Earn Complete Authority and learn Judgment Hall.")
                                :"Defeat the Last Judge and learn this Authority before using it.");return;
                    }
                    HunterAbilityRegistry.cast(p,ability.name());return;
                }
                if(RangedManifestationController.dismiss(p)){feedback(p,"Manifestation ended.");return;}
                var ability=PowerCatalog.get().abilities().get(RangedManifestationRules.ROOT);
                if(!RangedManifestationEligibility.available(p,ability)||!HunterSkills.hasLearned(p,ability.name())){
                    feedback(p,JudgmentAwakening.awakened(p)
                            ?"Manifestation requires earned Monarch mastery and the learned skill. Check /hunterjudgment status."
                            :"Complete and claim the Judgment Job before using Manifestation.");return;
                }
                HunterAbilityRegistry.cast(p,ability.name());
            }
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
