package com.huntersandgates.test;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildHunter;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyEliteFactoryGameTests {
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeEliteVacancyRegistersOnceAndSurvivesNativeSave(GameTestHelper helper) throws Exception {
        var plan = SocietyGenerationPlan.original(316, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(316));
        var manifest = NativeOriginalGuildDefinitions.prepare(plan, definitions, List.of(), List.of());
        var settings = new SocietyGenerationSettings(plan, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var owner = new HunterSocietySavedData();
        helper.assertTrue(((SocietyGenerationCarrier) (Object) owner).hg$initializeGeneration(settings, manifest),
                "Detached fresh native owner accepts the founding manifest");
        var candidates = NativeOriginalEliteRoster.preview(plan, manifest, definitions, List.of());
        var candidate = candidates.stream().filter(c -> c.proposedRank() != OriginalEliteCandidates.Rank.S).findFirst().orElseThrow();
        var prepared = NativeOriginalEliteFactory.prepare(owner, definitions);
        var nativeVacancy = new GuildHunter(UUID.randomUUID(), "Native vacancy fixture", "S", "Fighter");
        UUID originalVacancyId = nativeVacancy.id;
        helper.assertTrue(prepared.materializeVacancy(candidate.foundingSlot(), nativeVacancy), "Native factory registers a founding elite");
        var id = FoundingEliteIdentity.id(plan, candidate.foundingSlot());
        var profile = owner.getHunterProfile(id);
        var growth = ((NativeGrowthCarrier) (Object) profile).hg$getGrowth();
        helper.assertTrue(profile != null && owner.allHunterProfiles().size() == 1 && growth != null
                        && candidate.name().equals(profile.name) && "S".equals(profile.rank)
                        && candidate.proposedRank().name().equals(growth.growth().registeredRank().name())
                        && profile.awakeningPower == growth.projectedAwakeningPower()
                        && profile.powerCeiling == growth.projectedPowerCeiling()
                        && !profile.canonical && !profile.nationalLevel && profile.raids == 0
                        && profile.trainingSessions == 0 && originalVacancyId.equals(nativeVacancy.id),
                "The native profile preserves stable identity, real rank band and clean history without mutating the vacancy");
        long xp = profile.xp;
        helper.assertTrue(!prepared.materializeVacancy(candidate.foundingSlot(), nativeVacancy)
                        && owner.getHunterProfile(id) == profile && profile.xp == xp,
                "Repeating the slot does not register a second person or award mastery");
        var tag = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, tag, helper.getLevel().registryAccess());
        var restoredProfile = restored.getHunterProfile(id);
        helper.assertTrue(restoredProfile != null && restoredProfile.name.equals(profile.name)
                        && growth.equals(((NativeGrowthCarrier) (Object) restoredProfile).hg$getGrowth())
                        && !NativeOriginalEliteFactory.prepare(restored, definitions).materializeVacancy(candidate.foundingSlot(), nativeVacancy)
                        && restored.allHunterProfiles().size() == 1,
                "Actual native serialization restores the same elite identity and rejects replay");
        helper.succeed();
    }
}
