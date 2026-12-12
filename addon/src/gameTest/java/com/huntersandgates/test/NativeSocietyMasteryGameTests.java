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
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.fromId("super_strength").orElseThrow())) {
            fixture.profile().level=20;
            fixture.profile().xp=HunterProgressionRules.xpForNextLevel(20)-1;
            boolean[] rewarded={false};
            var challenge=new MasteryChallenge("native_chain_trial",PowerMastery.INTERMEDIATE,Set.of(MasteryEvidence.Kind.CHAIN),Set.of("super_strength_1"),1,1,1,20,1,false);
            Consumer<LivingIncomingDamageEvent> reward=event->{
                if(!rewarded[0]&&event.getEntity()==fixture.target()&&event.getSource().getEntity()==fixture.hunter()){
                    rewarded[0]=true;
                    HunterProgressionRules.awardXp(fixture.profile(),1);
                    helper.assertTrue(!PowerProgression.observe(fixture.hunter(),"super_strength",List.of(challenge),new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),fixture.target().getUUID(),"super_strength_1",MasteryEvidence.Kind.CHAIN,helper.getLevel().getGameTime(),event.getAmount(),true,false,false)),"Actual outgoing native damage awards native XP without creating ordinary-class family mastery");
                }
            };
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,reward);
            try {
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter(),PowerCatalog.get().abilities().get("super_strength_1")),
                        "The actual Fighter class strike can synchronously advance native XP during native payment");
            } finally { NeoForge.EVENT_BUS.unregister(reward); }
            var state=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            helper.assertTrue(rewarded[0]&&fixture.profile().level==21&&fixture.profile().xp==0
                            &&state.earnedMastery()==PowerMastery.INTERMEDIATE&&state.portfolio().families().isEmpty()
                            &&!state.ready("super_strength_1",helper.getLevel().getServer().overworld().getGameTime())
                            &&fixture.profile().combatFatigue>0&&fixture.profile().combatSkillsUsed==1,
                    "Reentrant native rewards preserve the native level checkpoint and empty class portfolio and the same action's fatigue/cooldown commit");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void restrictedAbilitiesCannotBypassSharedOrDirectEntryPoints(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            qualifyJob(helper,policy,fixture,"judgment");
            fixture.profile().level=41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            var state=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            var beam=PowerCatalog.get().abilities().get("gaster_blaster");
            var shortcut=PowerCatalog.get().abilities().get("shortcut");
            var start=fixture.hunter().position();
            helper.assertTrue(!NativeSocietyPowerBridge.canUseAbility(fixture.hunter(),beam)
                            &&!PowerCombat.canUseAbility(fixture.hunter(),beam.id())
                            &&!NativeSocietyPowerBridge.canUseAbility(fixture.hunter(),shortcut)
                            &&!PowerEngine.castNpc(fixture.hunter(),beam)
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
            var paid=NativePowerStorage.state(fixture.hunter()).orElseThrow();int fatigue=fixture.profile().combatFatigue;
            policy.set("sans",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.canUseAbility(fixture.hunter(),beam)
                            &&NativeSocietyPowerBridge.canUseAbility(fixture.hunter(),shortcut)
                            &&paid.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                            &&fixture.profile().combatFatigue==fatigue,
                    "Restoring the cap reopens already earned job techniques without granting progress or refunding the lower cast");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void loweringCapCancelsOnlyHigherConstructsAndKeepsTheirPayment(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.SANS)) {
            qualifyJob(helper,policy,fixture,"judgment");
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
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.fromId("super_strength").orElseThrow());
            var player=TestHunters.awakened(helper)) {
            qualifyJob(helper,policy,fixture,"iron_body");
            fixture.profile().level=41;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            policy.set("super_strength",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            var advanced=PowerCatalog.get().abilities().get(com.huntersandgates.monarch.MonarchTechniques.IRON_REBUKE);
            try(var lineage=com.huntersandgates.test.monarch.MonarchLineageFixture.prepare(fixture.hunter(),advanced.id())){
            helper.assertTrue(PowerCombat.canUseAbility(fixture.hunter(),advanced.id()),
                    "The actual earned Iron Body identity and exact earlier research admit its registered later technique before the cap");
            double base=fixture.hunter().getAttributeValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(PowerEngine.execute(fixture.hunter(),PowerCatalog.get().abilities().get("super_strength_2")),"Actual native Fighter buff begins");
            policy.set("super_strength",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            helper.assertTrue(PowerRuntime.activeCount(fixture.hunter())==1
                            &&fixture.hunter().getAttributeValue(Attributes.ATTACK_DAMAGE)>base
                            &&!PowerEngine.execute(fixture.hunter(),advanced),
                    "A permitted lower-stage buff survives while the later Iron Body technique is locked");
            policy.set("sans",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            helper.getLevel().addNewPlayer(player.player);
            player.qualifyJob(helper,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
            PowerProfiles.ensureAwakening(player.player);
            helper.assertTrue(PowerEngine.execute(player.player,PowerCatalog.get().abilities().get("gaster_blaster")),
                    "NPC mastery settings do not restrict the player's native ability path");
            PowerCombat.clear(player.player);
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void nativeAwardPersistsEarnedStagesSeparatelyFromConfiguredCap(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.fromId("fire").orElseThrow())) {
            helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty(),
                    "Ordinary native Mage starts without independent family research");
            policy.set("fire",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.BEGINNER);
            fixture.profile().level=20;
            fixture.profile().xp=HunterProgressionRules.xpForNextLevel(20)-1;
            long sessions=fixture.profile().trainingSessions;
            HunterProgressionRules.awardXp(fixture.profile(),1);
            var earned=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            helper.assertTrue(fixture.profile().level==21&&fixture.profile().xp==0
                            &&fixture.profile().trainingSessions==sessions&&earned.earnedMastery()==PowerMastery.INTERMEDIATE
                            &&NativeSocietyPowerBridge.effectiveMastery(fixture.hunter(),"fire").orElseThrow()==PowerMastery.BEGINNER,
                    "Actual native XP advances the native class level while a lower access cap remains independent");
            var loaded=SocietyHunterProfile.load(fixture.profile().save());
            helper.assertTrue(((NativeGrowthCarrier)(Object)loaded).hg$getPowers().equals(earned),
                    "Native serialization keeps earned mastery and cooldown state together");
            loaded.level=1;
            fixture.data().putHunterProfile(loaded);
            NativeSocietyPowerBridge.observeMastery(loaded);
            policy.set("fire",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.INTERMEDIATE
                            &&NativeSocietyPowerBridge.effectiveMastery(fixture.hunter(),"fire").orElseThrow()==PowerMastery.BEGINNER
                            &&NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty(),
                    "Same-character replacement retains the native observation archive; current native class level remains authoritative for access");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void balancedNaturalCapAndUnrestrictedEarnedStageRemainDistinct(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.fromId("fire").orElseThrow())) {
            fixture.profile().level=100;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            long xp=fixture.profile().xp;
            policy.set("fire",PowerPolicy.MasteryMode.BALANCED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.effectiveMastery(fixture.hunter(),"fire").orElseThrow()==PowerMastery.ADVANCED,
                    "Balanced uses this character's immutable native aptitude50 rather than rank or family rarity");
            policy.set("fire",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.effectiveMastery(fixture.hunter(),"fire").orElseThrow()==PowerMastery.TRANSCENDENT,
                    "Unrestricted projects the actual native level100 without inventing an ordinary family portfolio");
            policy.set("fire",PowerPolicy.MasteryMode.RESTRICTED,PowerMastery.MASTER);
            helper.assertTrue(NativeSocietyPowerBridge.effectiveMastery(fixture.hunter(),"fire").orElseThrow()==PowerMastery.MASTER
                            &&NativePowerStorage.state(fixture.hunter()).orElseThrow().earnedMastery()==PowerMastery.TRANSCENDENT
                            &&fixture.profile().rank.equals("E")&&fixture.profile().xp==xp
                            &&NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty(),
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
            hunter.getEntityData().set(HunterEntity.DATA_HunterClass,"Tanker");
            hunter.getPersistentData().putString("huntersgates_family_v1","sans");
            hunter.getPersistentData().putInt("level",100);
            com.huntersandgates.platform.NpcPowerProfiles.ensure(hunter);
            helper.assertTrue(!PowerCombat.canUseAbility(hunter,"bone_barrage")&&!PowerCombat.canUseAbility(hunter,"gaster_blaster")
                            &&PowerCombat.canUseAbility(hunter,"barriers_1"),
                    "An unmanaged native Tank retains its class barrier; archived Sans and level tags grant neither a job nor its techniques");
            hunter.discard();
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mastery",timeoutTicks=40)
    public static void earnedTranscendentMasteryNeverGrantsPlayerAuthority(GameTestHelper helper) {
        try(var policy=new PolicyScope(helper);var fixture=NativeSocietyCombatGameTests.fixture(helper,PowerFamily.fromId("fire").orElseThrow())) {
            fixture.profile().level=100;
            NativeSocietyPowerBridge.observeMastery(fixture.profile());
            policy.set("fire",PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
            var authority=PowerCatalog.get().abilities().get("sans_authority");
            var before=NativePowerStorage.state(fixture.hunter()).orElseThrow();
            int fatigue=fixture.profile().combatFatigue;
            long skills=fixture.profile().combatSkillsUsed;
            helper.assertTrue(authority!=null&&authority.tier().equals("authority")
                            &&NativeSocietyPowerBridge.effectiveMastery(fixture.hunter(),"fire").orElseThrow()==PowerMastery.TRANSCENDENT,
                    "The actual native Mage has level100 under unrestricted class access");
            helper.assertTrue(!NativeSocietyPowerBridge.canUseAbility(fixture.hunter(),authority)
                            &&!PowerEngine.castNpc(fixture.hunter(),authority)
                            &&!PowerEngine.execute(fixture.hunter(),authority)
                            &&!PowerCombat.canUseAbility(fixture.hunter(),authority.id()),
                    "NPC Transcendent mastery cannot enter any player-only Authority execution route");
            helper.assertTrue(before.equals(NativePowerStorage.state(fixture.hunter()).orElseThrow())
                            &&fatigue==fixture.profile().combatFatigue&&skills==fixture.profile().combatSkillsUsed
                            &&NativeSocietyCombatGameTests.constructs(fixture.hunter()).isEmpty()
                            &&NativePowerStorage.state(fixture.hunter()).orElseThrow().portfolio().families().isEmpty(),
                    "Rejected Authority attempts preserve native resources, progression and effects");
        }
        helper.succeed();
    }

    /** Explicit earlier-job fixture: real native candidacy, career, selection and claim, not an independent family grant. */
    private static void qualifyJob(GameTestHelper helper,PolicyScope policy,NativeSocietyCombatGameTests.Fixture fixture,String job){
        var definition=com.huntersandgates.monarch.MonarchRoster.byId(job).orElseThrow();
        policy.set(definition.npcFamilyId(),PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.MASTER);
        fixture.profile().level=100;
        NativeSocietyPowerBridge.observeMastery(fixture.profile());
        NativeSocietyMonarchFixtures.qualifyWithExplicitNpcOptIn(helper,fixture.hunter(),job);
        helper.assertTrue(PowerProgression.get(fixture.hunter()).isPresent(),"Actual earlier job owns its class research checkpoint");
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
            var next=new PowerPolicy(families,before.playerPools(),before.npcPools(),before.npcMastery(),before.playerStart(),before.monarchs());
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),next);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(next),"Trusted test policy commits atomically");
        }
        @Override public void close(){PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);}
    }
}
