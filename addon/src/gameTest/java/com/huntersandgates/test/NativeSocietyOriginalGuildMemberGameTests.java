package com.huntersandgates.test;

import com.huntersandgates.society.generation.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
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
}
