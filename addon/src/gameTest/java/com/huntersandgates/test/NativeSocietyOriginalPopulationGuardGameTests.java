package com.huntersandgates.test;

import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.CanonicalHunterRegistry;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildSavedData;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalPopulationGuardGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void originalRegistryGuardRejectsCanonicalRecreationAndUnknownGuilds(GameTestHelper helper) throws Exception {
        var plan = SocietyGenerationPlan.original(316, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var settings = new SocietyGenerationSettings(plan, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(helper.getLevel().getSeed()));
        helper.assertTrue(definitions.size() >= 2, "Native founding templates exist");
        var known = definitions.getFirst();
        var unknown = definitions.get(1);
        var manifest = FoundingGuildManifest.from(plan, Map.of(known.id(),
                new FoundingGuildNames.Names("Original guild fixture", "Original leader fixture")));
        var roster = new FoundingIndependentRoster(plan.version(), plan.seed(), List.of("Original hunter fixture"));
        var owner = new HunterSocietySavedData();
        var guilds = new GuildSavedData();
        helper.assertTrue(!NativeOriginalPopulationGuard.blockCanonicalRegistration(owner)
                        && !NativeOriginalPopulationGuard.blockGuildDefinition(owner, unknown.id()),
                "Unconfigured legacy data keeps native creation behavior");
        helper.assertTrue(((SocietyGenerationCarrier) (Object) owner).hg$initializeGeneration(settings, manifest, roster),
                "Explicit experimental original manifest activates identity protection");
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Existing original Hunter", "C", "Fighter");
        owner.putHunterProfile(profile);
        helper.assertTrue(CanonicalHunterRegistry.ensureCanonicalHunters(guilds, owner) == 0
                        && owner.allHunterProfiles().size() == 1 && owner.getHunterProfile(profile.hunterId) == profile
                        && !profile.canonical,
                "Actual native canonical entry point cannot create or rewrite original identities");
        var ensure = NpcGuildBootstrap.class.getDeclaredMethod("ensureDefinition", ServerLevel.class,
                GuildSavedData.class, HunterSocietySavedData.class, NpcGuildDefinition.class, Set.class);
        ensure.setAccessible(true);
        helper.assertTrue(((Integer) ensure.invoke(null, helper.getLevel(), guilds, owner, unknown, new HashSet<String>())) == 0
                        && guilds.allGuilds().isEmpty(), "Unmapped guild definitions cannot fall back to canonical creation");
        var saved = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, saved, helper.getLevel().registryAccess());
        helper.assertTrue(CanonicalHunterRegistry.ensureCanonicalHunters(guilds, restored) == 0
                        && restored.allHunterProfiles().size() == 1, "Original protection persists after native reload");
        var corrupt = saved.copy();
        corrupt.getCompound(SocietyGenerationStorage.TAG_KEY).putInt("cursor", 999);
        var unreadable = (HunterSocietySavedData) load.invoke(null, corrupt, helper.getLevel().registryAccess());
        helper.assertTrue(CanonicalHunterRegistry.ensureCanonicalHunters(guilds, unreadable) == 0
                        && IndependentHunterPopulation.ensureBatch(helper.getLevel(), unreadable, 1).created() == 0
                        && unreadable.allHunterProfiles().size() == 1,
                "Quarantined founding metadata blocks new canon/independent seeding without losing profiles");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void populationPreflightReadsNativeQuotaAndDoesNotActivateUnsupportedPresets(GameTestHelper helper) {
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(helper.getLevel().getSeed()));
        var plan = SocietyGenerationPlan.original(316, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.MASSIVE);
        var budget = NativeFoundingPopulationBudget.inspect(plan, definitions);
        helper.assertTrue(budget.initialGuildSlots() == definitions.stream().mapToInt(NpcGuildDefinition::rosterSize).sum()
                        && budget.nativeIndependentTarget() == IndependentHunterPopulation.TARGET_INDEPENDENT_HUNTERS
                        && budget.maintainedGuildSlots() >= budget.initialGuildSlots()
                        && budget.decision() == FoundingPopulationBudget.Decision.CAPACITY_EXCEEDED,
                "Preflight reads the actual pinned native definition and independent targets, rejects unsupported capacity");
        helper.succeed();
    }
}
