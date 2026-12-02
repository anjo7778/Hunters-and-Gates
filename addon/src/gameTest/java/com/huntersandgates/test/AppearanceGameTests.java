package com.huntersandgates.test;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class AppearanceGameTests {
    private AppearanceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void survivalCosmeticsAreOwnedAndDoNotChangeNativeProgress(GameTestHelper helper)
            throws CommandSyntaxException {
        try (var original = TestHunters.awakened(helper);
             var other = TestHunters.awakened(helper);
             var newcomer = TestHunters.unawakened(helper)) {
            var player = original.player;
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            PowerProfiles.assignForTest(other.player, PowerFamily.LIGHTNING);
            var source = player.createCommandSourceStack().withPermission(0);
            var nativeClass = NativeHunterAccess.hunterClass(player);
            var rank = NativeHunterAccess.rank(player);
            var learned = NativeHunterAccess.learned(player);
            double mana = NativeHunterAccess.mana(player);
            helper.assertTrue(run(source, "hunterappearance status") == 1
                    && !player.hasData(AppearanceProfiles.SANS), "Reading Classic must not create saved data");
            helper.assertTrue(run(source, "hunterappearance preset crimson") == 1, "Survival preset applies");
            var firstCast = AppearanceProfiles.snapshotForCast(player);
            helper.assertTrue(firstCast.equals(SansAppearance.preset("crimson")), "Cast captures selected preset");
            helper.assertTrue(run(source, "hunterappearance color eye 123456") == 1, "Survival color edit applies");
            helper.assertTrue(run(source, "hunterappearance intensity 73") == 1, "Intensity applies");
            var edited = AppearanceProfiles.snapshotForCast(player);
            helper.assertTrue(edited.rgb(SansAppearance.Channel.EYE) == 0x123456 && edited.intensity() == .73,
                    "Owner receives independent color/intensity");
            helper.assertTrue(firstCast.rgb(SansAppearance.Channel.EYE) == 0xFF303D,
                    "Changing a profile cannot mutate an already captured snapshot");
            String saved = player.getData(AppearanceProfiles.SANS);
            helper.assertTrue(run(source, "hunterappearance color eye nonsense") == 0
                    && saved.equals(player.getData(AppearanceProfiles.SANS)), "Malformed input preserves prior selection");
            helper.assertTrue(run(other.player.createCommandSourceStack().withPermission(0), "hunterappearance preset crimson") == 0,
                    "A foreign family cannot customize Sans");
            helper.assertTrue(run(newcomer.player.createCommandSourceStack().withPermission(0), "hunterappearance preset crimson") == 0,
                    "Unawakened players cannot customize Sans");
            helper.assertTrue(!other.player.hasData(AppearanceProfiles.SANS) && !newcomer.player.hasData(AppearanceProfiles.SANS)
                            && AppearanceProfiles.snapshotForCast(other.player).equals(SansAppearance.CLASSIC),
                    "Rejected writes and fallback are isolated");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass)
                    && NativeHunterAccess.rank(player).equals(rank)
                    && NativeHunterAccess.learned(player).equals(learned)
                    && NativeHunterAccess.mana(player) == mana
                    && !NativeHunterAccess.isSystemPlayer(player)
                    && PowerProfiles.family(player).orElseThrow() == PowerFamily.SANS,
                    "Cosmetics do not change SLR progress, mana, System or family");
            helper.assertTrue(run(source, "hunterappearance reset") == 1
                    && AppearanceProfiles.saved(player).equals(SansAppearance.CLASSIC), "Explicit reset restores Classic");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void appearancePersistsAndUnknownVersionsArePreserved(GameTestHelper helper)
            throws CommandSyntaxException {
        try (var original = TestHunters.awakened(helper);
             var restored = TestHunters.unawakened(helper);
             var respawn = TestHunters.unawakened(helper)) {
            var player = original.player;
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            var custom = AppearanceProfiles.change(player, previous -> SansAppearance.preset("crimson")
                    .withColor(SansAppearance.Channel.BEAM_GLOW, 0xFF0077));
            restored.player.load(player.saveWithoutId(new CompoundTag()));
            EventHooks.onPlayerClone(respawn.player, player, true);
            helper.assertTrue(custom.equals(AppearanceProfiles.saved(restored.player)), "Save/load preserves palette");
            helper.assertTrue(custom.equals(AppearanceProfiles.saved(respawn.player)), "Death cloning preserves palette");
            player.setData(AppearanceProfiles.SANS, "9:future_appearance");
            helper.assertTrue(AppearanceProfiles.snapshotForCast(player).equals(SansAppearance.CLASSIC),
                    "Unknown data renders with Classic fallback");
            helper.assertTrue(run(player.createCommandSourceStack().withPermission(0), "hunterappearance reset") == 0
                            && "9:future_appearance".equals(player.getData(AppearanceProfiles.SANS)),
                    "Unknown saved versions must not be overwritten");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void editorDraftIsAtomicAndRejectsStaleBaseline(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            var baseline = AppearanceProfiles.saved(player);
            var crimson = SansAppearance.preset("crimson");
            var result = AppearanceProfiles.saveDraft(player, baseline.encode(), crimson.encode());
            helper.assertTrue(result.equals(crimson) && AppearanceProfiles.saved(player).equals(crimson),
                    "Editor applies a complete validated profile");
            boolean stale = false, malformed = false;
            try { AppearanceProfiles.saveDraft(player, baseline.encode(), SansAppearance.preset("void").encode()); }
            catch (IllegalStateException expected) { stale=true; }
            try { AppearanceProfiles.saveDraft(player, crimson.encode(), "invalid"); }
            catch (IllegalArgumentException expected) { malformed=true; }
            helper.assertTrue(stale && malformed && AppearanceProfiles.saved(player).equals(crimson),
                    "Stale/malformed drafts must not overwrite the authoritative palette");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void actualConstructsCaptureIndependentOwnerPalettes(GameTestHelper helper) {
        try (var first = TestHunters.awakened(helper);
             var second = TestHunters.awakened(helper)) {
            PowerProfiles.assignForTest(first.player,PowerFamily.SANS);
            PowerProfiles.assignForTest(second.player,PowerFamily.SANS);
            var crimson=SansAppearance.preset("crimson");
            var frost=SansAppearance.preset("frost");
            AppearanceProfiles.change(first.player,old->crimson);
            AppearanceProfiles.change(second.player,old->frost);
            var a=PowerConstructEntity.create(first.player,PowerConstructEntity.BLASTER,
                    first.player.position(),new Vec3(0,0,1),0,0);
            var b=PowerConstructEntity.create(second.player,PowerConstructEntity.BONE,
                    second.player.position(),new Vec3(0,0,1),0,0);
            try {
                helper.assertTrue(a.visualAppearance().equals(crimson)&&b.visualAppearance().equals(frost),
                        "Actual constructs must capture their individual owner palette");
                helper.assertTrue(a.visualOwner().filter(first.player.getUUID()::equals).isPresent()
                                &&b.visualOwner().filter(second.player.getUUID()::equals).isPresent()
                                &&a.visualEyeLifetime()==31&&b.visualEyeLifetime()==12,
                        "Eye pulses must use actual independent construct owners and bounded default lifetime");
                AppearanceProfiles.change(first.player,old->SansAppearance.CLASSIC);
                helper.assertTrue(a.visualAppearance().equals(crimson),
                        "An existing construct keeps its immutable visual snapshot");
                var c=PowerConstructEntity.create(first.player,PowerConstructEntity.BLASTER,
                        first.player.position(),new Vec3(0,0,1),0,0);
                try {
                    helper.assertTrue(c.visualAppearance().equals(SansAppearance.CLASSIC),
                            "A new construct reflects the newly saved palette");
                } finally { c.discard(); }
            } finally { a.discard(); b.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void shortcutCosmeticUsesValidatedEndpointsAndCapturedColor(GameTestHelper helper) {
        try (var fixture=TestHunters.awakened(helper)) {
            var player=fixture.player;
            PowerProfiles.assignForTest(player,PowerFamily.SANS);
            var crimson=SansAppearance.preset("crimson");
            AppearanceProfiles.change(player,old->crimson);
            for(int x=0;x<8;x++)for(int z=0;z<8;z++){
                helper.setBlock(new BlockPos(x,0,z),Blocks.STONE);
                helper.setBlock(new BlockPos(x,1,z),Blocks.AIR);
                helper.setBlock(new BlockPos(x,2,z),Blocks.AIR);
                helper.setBlock(new BlockPos(x,3,z),Blocks.AIR);
            }
            BlockPos start=helper.absolutePos(new BlockPos(3,1,1));
            player.setPos(start.getX()+.5,start.getY(),start.getZ()+.5);
            player.setYRot(0);player.setXRot(0);
            // First verify a valid, supported destination and the actual native path.
            Vec3 departure=player.position().add(0,1,0);
            Vec3 expected=PowerCombat.shortcutDestination(player);
            helper.assertTrue(expected!=null,"Shortcut fixture has no valid destination");
            helper.assertTrue(PowerCombat.shortcut(player),"Validated shortcut must succeed");
            var effects=helper.getLevel().getEntitiesOfClass(PowerEffectEntity.class,
                    player.getBoundingBox().inflate(16),e->e.ownedBy(player)&&e.style()==PowerEffectEntity.SHORTCUT);
            try {
                helper.assertTrue(effects.size()==1,"Exactly one bounded endpoint effect should be created");
                var effect=effects.getFirst();
                helper.assertTrue(effect.position().distanceToSqr(departure)<.0001
                                &&effect.position().add(effect.end()).distanceToSqr(expected.add(0,1,0))<.0001
                                &&player.position().distanceToSqr(expected)<.0001,
                        "Visual endpoints must match the validated teleport");
                helper.assertTrue(effect.colorArgb()==crimson.glowArgb(SansAppearance.Channel.SHORTCUT)
                                &&effect.auraArgb()==crimson.opaqueArgb(SansAppearance.Channel.AURA)
                                &&effect.soulArgb()==crimson.glowArgb(SansAppearance.Channel.SOUL)
                                &&effect.eyeArgb()==crimson.glowArgb(SansAppearance.Channel.EYE)
                                &&effect.visualOwner().filter(player.getUUID()::equals).isPresent()
                                &&effect.lifetime()==16,"Shortcut must use saved tint and finite lifetime");
                AppearanceProfiles.change(player,old->SansAppearance.CLASSIC);
                helper.assertTrue(effect.colorArgb()==crimson.glowArgb(SansAppearance.Channel.SHORTCUT)
                                &&effect.soulArgb()==crimson.glowArgb(SansAppearance.Channel.SOUL)
                                &&effect.eyeArgb()==crimson.glowArgb(SansAppearance.Channel.EYE),
                        "Active endpoint effect must retain its original palette");
                helper.assertTrue(!PowerEffectEntity.spawnShortcut(player,departure,departure,crimson)
                        &&!PowerEffectEntity.spawnShortcut(player,departure,departure.add(0,0,100),crimson),
                        "Degenerate or oversized visual endpoints must fail closed");
            } finally { effects.forEach(PowerEffectEntity::discard); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void eyePreferencesAreOwnedAndPersistWithoutChangingProgress(GameTestHelper helper) throws CommandSyntaxException {
        try(var original=TestHunters.awakened(helper);var other=TestHunters.awakened(helper);
            var restored=TestHunters.unawakened(helper);var respawn=TestHunters.unawakened(helper)){
            var player=original.player;
            PowerProfiles.assignForTest(player,PowerFamily.SANS);
            PowerProfiles.assignForTest(other.player,PowerFamily.LIGHTNING);
            var source=player.createCommandSourceStack().withPermission(0);
            var learned=NativeHunterAccess.learned(player);
            double mana=NativeHunterAccess.mana(player);
            helper.assertTrue(!player.hasData(AppearanceProfiles.SANS_EYE)
                    &&AppearanceProfiles.eyeSettings(player).equals(com.huntersandgates.appearance.SansEyeSettings.DEFAULT),
                    "Awakened Sans has a default cast glow preference without a write");
            helper.assertTrue(run(source,"hunterappearance eye mode always_on")==1
                    &&run(source,"hunterappearance eye side right")==1,"Survival eye preferences apply");
            var saved=AppearanceProfiles.eyeSettings(player);
            helper.assertTrue(saved.encode().equals("1:always_on:right"),"Both preferences are stored");
            helper.assertTrue(run(other.player.createCommandSourceStack().withPermission(0),"hunterappearance eye mode always_on")==0,
                    "Foreign family cannot change Sans eye settings");
            restored.player.load(player.saveWithoutId(new CompoundTag()));
            EventHooks.onPlayerClone(respawn.player,player,true);
            helper.assertTrue(saved.equals(AppearanceProfiles.eyeSettings(restored.player))
                    &&saved.equals(AppearanceProfiles.eyeSettings(respawn.player)),"Eye preferences survive load and death clone");
            player.setData(AppearanceProfiles.SANS_EYE,"9:future_eye");
            helper.assertTrue(run(source,"hunterappearance eye mode off")==0
                    &&player.getData(AppearanceProfiles.SANS_EYE).equals("9:future_eye"),"Unknown data remains intact");
            helper.assertTrue(NativeHunterAccess.learned(player).equals(learned)&&NativeHunterAccess.mana(player)==mana
                    &&!player.hasData(AppearanceProfiles.SANS),"Eye preference is separate from progression, mana and palette");
        }
        helper.succeed();
    }

    private static int run(CommandSourceStack source, String command) throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(command, source);
    }
}
