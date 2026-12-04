package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class EvolutionPolicyGameTests {
    private EvolutionPolicyGameTests() {}

    @GameTest(template = "empty", batch = "evolution_policy", timeoutTicks = 40)
    public static void evolutionSettingsPersistExactFlagsAndPreserveUnknownRecords(GameTestHelper helper) throws Exception {
        var registries = helper.getLevel().registryAccess();
        var data = new EvolutionPolicyData();
        helper.assertTrue(!data.policy().npcGrowth() && !data.policy().monsterGrowth() && !data.policy().factions(),
                "Installing the expansion cannot activate a world");
        data.change(0, EvolutionPolicy.Feature.NPC_GROWTH, true);
        data.change(1, EvolutionPolicy.Feature.FACTIONS, true);
        var original = data.save(new CompoundTag(), registries);
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(original, bytes);
        var read = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.create(1_048_576));
        var restored = EvolutionPolicyData.load(read, registries);
        helper.assertTrue(restored.healthy() && restored.policy().equals(data.policy())
                        && restored.save(new CompoundTag(), registries).equals(original),
                "Native compressed persistence retains the exact per-world choice and revision");
        var legacy = original.copy(); legacy.putInt("schema",1);
        legacy.remove("supernatural_combat"); legacy.remove("npc_partial_authority"); legacy.remove("npc_complete_authority");
        var migrated = EvolutionPolicyData.load(legacy,registries);
        helper.assertTrue(migrated.healthy() && migrated.policy().npcGrowth() && migrated.policy().factions()
                        && !migrated.policy().supernaturalCombat() && !migrated.policy().npcPartialAuthority()
                        && !migrated.policy().npcCompleteAuthority() && !migrated.policy().npcDivineProgression(),
                "Earlier adopted worlds keep their choices without silently gaining advanced combat or Authority");
        data.change(data.policy().revision(), EvolutionPolicy.Feature.NPC_DIVINE_PROGRESSION, true);
        var divine = data.save(new CompoundTag(), registries);
        helper.assertTrue(divine.getInt("schema") == 3 && EvolutionPolicyData.load(divine, registries).policy().npcDivineProgression()
                        && !restored.policy().npcDivineProgression(),
                "Only explicit new opt-in permits divine milestones; old schema stays disabled");
        var downgraded = divine.copy(); downgraded.putInt("schema", 2);
        helper.assertTrue(!EvolutionPolicyData.load(downgraded, registries).healthy(), "A divine policy cannot be silently downgraded");
        var invalid = original.copy(); invalid.putInt("schema", 99); invalid.putString("future", "preserve");
        var quarantined = EvolutionPolicyData.load(invalid, registries);
        helper.assertTrue(!quarantined.healthy() && !quarantined.isDirty()
                        && quarantined.save(new CompoundTag(), registries).equals(invalid),
                "Unsupported settings are retained without defaults overwriting the original");
        var malformed = original.copy(); malformed.putByte("npc_growth", (byte) 2);
        helper.assertTrue(!EvolutionPolicyData.load(malformed, registries).healthy(),
                "A noncanonical boolean cannot silently enable an expansion");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "evolution_policy", timeoutTicks = 40)
    public static void evolutionCommandsRequireAuthorityAndDoNotChangeOtherWorldSettings(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer();
        var source = server.createCommandSourceStack();
        var before = EvolutionPolicyServer.snapshot(server);
        var rules = helper.getLevel().getGameRules().createTag().copy();
        long gameTime = helper.getLevel().getGameTime(), dayTime = helper.getLevel().getDayTime();
        boolean denied = false;
        try { EvolutionPolicyServer.edit(source.withPermission(0), before.policy().revision(), EvolutionPolicy.Feature.NPC_GROWTH, true); }
        catch (IllegalStateException expected) { denied = true; }
        helper.assertTrue(denied && EvolutionPolicyServer.snapshot(server).equals(before),
                "An unauthorized source cannot create or mutate evolution state");
        try {
            int result = server.getCommands().getDispatcher().execute("hunterevolution npcs enable", source);
            var enabled = EvolutionPolicyServer.snapshot(server);
            helper.assertTrue(result == 1 && enabled.policy().npcGrowth()
                            && enabled.policy().monsterGrowth() == before.policy().monsterGrowth()
                            && enabled.policy().factions() == before.policy().factions(),
                    "The registered command enables only the selected expansion owner");
            helper.assertTrue(gameTime == helper.getLevel().getGameTime() && dayTime == helper.getLevel().getDayTime()
                            && rules.equals(helper.getLevel().getGameRules().createTag()),
                    "Feature adoption does not advance time or overwrite native gamerules");
        } finally {
            var current = EvolutionPolicyServer.snapshot(server);
            EvolutionPolicyServer.edit(source, current.policy().revision(), EvolutionPolicy.Feature.NPC_GROWTH, before.policy().npcGrowth());
        }
        helper.succeed();
    }
}
