package com.huntersandgates.test;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Actual native class, learned-skill, payment and saved-data boundaries. No separate family assignment. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class HunterClassesGameTests {
    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void nativeClassKitsDoNotAssignAnIndependentPowerFamily(GameTestHelper helper){
        for(var role:HunterRole.values())try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;
            var nativeClass=HunterClassRegistry.byId(net.minecraft.resources.ResourceLocation.parse(role.nativeId())).orElseThrow();
            helper.assertTrue(HunterClassRegistry.assign(player,nativeClass),"Native class assignment is fixture setup");
            double mana=NativeHunterAccess.mana(player),xp=fixture.state().Xp,level=fixture.state().Level;
            String rank=NativeHunterAccess.rank(player);
            PowerProfiles.ensureAwakening(player);
            Set<String> names=HunterClassAccess.skills(player).stream().map(PowerCatalog.Ability::name).collect(Collectors.toSet());
            helper.assertTrue(HunterClassAccess.role(player).orElseThrow()==role,"Exact native registry id determines the role");
            helper.assertTrue(NativeHunterAccess.learned(player).containsAll(names),"Every class technique is learned through SLR");
            for(var ability:PowerCatalog.get().abilities().values())
                helper.assertTrue(PowerCombat.canUseAbility(player,ability.id())==role.permits(ability.id()),
                        "Class admission must match the curated kit: "+role+" / "+ability.id());
            helper.assertTrue(!player.hasData(PowerProfiles.FAMILY)&&!player.hasData(PowerProfiles.PROGRESSION),
                    "Class reconciliation creates no independent family or mastery progression");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass.id())&&NativeHunterAccess.rank(player).equals(rank)
                            &&NativeHunterAccess.mana(player)==mana&&fixture.state().Xp==xp&&fixture.state().Level==level,
                    "Reconciliation preserves native class, rank, XP, level and mana");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void retiredSkillsAreArchivedBeforeNativeSlotsAreCleared(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            var old=PowerCatalog.get().abilities().get("bone_barrage");
            player.setData(PowerProfiles.FAMILY,"1:sans");
            var previous=new CompoundTag();previous.putInt("future_schema",99);
            player.setData(PowerProfiles.PROGRESSION,previous.copy());
            helper.assertTrue(NativeHunterAccess.learn(player,old.name())&&NativeHunterAccess.equip(player,old.name(),1),"Real old learned skill and slot are migration setup");
            double mana=NativeHunterAccess.mana(player);
            PowerProfiles.ensureAwakening(player);
            var archive=player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE).getCompound("skills").getCompound(old.name());
            helper.assertTrue(archive.getBoolean("learned")&&archive.getList("slots",Tag.TAG_INT).getInt(0)==1,
                    "The original learned state and exact native slot were archived first");
            helper.assertTrue("1:sans".equals(player.getData(PowerProfiles.FAMILY))&&previous.equals(player.getData(PowerProfiles.PROGRESSION)),
                    "Retired family and unknown progression bytes remain preserved");
            helper.assertTrue(!NativeHunterAccess.hasLearned(player,old.name())&&!old.name().equals(NativeHunterAccess.equipped(player,1)),
                    "The retired skill is no longer learned or equipped");
            HunterAbilityRegistry.cast(player,old.name());
            helper.assertTrue(!PowerEngine.execute(player,old)&&!PowerCombat.canUseAbility(player,old.id())
                            &&NativeHunterAccess.mana(player)==mana&&!AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,old.id()),
                    "Both native registry and direct execution reject retired casting without charging or starting a cooldown");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void classChangesRevokeOldSkillsWithoutDrawingPowers(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            PowerProfiles.ensureAwakening(player);
            var fighter=PowerCatalog.get().abilities().get("super_strength_1");
            helper.assertTrue(NativeHunterAccess.hasLearned(player,fighter.name()),"Fighter learns its class skill");
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.COMBAT_MAGE),"Actual native class change is fixture setup");
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(!PowerCombat.canUseAbility(player,fighter.id())&&!NativeHunterAccess.hasLearned(player,fighter.name()),
                    "A stale skill and old class cannot authorize a cast");
            helper.assertTrue(PowerCombat.canUseAbility(player,"fire_1")&&NativeHunterAccess.hasLearned(player,PowerCatalog.get().abilities().get("fire_1").name()),
                    "Mage receives its own class kit");
            helper.assertTrue(PowerPolicyServer.acquireInitial(player.server,PowerHolder.player(player.getUUID())).isEmpty()
                            &&PowerPolicyServer.tryAcquireAdditional(player.server,PowerHolder.player(player.getUUID()),"sans").isPresent(),
                    "Old policy APIs cannot grant an independent superhero family");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void healerSkillPaysNativeManaOnceAndKeepsItsCooldown(GameTestHelper helper){
        try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.SUPPORT_MAGE),"Native healer class fixture");
            PowerProfiles.ensureAwakening(player);
            player.setHealth(Math.max(1,player.getMaxHealth()/2));
            fixture.state().MP=HunterMana.maximum(player);
            var ability=PowerCatalog.get().abilities().get("healing_1");
            int cost=com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,ability);
            double before=NativeHunterAccess.mana(player);float health=player.getHealth();
            helper.assertTrue(cost>0&&before>=cost,"The real survival healer can afford a nonzero native payment");
            HunterAbilityRegistry.cast(player,ability.name());
            helper.assertTrue(player.getHealth()>health&&Math.abs(NativeHunterAccess.mana(player)-(before-cost))<.0001,
                    "Useful class healing consumes the exact native mana quote once");
            double paid=NativeHunterAccess.mana(player);
            helper.assertTrue(AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,ability.id()),"Native cooldown is committed");
            HunterAbilityRegistry.cast(player,ability.name());
            helper.assertTrue(NativeHunterAccess.mana(player)==paid,"An immediate repeat cannot debit mana again");
        }
        helper.succeed();
    }
}
