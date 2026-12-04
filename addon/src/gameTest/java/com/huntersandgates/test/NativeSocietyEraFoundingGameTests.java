package com.huntersandgates.test;

import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

/** Actual transformed native factories, scoped to disposable save owners. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyEraFoundingGameTests {
    private record Fixture(HunterSocietySavedData owner, NativeOriginalFoundingCoordinator.Prepared prepared) {}

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void frozenEraSelectionReservesExactPopulationAndSurvivesNativeSave(GameTestHelper helper) throws Exception {
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(helper.getLevel().getSeed()));
        for (var era : SocietyGenerationPlan.Era.values()) {
            var fixture = fixture(helper, EraFoundingPolicy.forEra(era));
            var ready = fixture.prepared();
            int expectedGuilds = switch (era) { case FIRST_AWAKENING -> 0; case DEVELOPING -> 80; default -> 200; };
            helper.assertTrue(ready.guilds().names().size() == expectedGuilds
                            && ready.members().total() + expectedGuilds + ready.independents().names().size() == 1000,
                    "Frozen era controls actual active guild quotas without changing total native population");
            var reversed = new ArrayList<>(definitions); Collections.reverse(reversed);
            helper.assertTrue(NativeOriginalGuildDefinitions.activeDefinitions(ready.settings(), definitions).equals(
                            NativeOriginalGuildDefinitions.activeDefinitions(ready.settings(), reversed)),
                    "Initial active guild selection is deterministic and independent of native list order");
            var saved = fixture.owner().save(new CompoundTag(), helper.getLevel().registryAccess());
            var loaded = load(saved, helper.getLevel().registryAccess());
            var snapshot = ((SocietyGenerationCarrier) (Object) loaded).hg$getGenerationSnapshot();
            helper.assertTrue(snapshot.status() == SocietyGenerationStorage.Status.CONFIGURED
                            && ready.settings().equals(snapshot.settings()) && ready.guilds().equals(snapshot.guilds())
                            && ready.members().equals(snapshot.guildMembers())
                            && loaded.allHunterProfiles().isEmpty() && loaded.allProfiles().isEmpty(),
                    "The real save preserves explicit era values and empty institutions without inventing past actors");
            var guilds = new GuildSavedData();
            for (var definition : definitions) if (!ready.guilds().names().containsKey(definition.id()))
                ensure(helper.getLevel(), guilds, loaded, definition);
            helper.assertTrue(guilds.allGuilds().isEmpty() && loaded.allProfiles().isEmpty(),
                    "Every inactive canonical definition remains blocked through actual native repair after load");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void firstAwakeningNativeBatchCanCrossTheOldIndependentLimit(GameTestHelper helper) throws Exception {
        var fixture = fixture(helper, EraFoundingPolicy.forEra(SocietyGenerationPlan.Era.FIRST_AWAKENING));
        var owner = fixture.owner();
        var first = IndependentHunterPopulation.ensureBatch(helper.getLevel(), owner, 420);
        var next = IndependentHunterPopulation.ensureBatch(helper.getLevel(), owner, 2);
        helper.assertTrue(first.created() == 420 && next.created() == 2 && owner.allHunterProfiles().size() == 422
                        && NativeOriginalIndependentFactory.target(owner) == 1000,
                "The native scheduler consumes the saved all-independent founding plan beyond its old fixed420 quota");
        helper.assertTrue(owner.allHunterProfiles().stream().allMatch(p -> p.xp == 0 && p.raids == 0
                        && p.wins == 0 && p.losses == 0 && p.trainingSessions == 0 && p.publicReputation == 0
                        && p.level == HunterProgressionRules.naturalMinLevel(p.rank)
                        && NativeEraFoundingHistory.isFounder(owner, p)),
                "New first-era Hunters have zero learned history and retain the native floor for their actual innate rank");
        var firstId = FoundingEliteIdentity.id(fixture.prepared().settings().plan(), 0);
        var existing = owner.getHunterProfile(firstId);
        existing.xp = 1; existing.publicReputation = 17; // Represents later native-owned progress.
        var loaded = load(owner.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        var after = IndependentHunterPopulation.ensureBatch(helper.getLevel(), loaded, 1);
        helper.assertTrue(after.created() == 1 && loaded.getHunterProfile(firstId).xp == 1
                        && loaded.getHunterProfile(firstId).publicReputation == 17
                        && ((SocietyGenerationCarrier) (Object) loaded).hg$getGenerationSnapshot().independents().cursor() == 423,
                "Reload resumes one saved vacancy and never reapplies novice settings to an existing person");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void startingMasteryChangesWithoutRewritingNativeAwakeningPower(GameTestHelper helper) {
        var first = fixture(helper, EraFoundingPolicy.forEra(SocietyGenerationPlan.Era.FIRST_AWAKENING));
        var veteran = fixture(helper, EraFoundingPolicy.forEra(SocietyGenerationPlan.Era.VETERAN));
        var vacancy = new GuildHunter(UUID.randomUUID(), "Native vacancy", "A", "Fighter");
        var novice = NativeOriginalIndependentFactory.create(first.owner(), vacancy, "A", "Korea", new Random(871), 0);
        var experienced = NativeOriginalIndependentFactory.create(veteran.owner(), vacancy, "A", "Korea", new Random(871), 0);
        helper.assertTrue(novice.rank.equals(experienced.rank) && novice.hunterClass.equals(experienced.hunterClass)
                        && novice.awakeningPower == experienced.awakeningPower && novice.powerCeiling == experienced.powerCeiling
                        && novice.potential == experienced.potential && novice.awakeningPower > 0,
                "The same real native vacancy retains rank, class, innate power, ceiling and potential across eras");
        helper.assertTrue(novice.level == HunterProgressionRules.naturalMinLevel(novice.rank)
                        && novice.xp == 0 && experienced.level >= novice.level && experienced.xp > 0
                        && novice.raids == 0 && experienced.raids == 0 && novice.trainingSessions == 0
                        && experienced.trainingSessions == 0 && novice.wins == 0 && experienced.wins == 0,
                "Experienced founding context supplies starting mastery without fabricated live training or combat receipts");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeCoreRepairCannotRefillMatureResourcesIntoAnEarlyGuild(GameTestHelper helper) throws Exception {
        var defaultPolicy = EraFoundingPolicy.forEra(SocietyGenerationPlan.Era.DEVELOPING);
        // An explicitly frozen custom presence proves runtime uses saved numeric policy, not current era defaults.
        var policy = new EraFoundingPolicy(defaultPolicy.version(), defaultPolicy.era(), 100,
                defaultPolicy.guildRosterPercent(), defaultPolicy.guildExperiencePercent(),
                defaultPolicy.guildTreasuryPercent(), defaultPolicy.guildReputationPercent(),
                defaultPolicy.hunterExperiencePercent(), defaultPolicy.hunterReputationPercent(),
                defaultPolicy.founderMinimumAge(), defaultPolicy.founderMaximumAge(),
                defaultPolicy.licensingAvailable(), defaultPolicy.academyAvailable(),
                defaultPolicy.advancedServicesAvailable(), defaultPolicy.backstoryYears());
        var fixture = fixture(helper, policy);
        var definition = NpcGuildRegistry.definitionsFor(helper.getLevel().getSeed()).stream()
                .filter(NpcGuildDefinition::official).findFirst().orElseThrow();
        var expected = NativeOriginalGuildDefinitions.projectSaved(fixture.owner(), definition);
        var guilds = new GuildSavedData();
        ensure(helper.getLevel(), guilds, fixture.owner(), definition);
        var guild = guilds.allGuilds().iterator().next();
        var profile = fixture.owner().getProfile(guild.id);
        helper.assertTrue(guild.level == expected.initialLevel() && guild.xp == expected.initialXp()
                        && guild.totalClears == 0 && guild.hunters.size() == expected.rosterSize()
                        && profile.treasury == expected.initialTreasury() && profile.reputation == expected.initialReputation()
                        && profile.targetRosterSize == expected.targetRosterSize(),
                "Actual native core guild creation retains the frozen early resources and zero clear receipts");
        helper.assertTrue(guild.hunters.stream().allMatch(h -> {
            var person = fixture.owner().getHunterProfile(h.id);
            return person != null && person.name.equals(h.name) && person.rank.equals(h.rank)
                    && person.hunterClass.equals(h.hunterClass) && !person.canonical && person.raids == 0;
        }), "Every actual original leader/member has native rank/class ownership and a clean live history");
        guild.level = 2; guild.xp = 7; guild.totalClears = 1;
        profile.treasury = 999; profile.reputation = 5;
        var loaded = load(fixture.owner().save(new CompoundTag(), helper.getLevel().registryAccess()),
                helper.getLevel().registryAccess());
        ensure(helper.getLevel(), guilds, loaded, definition);
        var restored = loaded.getProfile(guild.id);
        helper.assertTrue(guild.level == 2 && guild.xp == 7 && guild.totalClears == 1
                        && restored.treasury == 999 && restored.reputation == 5
                        && restored.targetRosterSize == expected.targetRosterSize(),
                "Native repair after rejoin preserves actual progress and never restores canonical institutional floors");
        helper.succeed();
    }

    private static Fixture fixture(GameTestHelper helper, EraFoundingPolicy policy) {
        long seed = helper.getLevel().getSeed();
        var plan = SocietyGenerationPlan.original(seed, 8271L, policy.era(), SocietyGenerationPlan.Population.SMALL);
        var settings = new SocietyGenerationSettings(plan, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true, policy);
        var prepared = NativeOriginalFoundingCoordinator.prepare(settings, seed);
        var owner = new HunterSocietySavedData();
        var history = WorldChronicle.newWorld(seed, plan.seed(), 0, WorldChronicle.Era.valueOf(policy.era().name()),
                List.of(CivicChronicleSource.countryRegion(seed, 0), CivicChronicleSource.countryRegion(seed, 1)));
        helper.assertTrue(!prepared.install(owner) && prepared.installWithHistory(owner, history),
                "Policy-bearing founding commits together with its authoritative era history");
        return new Fixture(owner, prepared);
    }

    private static void ensure(ServerLevel level, GuildSavedData guilds, HunterSocietySavedData owner,
                               NpcGuildDefinition definition) throws Exception {
        var method = NpcGuildBootstrap.class.getDeclaredMethod("ensureDefinition", ServerLevel.class,
                GuildSavedData.class, HunterSocietySavedData.class, NpcGuildDefinition.class, Set.class);
        method.setAccessible(true);
        method.invoke(null, level, guilds, owner, definition, new HashSet<String>());
    }

    private static HunterSocietySavedData load(CompoundTag data, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, data, registries);
    }
}
