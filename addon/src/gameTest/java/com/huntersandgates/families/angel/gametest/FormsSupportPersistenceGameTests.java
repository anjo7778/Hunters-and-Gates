package com.huntersandgates.families.angel.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Actual native persistence of the fifteen assigned pre-expansion loadouts.
 * This tests compatibility, not earned mastery or a completed new moveset.
 */
@GameTestHolder("huntersgates")
public final class FormsSupportPersistenceGameTests {
    private record Legacy(String id,String first,String second,String signature) {
        List<String> names() { return List.of(first,second,signature); }
        List<String> ids() { return List.of(id+"_1",id+"_2",id+"_authority"); }
    }
    // Freeze historical names independently of the current generated catalogue:
    // SLR stores these names in its learned list, selection and both slot pages.
    private static final List<Legacy> LEGACY=List.of(
        new Legacy("angel","Hunter Seraphic Mantle","Hunter Judgment Lance","Hunter Angel Authority"),
        new Legacy("beast_transformation","Hunter Primal Form","Hunter Rending Pounce","Hunter Beast Transformation Authority"),
        new Legacy("devil","Hunter Devil Trigger","Hunter Infernal Rend","Hunter Devil Authority"),
        new Legacy("dragon","Hunter Draconic Ascension","Hunter Dragon Breath","Hunter Dragon Authority"),
        new Legacy("elemental_body","Hunter Elemental Body","Hunter Elemental Discharge","Hunter Elemental Body Authority"),
        new Legacy("phoenix","Hunter Phoenix Mantle","Hunter Rebirth Covenant","Hunter Phoenix Authority"),
        new Legacy("saiyan","Hunter Super Saiyan","Hunter Meteor Rush","Hunter Saiyan Authority"),
        new Legacy("titan","Hunter Titan Form","Hunter Titan Stomp","Hunter Titan Authority"),
        new Legacy("barriers","Hunter Aegis Dome","Hunter Bulwark Pulse","Hunter Barriers Authority"),
        new Legacy("healing","Hunter Restoring Touch","Hunter Sanctuary","Hunter Healing Authority"),
        new Legacy("purification","Hunter Purifying Light","Hunter Consecration","Hunter Purification Authority"),
        new Legacy("reflection","Hunter Mirror Ward","Hunter Reversal Field","Hunter Reflection Authority"),
        new Legacy("reinforcement","Hunter Body Reinforcement","Hunter Impact Fortification","Hunter Reinforcement Authority"),
        new Legacy("sealing","Hunter Binding Sigil","Hunter Hex Lock","Hunter Sealing Authority"),
        new Legacy("regeneration","Hunter Accelerated Recovery","Hunter Second Wind","Hunter Regeneration Authority")
    );

    @GameTestGenerator
    public static Collection<TestFunction> legacyLoadouts() {
        return LEGACY.stream().map(legacy->new TestFunction("forms_support_persistence",
            "huntersgates:forms_legacy_loadout_"+legacy.id(),"huntersgates:empty",40,0,true,
            helper->roundTrip(helper,legacy))).toList();
    }

