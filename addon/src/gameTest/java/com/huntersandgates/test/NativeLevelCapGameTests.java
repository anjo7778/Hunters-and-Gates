package com.huntersandgates.test;

import com.mojang.serialization.Dynamic;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.LevelCapRules;

/** Real registered native rules and the vanilla save/load path. These fixtures
 * never change a running world's settings or implement another level owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeLevelCapGameTests {
    private static final String RULE = "soloLevelingLevelCap";

    @GameTest(template = "empty", batch = "native_level_cap_rules", timeoutTicks = 40)
    public static void newNativeWorldRulesDefaultToUnlimitedPlayerLevels(GameTestHelper helper) {
        var cap = SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP;
        var rules = new GameRules();
        helper.assertTrue(rules.getInt(cap) == LevelCapRules.UNLIMITED
                        && rules.createTag().getString(RULE).equals("0"),
                "The actual native rule registry gives a new world the serialized unlimited sentinel");
        helper.assertTrue(LevelCapRules.isUnlimited(rules.getInt(cap))
                        && !LevelCapRules.isCapped(200, rules.getInt(cap))
                        && !LevelCapRules.isCapped(301, rules.getInt(cap))
                        && LevelCapRules.clampLevel(301, rules.getInt(cap)) == 301,
                "The unchanged native cap logic permits the existing progression beyond 150 and 300");
        helper.assertTrue(rules.getInt(SololevelingModGameRules.SOLO_LEVELING_XP_MULTIPLIER) == 10
                        && rules.getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL) == 40
                        && rules.getInt(SololevelingModGameRules.SOLO_LEVELING_ENEMY_SCALE) == 100
                        && rules.getInt(SololevelingModGameRules.SOLO_LEVELING_BOSS_POWER) == 100,
                "The exact registration slice changes no neighboring native progression or difficulty default");
        var missing = rules.createTag();
        missing.remove(RULE);
        var loadedWithoutExplicitCap = new GameRules(new Dynamic<>(NbtOps.INSTANCE, missing));
        helper.assertTrue(loadedWithoutExplicitCap.getInt(cap) == LevelCapRules.UNLIMITED,
                "A world with no serialized cap inherits the registered native unlimited default");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "native_level_cap_rules", timeoutTicks = 40)
    public static void explicitNativeLevelCapsSurviveCompressedSaveAndReload(GameTestHelper helper) throws IOException {
        var cap = SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP;
        for (int value : new int[]{150, 300, 0}) {
            var original = new GameRules();
            original.getRule(cap).set(value, null);
            original.getRule(SololevelingModGameRules.SOLO_LEVELING_XP_MULTIPLIER).set(7, null);
            original.getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL).set(60, null);
            original.getRule(SololevelingModGameRules.SOLO_LEVELING_ENEMY_SCALE).set(125, null);
            var saved = original.createTag();
            var bytes = new ByteArrayOutputStream();
            NbtIo.writeCompressed(saved, bytes);
            var loadedTag = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.create(1_048_576));
            var loaded = new GameRules(new Dynamic<>(NbtOps.INSTANCE, loadedTag));
            helper.assertTrue(loaded.getInt(cap) == value && loaded.createTag().equals(saved)
                            && loaded.copy().getInt(cap) == value,
                    "The native compressed save and rule loader preserve the explicit cap and every other rule: " + value);
            if (value == 0) {
                helper.assertTrue(LevelCapRules.isUnlimited(loaded.getInt(cap))
                                && !LevelCapRules.isCapped(301, loaded.getInt(cap))
                                && LevelCapRules.clampLevel(301, loaded.getInt(cap)) == 301,
                        "An explicitly saved unlimited rule remains unlimited after reload");
            } else {
                helper.assertTrue(!LevelCapRules.isUnlimited(loaded.getInt(cap))
                                && LevelCapRules.isCapped(value, loaded.getInt(cap))
                                && !LevelCapRules.isCapped(value - 1, loaded.getInt(cap))
                                && LevelCapRules.clampLevel(value + 1, loaded.getInt(cap)) == value,
                        "An explicitly saved finite native cap remains effective after reload: " + value);
            }
        }
        helper.succeed();
    }

    private NativeLevelCapGameTests() {}
}
