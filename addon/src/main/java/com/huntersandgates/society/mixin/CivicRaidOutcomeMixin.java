package com.huntersandgates.society.mixin;

import com.huntersandgates.society.civic.CivicRaidObservation;
import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.hunter.HunterLifeSimulation",remap=false)
public abstract class CivicRaidOutcomeMixin {
    @Unique private static final ThreadLocal<ArrayDeque<Map<UUID,CivicRaidObservation>>> huntersgates$civicRaids=ThreadLocal.withInitial(ArrayDeque::new);
    @Inject(method="recordRaidProfiles(Ljava/lang/Iterable;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;IZLjava/util/Random;Z)V",at=@At("HEAD"))
    private static void huntersgates$beginPublicRaid(Iterable<UUID> participants,HunterSocietySavedData data,int rank,boolean success,Random random,boolean mayInjure,CallbackInfo callback) {
        Map<UUID,CivicRaidObservation> before=new LinkedHashMap<>();
        long cycle = data.getSimulationCycle();
        for (UUID id : participants) {
            if (before.size() >= 64) break;
            if (id == null || before.containsKey(id)) continue;
            var profile = data.getHunterProfile(id);
            if (profile == null || !id.equals(profile.hunterId)) continue;
            var observation = CivicRaidObservation.capture(id, cycle, profile.raids, profile.wins, profile.losses);
            if (observation != null) before.put(id, observation);
        }
        var stack=huntersgates$civicRaids.get();if(stack.size()>=8)stack.clear();stack.push(before);
    }
    @Inject(method="recordRaidProfiles(Ljava/lang/Iterable;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;IZLjava/util/Random;Z)V",at=@At("RETURN"))
    private static void huntersgates$finishPublicRaid(Iterable<UUID> participants,HunterSocietySavedData data,int rank,boolean success,Random random,boolean mayInjure,CallbackInfo callback) {
        var stack=huntersgates$civicRaids.get();if(stack.isEmpty())return;var before=stack.pop();if(stack.isEmpty())huntersgates$civicRaids.remove();
        var server=ServerLifecycleHooks.getCurrentServer();if(server!=null && server.isSameThread())CivicService.nativeRaidRecorded(server,data,before,success);
    }
}