    private static void roundTrip(GameTestHelper helper,Legacy legacy) {
        try(var original=FamilyTestFixture.awakened(helper);
            var restored=FamilyTestFixture.unawakened(helper);
            var respawn=FamilyTestFixture.unawakened(helper)) {
            var player=original.player;
            helper.assertTrue(!player.hasData(PowerProfiles.PROGRESSION),"Legacy setup starts without a new portfolio");
            // Model a real old save: the historical family attachment and native
            // learned names exist before the shared migration sees the player.
            player.setData(PowerProfiles.FAMILY,"1:"+legacy.id());
            var ids=legacy.ids();var names=legacy.names();
            for(int i=0;i<names.size();i++) {
                var nativeAbility=HunterAbilityRegistry.byName(names.get(i)).orElseThrow();
                helper.assertTrue(nativeAbility.id().getNamespace().equals("huntersgates")
                    &&nativeAbility.id().getPath().equals(ids.get(i))
                    &&PowerAbilities.byId(ids.get(i)).name().equals(names.get(i)),"Historical native name still identifies the exact stable skill");
                NativeHunterAccess.learn(player,names.get(i));
                helper.assertTrue(NativeHunterAccess.hasLearned(player,names.get(i)),"Old native learned entry exists");
            }
            helper.assertTrue(NativeHunterAccess.equip(player,names.get(0),1)
                &&NativeHunterAccess.equip(player,names.get(1),8)
                &&NativeHunterAccess.equip(player,names.get(2),16),"Both native slot pages retain the historical loadout");
            original.state().PselectedPower=legacy.signature();
            var nativeClass=NativeHunterAccess.hunterClass(player);
            var rank=NativeHunterAccess.rank(player);var level=NativeHunterAccess.level(player);
            var mana=NativeHunterAccess.mana(player);var system=NativeHunterAccess.isSystemPlayer(player);

            PowerProfiles.ensureAwakening(player);
            var portfolio=PowerProgression.get(player).orElseThrow();
            var progress=portfolio.families().get(legacy.id());
            helper.assertTrue(portfolio.families().keySet().equals(Set.of(legacy.id()))
                &&progress.earned()==PowerMastery.BEGINNER&&progress.completed().isEmpty()&&progress.evidence().isEmpty()
                &&progress.legacyAbilities().equals(Set.copyOf(ids)),"Migration preserves only actual old skills without granting mastery or another family");
            var signature=PowerCatalog.get().abilities().get(ids.get(2));
            helper.assertTrue(signature.tier().equals("signature")
                &&!PowerCatalog.get().families().get(legacy.id()).authorityEligible()
                &&PowerEvolution.canUse(player,signature),"The preserved old ultimate remains a signature without a true Authority grant");
            for(var ability:PowerCatalog.get().abilities().values())if(ability.family().equals(legacy.id())&&!ids.contains(ability.id())
                    &&!ability.tier().equals("awakening")&&ability.requiredMastery().ordinal()>PowerMastery.BEGINNER.ordinal())
                helper.assertTrue(!PowerEvolution.canUse(player,ability)&&!NativeHunterAccess.hasLearned(player,ability.name()),
                    "Legacy migration cannot silently unlock an added high-stage technique");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass)
                &&NativeHunterAccess.rank(player).equals(rank)&&NativeHunterAccess.level(player)==level
                &&NativeHunterAccess.mana(player)==mana&&NativeHunterAccess.isSystemPlayer(player)==system,
                "Migration leaves native class, rank, level, resource and System ownership unchanged");

            var learned=List.copyOf(NativeHunterAccess.learned(player));
            restored.player.load(player.saveWithoutId(new CompoundTag()));
            assertLoadout(helper,restored.player,legacy,learned);
            helper.assertTrue(PowerProgression.get(restored.player).orElseThrow().equals(portfolio),
                "Actual entity NBT load preserves the complete migrated portfolio");
            PowerProfiles.ensureAwakening(restored.player);
            helper.assertTrue(PowerProgression.get(restored.player).orElseThrow().equals(portfolio)
                &&NativeHunterAccess.mana(restored.player)==mana,"Reload reevaluation is idempotent and cannot charge native mana");

            EventHooks.onPlayerClone(respawn.player,player,true);
            helper.assertTrue(PowerProgression.get(respawn.player).orElseThrow().equals(portfolio),
                "The actual death-clone event preserves family and legacy signature witnesses");
            assertLoadout(helper,respawn.player,legacy,learned);
        }
        helper.succeed();
    }

    private static void assertLoadout(GameTestHelper helper,ServerPlayer player,Legacy legacy,List<String> learned) {
        var names=legacy.names();
        helper.assertTrue(NativeHunterAccess.learned(player).equals(learned)
            &&NativeHunterAccess.equipped(player,1).equals(names.get(0))
            &&NativeHunterAccess.equipped(player,8).equals(names.get(1))
            &&NativeHunterAccess.equipped(player,16).equals(names.get(2))
            &&player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null)
                .orElseThrow().PselectedPower.equals(legacy.signature()),
            "Native learned names, selection and both saved slot pages survive the native lifecycle");
    }
}
