package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeOreTrial;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeOreTrialGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void nativeDataLoaderAcceptsDOnlyAuthoredGallery(GameTestHelper helper){
        helper.assertTrue(NativeOreTrial.definitionMatches(),"Actual pinned native definition and rank");
        var definition=DungeonDataManager.snapshot().dungeon(NativeOreTrial.DUNGEON).orElseThrow();
        helper.assertTrue(definition.encounters().size()==2&&definition.markers().size()==5,
            "Native loader retains exact authored encounters and markers");
        for(var rank:ProceduralDungeonRank.values()){
            boolean offered=DatapackDungeonGateHandler.optionsForRank(rank).stream()
                .anyMatch(option->NativeOreTrial.DUNGEON.equals(option.id()));
            helper.assertTrue(offered==(rank==ProceduralDungeonRank.D),"Native gate selection respects sole D rank: "+rank);
        }
        helper.succeed();
    }
}
