package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NpcGrowthProfile;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.EconomyBalance;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildDeployment;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModItems;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

/** Contracts against the pinned native encounter/economy owners, not a second reward system. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyEncounterGameTests {
    private static final String BATCH = "huntersgates_native_encounters";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeThreatTablesKeepTheirOwnVocabularyAndExistingCrystalItems(GameTestHelper helper) {
        String[] labels = {"E", "D", "C", "B", "A", "S", "SS", "NATIONAL", "GOD"};
        long[] teamPower = {1100, 2100, 3800, 6800, 12000, 21000, 34000, 55000, 90000};
        long[] raidXp = {90, 160, 300, 560, 1000, 1700, 2600, 4000, 6500};
        int[] reserves = {32, 48, 72, 110, 160, 240, 300, 380, 480};
        int[] yields = {1, 1, 2, 2, 3, 4, 5, 6, 8};
        long previousValue = 0;
        for (int rank = 1; rank <= 9; rank++) {
            int index = rank - 1;
            helper.assertTrue(DungeonExpansionCompatibility.rankLabel(rank).equals(labels[index])
                            && HunterProgressionRules.gateTeamPower(rank) == teamPower[index]
                            && HunterProgressionRules.raidXp(rank, true) == raidXp[index],
                    "The native threat/encounter table is preserved at rank " + rank);
            helper.assertTrue(HunterProgressionRules.raidXp(rank, false)
                            == Math.max(20L, Math.round(raidXp[index] * .35)),
                    "Native unsuccessful raids retain their reduced native mastery award");
            helper.assertTrue(EconomyBalance.reserveForRank(rank) == reserves[index]
                            && EconomyBalance.baseMiningYield(rank) == yields[index]
                            && GateOperationsManager.reserveForRank(rank) == reserves[index],
                    "Mining consumes the same native threat mapping as existing gate operations");
            String crystalTier = labels[Math.min(rank, 6) - 1].toLowerCase(java.util.Locale.ROOT);
            var crystal = GuildStorageManager.crystalForRank(rank);
            helper.assertTrue(crystal != Items.AIR && BuiltInRegistries.ITEM.getKey(crystal).toString()
                            .equals("sololeveling:mana_crystal_" + crystalTier),
                    "Higher threats use registered native S crystals, not invented SS/God items");
            long value = EconomyBalance.estimatedResourceValue(rank);
            helper.assertTrue(value == (long) reserves[index] * EconomyBalance.minedCrystalValue(rank)
                            && value > previousValue,
                    "Native total resource value rises with threat without duplicating crystal currency");
            previousValue = value;
        }
        helper.assertTrue(NpcGrowthProfile.HumanRank.values().length == 10
                        && NpcGrowthProfile.HumanRank.values()[9] == X,
                "Gate threat GOD does not add God to the capped human rank vocabulary");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeRaidPreparationUsesActualSquadReadinessWithoutMutatingDeployment(GameTestHelper helper)throws Exception {
        try(var f=fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            try{
                var member=f.add("S","Fighter",12000,100);member.power=100;
                var method=HunterSocietySimulation.class.getDeclaredMethod("raidStartChance",GuildData.class,
                        SocietyGuildProfile.class,HunterSocietySavedData.class);
                method.setAccessible(true);
                double before=(Double)method.invoke(null,f.guild,f.guildProfile,f.society);
                helper.assertTrue(com.huntersandgates.society.raid.NativeTacticalReadiness.prepareThreat(f.guild,f.society,9)==9,
                        "Disabled tactical policy leaves the native proposed threat untouched");
                services.autonomousTactics(true);
                double after=(Double)method.invoke(null,f.guild,f.guildProfile,f.society);
                helper.assertTrue(after==0&&after<=before
                                &&com.huntersandgates.society.raid.NativeTacticalReadiness.prepareThreat(f.guild,f.society,9)==1
                                &&!com.huntersandgates.society.raid.NativeTacticalReadiness.approveIndependent(List.of(member),9),
                        "Actual transformed native preparation is deferred for a critically weak roster");
                // This fighter's nominal rank-one baseline is high rather
                // than critical, but an unscouted ranged-pressure hypothesis
                // exposes a critical coverage deficit. Do not add a party.
                member.power=700;member.combatFatigue=0;
                helper.assertTrue((Double)method.invoke(null,f.guild,f.guildProfile,f.society)==0
                                &&!com.huntersandgates.society.raid.NativeTacticalReadiness.approveIndependent(List.of(member),1),
                        "Native pre-commit tactics defer a squad with a critical unscouted matchup");
                member.power=250000;
                helper.assertTrue(com.huntersandgates.society.raid.NativeTacticalReadiness.prepareThreat(f.guild,f.society,9)==9
                                &&com.huntersandgates.society.raid.NativeTacticalReadiness.approveIndependent(List.of(member),9),
                        "A capable single Hunter is not rejected for missing mandatory classes");
                helper.assertTrue(f.guild.deployments.isEmpty()&&member.raids==0&&member.wins==0,
                        "Readiness never creates deployments, raid outcomes or rewards");
            }finally{owner.hg$setServices(previous);owner.hg$setQuarantinedServices(quarantine);}
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void offscreenForecastTechniquesRespectNativeSavedPowerAndCooldown(GameTestHelper helper){
        try(var f=fixture(helper)){
            var p=f.add("S","Fighter",12000,1);
            p.status=HunterLifeStatus.ACTIVE;p.injuryDaysRemaining=0;p.combatFatigue=0;
            var owner=carrier(p);
            var prior=owner.hg$getPowers();
            var pending=owner.hg$getPendingPowers();
            var quarantine=owner.hg$getQuarantinedPowers();
            var server=helper.getLevel().getServer();long now=server.overworld().getGameTime();
            try{
                owner.hg$setPendingPowers(null);owner.hg$setQuarantinedPowers(null);
                owner.hg$setPowers(new com.huntersandgates.society.NativePowerState(p.hunterId,"sans",0,java.util.Map.of()));
                var before=p.save();
                var kit=com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,p);
                helper.assertTrue(kit.skills().size()==1&&kit.skills().getFirst().id().equals("bone_barrage")
                                &&p.save().equals(before),
                        "Actual saved Beginner Sans contributes only the reviewed ready starter without spending native resources");
                owner.hg$setPowers(new com.huntersandgates.society.NativePowerState(p.hunterId,"sans",now+1000,java.util.Map.of()));
                helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,p).skills().isEmpty(),
                        "Native global cooldown excludes the technique snapshot");
                owner.hg$setPowers(new com.huntersandgates.society.NativePowerState(p.hunterId,"sans",0,
                        java.util.Map.of("bone_barrage",now+1000)));
                helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,p).skills().isEmpty(),
                        "Native individual cooldown, mastery and unreviewed teleport cannot be bypassed");
                owner.hg$setPowers(new com.huntersandgates.society.NativePowerState(p.hunterId,"sans",0,java.util.Map.of()));
                p.combatFatigue=100;
                helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,p).skills().isEmpty(),
                        "Native exhausted Hunter cannot supply a forecast technique");
            }finally{
                owner.hg$setPowers(prior);owner.hg$setPendingPowers(pending);owner.hg$setQuarantinedPowers(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void forecastRecoveryKeepsActualNativeClassAndPowerOwnershipSeparate(GameTestHelper helper){
        try(var f=fixture(helper)){
            var healer=f.add("S","Healer",12000,1);
            var fighter=f.add("S","Fighter",12000,1);
            var server=helper.getLevel().getServer();long now=server.overworld().getGameTime();
            var healerOwner=carrier(healer);var fighterOwner=carrier(fighter);
            var priorHealer=healerOwner.hg$getPowers();var priorFighter=fighterOwner.hg$getPowers();
            var pendingHealer=healerOwner.hg$getPendingPowers();var pendingFighter=fighterOwner.hg$getPendingPowers();
            var quarantineHealer=healerOwner.hg$getQuarantinedPowers();var quarantineFighter=fighterOwner.hg$getQuarantinedPowers();
            try{
                for(var profile:List.of(healer,fighter)){
                    profile.status=HunterLifeStatus.ACTIVE;profile.injuryDaysRemaining=0;profile.combatFatigue=0;
                    carrier(profile).hg$setPendingPowers(null);carrier(profile).hg$setQuarantinedPowers(null);
                }
                healerOwner.hg$setPowers(null);
                fighterOwner.hg$setPowers(new com.huntersandgates.society.NativePowerState(fighter.hunterId,"healing",0,java.util.Map.of()));
                var beforeHealer=healer.save();var beforeFighter=fighter.save();
                var team=com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,healer);
                var self=com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,fighter);
                var kind=com.huntersandgates.society.raid.ForecastTechnique.Kind.ALLY_HEAL;
                helper.assertTrue(team.skills().size()==1&&team.skills().getFirst().kind()==kind
                                &&team.skills().getFirst().id().equals("native_healer_support")
                                &&team.skills().getFirst().recovery()==8&&beforeHealer.equals(healer.save()),
                        "Registered native Healer class contributes bounded estimated ally support without assigning a power");
                helper.assertTrue(self.skills().stream().filter(s->s.kind().heals()).count()==1
                                &&self.skills().stream().anyMatch(s->s.kind()==com.huntersandgates.society.raid.ForecastTechnique.Kind.SELF_HEAL
                                        &&s.id().equals("healing_1")&&s.recovery()==16)
                                &&beforeFighter.equals(fighter.save()),
                        "Actual bound zero-radius healing ability contributes self recovery only; native resources remain unchanged");
                fighterOwner.hg$setPowers(new com.huntersandgates.society.NativePowerState(fighter.hunterId,"healing",now+1000,java.util.Map.of()));
                helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,fighter).skills().isEmpty(),
                        "Native custom cooldown cannot be bypassed to acquire healing");
                healer.combatFatigue=100;
                helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.raidForecastLoadout(server,healer).skills().isEmpty(),
                        "Exhausted native Healer cannot supply recovery");
            }finally{
                healerOwner.hg$setPowers(priorHealer);healerOwner.hg$setPendingPowers(pendingHealer);healerOwner.hg$setQuarantinedPowers(quarantineHealer);
                fighterOwner.hg$setPowers(priorFighter);fighterOwner.hg$setPendingPowers(pendingFighter);fighterOwner.hg$setQuarantinedPowers(quarantineFighter);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeReinforcementRankingUsesActualReadyRegisteredProfiles(GameTestHelper helper){
        try(var f=fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            try{
                var responder=f.add("S","Assassin",10000,30);
                var tank=f.add("S","Tanker",9000,30);
                var stronger=f.add("S","Assassin",10000,30);
                var exhausted=f.add("S","Tanker",100000,30);
                for(var p:List.of(responder,tank,stronger,exhausted)){
                    p.status=HunterLifeStatus.ACTIVE;p.injuryDaysRemaining=0;p.combatFatigue=0;
                    p.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
                }
                responder.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.TRAVELING_TO_GATE;
                responder.power=10000;tank.power=9000;stronger.power=10000;exhausted.power=100000;exhausted.combatFatigue=100;
                var server=helper.getLevel().getServer();
                var current=List.of(responder.hunterId);
                var pool=List.of(stronger,exhausted,tank);
                helper.assertTrue(com.huntersandgates.society.raid.NativeReinforcementTactics.order(server,f.society,current,pool).isEmpty(),
                        "Disabled optional tactics does not propose a replacement reinforcement order");
                services.autonomousTactics(true);
                var before=f.hunters.stream().map(SocietyHunterProfile::save).toList();
                var ranked=com.huntersandgates.society.raid.NativeReinforcementTactics.order(server,f.society,current,pool);
                helper.assertTrue(ranked.equals(List.of(tank,stronger)),
                        "The actual existing Assassin response favors the ready complementary tanker, not the exhausted or merely stronger Hunter");
                helper.assertTrue(com.huntersandgates.society.raid.NativeReinforcementTactics.order(server,f.society,current,
                                List.of(stronger,responder,tank)).isEmpty(),
                        "An existing responder cannot re-enter its own candidate pool");
                helper.assertTrue(before.equals(f.hunters.stream().map(SocietyHunterProfile::save).toList())&&f.guild.deployments.isEmpty(),
                        "Ranking does not anchor, deploy, pay, injure or reward a registered Hunter");
            }finally{owner.hg$setServices(previous);owner.hg$setQuarantinedServices(quarantine);}
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeHighThreatTeamSelectionUsesAllMembersAndEarnedNumericPower(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            String[] roles = {"Tanker", "Healer", "Fighter", "Mage", "Ranger", "Assassin", "Tanker", "Fighter", "Mage"};
            for (int i = 0; i < roles.length; i++) fixture.add("S", roles[i], 12000, 100);
            var promoted = fixture.hunters.getFirst();
            var initial = growth(promoted);
            carrier(promoted).hg$setGrowth(withGrowth(initial,
                    new NpcGrowthProfile(S, S, SS, X, S, initial.curve().thresholds().get(S) - 4)));
            long powerBefore = promoted.power;
            promoted.trainingSessions++;
            HunterProgressionRules.awardXp(promoted, 20);
            helper.assertTrue(growth(promoted).growth().currentRank() == SS
                            && growth(promoted).growth().registeredRank() == S
                            && promoted.power > powerBefore,
                    "A real native training outcome projects earned power before public reassessment");
            for (int threat = 6; threat <= 9; threat++) {
                var team = HunterLifeSimulation.selectHighRankRaidTeam(fixture.guild, fixture.society, threat, new Random(17));
                long sum = team.members.stream().mapToLong(member -> fixture.society.getHunterProfile(member.id).power).sum();
                helper.assertTrue(team.members.size() >= threat && team.members.size() <= 12
                                && team.power == sum && team.compositionBonus > 0,
                        "Native high-threat selection counts every available member and native class composition");
            }
            promoted.status = HunterLifeStatus.INJURED;
            promoted.injuryDaysRemaining = 2;
            var available = HunterLifeSimulation.selectHighRankRaidTeam(fixture.guild, fixture.society, 9, new Random(17));
            helper.assertTrue(available.members.stream().noneMatch(member -> member.id.equals(promoted.hunterId)),
                    "The native selector excludes injured hunters instead of spending their projected power");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeDeploymentCompletionPaysAndObservesOneOutcomeOnly(GameTestHelper helper) {
        for (int threat : new int[]{1, 6, 7, 8, 9}) {
            try (var fixture = fixture(helper)) {
                for (String role : new String[]{"Tanker", "Healer", "Fighter"}) fixture.add("E", role, 100, 1);
                var team = fixture.guild.teams.getFirst();
                UUID gateId = UUID.randomUUID();
                long guildXpReward = switch (threat) { case 1 -> 200; case 6 -> 20000; case 7 -> 35000; case 8 -> 55000; default -> 90000; };
                fixture.guild.deployments.add(new GuildDeployment(UUID.randomUUID(), team.id, team.name,
                        DungeonExpansionCompatibility.rankLabel(threat) + "-Rank Gate", threat,
                        gateId.toString(), helper.getLevel().getGameTime(), guildXpReward));
                long[] masteryBefore = fixture.hunters.stream().mapToLong(NativeSocietyEncounterGameTests::totalMasteryXp).toArray();
                long[] nativeAward = fixture.hunters.stream().mapToLong(profile ->
                        Math.max(1L, Math.round(HunterProgressionRules.adjustedRaidXp(profile, threat, true)
                                * (.85 + profile.potential / 250.0)))).toArray();
                long incomeBefore = fixture.guildProfile.totalRaidIncome;
                // This is the native live-deployment completion fallback used when the gate
                // entity has already been removed. It reaches the real result/award owner.
                GateOperationsManager.completeDeploymentForGateFallback(gateId, threat, fixture.guild.id,
                        team.memberIds, helper.getLevel().getGameTime(), fixture.guilds, fixture.society);
                helper.assertTrue(fixture.guild.deployments.isEmpty() && fixture.guild.totalClears == 1
                                && fixture.guildProfile.successfulRaids == 1
                                && fixture.guildProfile.totalRaidIncome > incomeBefore,
                        "The native completion path removes the deployment and pays the owning native guild once");
                for (int i = 0; i < fixture.hunters.size(); i++) {
                    var hunter = fixture.hunters.get(i);
                    helper.assertTrue(hunter.raids == 1 && hunter.wins == 1 && hunter.losses == 0
                                    && hunter.lastGateRank == threat
                                    && totalMasteryXp(hunter) == masteryBefore[i] + nativeAward[i]
                                    && growth(hunter).sequence() == 1 && growth(hunter).growth().trainingProgress() == 24,
                            "One native clear gives one native mastery award and one extension outcome at threat " + threat);
                }
                var records = fixture.society.recentOperations(fixture.guild.id, 20);
                helper.assertTrue(records.size() == 1 && records.getFirst().gateId.equals(gateId)
                                && records.getFirst().gateRank == threat && records.getFirst().outcome.equals("SUCCESS"),
                        "The existing native operation history owns the completed raid record");
                long treasury = fixture.guildProfile.treasury;
                long income = fixture.guildProfile.totalRaidIncome;
                long xp = fixture.guild.xp;
                int guildLevel = fixture.guild.level;
                var snapshots = fixture.hunters.stream().map(SocietyHunterProfile::save).toList();
                GateOperationsManager.completeDeploymentForGateFallback(gateId, threat, fixture.guild.id,
                        team.memberIds, helper.getLevel().getGameTime(), fixture.guilds, fixture.society);
                for (var hunter : fixture.hunters) NativeSocietyGrowthBridge.onNativeAward(hunter, 6500);
                helper.assertTrue(fixture.guildProfile.treasury == treasury
                                && fixture.guildProfile.totalRaidIncome == income
                                && fixture.guild.xp == xp && fixture.guild.level == guildLevel
                                && fixture.guild.totalClears == 1
                                && fixture.society.recentOperations(fixture.guild.id, 20).size() == 1
                                && fixture.hunters.stream().map(SocietyHunterProfile::save).toList().equals(snapshots),
                        "A duplicate native completion/observation cannot replay guild money, XP, hunter growth or history");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    @SuppressWarnings("unchecked")
    public static void nativeAbstractGuildOccupationUsesContextAndCannotResumeAfterObservation(GameTestHelper helper)throws Exception {
        exerciseNativeGuildOccupation(helper,false);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    @SuppressWarnings("unchecked")
    public static void nativePhysicalPresenceWatermarkRejectsUnloadedOrReplacedRaidParticipant(GameTestHelper helper)throws Exception {
        exerciseNativeGuildOccupation(helper,true);
    }

    @SuppressWarnings("unchecked")
    private static void exerciseNativeGuildOccupation(GameTestHelper helper,boolean physical)throws Exception {
        try(var f=fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            var level=helper.getLevel();
            var gate=SololevelingModEntities.PORTAL_1.get().create(level);
            helper.assertTrue(gate!=null,"Native portal factory is available");
            var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
            gate.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);gate.setNoGravity(true);
            if(gate instanceof net.minecraft.world.entity.Mob mob)mob.setNoAi(true);
            helper.assertTrue(level.addFreshEntity(gate),"Actual native gate is loaded");
            try{
                services.autonomousTactics(true);
                f.guild.level=10;
                int rank=DungeonExpansionCompatibility.gateRank(gate);
                String label=new String[]{"E","D","C","B","A","S"}[Math.clamp(rank,1,6)-1];
                for(String role:new String[]{"Fighter","Tanker","Mage","Ranger","Assassin","Healer","Fighter","Tanker"}){
                    var p=f.add(label,role,Math.max(100,HunterProgressionRules.gateTeamPower(rank)/2),30);
                    p.discipline=80;p.reliability=80;
                }
                // Limit the actual native chooser to this fixture's live guild.
                // No native occupation or result tags are forged.
                var isolated=new GuildSavedData();
                var field=GuildSavedData.class.getDeclaredField("guilds");field.setAccessible(true);
                ((java.util.Map<UUID,GuildData>)field.get(isolated)).put(f.guild.id,f.guild);
                var start=com.nexshey.huntersociety.gate.GateWorldRuntime.class.getDeclaredMethod("tryStartNpcRaid",
                        net.minecraft.server.level.ServerLevel.class,net.minecraft.world.entity.Entity.class,
                        GuildSavedData.class,HunterSocietySavedData.class,long.class,Random.class);
                start.setAccessible(true);
                helper.assertTrue((Boolean)start.invoke(null,level,gate,isolated,f.society,level.getGameTime(),new Random(316)),
                        "Real native admission and paid start create an eligible occupation");
                var tags=gate.getPersistentData();
                long due=tags.getLong("hs_live_npc_raid_due");
                helper.assertTrue(tags.contains("huntersgates_abstract_guild_raid",net.minecraft.nbt.Tag.TAG_COMPOUND),
                        "Actual successful native start creates the occupation token");
                long base=HunterProgressionRules.gateTeamPower(rank);
                var occupied=com.nexshey.huntersociety.gate.GateEntryManager.occupiedHunterIds(gate);
                String forecastKey="huntersgates_guild_raid_forecast";
                if(due-level.getGameTime()>400){
                    helper.assertTrue(tags.contains(forecastKey,net.minecraft.nbt.Tag.TAG_COMPOUND),
                            "Actual admitted, unobserved native gate owns a persistent forecast");
                    var envelope=tags.getCompound(forecastKey);
                    var initial=com.huntersandgates.society.raid.ExpeditionProgress.load(envelope.getByteArray("state"));
                    var forecastBefore=f.hunters.stream().map(SocietyHunterProfile::save).toList();
                    long stepTick=initial.tick()+initial.plan().cadence();
                    com.huntersandgates.society.raid.NativeAbstractGuildRaid.observeForecast(
                            level,gate,isolated,f.society,stepTick,false);
                    var advanced=com.huntersandgates.society.raid.ExpeditionProgress.load(envelope.getByteArray("state"));
                    helper.assertTrue(advanced.turn()==1&&advanced.tick()==stepTick
                                    &&forecastBefore.equals(f.hunters.stream().map(SocietyHunterProfile::save).toList()),
                            "Controlled native observation advances one forecast turn, no real Hunter resources");
                    byte[] saved=envelope.getByteArray("state").clone();
                    com.huntersandgates.society.raid.NativeAbstractGuildRaid.observeForecast(
                            level,gate,isolated,f.society,stepTick,false);
                    helper.assertTrue(java.util.Arrays.equals(saved,envelope.getByteArray("state")),
                            "Repeated native observation cannot replay forecast progress");
                    // Controlled local model input, not a real native injury/death.
                    // The actual raid occupation, roster, profile and due tick stay unchanged.
                    var weakened=new java.util.ArrayList<com.huntersandgates.society.raid.ExpeditionProgress.Member>();
                    for(int i=0;i<initial.members().size();i++){
                        var m=initial.members().get(i);
                        int condition=initial.members().size()==1?10:i==0?0:100;
                        weakened.add(new com.huntersandgates.society.raid.ExpeditionProgress.Member(m.id(),m.offense(),m.guard(),
                                m.reach(),condition,0,m.loadout()));
                    }
                    var retreat=com.huntersandgates.society.raid.ExpeditionProgress.start(initial.plan(),weakened);
                    var predicted=com.huntersandgates.society.raid.ForecastWithdrawal.advance(retreat,stepTick);
                    envelope.putByteArray("state",com.huntersandgates.society.raid.ExpeditionProgress.save(retreat));
                    envelope.remove("withdrawal_reason");envelope.remove("rescue_needed");
                    com.huntersandgates.society.raid.NativeAbstractGuildRaid.observeForecast(
                            level,gate,isolated,f.society,stepTick,false);
                    helper.assertTrue(envelope.getInt("schema")==2
                                    &&envelope.getString("withdrawal_reason").equals(predicted.reason().name())
                                    &&envelope.contains("rescue_needed",net.minecraft.nbt.Tag.TAG_BYTE)
                                    &&envelope.getBoolean("rescue_needed")==predicted.rescueNeeded()
                                    &&predicted.step().state().equals(com.huntersandgates.society.raid.ExpeditionProgress.load(envelope.getByteArray("state")))
                                    &&forecastBefore.equals(f.hunters.stream().map(SocietyHunterProfile::save).toList())
                                    &&tags.getLong("hs_live_npc_raid_due")==due,
                            "Exact native occupation persists modeled retreat and casualty transport without touching real resources or the schedule");
                    var retreatSaved=envelope.copy();
                    com.huntersandgates.society.raid.NativeAbstractGuildRaid.observeForecast(
                            level,gate,isolated,f.society,stepTick,false);
                    helper.assertTrue(retreatSaved.equals(envelope),"Replayed withdrawal cannot spend a second transport action");
                    envelope.putByteArray("state",new byte[]{1,2,3});
                    com.huntersandgates.society.raid.NativeAbstractGuildRaid.observeForecast(
                            level,gate,isolated,f.society,stepTick+1,false);
                    helper.assertTrue(tags.contains(forecastKey+"_blocked")
                                    &&java.util.Arrays.equals(new byte[]{1,2,3},envelope.getByteArray("state")),
                            "Unreadable forecast is blocked and its bytes are retained until native cleanup");
                }
                long healthy=com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(level,gate,isolated,f.society,rank,due,base,false);
                for(UUID id:occupied)f.society.getHunterProfile(id).combatFatigue=100;
                var before=f.hunters.stream().map(SocietyHunterProfile::save).toList();
                long tired=com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(level,gate,isolated,f.society,rank,due,base,false);
                helper.assertTrue(tired>=healthy&&tired>base&&before.equals(f.hunters.stream().map(SocietyHunterProfile::save).toList()),
                        "The exact native occupied party produces context-dependent pressure without changing its saved resources");
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                level,gate,isolated,f.society,rank,due-1,base,false)==base,
                        "A not-yet-due native occupation cannot change the requirement");
                var frozen=tags.getCompound("huntersgates_abstract_guild_raid").copy();
                helper.assertTrue(frozen.getInt("schema")==4&&frozen.getLong("due")==due
                                &&frozen.getCompound("content").equals(com.huntersandgates.society.raid.NativeRaidContent.identity(
                                        com.huntersandgates.society.raid.NativeRaidContent.snapshot(gate,rank))),
                        "The native occupation token freezes the actual due tick and physical evidence");
                if(physical){
                    var p=f.society.getHunterProfile(occupied.getFirst());
                    var beforeBody=p.save();
                    long initialEpoch=com.huntersandgates.society.raid.NativeRaidPresence.epoch(p);
                    var body=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
                    helper.assertTrue(body!=null,"Native Hunter body is available");
                    body.setPos(gate.getX()+1,gate.getY(),gate.getZ());
                    body.setNoGravity(true);body.setNoAi(true);
                    HunterPresenceManager.syncIdentity(p,body,level.getGameTime());
                    try{
                        helper.assertTrue(level.addFreshEntity(body)&&HunterPresenceManager.profileFor(f.society,body)==p,
                                "The actual native physical body is linked to the admitted Hunter");
                        long beforeSave=com.huntersandgates.society.raid.NativeRaidPresence.epoch(p);
                        var savePhysical=HunterPresenceManager.class.getDeclaredMethod("savePhysicalState",
                                SocietyHunterProfile.class,HunterEntity.class,long.class);
                        savePhysical.setAccessible(true);
                        savePhysical.invoke(null,p,body,level.getGameTime());
                        long afterSave=com.huntersandgates.society.raid.NativeRaidPresence.epoch(p);
                        helper.assertTrue(afterSave>beforeSave&&afterSave>initialEpoch,
                                "A real native physical save invalidates even a same-tick abstract admission");
                    }finally{body.discard();}
                    long observedEpoch=com.huntersandgates.society.raid.NativeRaidPresence.epoch(p);
                    var reloaded=SocietyHunterProfile.load(p.save());
                    helper.assertTrue(com.huntersandgates.society.raid.NativeRaidPresence.epoch(reloaded)==observedEpoch,
                            "Physical observation persists in the native Hunter record");
                    var stale=SocietyHunterProfile.load(beforeBody);
                    f.society.putHunterProfile(stale);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeRaidPresence.epoch(stale)==observedEpoch,
                            "Replacing the exact native identity with an older profile cannot erase physical evidence");
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due,base,false)==base
                                    &&!tags.contains("huntersgates_abstract_guild_raid"),
                            "Even after physical discard and stale profile replacement the old gate token cannot resume abstract resolution");
                    com.huntersandgates.society.raid.NativeAbstractGuildRaid.started(level,gate,isolated,f.society,false);
                    helper.assertTrue(!tags.contains("huntersgates_abstract_guild_raid")
                                    &&com.nexshey.huntersociety.gate.GateWorldRuntime.isLiveNpcRaid(gate)
                                    &&tags.getLong("hs_live_npc_raid_due")==due,
                            "A replayed admission callback cannot regain authority or change the native occupied raid");
                    var malformed=p.save();
                    malformed.putString(com.huntersandgates.society.raid.NativeRaidPresence.KEY,"unknown");
                    var invalid=SocietyHunterProfile.load(malformed);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeRaidPresence.epoch(invalid)<0
                                    &&invalid.save().getString(com.huntersandgates.society.raid.NativeRaidPresence.KEY).equals("unknown"),
                            "Unreadable presence evidence is retained rather than reset to an eligible epoch");
                }else{
                try{
                    tags.putLong("hs_live_npc_raid_due",due+1);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due+1,base,false)==base,
                            "A rescheduled native occupation cannot reuse the old tactical token");
                }finally{tags.putLong("hs_live_npc_raid_due",due);}
                helper.assertTrue(!tags.contains("huntersgates_abstract_guild_raid")
                                &&com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due,base,false)==base,
                        "Restoring a rescheduled due tick cannot resurrect the revoked token");
                // Reinsert the isolated fixture's original snapshot only to exercise
                // independent corruption and observer probes, not a gameplay re-admission.
                var oldToken=frozen.copy();oldToken.putInt("schema",3);oldToken.remove("content");
                try{
                    tags.put("huntersgates_abstract_guild_raid",oldToken);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due,base,false)==base,
                            "Legacy tokens with no reviewed content identity retain native resolution");
                }finally{tags.put("huntersgates_abstract_guild_raid",frozen);}
                // Controlled native binding evidence: not actual generation or a teleport.
                // A generated instance can outlive the live observer roster.
                String instanceKey=com.huntersandgates.society.raid.NativeRaidContent.GENERATED_INSTANCE_KEY;
                var beforeBinding=f.hunters.stream().map(SocietyHunterProfile::save).toList();
                try{
                    tags.putString(instanceKey,UUID.randomUUID().toString());
                    var bound=tags.copy();
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.settlementForecast(
                                    level,gate,isolated,f.society,rank,due,false)==null
                                    &&!tags.contains("huntersgates_abstract_guild_raid")
                                    &&tags.getString(instanceKey).equals(bound.getString(instanceKey))
                                    &&tags.getLong("hs_live_npc_raid_due")==due
                                    &&beforeBinding.equals(f.hunters.stream().map(SocietyHunterProfile::save).toList()),
                            "Native generated-instance binding revokes optional forecast settlement even without a live observer");
                    tags.remove(instanceKey);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due,base,false)==base,
                            "Removing physical binding evidence cannot restore a revoked abstract token");
                    tags.put("huntersgates_abstract_guild_raid",frozen.copy());
                    tags.putInt(instanceKey,42);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due,base,false)==base
                                    &&!tags.contains("huntersgates_abstract_guild_raid")&&tags.getInt(instanceKey)==42,
                            "Unreadable generated binding also preserves native-only resolution without modifying its evidence");
                }finally{
                    tags.remove(instanceKey);
                    tags.put("huntersgates_abstract_guild_raid",frozen);
                }
                var observer=UUID.randomUUID();
                com.nexshey.huntersociety.gate.GateWorldRuntime.setObservedByPlayer(gate,observer,true);
                com.nexshey.huntersociety.gate.GateWorldRuntime.setObservedByPlayer(gate,observer,false);
                helper.assertTrue(!tags.contains("huntersgates_abstract_guild_raid")
                                &&!tags.contains("huntersgates_guild_raid_forecast")
                                &&!tags.contains("huntersgates_guild_raid_forecast_blocked")
                                &&com.huntersandgates.society.raid.NativeAbstractGuildRaid.requiredPower(
                                    level,gate,isolated,f.society,rank,due,base,false)==base,
                        "A real native observer transition permanently returns the occupation to its native calculation");
                }
            }finally{
                com.nexshey.huntersociety.gate.GateWorldRuntime.clearGateRuntime(gate);
                com.nexshey.huntersociety.gate.GateEntryManager.clearRaidOccupancy(gate);
                net.solocraft.guild.GuildGateHelper.clearReservation(gate);
                gate.discard();owner.hg$setServices(previous);owner.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    @SuppressWarnings("unchecked")
    public static void nativeGuildSettlementAnnotatesOnlyActualRecordedHunterOutcomes(GameTestHelper helper)throws Exception{
        try(var f=fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            services.autonomousTactics(true);
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            var level=helper.getLevel();
            var gate=SololevelingModEntities.PORTAL_1.get().create(level);
            helper.assertTrue(gate!=null,"Actual native portal is available");
            var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
            gate.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);gate.setNoGravity(true);
            if(gate instanceof net.minecraft.world.entity.Mob mob)mob.setNoAi(true);
            helper.assertTrue(level.addFreshEntity(gate),"Actual native portal is loaded");
            try{
                f.guild.level=10;
                int rank=DungeonExpansionCompatibility.gateRank(gate);
                String label=new String[]{"E","D","C","B","A","S"}[Math.clamp(rank,1,6)-1];
                for(String role:new String[]{"Fighter","Tanker","Mage","Ranger","Assassin","Healer","Fighter","Tanker"}){
                    var p=f.add(label,role,Math.max(100,HunterProgressionRules.gateTeamPower(rank)/2),30);
                    p.discipline=80;p.reliability=80;
                }
                var isolated=new GuildSavedData();
                var field=GuildSavedData.class.getDeclaredField("guilds");field.setAccessible(true);
                ((java.util.Map<UUID,GuildData>)field.get(isolated)).put(f.guild.id,f.guild);
                var runtime=com.nexshey.huntersociety.gate.GateWorldRuntime.class;
                var start=runtime.getDeclaredMethod("tryStartNpcRaid",net.minecraft.server.level.ServerLevel.class,
                        net.minecraft.world.entity.Entity.class,GuildSavedData.class,HunterSocietySavedData.class,long.class,Random.class);
                start.setAccessible(true);
                helper.assertTrue((Boolean)start.invoke(null,level,gate,isolated,f.society,level.getGameTime(),new Random(316)),
                        "The actual paid native start creates the exact occupied roster");
                var tags=gate.getPersistentData();
                long due=tags.getLong("hs_live_npc_raid_due");
                var ids=List.copyOf(com.nexshey.huntersociety.gate.GateEntryManager.occupiedHunterIds(gate));
                var envelope=tags.getCompound("huntersgates_guild_raid_forecast");
                helper.assertTrue(envelope.contains("state",net.minecraft.nbt.Tag.TAG_BYTE_ARRAY),
                        "A long enough genuinely admitted gate has a forecast, not an invented result");
                var initial=com.huntersandgates.society.raid.ExpeditionProgress.load(envelope.getByteArray("state"));
                long observedAt=initial.tick()+initial.plan().cadence();
                com.huntersandgates.society.raid.NativeAbstractGuildRaid.observeForecast(level,gate,isolated,f.society,observedAt,false);
                var forecast=com.huntersandgates.society.raid.ExpeditionProgress.load(envelope.getByteArray("state"));
                helper.assertTrue(forecast.turn()==1&&com.huntersandgates.society.raid.NativeAbstractGuildRaid.settlementForecast(
                                level,gate,isolated,f.society,rank,due-1,false)==null
                                &&com.huntersandgates.society.raid.NativeAbstractGuildRaid.settlementForecast(
                                level,gate,isolated,f.society,rank,due,true)==null,
                        "A not-due or physically observed gate cannot supply a forecast settlement receipt");
                var verified=com.huntersandgates.society.raid.NativeAbstractGuildRaid.settlementForecast(level,gate,isolated,f.society,rank,due,false);
                helper.assertTrue(forecast.equals(verified),"The exact due occupation supplies its last observed forecast");
                var mismatched=new ArrayList<>(ids);mismatched.set(0,UUID.randomUUID());
                helper.assertTrue(com.huntersandgates.society.raid.NativeForecastSettlement.begin(f.society,verified,mismatched,rank)==null,
                        "The native transaction cannot substitute another Hunter for a forecast member");
                var before=new java.util.HashMap<UUID,Long>();
                for(UUID id:ids)before.put(id,f.society.getHunterProfile(id).raids);
                helper.assertTrue(services.raidDebriefs().size()==0,"A forecast itself records no native outcome");
                var resolve=runtime.getDeclaredMethod("resolveNpcRaid",net.minecraft.server.level.ServerLevel.class,
                        net.minecraft.world.entity.Entity.class,GuildSavedData.class,HunterSocietySavedData.class,long.class);
                resolve.setAccessible(true);
                // Controlled due argument drives the real native resolver; no success or loss is forced.
                resolve.invoke(null,level,gate,isolated,f.society,due);
                for(var member:forecast.members()){
                    var p=f.society.getHunterProfile(member.id());var receipt=services.raidDebriefs().last(member.id());
                    helper.assertTrue(p!=null&&p.raids==before.get(member.id())+1&&receipt!=null
                                    &&receipt.raidCounter()==p.raids&&receipt.forecast()!=null
                                    &&receipt.forecast().equals(com.huntersandgates.society.raid.RaidDebriefLedger.Forecast.from(forecast,member)),
                            "Only the actual native counter commit annotates its matched forecast for each occupied Hunter");
                }
                byte[] evidence=services.raidDebriefs().encode();
                helper.assertTrue(java.util.Arrays.equals(evidence,
                                com.huntersandgates.society.raid.RaidDebriefLedger.decode(evidence).encode()),
                        "Matched forecast and actual native debrief survive the persisted ledger codec");
            }finally{
                com.nexshey.huntersociety.gate.GateWorldRuntime.clearGateRuntime(gate);
                com.nexshey.huntersociety.gate.GateEntryManager.clearRaidOccupancy(gate);
                net.solocraft.guild.GuildGateHelper.clearReservation(gate);
                gate.discard();owner.hg$setServices(previous);owner.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeGateMetadataDoesNotTreatFallbackAsDiscoveredDungeonContent(GameTestHelper helper){
        var level=helper.getLevel();
        var gate=SololevelingModEntities.PORTAL_1.get().create(level);
        helper.assertTrue(gate!=null,"Actual native portal factory is available");
        var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        gate.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);gate.setNoGravity(true);
        if(gate instanceof net.minecraft.world.entity.Mob mob)mob.setNoAi(true);
        helper.assertTrue(level.addFreshEntity(gate),"Actual native gate is loaded");
        try{
            int rank=DungeonExpansionCompatibility.gateRank(gate);
            var info=DungeonExpansionCompatibility.gateInfo(gate);
            var actual=com.huntersandgates.society.raid.NativeRaidContent.snapshot(gate,rank);
            helper.assertTrue(actual!=null&&actual.rank()==rank&&!info.dungeonExpansion()
                            &&actual.source()==com.huntersandgates.society.raid.RaidDungeonProfile.Source.UNKNOWN
                            &&!actual.reviewed(),
                    "A native ordinary portal has a verified rank, not a discovered expansion definition");
            helper.assertTrue(com.huntersandgates.society.raid.NativeRaidContent.snapshot(gate,rank==9?8:rank+1)==null,
                    "A live gate cannot be assigned a different frozen rank by the forecast");
            // Typed native GateInfo DTO fixtures, not spawned dungeon evidence.
            var unavailable=new DungeonExpansionCompatibility.GateInfo(true,"test_definition","dungeon.test","",rank,false,0,0,0);
            var bound=com.huntersandgates.society.raid.NativeRaidContent.fromInfo(unavailable,true);
            helper.assertTrue(!bound.reviewed()&&bound.binding().equals("test_definition")
                            &&bound.approachPercent()==100&&bound.attritionPercent()==100,
                    "A native content-bridge fallback knows the binding but not a resolved definition");
            var definition=new DungeonExpansionCompatibility.GateInfo(true,"test_definition","dungeon.test","entity.test.boss",rank,true,10,20,4);
            var reviewed=com.huntersandgates.society.raid.NativeRaidContent.fromInfo(definition,true);
            helper.assertTrue(reviewed.reviewed()&&reviewed.red()&&reviewed.minLevel()==10&&reviewed.maxLevel()==20
                            &&reviewed.creatureTypes()==4&&reviewed.approachPercent()==106
                            &&reviewed.attritionPercent()==110&&reviewed.objectivePercent()==110,
                    "Reviewed definition DTO contributes bounded planning workload, not a spawned mob count");
            helper.assertTrue(com.huntersandgates.society.raid.NativeRaidContent.fromInfo(definition,false).equals(bound)
                            &&!com.huntersandgates.society.raid.NativeRaidContent.identity(bound).equals(
                                com.huntersandgates.society.raid.NativeRaidContent.identity(reviewed)),
                    "Unavailable API or changed definition metadata cannot impersonate the previous content identity");
        }finally{gate.discard();}
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeInstanceReturnMetadataDoesNotExposeUndiscoveredExit(GameTestHelper helper){
        // Isolated actual SLR saved-data instance, not generated-room gameplay.
        // No existing world instance, portal or player is created/moved.
        var data=new net.solocraft.dungeon.runtime.DungeonInstanceSavedData();
        var id=UUID.randomUUID();
        var definition=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("slrdungeons","hg_exit_fixture");
        data.create(id,definition,helper.getLevel().dimension(),316L,10,helper.getLevel().getGameTime());
        var instance=data.getInstance(id).orElseThrow();
        try{
            var start=new net.minecraft.core.BlockPos(0,70,0);var exit=new net.minecraft.core.BlockPos(2,70,0);
            instance.setPlayerStart(start);
            instance.addOccupiedVolume(new net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Bounds(start,new net.minecraft.core.BlockPos(8,74,8)));
            var volumes=List.of(new com.huntersandgates.society.raid.RaidInstanceScope.Volume(
                    new com.huntersandgates.society.raid.RaidInstanceScope.Point(0,70,0),
                    new com.huntersandgates.society.raid.RaidInstanceScope.Point(8,74,8)));
            var visited=new java.util.ArrayList<com.huntersandgates.society.raid.RaidInstanceScope.Point>();
            visited.add(new com.huntersandgates.society.raid.RaidInstanceScope.Point(0,70,0));
            instance.setExit(exit);
            instance.setReturnPortalDeferred(false);instance.setReturnPortalSuppressed(false);
            var read=com.huntersandgates.society.raid.NativeRaidExitStatus.read(instance);
            var report=com.huntersandgates.society.raid.RaidExitEvidence.review(read,volumes,visited);
            helper.assertTrue(report.status()==com.huntersandgates.society.raid.RaidExitEvidence.Status.NOT_OBSERVED
                            &&report.observedPosition()==null,
                    "The native registered exit does not disclose an unvisited position");
            visited.add(new com.huntersandgates.society.raid.RaidInstanceScope.Point(1,70,0));
            visited.add(new com.huntersandgates.society.raid.RaidInstanceScope.Point(2,70,0));
            report=com.huntersandgates.society.raid.RaidExitEvidence.review(read,volumes,visited);
            helper.assertTrue(report.status()==com.huntersandgates.society.raid.RaidExitEvidence.Status.OBSERVED
                            &&visited.getLast().equals(report.observedPosition()),
                    "Only an actually recorded native exit waypoint is reported by the pure evidence review");
            instance.setReturnPortalDeferred(true);
            report=com.huntersandgates.society.raid.RaidExitEvidence.review(
                    com.huntersandgates.society.raid.NativeRaidExitStatus.read(instance),volumes,visited);
            helper.assertTrue(report.status()==com.huntersandgates.society.raid.RaidExitEvidence.Status.DEFERRED
                            &&report.observedPosition()==null,
                    "Native deferred placement supersedes earlier observed coordinates");
            instance.setReturnPortalSuppressed(true);
            report=com.huntersandgates.society.raid.RaidExitEvidence.review(
                    com.huntersandgates.society.raid.NativeRaidExitStatus.read(instance),volumes,visited);
            helper.assertTrue(report.status()==com.huntersandgates.society.raid.RaidExitEvidence.Status.SUPPRESSED
                            &&report.observedPosition()==null&&instance.exit().orElseThrow().equals(exit),
                    "Native suppression is reported without clearing or replacing the existing exit marker");
        }finally{data.remove(id);}
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void independentAbstractScopeCannotAdoptEmptyOrObservedGate(GameTestHelper helper){
        try(var f=fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var previous=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            var level=helper.getLevel();
            var gate=SololevelingModEntities.PORTAL_1.get().create(level);
            helper.assertTrue(gate!=null,"Native portal factory is available");
            var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
            gate.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);gate.setNoGravity(true);
            if(gate instanceof net.minecraft.world.entity.Mob mob)mob.setNoAi(true);
            helper.assertTrue(level.addFreshEntity(gate),"Actual native gate is loaded");
            try{
                helper.assertTrue(!com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society),
                        "Legacy/default tactics do not open a tracking scope");
                services.autonomousTactics(true);
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society),
                        "Opt-in permits a single invocation scope");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().equals(List.of(gate)),
                        "Repeated native eligibility callbacks cannot duplicate a candidate");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.started(level,gate,f.society,false);
                helper.assertTrue(!gate.getPersistentData().contains("huntersgates_abstract_independent_raid"),
                        "Candidate selection alone cannot invent an actual native occupation");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                var observer=UUID.randomUUID();
                com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime.setObservedByPlayer(gate,observer,true);
                com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime.setObservedByPlayer(gate,observer,false);
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty(),
                        "Native observer entry invalidates that candidate for the current invocation");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.end();
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty()
                                &&com.huntersandgates.society.raid.NativeAbstractIndependentRaid.requiredPower(
                                    level,gate,f.society,1,level.getGameTime(),1100,false)==1100,
                        "Scope cleanup cannot change an unowned native requirement");
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society),
                        "A later native invocation can start a fresh scope");
                com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime.setObservedByPlayer(gate,observer,true);
                com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime.setObservedByPlayer(gate,observer,false);
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty(),
                        "Observation before the first admission callback cannot become abstract later in this pass");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.end();
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society),
                        "A separate invocation opens a fresh scope after the observed pass");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.clear(gate);
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty(),
                        "A clear before the first admission callback also prevents later adoption");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.end();
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society),
                        "A separate invocation opens a fresh scope after the cleared pass");
                String instanceKey=com.huntersandgates.society.raid.NativeRaidContent.GENERATED_INSTANCE_KEY;
                try{
                    gate.getPersistentData().putString(instanceKey,UUID.randomUUID().toString());
                    com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty(),
                            "A physically bound gate cannot enter the independent abstract candidate scope");
                    gate.getPersistentData().remove(instanceKey);
                    com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                    helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty(),
                            "Clearing binding later in the same native invocation cannot re-offer the gate");
                }finally{gate.getPersistentData().remove(instanceKey);}
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.end();
                helper.assertTrue(com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society),
                        "Fresh independent scope after controlled physical evidence probe");
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.eligible(gate,false);
                helper.assertTrue(!com.huntersandgates.society.raid.NativeAbstractIndependentRaid.begin(level,f.society)
                                &&com.huntersandgates.society.raid.NativeAbstractIndependentRaid.candidates().isEmpty(),
                        "An unexpected recursive invocation invalidates the outer candidate scope");
            }finally{
                com.huntersandgates.society.raid.NativeAbstractIndependentRaid.end();
                gate.discard();owner.hg$setServices(previous);owner.hg$setQuarantinedServices(quarantine);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void committedNativeRaidDebriefPersistsAndDefersNewRisk(GameTestHelper helper)throws Exception{
        try(var f=fixture(helper)){
            var owner=(com.huntersandgates.society.SocietyServicesCarrier)(Object)f.society;
            var prior=owner.hg$getServices();var quarantine=owner.hg$getQuarantinedServices();
            var services=new com.huntersandgates.society.SocietyServicesState();
            owner.hg$setQuarantinedServices(null);owner.hg$setServices(services);
            try{
                services.autonomousTactics(true);
                var hunter=f.add("S","Fighter",12000,100);
                var ids=List.of(hunter.hunterId);
                long raids=hunter.raids,losses=hunter.losses,wins=hunter.wins;
                var before=com.huntersandgates.society.raid.NativeRaidDebriefs.begin(f.society,ids,9);
                HunterLifeSimulation.recordRaidProfiles(ids,f.society,9,false,new Random(0){
                    @Override public double nextDouble(){return 0;}
                    @Override public int nextInt(int bound){return 0;}
                },false);
                var record=services.raidDebriefs().last(hunter.hunterId);
                helper.assertTrue(record!=null&&record.raidCounter()==raids+1&&record.guild().equals(f.guild.id)
                                &&record.outcome()==com.huntersandgates.society.raid.RaidDebriefLedger.Outcome.FAILURE
                                &&hunter.losses==losses+1&&hunter.wins==wins
                                &&record.injuryDays()==hunter.injuryDaysRemaining&&record.fatigue()==hunter.combatFatigue
                                &&com.huntersandgates.society.raid.NativeRaidDebriefs.resting(f.society,hunter),
                        "Actual native failure creates one debrief with committed counters and recovery preference");
                byte[] checkpoint=services.raidDebriefs().encode();
                long xp=hunter.xp;
                com.huntersandgates.society.raid.NativeRaidDebriefs.committed(f.society,before,9,false);
                helper.assertTrue(java.util.Arrays.equals(checkpoint,services.raidDebriefs().encode())&&hunter.xp==xp
                                &&hunter.raids==raids+1&&hunter.losses==losses+1,
                        "Repeated observer cannot rewrite rest or repeat native progression");
                var tag=f.society.save(new net.minecraft.nbt.CompoundTag(),helper.getLevel().registryAccess());
                var load=HunterSocietySavedData.class.getDeclaredMethod("load",net.minecraft.nbt.CompoundTag.class,
                        net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
                var restored=(HunterSocietySavedData)load.invoke(null,tag,helper.getLevel().registryAccess());
                var saved=((com.huntersandgates.society.SocietyServicesCarrier)(Object)restored).hg$getServices();
                helper.assertTrue(saved.autonomousTactics()&&record.equals(saved.raidDebriefs().last(hunter.hunterId)),
                        "Native save/reload retains the exact raid and rest evidence");
                services.autonomousTactics(false);
                helper.assertTrue(!com.huntersandgates.society.raid.NativeRaidDebriefs.resting(f.society,hunter)
                                &&services.raidDebriefs().last(hunter.hunterId).equals(record),
                        "Policy pause releases only additional preparation restrictions, not native injuries or history");
            }finally{owner.hg$setServices(prior);owner.hg$setQuarantinedServices(quarantine);}
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeFailedRaidRetainsLossInjuryAndReducedEarnedProgress(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var hunter = fixture.add("E", "Fighter", 100, 1);
            long incomeBefore = fixture.guildProfile.totalRaidIncome;
            long nativeBefore = totalMasteryXp(hunter);
            long expected = Math.max(1L, Math.round(HunterProgressionRules.adjustedRaidXp(hunter, 9, false)
                    * (.85 + hunter.potential / 250.0)));
            // Only the native random input is deterministic; the real failure/injury
            // procedure chooses and applies its own result. Fatality is a separate path.
            HunterLifeSimulation.recordRaidProfiles(List.of(hunter.hunterId), fixture.society, 9,
                    false, new Random(0) {
                        @Override public double nextDouble() { return 0; }
                        @Override public int nextInt(int bound) { return 0; }
                    }, false);
            helper.assertTrue(hunter.raids == 1 && hunter.losses == 1 && hunter.wins == 0
                            && hunter.injuryDaysRemaining > 0 && !hunter.isAvailable()
                            && totalMasteryXp(hunter) == nativeBefore + expected
                            && fixture.guildProfile.totalRaidIncome == incomeBefore,
                    "A native failed high-threat raid records loss/injury, reduced mastery and no success payout");
            var observed = growth(hunter);
            helper.assertTrue(observed.sequence() == 1 && observed.growth().trainingProgress() == 16
                            && observed.growth().potentialCeiling() == X,
                    "The native loss is observed once without rerolling private capacity or granting God rank");
            NativeSocietyGrowthBridge.onNativeAward(hunter, 1);
            helper.assertTrue(growth(hunter).equals(observed), "Repeated loss observation does not duplicate earned progress");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeEquipmentAndItsPowerBonusSurviveEarnedGrowthAndProfileReload(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            var profile = fixture.add("E", "Fighter", 100, 1);
            HunterEquipmentManager.ensureLoadout(profile);
            var before = Equipment.of(profile);
            helper.assertTrue(profile.weaponLoadoutAssigned && !profile.mainWeaponId.isBlank()
                            && before.bonus > 0 && before.tier >= 1 && before.tier <= 6,
                    "The pinned native equipment manager owns a registered class-appropriate starting loadout");
            var start = growth(profile);
            carrier(profile).hg$setGrowth(withGrowth(start,
                    new NpcGrowthProfile(E, E, D, X, E, start.curve().thresholds().get(E) - 4)));
            long nativeBefore = totalMasteryXp(profile);
            profile.trainingSessions++;
            HunterProgressionRules.awardXp(profile, 100);
            helper.assertTrue(growth(profile).growth().currentRank() == D
                            && totalMasteryXp(profile) > nativeBefore && Equipment.of(profile).equals(before)
                            && !HunterEquipmentManager.ensureLoadout(profile),
                    "Earned extension growth retains native mastery and does not reroll or overwrite the native loadout");
            var restored = SocietyHunterProfile.load(profile.save());
            helper.assertTrue(Equipment.of(restored).equals(before) && growth(restored).equals(growth(profile)),
                    "Native equipment, bonus and earned growth round-trip through the same saved character");
            HunterEntity presence = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(presence != null, "The native presence factory is available");
            try {
                HunterPresenceManager.syncIdentity(restored, presence, helper.getLevel().getGameTime());
                HunterEquipmentManager.setRaidReady(presence, restored);
                helper.assertTrue(!presence.getMainHandItem().isEmpty()
                                && BuiltInRegistries.ITEM.getKey(presence.getMainHandItem().getItem()).toString().equals(before.main),
                        "A replacement native presence draws the saved native weapon after growth");
            } finally { presence.discard(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void extendedHumanPowerUsesFiniteNativeCombatCapsWithoutNpcGod(GameTestHelper helper) {
        try (var fixture = fixture(helper)) {
            long[] power = {100, 8500, 20000, 50000, 120000, 250000};
            NpcGrowthProfile.HumanRank[] expected = {E, S, SS, SSS, EX, X};
            double previousDamage = 0;
            double previousHealth = 0;
            for (int i = 0; i < power.length; i++) {
                var profile = fixture.add(i == 0 ? "E" : "S", "Fighter", power[i], 100, false);
                helper.assertTrue(growth(profile).growth().awakeningRank() == expected[i],
                        "Native numeric strength maps to the documented human enrollment band");
                HunterEntity presence = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
                helper.assertTrue(presence != null, "Native hunter factory exists");
                try {
                    HunterPresenceManager.syncIdentity(profile, presence, helper.getLevel().getGameTime());
                    double health = presence.getMaxHealth();
                    double damage = presence.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    helper.assertTrue(Double.isFinite(health) && Double.isFinite(damage)
                                    && health > 0 && health <= 2048 && damage > 0 && damage <= 260
                                    && health >= previousHealth && damage >= previousDamage,
                            "E..X projected strength remains monotonic and within the native physical combat caps");
                    helper.assertTrue(profile.rank.equals(i == 0 ? "E" : "S")
                                    && growth(profile).growth().potentialCeiling().ordinal() <= X.ordinal(),
                            "Higher native gate threats never add a human NPC God rank");
                    previousHealth = health;
                    previousDamage = damage;
                } finally { presence.discard(); }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeNpcAttributedDeathUsesTheExistingSlrCrystalDropOwner(GameTestHelper helper) {
        try (var fixture = NativeSocietyCombatGameTests.fixture(helper, PowerFamily.SANS)) {
            var hunter = fixture.hunter();
            var level = helper.getLevel();
            var boss = SololevelingModEntities.GOBLIN_KING.get().create(level);
            helper.assertTrue(boss != null && !hunter.isTame(),
                    "The fixture uses an actual SLR Goblin King and an independent native Hunter");
            boss.setPos(fixture.target().position());
            boss.setNoAi(true); boss.setNoGravity(true); boss.setPersistenceRequired();
            // A wounded native enemy keeps its real type, death event and item owner.
            // The test inflicts real attributed damage; it never calls a loot procedure.
            fixture.target().discard();
            helper.assertTrue(level.addFreshEntity(boss), "The real SLR enemy enters the test world");
            boss.setHealth(1);
            hunter.setTarget(boss);
            var area = boss.getBoundingBox().inflate(4);
            var originalDrops = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(ItemEntity::getUUID).toList();
            LivingDeathEvent[] observed = new LivingDeathEvent[1];
            Consumer<LivingDeathEvent> listener = event -> {
                if (event.getEntity() == boss) observed[0] = event;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, listener);
            try {
                helper.assertTrue(NativeHunterAccess.hurt(hunter, boss, 4),
                        "The normal managed-NPC attributed damage path accepts the real hostile enemy");
                helper.assertTrue(!boss.isAlive() && observed[0] != null && !observed[0].isCanceled()
                                && observed[0].getSource().getEntity() == hunter,
                        "A real native death event credits the independent NPC rather than an invented player owner");
                var drops = level.getEntitiesOfClass(ItemEntity.class, area,
                        item -> !originalDrops.contains(item.getUUID())
                                && item.getItem().is(SololevelingModItems.MANA_CRYSTAL_A.get()));
                helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                        "SLR's existing LivingDeathEvent handler spawns exactly one real native A crystal for this enemy");
                UUID dropId = drops.getFirst().getUUID();
                helper.assertTrue(!NativeHunterAccess.hurt(hunter, boss, 4)
                                && level.getEntitiesOfClass(ItemEntity.class, area,
                                item -> !originalDrops.contains(item.getUUID())
                                        && item.getItem().is(SololevelingModItems.MANA_CRYSTAL_A.get())).size() == 1
                                && level.getEntity(dropId) == drops.getFirst(),
                        "Rejected damage to the defeated enemy does not invoke a second native loot payout");
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
                boss.discard();
                for (var item : level.getEntitiesOfClass(ItemEntity.class, area))
                    if (!originalDrops.contains(item.getUUID())) item.discard();
            }
        }
        helper.succeed();
    }

    static void prepareNativeBridge(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native population/history initialization completes before this fixture");
        NativeSocietyGrowthBridge.start(server);
    }

    private static Fixture fixture(GameTestHelper helper) {
        prepareNativeBridge(helper);
        var level = helper.getLevel().getServer().overworld();
        var guilds = GuildSavedData.get(level);
        var society = HunterSocietySavedData.get(level);
        var guild = guilds.createGuild("HG encounter " + UUID.randomUUID(), UUID.randomUUID(), "HG fixture");
        var nativeProfile = new SocietyGuildProfile(guild.id, "hg_disposable_encounter", GuildStrategy.BALANCED, 1_000_000, 50);
        society.putProfile(nativeProfile);
        return new Fixture(helper, guilds, society, guild, nativeProfile);
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) { return (NativeGrowthCarrier) (Object) profile; }
    private static NativeGrowthState growth(SocietyHunterProfile profile) { return carrier(profile).hg$getGrowth(); }
    private static NativeGrowthState withGrowth(NativeGrowthState state, NpcGrowthProfile growth) {
        return new NativeGrowthState(state.hunterId(), growth, state.curve(), state.baseAwakeningPower(),
                state.basePowerCeiling(), state.nativeMasteryPotential(), state.trainingSessions(), state.raids(),
                state.wins(), state.lastEvaluationCycle(), state.sequence());
    }
    private static long totalMasteryXp(SocietyHunterProfile profile) {
        long sum = profile.xp;
        for (int level = 1; level < profile.level; level++) sum += HunterProgressionRules.xpForNextLevel(level);
        return sum;
    }
    private record Equipment(String main, String off, String style, int tier, int quality, long bonus) {
        static Equipment of(SocietyHunterProfile p) { return new Equipment(p.mainWeaponId, p.offWeaponId,
                p.weaponStyle, p.equipmentTier, p.equipmentQuality, p.equipmentPowerBonus); }
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final GuildSavedData guilds;
        final HunterSocietySavedData society;
        final GuildData guild;
        final SocietyGuildProfile guildProfile;
        final List<SocietyHunterProfile> hunters = new ArrayList<>();
        Fixture(GameTestHelper helper, GuildSavedData guilds, HunterSocietySavedData society,
                GuildData guild, SocietyGuildProfile guildProfile) {
            this.helper = helper; this.guilds = guilds; this.society = society;
            this.guild = guild; this.guildProfile = guildProfile;
        }
        SocietyHunterProfile add(String rank, String role, long innate, int level) { return add(rank, role, innate, level, true); }
        SocietyHunterProfile add(String rank, String role, long innate, int level, boolean deterministicCapacity) {
            var p = new SocietyHunterProfile(UUID.randomUUID(), guild.id, "HG encounter member", rank, role);
            p.level = level; p.potential = 50; p.awakeningPower = innate; p.powerCeiling = innate * 2;
            HunterProgressionRules.recalculatePower(p);
            society.putHunterProfile(p); hunters.add(p);
            NativeSocietyGrowthBridge.enroll(p);
            helper.assertTrue(growth(p) != null, "Native registered fixture receives one stable growth record");
            if (deterministicCapacity) {
                var start = growth(p).growth().awakeningRank();
                carrier(p).hg$setGrowth(withGrowth(growth(p), NpcGrowthProfile.awaken(start, X, X)));
            }
            var roster = new GuildHunter(p.hunterId, p.name, p.rank, p.hunterClass);
            roster.status = "idle";
            guild.hunters.add(roster); guild.teams.getFirst().memberIds.add(p.hunterId);
            return p;
        }
        @Override public void close() {
            for (var profile : hunters) {
                var current = society.getHunterProfile(profile.hunterId);
                if (current != null) society.allHunterProfiles().remove(current);
            }
            society.removeProfile(guild.id); society.removeGuildEconomyAccount(guild.id);
            guilds.deleteGuild(guild.id); society.setDirty(); guilds.markDirty();
        }
    }
}
