package com.huntersandgates.test;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalIndependentGameTests {
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeIndependentBatchResumesFoundingSlotsWithoutExtraPopulation(GameTestHelper helper) throws Exception {
        var plan = SocietyGenerationPlan.original(0, 151L, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.SMALL);
        var settings = new SocietyGenerationSettings(plan, true, true, true, SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(helper.getLevel().getSeed()));
        var guilds = NativeOriginalGuildDefinitions.prepare(plan, definitions, List.of(), List.of());
        var roster = NativeOriginalIndependentFactory.prepare(plan, guilds, 8, List.of());
        var owner = new HunterSocietySavedData();
        helper.assertTrue(carrier(owner).hg$initializeGeneration(settings, guilds, roster),
                "A detached fresh native owner accepts a fixed independent vacancy budget");
        var first = IndependentHunterPopulation.ensureBatch(helper.getLevel(), owner, 3);
        helper.assertTrue(first.created() == 3 && owner.allHunterProfiles().size() == 3
                        && carrier(owner).hg$getGenerationSnapshot().independents().cursor() == 3,
                "Actual native scheduler commits exactly three original founding records");
        var saved = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, saved, helper.getLevel().registryAccess());
        helper.assertTrue(carrier(restored).hg$getGenerationSnapshot().independents().cursor() == 3,
                "Native save/load restores the exact committed cursor");
        var next = IndependentHunterPopulation.ensureBatch(helper.getLevel(), restored, 99);
        helper.assertTrue(next.created() == 5 && restored.allHunterProfiles().size() == 8
                        && carrier(restored).hg$getGenerationSnapshot().independents().remaining() == 0,
                "Native batch honors the remaining founding budget, not the larger requested batch");
        for (int i = 0; i < 8; i++) {
            var profile = restored.getHunterProfile(FoundingEliteIdentity.id(plan, i));
            helper.assertTrue(profile != null && roster.names().get(i).equals(profile.name)
                            && !profile.canonical && !profile.nationalLevel && profile.raids == 0,
                    "All slots retain the saved original identity and clean native history");
        }
        var elite = restored.getHunterProfile(FoundingEliteIdentity.id(plan, 4));
        var growth = ((NativeGrowthCarrier) (Object) elite).hg$getGrowth();
        helper.assertTrue(growth != null && growth.growth().registeredRank().name().equals("SS"),
                "The actual native batch can register the planned elite band");
        helper.assertTrue(IndependentHunterPopulation.ensureBatch(helper.getLevel(), restored, 2).created() == 0
                        && restored.allHunterProfiles().size() == 8,
                "A completed founding budget cannot add extra people or replay slots");
        var corrupt = restored.save(new CompoundTag(), helper.getLevel().registryAccess());
        corrupt.getCompound(SocietyGenerationStorage.TAG_KEY).putInt("cursor", 9);
        var bad = (HunterSocietySavedData) load.invoke(null, corrupt, helper.getLevel().registryAccess());
        helper.assertTrue(carrier(bad).hg$getGenerationSnapshot().status() == SocietyGenerationStorage.Status.QUARANTINED
                        && bad.allHunterProfiles().size() == 8
                        && corrupt.get(SocietyGenerationStorage.TAG_KEY).equals(bad.save(new CompoundTag(),
                        helper.getLevel().registryAccess()).get(SocietyGenerationStorage.TAG_KEY)),
                "Corrupt founding cursor is preserved without dropping native profiles");
        helper.succeed();
    }
    private static SocietyGenerationCarrier carrier(HunterSocietySavedData owner) {
        return (SocietyGenerationCarrier) (Object) owner;
    }
}
