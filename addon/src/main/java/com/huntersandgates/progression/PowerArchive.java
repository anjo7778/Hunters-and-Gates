package com.huntersandgates.progression;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** Read-only owner view for native System/archive UI adapters. Contains no hidden NPC potential. */
public final class PowerArchive {
    public record Technique(String id,String nativeName,String tier,PowerMastery required,boolean learned,boolean available,List<Integer> slots){}
    public record Milestone(String id,String name,String objective,PowerMastery unlocks,boolean completed,int outcomes,int requiredOutcomes){}
    public record Family(String id,String name,boolean selected,PowerMastery earned,List<Technique> techniques,List<Milestone> milestones,AutomationControls controls){
        public Set<String> controlFeatures(){return PowerPreferences.features(id);}
    }
    private PowerArchive(){}
    public static List<Family> owned(ServerPlayer player){
        if(!player.server.isSameThread())throw new IllegalStateException("Power archive must be read on its owning server thread");
        var saved=PowerProgression.get(player).orElse(null);if(saved==null)return List.of();var result=new ArrayList<Family>();
        for(var entry:saved.families().entrySet()){
            String id=entry.getKey();var progress=entry.getValue();var definition=PowerCatalog.get().families().get(id);
            var abilities=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(id))
                    .filter(a->!id.equals("sans")||com.huntersandgates.families.sans.SansV2Powers.parent(a.id())
                        .filter(power->com.huntersandgates.families.sans.SansV2Loadouts.selected(player,power).equals(a.id())).isPresent())
                    .map(a->new Technique(a.id(),id.equals("sans")?com.huntersandgates.families.sans.SansV2Powers.parent(a.id()).orElseThrow().title():a.name(),a.tier(),a.requiredMastery(),
                    NativeHunterAccess.hasLearned(player,a.name()),PowerEvolution.canUse(player,a),java.util.stream.IntStream.rangeClosed(1,NativeHunterAccess.SKILL_SLOTS)
                        .filter(slot->a.name().equals(NativeHunterAccess.equipped(player,slot))).boxed().toList())).toList();
            var milestones=PowerMasteryCatalog.entries(id).stream().map(e->new Milestone(e.challenge().id(),e.name(),e.objective(),e.challenge().unlocks(),
                    progress.completed().contains(e.challenge().id()),progress.completed().contains(e.challenge().id())?e.challenge().outcomes():progress.evidence().getOrDefault(e.challenge().id(),ChallengeProgress.EMPTY).outcomes(),e.challenge().outcomes())).toList();
            result.add(new Family(id,definition==null?id:definition.name(),id.equals(saved.primary()),progress.earned(),abilities,milestones,saved.controlsFor(id)));
        }
        return List.copyOf(result);
    }
}
