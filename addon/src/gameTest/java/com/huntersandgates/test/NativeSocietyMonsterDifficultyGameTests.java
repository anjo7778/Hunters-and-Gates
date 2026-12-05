package com.huntersandgates.test;

import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.monster.MonsterDifficultyPolicy;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Genuine registered owner commands and fresh native SavedData file reopen; no elapsed-time claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonsterDifficultyGameTests {
    @GameTest(template = "empty", batch = "native_monster_difficulty", timeoutTicks = 80)
    @SuppressWarnings("unchecked")
    public static void actualOwnerAdoptsIndependentComponentsAndReopensTheExactNativePolicy(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var server = level.getServer();
        var day = LivingTimeServer.ecologyDay(server).orElseThrow();
        var state = new MonsterSocietyState(level.getSeed(), day);
        var home = new MonsterSocietyState.Region(400, 400);
        var colony = state.found(home, MonsterSocietyState.Species.GOBLIN, day);
        var saved = new MonsterSocietySavedData(state);
        var field = MonsterSocietyServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
        var owners = (Map<MinecraftServer, MonsterSocietySavedData>) field.get(null);
        boolean present = owners.containsKey(server); var previous = owners.get(server);
        var previousHost = server.getSingleplayerProfile(); Path directory = null;
        try (var host = TestHunters.unawakened(helper); var visitor = TestHunters.unawakened(helper)) {
            // Disclosed original colony fixture; only the original configuration
            // command may adopt or revise its policy during these observations.
            owners.put(server, saved); server.setSingleplayerProfile(host.player.getGameProfile());
            var clock = LivingTimeServer.status(server); long gameTime = level.getGameTime(), dayTime = level.getDayTime();
            var dispatcher = server.getCommands().getDispatcher(); var source = host.player.createCommandSourceStack();
            helper.assertTrue(dispatcher.execute("hgmobs difficulty", source) == 1 && !state.difficulty().adopted(),
                    "Reading the existing owner command preserves legacy behavior and bytes");
            byte[] original = state.encode(); boolean denied = false;
            try { dispatcher.execute("hgmobs difficulty static 0", visitor.player.createCommandSourceStack()); }
            catch (CommandSyntaxException expected) { denied = true; }
            helper.assertTrue(denied && Arrays.equals(original, state.encode()),
                    "The real command dispatcher rejects another player before adopting a policy");
            helper.assertTrue(dispatcher.execute("hgmobs difficulty natural_dynamic 0", source) == 1
                            && state.difficulty().equals(new MonsterDifficultyPolicy(1, MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC, day)),
                    "The integrated owner explicitly selects both independent native components");
            byte[] adopted = state.encode();
            helper.assertTrue(dispatcher.execute("hgmobs difficulty static 0", source) == 0 && Arrays.equals(adopted, state.encode()),
                    "A stale policy revision cannot reinterpret the original world");
            long revision = 1;
            for (var mode : new MonsterDifficultyPolicy.Mode[]{MonsterDifficultyPolicy.Mode.STATIC,
                    MonsterDifficultyPolicy.Mode.NATURAL, MonsterDifficultyPolicy.Mode.DYNAMIC,
                    MonsterDifficultyPolicy.Mode.NATURAL_DYNAMIC, MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1}) {
                helper.assertTrue(dispatcher.execute("hgmobs difficulty " + mode.command() + " " + revision, source) == 1,
                        "Each explicitly supported component combination uses the registered owner command");
                revision++;
                helper.assertTrue(state.difficulty().revision() == revision && state.difficulty().mode() == mode
                                && state.difficulty().natural() == mode.natural() && state.difficulty().dynamic() == mode.dynamic(),
                        "The original owner retains the exact selected components and monotonic revision");
            }
            helper.assertTrue(state.difficulty().mode() == MonsterDifficultyPolicy.Mode.CATACLYSMIC_V1
                            && state.difficulty().developmentOpportunities() == 2 && state.difficulty().eliteOpportunityDivisor() == 6,
                    "The explicitly selected versioned profile retains its bounded paid opportunities");
            // The complete snapshot must remain exact, including a legitimate
            // null epoch when this world has never adopted Living Time.
            var after = LivingTimeServer.status(server);
            helper.assertTrue(state.colony(home).orElseThrow().equals(colony) && state.summary().population() == colony.population()
                            && state.evolution().size() == 0 && state.adaptation().size() == 0 && state.expedition(home).isEmpty()
                            && gameTime == level.getGameTime() && dayTime == level.getDayTime()
                            && clock.equals(after),
                    "Choosing future development changes no original body, population, supplies, earned receipt or native clock");
            byte[] expected = state.encode(); directory = Files.createTempDirectory("hg-native-monster-difficulty-");
            var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), server.registryAccess());
            saved.setDirty(); writer.set(MonsterSocietySavedData.NAME, saved); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
            var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), server.registryAccess());
            var reopened = reader.get(new SavedData.Factory<>(MonsterSocietySavedData::unreadable, MonsterSocietySavedData::load, null), MonsterSocietySavedData.NAME);
            helper.assertTrue(Files.isRegularFile(directory.resolve(MonsterSocietySavedData.NAME + ".dat"))
                            && reopened != null && reopened.healthy(level.getSeed()) && Arrays.equals(expected, reopened.state().encode())
                            && reopened.state().difficulty().equals(state.difficulty()) && reopened.state().colony(home).orElseThrow().equals(colony),
                    "A fresh original native file reader restores the same policy, resources and existing colony identity together");
        } finally {
            server.setSingleplayerProfile(previousHost);
            if (present) owners.put(server, previous); else owners.remove(server);
            if (directory != null) try (var files = Files.walk(directory)) {
                for (var path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
        helper.succeed();
    }
    private NativeSocietyMonsterDifficultyGameTests() {}
}
