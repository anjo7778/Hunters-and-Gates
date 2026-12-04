package com.huntersandgates.test;

import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.guild.NpcGuildDefinition;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import com.nexshey.huntersociety.hunter.HunterNameGenerator;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalGuildMemberGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void guildMemberProjectionUsesPersistedNamesWithoutChangingNativeIdentity(GameTestHelper helper) throws Exception {
        var plan = SocietyGenerationPlan.original(316, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.SMALL);
        var settings = new SocietyGenerationSettings(plan, true, true, true, SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var manifest = FoundingGuildManifest.from(plan, Map.of("a", new FoundingGuildNames.Names("Original guild fixture", "Original leader fixture")));
        var independents = FoundingIndependentRoster.plan(plan, 2, List.of("Original leader fixture"));
        var members = NativeOriginalGuildMembers.prepare(plan, manifest, independents, Map.of("a", 2), List.of());
        var owner = new HunterSocietySavedData();
        helper.assertTrue(((SocietyGenerationCarrier) (Object) owner).hg$initializeGeneration(settings, manifest, independents, members),
                "All founding name namespaces can be persisted atomically");
        var guilds = new GuildSavedData();
        var guild = guilds.createGuild(manifest.require("a").guild(), UUID.randomUUID(), "Original leader fixture");
        guild.hunters.clear();
        var leader = new GuildHunter(UUID.randomUUID(), "Original leader fixture", "S", "Fighter");
        var first = new GuildHunter(UUID.randomUUID(), "Unregistered one", "C", "Mage");
        var second = new GuildHunter(UUID.randomUUID(), "Unregistered two", "D", "Fighter");
        UUID firstId = first.id;
        guild.hunters.add(leader); guild.hunters.add(first); guild.hunters.add(second);
        helper.assertTrue(NativeOriginalGuildMembers.projectUnregistered(owner, guild, "a")
                        && leader.name.equals("Original leader fixture")
                        && first.name.equals(members.require("a").get(0)) && second.name.equals(members.require("a").get(1))
                        && first.id.equals(firstId) && first.rank.equals("C") && first.hunterClass.equals("Mage")
                        && owner.allHunterProfiles().isEmpty(),
                "Only unregistered native guild member names change; no extra profiles or roles are created");
        var registered = new SocietyHunterProfile(first.id, guild.id, first.name, first.rank, first.hunterClass);
        owner.putHunterProfile(registered);
        String prior = second.name;
        helper.assertTrue(!NativeOriginalGuildMembers.projectUnregistered(owner, guild, "a")
                        && second.name.equals(prior) && owner.getHunterProfile(firstId) == registered,
                "Any already registered member blocks the entire projection");
        var tag = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, tag, helper.getLevel().registryAccess());
        helper.assertTrue(members.equals(((SocietyGenerationCarrier) (Object) restored).hg$getGenerationSnapshot().guildMembers()),
                "Native save/reload preserves the complete founding member reservation");
        var corrupt = tag.copy();
        corrupt.getCompound(SocietyGenerationStorage.TAG_KEY).putByteArray("guild_members", new byte[]{1});
        var bad = (HunterSocietySavedData) load.invoke(null, corrupt, helper.getLevel().registryAccess());
        helper.assertTrue(((SocietyGenerationCarrier) (Object) bad).hg$getGenerationSnapshot().status() == SocietyGenerationStorage.Status.QUARANTINED
                        && bad.getHunterProfile(firstId) != null
                        && corrupt.get(SocietyGenerationStorage.TAG_KEY).equals(bad.save(new CompoundTag(),
                                helper.getLevel().registryAccess()).get(SocietyGenerationStorage.TAG_KEY)),
                "Unreadable member reservations are preserved without replacing native people");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void actualNativeSeedUsesReservedMemberNamesBeforeProfileRegistration(GameTestHelper helper) throws Exception {
        long worldSeed = helper.getLevel().getSeed();
        var definition = NpcGuildRegistry.definitionsFor(worldSeed).stream()
                .filter(d -> !d.official() && d.guildMaster() != null && !d.guildMaster().isBlank())
                .min(Comparator.comparingInt(NpcGuildDefinition::rosterSize)).orElseThrow();
        var plan = SocietyGenerationPlan.original(316, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var settings = new SocietyGenerationSettings(plan, true, true, true,
                SocietyGenerationSettings.EventIntensity.NORMAL, true);
        var guildManifest = NativeOriginalGuildDefinitions.prepare(plan, List.of(definition), List.of(), List.of());
        var identity = guildManifest.require(definition.id());
        var ensure = NpcGuildBootstrap.class.getDeclaredMethod("ensureDefinition", ServerLevel.class,
                GuildSavedData.class, HunterSocietySavedData.class, NpcGuildDefinition.class, Set.class);
        ensure.setAccessible(true);

        // Measure the real native template in a detached, guild-only control.
        // Do not assume rosterSize includes its leader or invent a fixture count.
        var control = new HunterSocietySavedData();
        var controlGuilds = new GuildSavedData();
        helper.assertTrue(((SocietyGenerationCarrier) (Object) control).hg$initializeGeneration(settings, guildManifest),
                "Guild-only control preserves native member seeding");
        ensure.invoke(null, helper.getLevel(), controlGuilds, control, definition, new HashSet<String>());
        var seededControl = controlGuilds.allGuilds().iterator().next();
        long leaders = seededControl.hunters.stream().filter(h -> identity.leader().equals(h.name)).count();
        helper.assertTrue(leaders == 1 && seededControl.hunters.size() > 1,
                "Native template has exactly one projected leader and ordinary members");
        int ordinarySlots = seededControl.hunters.size() - 1;

        var independents = NativeOriginalIndependentFactory.prepare(plan, guildManifest, 0, List.of());
        var members = NativeOriginalGuildMembers.prepare(plan, guildManifest, independents,
                Map.of(definition.id(), ordinarySlots), List.of());
        var owner = new HunterSocietySavedData();
        var guilds = new GuildSavedData();
        helper.assertTrue(((SocietyGenerationCarrier) (Object) owner).hg$initializeGeneration(settings, guildManifest, independents, members),
                "Fresh native owner accepts the measured founding roster");
        var used = new HashSet<String>();
        ensure.invoke(null, helper.getLevel(), guilds, owner, definition, used);
        helper.assertTrue(guilds.allGuilds().size() == 1, "Native creation still owns the guild");
        var guild = guilds.allGuilds().iterator().next();
        var expected = new HashSet<>(members.require(definition.id()));
        expected.add(identity.leader());
        var actual = new HashSet<String>();
        int memberSlot = 0;
        for (var hunter : guild.hunters) {
            if (!identity.leader().equals(hunter.name)) {
                helper.assertTrue(FoundingGuildMemberIdentity.id(plan, definition.id(), memberSlot++).equals(hunter.id),
                        "Founding member UUID is assigned before native teams and profiles capture it");
            }
            var profile = owner.getHunterProfile(hunter.id);
            helper.assertTrue(actual.add(hunter.name) && profile != null
                            && hunter.name.equals(profile.name) && hunter.rank.equals(profile.rank)
                            && hunter.hunterClass.equals(profile.hunterClass) && guild.id.equals(profile.slrGuildId),
                    "Real native profile creation registers each projected name on the matching native identity");
        }
        var projected = NativeOriginalGuildDefinitions.projectSaved(owner, definition);
        helper.assertTrue(projected.rosterSize() == ordinarySlots + 1 && projected.targetRosterSize() == ordinarySlots + 1,
                "The saved member reservation supplies the actual native initial and target quotas");
        var rosterIds = guild.hunters.stream().map(h -> h.id).collect(java.util.stream.Collectors.toSet());
        helper.assertTrue(guild.teams.stream().flatMap(team -> team.memberIds.stream()).allMatch(rosterIds::contains),
                "Native team references contain only registered founding IDs, not temporary IDs");
        helper.assertTrue(expected.equals(actual) && owner.allHunterProfiles().size() == guild.hunters.size(),
                "Native seeding uses precisely the original reserved roster without extra people");
        helper.assertTrue(used.containsAll(HunterNameGenerator.usedNames(owner)),
                "Subsequent native seeding sees the projected names in its own reservation set");
        var ids = guild.hunters.stream().map(h -> h.id).collect(java.util.stream.Collectors.toSet());
        var saved = owner.save(new CompoundTag(), helper.getLevel().registryAccess());
        var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (HunterSocietySavedData) load.invoke(null, saved, helper.getLevel().registryAccess());
        ensure.invoke(null, helper.getLevel(), guilds, restored, definition, used);
        helper.assertTrue(guilds.allGuilds().size() == 1 && ids.equals(guild.hunters.stream()
                        .map(h -> h.id).collect(java.util.stream.Collectors.toSet()))
                        && expected.equals(guild.hunters.stream().map(h -> h.name).collect(java.util.stream.Collectors.toSet())),
                "Repeat native repair retains the saved guild and member identities");
        helper.succeed();
    }
}
