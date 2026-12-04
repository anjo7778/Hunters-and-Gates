package com.huntersandgates.test;

import com.huntersandgates.society.generation.NativeOriginalGuildDefinitions;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.society.generation.SocietyGenerationStorage;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.guild.GuildSavedData;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalGuildGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void originalGuildDefinitionProjectionRetainsNativeRolesAndResources(GameTestHelper helper) {
        long seed = 316L;
        var original = List.copyOf(NpcGuildRegistry.definitionsFor(seed));
        var plan = SocietyGenerationPlan.original(seed, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var projected = NativeOriginalGuildDefinitions.project(plan, original, List.of());
        helper.assertTrue(!original.isEmpty() && original.size() == projected.size(),
                "Original identity projection does not add or remove native definitions");
        var oldNames = new HashSet<String>();
        var newNames = new HashSet<String>();
        for (var definition : original) if (definition.name() != null)
            oldNames.add(definition.name().strip().toLowerCase(Locale.ROOT));
        for (int i = 0; i < original.size(); i++) {
            NpcGuildDefinition a = original.get(i), b = projected.get(i);
            helper.assertTrue(!oldNames.contains(b.name().strip().toLowerCase(Locale.ROOT)) && newNames.add(b.name()),
                    "Original guild names exclude native template names and each other");
            var expected = new NpcGuildDefinition(a.id(), b.name(), a.country(), b.guildMaster(), a.masterRank(),
                    a.masterClass(), a.initialLevel(), a.initialXp(), a.initialClears(), a.rosterSize(),
                    a.targetRosterSize(), a.initialTreasury(), a.initialReputation(), a.strategy(), a.official(),
                    a.generationSlot());
            helper.assertTrue(expected.equals(b), "All non-name definition fields remain exactly native");
            if (a.guildMaster() != null && !a.guildMaster().isBlank())
                helper.assertTrue(!Objects.equals(a.guildMaster(), b.guildMaster()), "Named native leadership slot receives an original name");
            else helper.assertTrue(Objects.equals(a.guildMaster(), b.guildMaster()), "No role is manufactured for an empty leadership slot");
        }
        helper.assertTrue(projected.equals(NativeOriginalGuildDefinitions.project(plan, original, List.of())),
                "The exact pinned native definition set has deterministic founding names");
        helper.assertTrue(original.equals(NativeOriginalGuildDefinitions.project(SocietyGenerationPlan.legacy(seed),
                        original, List.of())), "Legacy definitions are unchanged");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeGuildCreationAndRepairUsePersistedFoundingNames(GameTestHelper helper) throws Exception {
        long seed = 316L;
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(seed));
        var plan = SocietyGenerationPlan.original(seed, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var settings = new SocietyGenerationSettings(plan, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var manifest = NativeOriginalGuildDefinitions.prepare(plan, definitions, List.of(), List.of());
        var definition = definitions.stream().filter(d -> !d.official()).min(Comparator.comparingInt(NpcGuildDefinition::rosterSize)).orElseThrow();
        var nativeData = new HunterSocietySavedData();
        var nativeGuilds = new GuildSavedData();
        var carrier = (SocietyGenerationCarrier) (Object) nativeData;
        helper.assertTrue(carrier.hg$initializeGeneration(settings, manifest), "Fresh detached native owner accepts the manifest");
        helper.assertTrue(NativeOriginalGuildDefinitions.projectSaved(new HunterSocietySavedData(), definition) == definition,
                "Unconfigured native owners never project or allocate names");
        var ensure = NpcGuildBootstrap.class.getDeclaredMethod("ensureDefinition", ServerLevel.class,
                GuildSavedData.class, HunterSocietySavedData.class, NpcGuildDefinition.class, Set.class);
        ensure.setAccessible(true);
        var used = new HashSet<String>();
        ensure.invoke(null, helper.getLevel(), nativeGuilds, nativeData, definition, used);
        String expected = manifest.require(definition.id()).guild();
        helper.assertTrue(nativeGuilds.allGuilds().size() == 1
                        && nativeGuilds.allGuilds().iterator().next().name.equals(expected),
                "Actual transformed native ensureDefinition creates the original guild, not the template name");
        var originalGuild = nativeGuilds.allGuilds().iterator().next();
        var saved = nativeData.save(new CompoundTag(), helper.getLevel().registryAccess());
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, saved, helper.getLevel().registryAccess());
        var restoredCarrier = (SocietyGenerationCarrier) (Object) restored;
        helper.assertTrue(manifest.equals(restoredCarrier.hg$getGenerationSnapshot().guilds())
                        && !restoredCarrier.hg$initializeGeneration(settings, manifest),
                "Native save/rejoin preserves the manifest and refuses reallocation");
        ensure.invoke(null, helper.getLevel(), nativeGuilds, restored, definition, used);
        helper.assertTrue(nativeGuilds.allGuilds().size() == 1
                        && nativeGuilds.allGuilds().iterator().next().id.equals(originalGuild.id)
                        && nativeGuilds.allGuilds().iterator().next().name.equals(expected),
                "Native repair after reload retains the same guild and name");
        var corrupt = saved.copy();
        corrupt.getCompound(SocietyGenerationStorage.TAG_KEY).putByteArray("guilds", new byte[]{1});
        var unreadable = (HunterSocietySavedData) load.invoke(null, corrupt, helper.getLevel().registryAccess());
        var snapshot = ((SocietyGenerationCarrier) (Object) unreadable).hg$getGenerationSnapshot();
        helper.assertTrue(snapshot.status() == SocietyGenerationStorage.Status.QUARANTINED && snapshot.guilds() == null
                        && corrupt.get(SocietyGenerationStorage.TAG_KEY).equals(unreadable.save(new CompoundTag(),
                                helper.getLevel().registryAccess()).get(SocietyGenerationStorage.TAG_KEY)),
                "Corrupt founding envelope is preserved and never regenerated");
        helper.succeed();
    }
}
