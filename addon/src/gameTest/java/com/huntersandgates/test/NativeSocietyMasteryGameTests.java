package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Policy changes are synchronous and isolated in their own batch; native XP remains authoritative. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMasteryGameTests {
    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void nativeRewardDuringExecutionCannotLosePaymentOrEarnedCheckpoint(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.LIGHTNING)) {
            fixture.profile().level=20;
            fixture.profile().xp=HunterProgressionRules.xpForNextLevel(20)-1;
            boolean[] rewarded={false};
            var challenge=new MasteryChallenge("native_chain_trial",PowerMastery.INTERMEDIATE,Set.of(MasteryEvidence.Kind.CHAIN),Set.of("arc_lightning"),1,1,1,20,1,false);
            Consumer<LivingIncomingDamageEvent> reward=event->{
                if(!rewarded[0]&&event.getEntity()==fixture.target()&&event.getSource().getEntity()==fixture.hunter()){
                    rewarded[0]=true;
                    HunterProgressionRules.awardXp(fixture.profile(),1);
                    helper.assertTrue(PowerProgression.observe(fixture.hunter(),"lightning",List.of(challenge),new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),fixture.target().getUUID(),"arc_lightning",MasteryEvidence.Kind.CHAIN,helper.getLevel().getGameTime(),event.getAmount(),true,false,false)),"Actual outgoing native damage can complete its authored milestone during the resource commit");
                }
            };
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,reward);
            try {
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter(),PowerCatalog.get().abilities().get("arc_lightning")),
                        "A successful native attack can synchronously advance native XP and independent family mastery");
            } finally { NeoForge.EVENT_BUS.unregister(reward); }
            var state=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            helper.assertTrue(rewarded[0]&&fixture.profile().level==21&&fixture.profile().xp==0
                            &&state.earnedMastery()==PowerMastery.INTERMEDIATE
                            &&!state.ready("arc_lightning",helper.getLevel().getServer().overworld().getGameTime())
                            &&fixture.profile().combatFatigue>0&&fixture.profile().combatSkillsUsed==1,
                    "Reentrant native rewards preserve the earned checkpoint and the same action's fatigue/cooldown commit");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void restrictedAbilitiesCannotBypassSharedOrDirectEntryPoints(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            fixture.profile().level=41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            var state=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            var beam=PowerCatalog.get().abilities().get("gaster_blaster");
            var shortcut=PowerCatalog.get().abilities().get("shortcut");
            var start=fixture.hunter().position();
            helper.assertTrue(!PowerEngine.castNpc(fixture.hunter(),beam)
                            &&!PowerEngine.execute(fixture.hunter(),beam)
                            &&!PowerRuntime.teleport(fixture.hunter(),6)
                            &&!PowerRuntime.teleport(fixture.hunter(),shortcut.id(),shortcut.steps().getFirst()),
                    "AI, direct execution and public movement helpers enforce the effective ability cap");
            var uncredited=PowerConstructEntity.create(fixture.hunter(),PowerFamily.SANS,
                    PowerConstructEntity.BLASTER,fixture.hunter().getEyePosition(),fixture.hunter().getLookAngle(),10,0);
            helper.assertTrue(uncredited.isRemoved(),"An NPC construct without an originating ability fails closed");
            var mismatched=PowerConstructEntity.create(fixture.hunter(),PowerFamily.SANS,"bone_barrage",
                    PowerConstructEntity.BONE,fixture.hunter().getEyePosition(),fixture.hunter().getLookAngle(),3,0)
                    .configure(beam.steps().getFirst());
            helper.assertTrue(mismatched.isRemoved(),"A low-stage construct label cannot authorize another ability's configuration");
            helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().equals(state)
                            &&fixture.profile().combatFatigue==0&&fixture.profile().combatSkillsUsed==0
                            &&fixture.hunter().position().equals(start),
                    "Rejected higher-stage actions change neither resources, saved progress nor position");
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter(),PowerCatalog.get().abilities().get("bone_barrage")),
                    "A lower-stage ability remains usable under the same family cap");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void loweringCapCancelsOnlyHigherConstructsAndKeepsTheirPayment(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            fixture.profile().level=41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            policy.set("sans",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(PowerEngine.execute(fixture.hunter(),PowerCatalog.get().abilities().get("bone_barrage")),
                    "The allowed low-stage attack is active before the policy change");
            helper.assertTrue(PowerEngine.castNpc(fixture.hunter(),PowerCatalog.get().abilities().get("gaster_blaster")),
                    "The higher-stage beam starts and pays its real native fatigue");
            var constructs=NativeSocietyCombatGameTests.constructs(fixture.hunter());
            var beam=constructs.stream().filter(c->c.kind()==PowerConstructEntity.BLASTER).findFirst().orElseThrow();
            var bones=constructs.stream().filter(c->c.kind()==PowerConstructEntity.BONE).toList();
            var session=PowerCombat.castSession(fixture.hunter());
            var state=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            int fatigue=fixture.profile().combatFatigue;
            float health=fixture.target().getHealth();
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            helper.assertTrue(beam.isRemoved()&&bones.size()==3&&bones.stream().noneMatch(Entity::isRemoved)
                            &&PowerCombat.isCurrentSession(fixture.hunter(),session),
                    "Immediate policy reconciliation removes the beam while preserving bones and their cast session");
            for(int i=0;i<30;i++)beam.tick();
            helper.assertTrue(fixture.target().getHealth()==health&&state.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                            &&fatigue>0&&fixture.profile().combatFatigue==fatigue,
                    "A canceled beam cannot fire later or refund an already committed cast");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void capsKeepLowerBuffsAndNeverRestrictPlayers(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.LIGHTNING);
            var player=TestHunters.awakened(helper)) {
            fixture.profile().level=41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            policy.set("lightning",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            double base=fixture.hunter().getAttributeValue(Attributes.MOVEMENT_SPEED);
            helper.assertTrue(PowerEngine.execute(fixture.hunter(),PowerCatalog.get().abilities().get("lightning_mantle")),"Native mantle begins");
            policy.set("lightning",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter())==1
                            &&fixture.hunter().getAttributeValue(Attributes.MOVEMENT_SPEED)>base
                            &&!PowerEngine.execute(fixture.hunter(),PowerCatalog.get().abilities().get("arc_lightning")),
                    "A permitted lower-stage buff survives while the higher-stage lightning attack is locked");
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            helper.getLevel().addNewPlayer(player.player);
            PowerProfiles.assignForTest(player.player,PowerFamily.SANS);
            helper.assertTrue(PowerEngine.execute(player.player,PowerCatalog.get().abilities().get("gaster_blaster")),
                    "NPC mastery settings do not restrict the player's native ability path");
            PowerCombat.clear(player.player);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void nativeAwardPersistsEarnedStagesSeparatelyFromConfiguredCap(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            grantEarned(fixture.hunter(),PowerMastery.INTERMEDIATE);
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            fixture.profile().level=20;
            fixture.profile().xp=HunterProgressionRules.xpForNextLevel(20)-1;
            long sessions=fixture.profile().trainingSessions;
            HunterProgressionRules.awardXp(fixture.profile(),1);
            var earned=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            helper.assertTrue(fixture.profile().level==21&&fixture.profile().xp==0
                            &&fixture.profile().trainingSessions==sessions&&earned.earnedMastery()==PowerMastery.INTERMEDIATE
                            &&NativeSocietyPowerBridge.mastery(fixture.hunter()).orElseThrow()==PowerMastery.BEGINNER,
                    "Native XP changes native level while the already earned individual stage stays saved under a lower access cap");
            var loaded=SocietyHunterProfile.load(fixture.profile().save());
            helper.assertTrue(((NativeGrowthCarrier)(Object)loaded).hg$getPowers().equals(earned),
                    "Native serialization keeps earned mastery and cooldown state together");
            loaded.level=1;
            fixture.data().putHunterProfile(loaded);
            NativeSocietyPowerBridge.observeMastery(loaded);
            policy.set("sans",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.INTERMEDIATE
                            &&NativeSocietyPowerBridge.mastery(fixture.hunter()).orElseThrow()==PowerMastery.INTERMEDIATE,
                    "Same-character replacement and lifting a cap preserve earned progress without granting unearned stages");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void balancedNaturalCapAndUnrestrictedEarnedStageRemainDistinct(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            grantEarned(fixture.hunter(),PowerMastery.TRANSCENDENT);
            fixture.profile().level=1;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            long xp=fixture.profile().xp;
            policy.set("sans",PowerPolicy.MasteryMode.BALANCED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.mastery(fixture.hunter()).orElseThrow()==PowerMastery.ADVANCED,
                    "Balanced uses this character's immutable native aptitude50 rather than rank or family rarity");
            policy.set("sans",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.mastery(fixture.hunter()).orElseThrow()==PowerMastery.TRANSCENDENT,
                    "Unrestricted permits earned Transcendence independently of the native level");
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.mastery(fixture.hunter()).orElseThrow()==PowerMastery.MASTER
                            &&NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.TRANSCENDENT
                            &&fixture.profile().rank.equals("E")&&fixture.profile().xp==xp,
                    "A mastery cap neither erases progress nor promotes Hunter rank or creates XP");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void unmanagedHuntersDoNotAcquireFictitiousMastery(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper)) {
            policy.set("sans",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            var hunter=(HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(hunter!=null,"Native hunter entity exists");
            hunter.getPersistentData().putString("huntersgates_family_v1","sans");
            hunter.getPersistentData().putInt("level",100);
            helper.assertTrue(PowerCombat.canUseAbility(hunter,"bone_barrage")&&!PowerCombat.canUseAbility(hunter,"gaster_blaster"),
                    "Unmanaged hunters retain only Beginner support; arbitrary entity tags cannot impersonate native mastery");
            hunter.discard();
        }
        helper.succeed();
    }

    private static void grantEarned(HunterEntity hunter,PowerMastery stage){
        var state=NativePowerStorage.state(hunter).orElseThrow();var portfolio=state.portfolio();var old=portfolio.families().get(state.familyId());
        NativePowerStorage.setState(hunter,state.withPortfolio(portfolio.progress(state.familyId(),old.preserveLegacy(stage,Set.of()))));
    }
    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void earnedTranscendentMasteryNeverGrantsPlayerAuthority(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            fixture.profile().level=100;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            grantEarned(fixture.hunter(),PowerMastery.TRANSCENDENT);
            policy.set("sans",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            var authority=PowerCatalog.get().abilities().get("sans_authority");
            var before=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            int fatigue=fixture.profile().combatFatigue;
            long skills=fixture.profile().combatSkillsUsed;
            helper.assertTrue(authority!=null&&authority.tier().equals("authority")
                            &&NativeSocietyPowerBridge.mastery(fixture.hunter()).orElseThrow()==PowerMastery.TRANSCENDENT,
                    "The real native hunter has earned the unrestricted highest NPC mastery stage");
            helper.assertTrue(!NativeSocietyPowerBridge.canUseAbility(fixture.hunter(),authority)
                            &&!PowerEngine.castNpc(fixture.hunter(),authority)
                            &&!PowerEngine.execute(fixture.hunter(),authority)
                            &&!PowerCombat.canUseAbility(fixture.hunter(),authority.id()),
                    "NPC Transcendent mastery cannot enter any player-only Authority execution route");
            helper.assertTrue(before.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                            &&fatigue==fixture.profile().combatFatigue&&skills==fixture.profile().combatSkillsUsed
                            &&NativeSocietyCombatGameTests.constructs(fixture.hunter()).isEmpty(),
                    "Rejected Authority attempts preserve native resources, progression and effects");
        }
        helper.succeed();
    }

    private static final class PolicyScope implements AutoCloseable {
        private final MinecraftServer server;
        private final PowerPolicy original;
        private final GameTestHelper helper;
        PolicyScope(GameTestHelper helper){this.helper=helper;server=helper.getLevel().getServer();original=PowerPolicyServer.policy(server);}
        void set(String family,PowerPolicy.MasteryMode mode,PowerMastery cap){
            var before=PowerPolicyServer.policy(server);
            var families=new LinkedHashMap<>(before.families());
            var rule=families.get(family);
            families.put(family,new PowerPolicy.FamilyRule(rule.availability(),rule.rarity(),rule.playerWeight(),rule.npcWeight(),
                    rule.npcOptIn(),rule.reservePlayer(),new PowerPolicy.MasteryRule(mode,cap)));
            var next=new PowerPolicy(families,before.playerPools(),before.npcPools(),before.npcMastery(),before.playerStart());
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),next);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(next),"Trusted test policy commits atomically");
        }
        @Override public void close(){PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);}
    }
}
