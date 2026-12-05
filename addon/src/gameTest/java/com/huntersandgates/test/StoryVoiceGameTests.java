package com.huntersandgates.test;

import com.huntersandgates.story.voice.NativeNpcVoices;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Uses real native entity serialization; bindings never create a replacement character. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class StoryVoiceGameTests {
    private static final String EXPEDITION = "huntersgates:expedition_lead", ASSOCIATION = "huntersgates:association";
    private StoryVoiceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeHunterVoiceSurvivesEntitySerializationWithoutChangingIdentityOrPower(GameTestHelper helper) {
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter != null, "Native HunterEntity fixture exists");
        hunter.getEntityData().set(HunterEntity.DATA_Rank, "D");
        hunter.getEntityData().set(HunterEntity.DATA_HunterClass, "Mage");
        var id = hunter.getUUID();
        helper.assertTrue(NativeNpcVoices.bind(hunter, List.of(EXPEDITION)).orElseThrow().equals(EXPEDITION), "Actual hunter bound");
        var saved = hunter.saveWithoutId(new CompoundTag());
        var restored = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        restored.load(saved);
        helper.assertTrue(restored.getUUID().equals(id)
                        && NativeNpcVoices.bind(restored, List.of(ASSOCIATION)).orElseThrow().equals(EXPEDITION)
                        && restored.getEntityData().get(HunterEntity.DATA_Rank).equals("D")
                        && restored.getEntityData().get(HunterEntity.DATA_HunterClass).equals("Mage"),
                "Save/reload preserves UUID, original voice, rank and class despite changed candidates");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void villagerVoicePersistsAndCannotBeCopiedToDifferentNativeUuid(GameTestHelper helper) {
        var original = EntityType.VILLAGER.create(helper.getLevel());
        NativeNpcVoices.bind(original, List.of(ASSOCIATION));
        var stored = original.getPersistentData().getCompound(NativeNpcVoices.KEY).copy();
        var other = EntityType.VILLAGER.create(helper.getLevel());
        other.getPersistentData().put(NativeNpcVoices.KEY, stored.copy());
        helper.assertTrue(NativeNpcVoices.bind(other, List.of(EXPEDITION)).isEmpty()
                        && stored.equals(other.getPersistentData().getCompound(NativeNpcVoices.KEY)),
                "Mismatched identity is retained but not spoken or rerolled");
        var saved = original.saveWithoutId(new CompoundTag());
        var restored = EntityType.VILLAGER.create(helper.getLevel()); restored.load(saved);
        helper.assertTrue(NativeNpcVoices.profile(restored).orElseThrow().equals(ASSOCIATION), "Native villager round trip retains voice");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureAndUnknownVoiceRecordsRemainUnchanged(GameTestHelper helper) {
        var npc = EntityType.VILLAGER.create(helper.getLevel());
        NativeNpcVoices.bind(npc, List.of(ASSOCIATION));
        var stored = npc.getPersistentData().getCompound(NativeNpcVoices.KEY);
        stored.putString("profile", "future:retired_profile");
        helper.assertTrue(NativeNpcVoices.bind(npc, List.of(EXPEDITION)).orElseThrow().equals("future:retired_profile"),
                "Unknown profile survives without changing the speaker");
        stored.putInt("schema", 99); var untouched = stored.copy();
        helper.assertTrue(NativeNpcVoices.bind(npc, List.of(EXPEDITION)).isEmpty()
                        && untouched.equals(npc.getPersistentData().getCompound(NativeNpcVoices.KEY)),
                "Future schema falls back to subtitles without modifying the record");
        helper.succeed();
    }
}
