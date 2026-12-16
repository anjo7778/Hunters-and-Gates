package com.huntersandgates.test;

import com.huntersandgates.society.raid.GateRaidRoster.Gate;
import com.huntersandgates.society.raid.NativeRaidRecruitment;
import com.huntersandgates.society.raid.RaidRecruitment;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Synthetic storage controls only. Never attach the test data to a world or start a raid. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyIndependentCapacityGameTests {
    @GameTest(template = "empty", batch = "huntersgates_native_capacity", timeoutTicks = 100)
    public static void independentTravelGroupsKeepEveryIdentityAcrossNativeSave(GameTestHelper helper) throws Exception {
        var access = helper.getLevel().registryAccess();
        var loader = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        loader.setAccessible(true);
        var runtime=com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime.class;
        var groups=runtime.getDeclaredMethod("groups",HunterSocietySavedData.class);
        groups.setAccessible(true);
        var max=runtime.getDeclaredMethod("maximumTeamSize",int.class);
        max.setAccessible(true);
        for (var gate : List.of(Gate.E, Gate.D, Gate.C, Gate.B, Gate.A)) {
            var data = new HunterSocietySavedData();
            var group = UUID.randomUUID();
            var unrelated = UUID.randomUUID();
            var expected = new ArrayList<UUID>();
            for (int i = 0; i < gate.minimum; i++) expected.add(addTraveller(data, group, gate));
            var spare = addTraveller(data, unrelated, gate);
            var restored = (HunterSocietySavedData)loader.invoke(null, data.save(new CompoundTag(), access), access);
            var members = travelling(restored, group);
            helper.assertTrue(RaidRecruitment.sameMembers(expected, members)
                            && List.of(spare).equals(travelling(restored, unrelated)),
                    "Independent travel identities changed after reload for " + gate + " observed " + members.size());
            int limit = NativeRaidRecruitment.independentSlots(gate, gate.minimum);
            int nativeMax=(int)max.invoke(null,gate.ordinal()+1);
            helper.assertTrue(nativeMax==limit,"Physical selector limit drifted for "+gate+" observed "+nativeMax);
            var actual=(java.util.Map<?,?>)groups.invoke(null,restored);
            var groupMembers=((List<?>)actual.get(group)).stream().map(SocietyHunterProfile.class::cast)
                    .map(p->p.hunterId).toList();
            helper.assertTrue(RaidRecruitment.sameMembers(expected,groupMembers),
                    "Native arrival grouping must preserve the raw saved members without trimming "+gate);
            if (limit < expected.size())
                helper.assertTrue(!RaidRecruitment.sameMembers(expected, members.subList(0, limit)),
                        "A selector-sized prefix is not a reserved group for " + gate);
            restored.getHunterProfile(expected.getLast()).independentActivityGroupId = unrelated;
            restored.getHunterProfile(spare).independentActivityGroupId = group;
            var changed = (HunterSocietySavedData)loader.invoke(null, restored.save(new CompoundTag(), access), access);
            var replaced = travelling(changed, group);
            var regrouped=(java.util.Map<?,?>)groups.invoke(null,changed);
            var raw=((List<?>)regrouped.get(group)).stream().map(SocietyHunterProfile.class::cast)
                    .map(p->p.hunterId).toList();
            helper.assertTrue(RaidRecruitment.sameMembers(replaced,raw) && !RaidRecruitment.sameMembers(expected,raw),
                    "Native arrival must expose the substituted member to the reservation guard");
            helper.assertTrue(replaced.size() == expected.size() && replaced.contains(spare)
                            && !RaidRecruitment.sameMembers(expected, replaced),
                    "A same-size replacement after reload invalidates the original group for " + gate);
        }
        helper.succeed();
    }

    private static UUID addTraveller(HunterSocietySavedData data, UUID group, Gate gate) {
        var p = new SocietyHunterProfile(UUID.randomUUID(), null, "HG capacity", gate.quotaRank.name(), "Fighter");
        p.independentActivityGroupId = group;
        p.operationalState = HunterOperationalState.TRAVELING_TO_GATE;
        data.putHunterProfile(p);
        return p.hunterId;
    }

    private static List<UUID> travelling(HunterSocietySavedData data, UUID group) {
        return data.allHunterProfiles().stream().filter(p -> group.equals(p.independentActivityGroupId)
                        && p.operationalState == HunterOperationalState.TRAVELING_TO_GATE)
                .map(p -> p.hunterId).toList();
    }
}
