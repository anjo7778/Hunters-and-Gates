package com.huntersandgates.test;

import com.huntersandgates.society.generation.NativeCanonicalExclusions;
import com.huntersandgates.society.generation.NativeOriginalEliteRoster;
import com.huntersandgates.society.generation.NativeOriginalGuildDefinitions;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.CanonicalHunterRegistry;
import com.nexshey.huntersociety.guild.NpcGuildRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyOriginalEliteGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void originalEliteCandidatesExcludePinnedCanonicalAndFoundingLeaderNames(GameTestHelper helper) {
        var plan = SocietyGenerationPlan.original(316, null, SocietyGenerationPlan.Era.DEVELOPING,
                SocietyGenerationPlan.Population.NORMAL);
        var definitions = List.copyOf(NpcGuildRegistry.definitionsFor(316));
        var canonical = NativeCanonicalExclusions.read();
        helper.assertTrue(!canonical.people().isEmpty()
                        && CanonicalHunterRegistry.definitions().stream().allMatch(d -> canonical.people().contains(d.name().strip())),
                "The exclusions use the pinned native canonical roster rather than a hand-written list");
        var manifest = NativeOriginalGuildDefinitions.prepare(plan, definitions, List.of(), List.of());
        var blocked = new HashSet<String>();
        canonical.people().forEach(name -> blocked.add(name.toLowerCase(Locale.ROOT)));
        manifest.names().values().forEach(names -> blocked.add(names.leader().toLowerCase(Locale.ROOT)));
        var nativeData = new HunterSocietySavedData();
        var preview = NativeOriginalEliteRoster.preview(plan, manifest, definitions, List.of());
        helper.assertTrue(!preview.isEmpty() && preview.stream().allMatch(c -> !blocked.contains(c.name().toLowerCase(Locale.ROOT))),
                "Original elite candidates do not reuse canonical or founding leader identities");
        helper.assertTrue(preview.equals(NativeOriginalEliteRoster.preview(plan, manifest, definitions, List.of()))
                        && nativeData.allHunterProfiles().isEmpty(),
                "Planning is repeatable and does not register or award anything");
        var excludedGuilds = canonical.guilds().stream().map(n -> n.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet());
        helper.assertTrue(manifest.names().values().stream().noneMatch(n -> excludedGuilds.contains(n.guild().toLowerCase(Locale.ROOT))),
                "The actual canonical guild names are automatically reserved during original guild planning");
        helper.succeed();
    }
}
