package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.GuildPolitics;
import com.huntersandgates.history.NativeGuildPolitics;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.mixin.GuildOffersAccessor;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.huntersandgates.phone.PhoneChat;
import com.huntersandgates.phone.PhoneChatService;
import com.huntersandgates.phone.PhoneItems;
import com.huntersandgates.phone.SmartphoneItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import com.nexshey.huntersociety.data.GuildMemberGrade;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterRecruitmentOfferStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.PlayerGuildRole;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.data.SocietyPlayerProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.HunterRecruitmentContractManager;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildDeployment;
import net.solocraft.guild.GuildSavedData;

/** Actual native owner/grades, contract acceptance, guild treasury and extension save checkpoints. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGuildGameTests {
    private static final String BATCH="huntersgates_society_guilds";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void viceMasterSquadCompletionPreservesOnePaidOutcomeAfterReload(GameTestHelper helper) throws Exception {
        completeSquad(helper, Change.NONE);
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void paidSquadSurvivesDeathOfItsHomeMaster(GameTestHelper helper) throws Exception {
        completeSquad(helper, Change.MASTER_DIES);
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void transferredGuildRejectsOldIssuerAndSettlesOnePendingSquad(GameTestHelper helper) throws Exception {
        completeSquad(helper, Change.OWNER_CHANGES);
    }

    private enum Change { NONE, MASTER_DIES, OWNER_CHANGES }

    private static void completeSquad(GameTestHelper helper, Change change) throws Exception {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        var clock = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
        clock.setAccessible(true);
        var data = HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
        long original = clock.getLong(data);
        try (Fixture f = new Fixture(helper)) {
            var guild = f.guild(null, "Station master");
            var master = f.member(guild, "Station master", GuildMemberGrade.GUILD_MASTER, 0);
            var deputy = f.member(guild, "Field deputy", GuildMemberGrade.VICE_MASTER, 0);
            var squad = List.of(deputy, f.member(guild, "River", GuildMemberGrade.MEMBER, 0),
                    f.member(guild, "Park", GuildMemberGrade.MEMBER, 0));
            var team = guild.teams.getFirst();
            var city = f.countries.country(0).cities().getFirst();
            for (var hunter : squad) {
                f.countries.enroll(hunter.hunterId, false, "", city.x(), city.z(), true, guild.id, f.cycle);
                guild.getHunter(hunter.hunterId).status = "idle";
                team.memberIds.add(hunter.hunterId);
            }
            f.reconcile(guild, 0);
            var roster = Set.copyOf(team.memberIds);
            helper.assertTrue(team.memberIds.size() == 3 && roster.size() == 3 && roster.contains(deputy.hunterId)
                            && !roster.contains(master.hunterId)
                            && deputy.guildGrade == GuildMemberGrade.VICE_MASTER
                            && master.hunterId.equals(GuildOrganizationService.leaderId(f.server, guild.id)),
                    "Vice master is the ranking deployed member while the master retains command of the guild");

            // Check the native operator independently of the deputy's administrative grade.
            UUID issuer = guild.ownerUUID;
            helper.assertTrue(guild.canOperate(issuer), "Only an authorized native operator supplies the order");
            // This fixture seeds the pending deployment and one prior expense. The live dispatch
            // test separately exercises the native Gate reservation and native fee.
            long initial = GuildTreasuryManager.balance(guild, f.data);
            helper.assertTrue(GuildTreasuryManager.spend(guild, 17, f.data, GuildTreasuryManager.FlowKind.OPERATIONS)
                            && GuildTreasuryManager.balance(guild, f.data) == initial - 17,
                    "One existing operations debit before deployment");
            var profile = f.data.getProfile(guild.id);
            long incomeBefore = profile.totalRaidIncome;
            long now = helper.getLevel().getGameTime();
            UUID gate = UUID.randomUUID();
            guild.deployments.add(new GuildDeployment(UUID.randomUUID(), team.id, team.name,
                    "E-Rank Gate", 1, gate.toString(), now, 200));
            if (change != Change.NONE) {
                if (change == Change.MASTER_DIES) {
                    master.status = HunterLifeStatus.DEAD;
                    HunterMortality.remember(f.data, master);
                    HunterMortality.remember(f.data, master);
                } else {
                    guild.ownerUUID = UUID.randomUUID();
                    guild.ownerName = deputy.name;
                    helper.assertTrue(!guild.canOperate(issuer) && guild.canOperate(guild.ownerUUID),
                            "A former operator cannot authorize another order");
                }
                f.reconcile(guild, 0);
                helper.assertTrue(GuildOrganizationService.leaderId(f.server, guild.id) == null,
                        "An unreconciled loss of leadership has no current NPC spokesman");
                var access = helper.getLevel().registryAccess();
                var pending = GuildData.load(guild.save(access), access);
                var checkpoint = load(f.data.save(new CompoundTag(), access), access);
                helper.assertTrue(pending.deployments.size() == 1 && roster.equals(Set.copyOf(pending.teams.getFirst().memberIds))
                                && pending.canOperate(issuer) == (change == Change.MASTER_DIES)
                                && GuildTreasuryManager.balance(pending, checkpoint) == initial - 17
                                && checkpoint.recentOperations(guild.id, 20).isEmpty()
                                && squad.stream().allMatch(p -> checkpoint.getHunterProfile(p.hunterId).raids == 0),
                        "The pending checkpoint preserves authority, one debit and no early result");
                var prior = f.carrier.hg$getServices();
                try {
                    f.carrier.hg$setServices(((SocietyServicesCarrier)(Object)checkpoint).hg$getServices());
                    helper.assertTrue(GuildOrganizationService.leaderId(f.server, guild.id) == null,
                            "Reloaded organization records cannot reinstate a stale leader");
                } finally {
                    f.carrier.hg$setServices(prior);
                }
                clock.setLong(f.data, f.cycle + 1);
                f.reconcile(guild, 1);
                f.reconcile(guild, 1);
                helper.assertTrue(deputy.hunterId.equals(GuildOrganizationService.leaderId(f.server, guild.id))
                                && deputy.guildGrade == GuildMemberGrade.GUILD_MASTER
                                && GuildTreasuryManager.balance(guild, f.data) == initial - 17
                                && guild.deployments.size() == 1 && roster.equals(Set.copyOf(team.memberIds)),
                        "Reconciliation cannot replace, charge or settle the pending team");
            }
            GateOperationsManager.completeDeploymentForGateFallback(gate, 1, guild.id, team.memberIds, now, f.guilds, f.data);
            var operations = f.data.recentOperations(guild.id, 20);
            helper.assertTrue(operations.size() == 1 && gate.equals(operations.getFirst().gateId)
                            && "SUCCESS".equals(operations.getFirst().outcome) && guild.deployments.isEmpty()
                            && guild.totalClears == 1 && profile.successfulRaids == 1 && profile.totalRaidIncome > incomeBefore
                            && master.raids == 0 && squad.stream().allMatch(p -> p.raids == 1 && p.wins == 1),
                    "The native operation owner pays the guild and records only the deployed Hunters");
            UUID operation = operations.getFirst().id;
            long balance = GuildTreasuryManager.balance(guild, f.data), income = profile.totalRaidIncome;
            long xp = guild.xp;
            var members = f.hunters.stream().map(SocietyHunterProfile::save).toList();
            var registries = helper.getLevel().registryAccess();
            var loaded = load(f.data.save(new CompoundTag(), registries), registries);
            var savedGuild = GuildData.load(guild.save(registries), registries);
            var saved = ((SocietyServicesCarrier)(Object) loaded).hg$getServices();
            var savedOperations = loaded.recentOperations(guild.id, 20);
            helper.assertTrue(savedOperations.size() == 1 && operation.equals(savedOperations.getFirst().id)
                            && savedGuild.deployments.isEmpty() && savedGuild.totalClears == 1 && savedGuild.xp == xp
                            && savedGuild.teams.getFirst().memberIds.size() == roster.size()
                            && roster.equals(Set.copyOf(savedGuild.teams.getFirst().memberIds))
                            && savedGuild.ownerUUID.equals(guild.ownerUUID)
                            && squad.stream().allMatch(p -> {
                                var restored = loaded.getHunterProfile(p.hunterId);
                                return restored != null && restored.raids == 1 && restored.wins == 1
                                        && restored.level == p.level && restored.xp == p.xp && restored.marketGold == p.marketGold;
                            })
                            && GuildTreasuryManager.balance(savedGuild, loaded) == balance
                            && loaded.getProfile(guild.id).totalRaidIncome == income
                            && loaded.getHunterProfile(deputy.hunterId).guildGrade == (change == Change.NONE
                                    ? GuildMemberGrade.VICE_MASTER : GuildMemberGrade.GUILD_MASTER)
                            && (change != Change.MASTER_DIES || (savedGuild.ownerUUID.equals(issuer)
                                    && HunterMortality.recorded(loaded, master.hunterId)
                                    && loaded.getHunterProfile(master.hunterId).status == HunterLifeStatus.DEAD
                                    && saved.civic().news().stream().filter(n -> guild.id.equals(n.subject())
                                        && n.topic() == CivicState.Topic.GUILD_LEADERSHIP).count() == 1))
                            && (change != Change.OWNER_CHANGES || !savedGuild.canOperate(issuer))
                            && loaded.getHunterProfile(master.hunterId).raids == 0
                            && saved.civic().news().stream().filter(n -> operation.equals(n.id())
                                && guild.id.equals(n.subject()) && n.topic() == CivicState.Topic.RAID_SUCCESS).count() == 1,
                    "Guild, roster, original operation, payment and recognition agree after save and reload");

            // Live native managers own settlement. Replay the saved callback against the restored
            // civic ledger on the matching server fixture, then retry the original completion.
            f.carrier.hg$setServices(saved);
            String publicBefore = saved.civic().toJson();
            var completed = savedOperations.getFirst();
            CivicService.operationRecorded(f.server, completed);
            var copy = GuildOperationRecord.load(completed.save());
            copy.id = UUID.randomUUID();
            CivicService.operationRecorded(f.server, copy);
            GateOperationsManager.completeDeploymentForGateFallback(gate, 1, guild.id, team.memberIds, now, f.guilds, f.data);
            helper.assertTrue(publicBefore.equals(saved.civic().toJson())
                            && (change != Change.MASTER_DIES || HunterMortality.recorded(f.data, master.hunterId))
                            && (change != Change.OWNER_CHANGES || !guild.canOperate(issuer))
                            && GuildTreasuryManager.balance(guild, f.data) == balance && profile.totalRaidIncome == income
                            && guild.xp == xp && guild.totalClears == 1 && profile.successfulRaids == 1
                            && guild.deployments.isEmpty() && team.memberIds.size() == roster.size()
                            && roster.equals(Set.copyOf(team.memberIds))
                            && f.data.recentOperations(guild.id, 20).size() == 1
                            && members.equals(f.hunters.stream().map(SocietyHunterProfile::save).toList()),
                    "Replay cannot charge, pay, recognize, reassign or train the same squad again");
        } finally {
            clock.setLong(data, original);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void nativeGuildLeaderInvitesOnlyEligibleKnownPlayer(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var viewer=TestHunters.awakened(helper)){
            var guild=f.guild(null,"Phone recruiting master");
            var leader=f.member(guild,"Phone recruiting master",GuildMemberGrade.GUILD_MASTER,5);
            f.reconcile(guild,0);
            helper.assertTrue(leader.hunterId.equals(GuildOrganizationService.leaderId(f.server,guild.id)),
                    "The invitation comes from the real reconciled NPC master");
            UUID player=viewer.player.getUUID();var services=SocietyServices.state(f.server);
            var capital=f.countries.country(0).cities().getFirst();
            f.countries.enroll(player,true,"",capital.x(),capital.z(),true,null,f.cycle);
            f.countries.enroll(leader.hunterId,false,"",capital.x(),capital.z(),true,guild.id,f.cycle);
            var account=new SocietyPlayerProfile(player);account.soloGateClears=1;
            f.data.putPlayerProfile(account);f.players.add(account);
            services.civic().observe(player,true,"Disclosed player",0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle);
            services.civic().observe(leader.hunterId,false,leader.name,0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle);
            helper.assertTrue(services.life().playerConversation(leader.hunterId,player,f.cycle),
                    "Fixture supplies an actual native conversation checkpoint, not a fabricated phone contact");
            var phone=new ItemStack(PhoneItems.SMARTPHONE.get());
            viewer.player.setItemSlot(EquipmentSlot.MAINHAND,phone);
            phone.getItem().use(viewer.player.level(),viewer.player,InteractionHand.MAIN_HAND);
            helper.assertTrue(SmartphoneItem.ownedBy(viewer.player.getMainHandItem(),viewer.player),"The authenticated phone is bound by actual item use");
            helper.assertTrue(PhoneChatService.open(viewer.player).messages().stream().noneMatch(m->m.topic()==PhoneChat.Topic.GUILD_INVITATION),
                    "No same-day interview invitation is fabricated");
            services.civic().conceal(leader.hunterId,true);
            long day=f.data.nextSimulationCycle();
            helper.assertTrue(day>f.cycle&&PhoneChatService.open(viewer.player).messages().stream().noneMatch(m->m.topic()==PhoneChat.Topic.GUILD_INVITATION),
                    "A concealed master cannot generate an incoming invitation");
            services.civic().conceal(leader.hunterId,false);
            var invitation=PhoneChatService.open(viewer.player);
            helper.assertTrue(invitation.messages().stream().anyMatch(m->m.topic()==PhoneChat.Topic.GUILD_INVITATION
                    &&m.status()==PhoneChat.Status.INVITED&&m.reply().contains(guild.name)),
                    "The real unfilled NPC guild issues a private invitation on the next native day");
            helper.assertTrue(PhoneChatService.open(viewer.player).messages().stream()
                    .filter(m->m.topic()==PhoneChat.Topic.GUILD_INVITATION).count()==1,
                    "Refreshing does not repeat the incoming encounter invitation");
            helper.assertTrue(account.guildId==null,"The invitation itself never changes actual native membership");
            account.guildId=guild.id;f.data.setDirty();
            helper.assertTrue(PhoneChatService.open(viewer.player).messages().stream().anyMatch(m->m.topic()==PhoneChat.Topic.GUILD_INVITATION
                    &&m.status()==PhoneChat.Status.UNAVAILABLE),
                    "An independently changed native guild membership invalidates the outstanding interview");
            account.guildId=null;f.data.setDirty();
            helper.assertTrue(PhoneChatService.open(viewer.player).messages().stream().noneMatch(m->m.topic()==PhoneChat.Topic.GUILD_INVITATION
                    &&m.status()==PhoneChat.Status.INVITED),"Invalidated invitations do not revive on the same encounter");
        }
        helper.succeed();
    }


    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void canonicalLeaderIsPreservedThenDeadMasterGetsOneStableNativeSuccessor(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper)){
            GuildData guild=f.guild(null,"Canonical master");UUID owner=guild.ownerUUID;
            var master=f.member(guild,"Canonical master",GuildMemberGrade.MEMBER,0);master.canonical=true;
            var successor=f.member(guild,"Eligible successor",GuildMemberGrade.VICE_MASTER,80);successor.ambition=100;successor.loyalty=0;
            f.reconcile(guild,0);f.reconcile(guild,20);
            helper.assertTrue(master.hunterId.equals(GuildOrganizationService.leaderId(f.server,guild.id))
                            &&master.guildGrade==GuildMemberGrade.GUILD_MASTER&&guild.ownerUUID.equals(owner),
                    "Existing canonical native leader remains authoritative despite a stronger ambitious officer; synthetic owner UUID is preserved");
            master.status=HunterLifeStatus.DEAD;
            com.huntersandgates.society.life.HunterMortality.remember(f.data, master);
            com.huntersandgates.society.life.HunterMortality.remember(f.data, master);
            f.reconcile(guild,21);
            helper.assertTrue(successor.hunterId.equals(GuildOrganizationService.leaderId(f.server,guild.id))
                            &&guild.ownerName.equals(successor.name)&&successor.guildGrade==GuildMemberGrade.GUILD_MASTER&&guild.ownerUUID.equals(owner),
                    "A genuine native vacancy appoints one living roster member and projects its actual identity into the existing guild");
            CompoundTag before=f.commerce.toTag();f.reconcile(guild,21);
            helper.assertTrue(before.equals(f.commerce.toTag()),"The same society day cannot replay succession or its history");
            HunterSocietySavedData restored=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var state=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce();
            GuildData restoredGuild=GuildData.load(guild.save(helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            helper.assertTrue(restored.getHunterProfile(master.hunterId).status == HunterLifeStatus.DEAD
                            && com.huntersandgates.society.life.HunterMortality.recorded(restored, master.hunterId)
                            && state.organizations().organization(guild.id).leaderId().equals(successor.hunterId)
                            &&restored.getHunterProfile(successor.hunterId).guildGrade==GuildMemberGrade.GUILD_MASTER
                            &&restoredGuild.ownerUUID.equals(owner)&&restoredGuild.ownerName.equals(successor.name),
                    "Native guild ownership and the native society's stable successor identity survive their actual serialization");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void nativeGuildLiquidityRecoveryPreservesMembershipAndTreasury(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper)){
            var guild=f.guild(null,"Recovery master");
            var master=f.member(guild,"Recovery master",GuildMemberGrade.GUILD_MASTER,10);
            master.dailySalary=100;
            long balance=GuildTreasuryManager.balance(guild,f.data);
            helper.assertTrue(GuildTreasuryManager.spend(guild,balance,f.data,GuildTreasuryManager.FlowKind.OPERATIONS),
                    "Fixture drains only the real native treasury");
            f.reconcile(guild,0);f.reconcile(guild,1);f.reconcile(guild,2);
            var org=f.commerce.organizations().organization(guild.id);
            helper.assertTrue(org.fiscal().freezesDiscretionarySpending()
                            && !GuildOrganizationService.permitsDiscretionarySpending(f.server,f.data,guild,1),
                    "Three actual observed payroll shortfalls place the guild into financial recovery");
            helper.assertTrue(guild.hunters.size()==1&&master.slrGuildId.equals(guild.id)
                            &&GuildTreasuryManager.balance(guild,f.data)==0,
                    "No membership, property, salaries or money are created or deleted by financial review");
            var before=f.commerce.toTag();f.reconcile(guild,2);
            helper.assertTrue(before.equals(f.commerce.toTag()),"Same native day does not advance a fiscal checkpoint");
            var restored=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var recovered=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce().organizations().organization(guild.id);
            helper.assertTrue(recovered.fiscal().equals(org.fiscal()),"Native save/reload retains the recovery checkpoint");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void nativeOfficerChallengeTakesTimeResolvesMemberVotesAndNeverReplacesPlayerOwner(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var player=TestHunters.unawakened(helper)){
            GuildData guild=f.guild(null,"Incumbent master");UUID synthetic=guild.ownerUUID;
            var master=f.member(guild,"Incumbent master",GuildMemberGrade.MEMBER,0);master.loyalty=30;
            var challenger=f.member(guild,"Experienced officer",GuildMemberGrade.VICE_MASTER,90);challenger.ambition=95;challenger.loyalty=15;
            var voter=f.member(guild,"Dissatisfied colleague",GuildMemberGrade.MEMBER,0);voter.loyalty=10;voter.ambition=80;
            f.reconcile(guild,0);f.reconcile(guild,14);var org=f.commerce.organizations().organization(guild.id);
            helper.assertTrue(challenger.hunterId.equals(org.challengerId())&&master.hunterId.equals(org.leaderId()),
                    "Native ambition, service record and low loyalty can open a real two-day leadership dispute");
            f.reconcile(guild,15);helper.assertTrue(master.hunterId.equals(org.leaderId()),"The vote cannot resolve before its recorded deadline");
            f.reconcile(guild,16);
            helper.assertTrue(challenger.hunterId.equals(org.leaderId())&&org.challengerId()==null
                            &&master.guildGrade==GuildMemberGrade.VICE_MASTER&&challenger.guildGrade==GuildMemberGrade.GUILD_MASTER
                            &&guild.ownerUUID.equals(synthetic)&&master.xp==0&&challenger.xp==0,
                    "A roster majority changes native grades and displayed leadership without replacing guild identity or granting combat progression");
            guild.ownerUUID=player.player.getUUID();guild.ownerName="Actual player owner";
            var account=new SocietyPlayerProfile(player.player.getUUID());account.guildId=guild.id;account.role=PlayerGuildRole.OWNER;
            f.data.putPlayerProfile(account);f.players.add(account);f.reconcile(guild,30);f.reconcile(guild,100);
            helper.assertTrue(guild.ownerUUID.equals(player.player.getUUID())&&guild.ownerName.equals("Actual player owner")
                            &&GuildOrganizationService.leaderId(f.server,guild.id)==null&&org.challengerId()==null,
                    "Native player ownership supersedes autonomous NPC politics and cannot be voted away");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void guildDashboardUsesNativeOwnershipAndDisclosedMembers(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var owner=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)){
            GuildData guild=f.guild(owner,"Dashboard owner");
            var visible=f.member(guild,"Disclosed officer",GuildMemberGrade.VICE_MASTER,3);
            var hidden=f.member(guild,"Concealed guild member",GuildMemberGrade.MEMBER,2);
            var civic=SocietyServices.state(f.server).civic();
            civic.observe(visible.hunterId,false,visible.name,0,"E",com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,f.cycle);
            civic.observe(hidden.hunterId,false,hidden.name,0,"E",com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,f.cycle);
            civic.conceal(hidden.hunterId,true);
            f.reconcile(guild,0);
            helper.assertTrue(GuildOrganizationService.openBranch(owner.player,f.data,f.commerce,guild.id,1).ok(),"Actual regional office created");
            long balance=GuildTreasuryManager.balance(guild,f.data);
            // Establish distinct, exact native values after native setup;
            // treasury/bootstrap reconciliation may normalize fixture terms.
            visible.dailySalary=23;hidden.dailySalary=41;
            f.data.getProfile(guild.id).targetRosterSize=49;
            var own=GuildOrganizationService.dashboard(owner.player,f.data,f.commerce,civic,guild.id);
            var foreign=GuildOrganizationService.dashboard(stranger.player,f.data,f.commerce,civic,guild.id);
            helper.assertTrue(own.owner()&&own.treasury()==balance&&own.members().size()==1
                    &&own.members().getFirst().name().equals(visible.name)&&own.members().getFirst().grade().equals(visible.guildGrade.name())
                    &&own.offices().size()==1&&own.offices().getFirst().mayClose(),"Owner panel is backed by native treasury, grade and office");
            helper.assertTrue(!foreign.owner()&&foreign.treasury()==-1&&foreign.members().size()==1
                    &&foreign.members().getFirst().grade().isEmpty()&&!foreign.offices().getFirst().mayClose()
                    &&!foreign.toString().contains(hidden.name),"Public panel excludes concealed members and owner-only financial and management values");
            var request=new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                    com.huntersandgates.society.network.SocietyView.Page.OVERVIEW,0,"browse","guilds",guild.name);
            var rows=com.huntersandgates.society.SocietyPortal.handle(stranger.player,request).rows();
            helper.assertTrue(rows.stream().anyMatch(row->row.id().equals(guild.id.toString())&&row.card().equals(foreign)),
                    "Public guild directory receives the same authorized dashboard after paging");
            var administration=own.administration();
            helper.assertTrue(administration!=null,"Native owner must receive administration");
            helper.assertTrue(administration.roster()==guild.hunters.size()&&administration.roster()>=2
                    &&administration.target()==49&&administration.teams()==guild.teams.size(),
                    "Owner administration reports actual native roster, target and teams: "+administration);
            helper.assertTrue(administration.dailySalary()==64,
                    "Owner aggregate includes both native salaries without disclosing hidden identities: "+administration.dailySalary());
            helper.assertTrue(administration.officeUpkeep()==GuildOrganizationService.BRANCH_DAILY
                    &&administration.regions().stream().anyMatch(region->region.country()==1&&region.office()&&!region.mayOpen()),
                    "Owner administration reports the funded native regional office: "+administration);
            helper.assertTrue(foreign.administration()==null&&foreign.members().stream().allMatch(member->member.managementTarget().isEmpty()),
                    "Public dashboard cannot expose administrative records or targets");
            visible.status=HunterLifeStatus.ACTIVE;
            visible.injuryDaysRemaining=0;
            visible.operationalState=com.nexshey.huntersociety.data.HunterOperationalState.IDLE;
            var refreshed=GuildOrganizationService.dashboard(owner.player,f.data,f.commerce,civic,guild.id);
            helper.assertTrue(refreshed.members().getFirst().managementTarget().equals(visible.hunterId.toString()),
                    "Actual disclosed available member has an exact administrative target: "+refreshed.members());
            var rank=visible.rank;long salary=visible.dailySalary;
            helper.assertTrue(!GuildOrganizationService.assignMemberGrade(stranger.player,f.data,civic,guild.id,visible.hunterId,"VICE_MASTER",GuildMemberGrade.OFFICER).ok()
                    &&!GuildOrganizationService.assignMemberGrade(owner.player,f.data,civic,guild.id,hidden.hunterId,"MEMBER",GuildMemberGrade.OFFICER).ok(),
                    "Foreign ownership and concealed member requests are denied");
            helper.assertTrue(GuildOrganizationService.assignMemberGrade(owner.player,f.data,civic,guild.id,visible.hunterId,"VICE_MASTER",GuildMemberGrade.OFFICER).ok()
                    &&visible.guildGrade==GuildMemberGrade.OFFICER
                    &&!GuildOrganizationService.assignMemberGrade(owner.player,f.data,civic,guild.id,visible.hunterId,"VICE_MASTER",GuildMemberGrade.MEMBER).ok(),
                    "Native owner changes an available officer grade once; stale expected grade cannot replay");
            helper.assertTrue(visible.rank.equals(rank)&&visible.dailySalary==salary
                    &&guild.ownerUUID.equals(owner.player.getUUID())&&GuildTreasuryManager.balance(guild,f.data)==balance,
                    "Administrative grade leaves combat rank, salary, ownership and treasury untouched");
            helper.assertTrue(!GuildOrganizationService.closeBranch(stranger.player,f.data,f.commerce,guild.id,1).ok()
                    &&GuildTreasuryManager.balance(guild,f.data)==balance,"Reading a guild cannot authorize a foreign close or spend");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void regionalOfficeSpendsRealTreasuryAndNativeManagerSignsExactlyOneLocalContract(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var player=TestHunters.unawakened(helper)){
            GuildData guild=f.guild(player,"Player regional guild");var candidate=f.localRecruit("Regional applicant");
            long starting=GuildTreasuryManager.balance(guild,f.data);
            helper.assertTrue(GuildOrganizationService.openBranch(player.player,f.data,f.commerce,guild.id,1).ok()
                            &&GuildTreasuryManager.balance(guild,f.data)==starting-500
                            &&!GuildOrganizationService.openBranch(player.player,f.data,f.commerce,guild.id,1).ok(),
                    "Opening one actual recruitment office spends exactly 500 native guild gold and duplicate opens cannot charge again");
            f.reconcile(guild,1);var branch=f.commerce.organizations().organization(guild.id).branches().getFirst();
            var offer=f.data.getHunterRecruitmentOffer(branch.offerId());
            helper.assertTrue(offer!=null&&offer.hunterId.equals(candidate.hunterId)&&offer.status==HunterRecruitmentOfferStatus.THINKING
                            &&GuildTreasuryManager.balance(guild,f.data)==starting-525,
                    "One funded work day pays operating costs and creates a real native offer for an actual resident");
            f.reconcile(guild,1);helper.assertTrue(GuildTreasuryManager.balance(guild,f.data)==starting-525,"The branch work checkpoint prevents duplicate daily debits");
            long beforeGold=candidate.marketGold;HunterRecruitmentContractManager.runDaily(f.server,offer.decisionCycle);
            helper.assertTrue(offer.status==HunterRecruitmentOfferStatus.ACCEPTED&&candidate.slrGuildId.equals(guild.id)
                            &&guild.getHunter(candidate.hunterId)!=null&&candidate.dailySalary==offer.salaryOffer
                            &&candidate.marketGold==beforeGold+offer.signingBonus
                            &&GuildTreasuryManager.balance(guild,f.data)==starting-525-offer.signingBonus,
                    "The existing native manager makes the actual acceptance decision, transfers signing gold and creates the native salaried roster membership");
            long after=GuildTreasuryManager.balance(guild,f.data);HunterRecruitmentContractManager.runDaily(f.server,offer.decisionCycle);
            helper.assertTrue(GuildTreasuryManager.balance(guild,f.data)==after&&candidate.marketGold==beforeGold+offer.signingBonus,
                    "Replaying the native contract manager does not sign or pay an already accepted offer twice");
            HunterSocietySavedData restored=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var stored=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce().organizations().organization(guild.id).branches().getFirst();
            helper.assertTrue(stored.lastWorkCycle()==f.cycle+1&&stored.offerId().equals(offer.id)
                            &&restored.getHunterRecruitmentOffer(offer.id).status==HunterRecruitmentOfferStatus.ACCEPTED
                            &&restored.getGuildEconomyAccount(guild.id).treasury==after,
                    "Real treasury, signed native offer and branch replay checkpoint share the native society save");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void availableGuildAgentNegotiatesRealRecruitmentTermsWithoutPrepaying(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var player=TestHunters.unawakened(helper)){
            GuildData guild=f.guild(player,"Contract management guild");
            var agent=f.member(guild,"Contract manager",GuildMemberGrade.MEMBER,10);
            agent.reliability=100;
            var life=SocietyServices.state(f.server).life();
            helper.assertTrue(life.changeCareer(agent.hunterId,LifeState.Career.CIVILIAN,f.cycle),"Native member takes contract management career");
            var candidate=f.localRecruit("Negotiated applicant");
            candidate.ambition=100;candidate.greed=100;candidate.salarySatisfaction=0;
            long signing=Math.clamp(com.nexshey.huntersociety.market.FreeAgentMarket.askingPrice(candidate),1,CommerceState.MAX_PRICE);
            long wage=HunterRecruitmentContractManager.expectedSalary(guild,candidate,GuildMemberGrade.MEMBER,f.data);
            var expected=new com.huntersandgates.society.commerce.AgentRecruitmentTerms(signing,wage).propose(100,100,0,100);
            long before=GuildTreasuryManager.balance(guild,f.data),wallet=candidate.marketGold;
            helper.assertTrue(GuildOrganizationService.openBranch(player.player,f.data,f.commerce,guild.id,1).ok(),"Lawful branch is funded");
            f.reconcile(guild,1);
            var branch=f.commerce.organizations().organization(guild.id).branches().getFirst();
            var offer=f.data.getHunterRecruitmentOffer(branch.offerId());
            helper.assertTrue(offer!=null&&candidate.hunterId.equals(offer.hunterId)
                            &&offer.status==HunterRecruitmentOfferStatus.THINKING
                            &&offer.signingBonus==expected.signingBonus()&&offer.salaryOffer==expected.salaryOffer(),
                    "The actual native offer contains the affordable negotiated terms");
            helper.assertTrue(candidate.slrGuildId==null&&candidate.marketGold==wallet
                            &&GuildTreasuryManager.balance(guild,f.data)==before-525,
                    "No signing payment or employment is manufactured before the native decision");
            helper.assertTrue(!life.canRecordProfessionalWork(agent.hunterId,f.cycle+1),
                    "The actual negotiation consumes the agent's professional work for that native day");
            f.reconcile(guild,1);
            helper.assertTrue(branch.offerId().equals(offer.id)&&GuildTreasuryManager.balance(guild,f.data)==before-525,
                    "A repeated reconciliation cannot generate a new offer or duplicate its cost");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void nativeGuildBusinessSponsorshipPaysOnlyObservedClearAndRefundsUnusedReserve(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var player=TestHunters.awakened(helper)){
            player.state().golds=1000;var applicant=f.data.getOrCreatePlayerProfile(player.player.getUUID());f.players.add(applicant);
            RankerCareerManager.recordGateClear(player.player,UUID.randomUUID(),1,false,true);applicant.publicReputation=30;
            GuildData business=f.guild(null,"Commercial master");f.data.getProfile(business.id).strategy=GuildStrategy.ECONOMIC;
            var master=f.member(business,"Commercial master",GuildMemberGrade.MEMBER,5);f.reconcile(business,0);
            long starting=GuildTreasuryManager.balance(business,f.data);
            var sponsored=CommerceService.requestGuildSponsorship(player.player,f.data,f.commerce,business.id);
            helper.assertTrue(sponsored.ok()&&GuildTreasuryManager.balance(business,f.data)==starting-5000
                            &&PlayerGuildFunds.balance(player.player)==1000,
                    "A native economic guild's real business treasury funds a finite 5000-gold campaign, held in escrow until an earned outcome");
            helper.assertTrue(!CommerceService.requestGuildSponsorship(player.player,f.data,f.commerce,business.id).ok(),
                    "A business cannot be charged for a duplicate campaign within its persisted cooldown");
            f.member(business,master.name,GuildMemberGrade.MEMBER,0);
            helper.assertTrue(CommerceService.canGuildSponsor(f.server,f.data,business.id),
                    "A second matching name cannot displace the recorded living master");
            master.status=HunterLifeStatus.DEAD;
            HunterMortality.remember(f.data,master);
            helper.assertTrue(!CommerceService.canGuildSponsor(f.server,f.data,business.id)
                            && GuildTreasuryManager.balance(business,f.data)==starting-5000,
                    "A namesake cannot authorize another campaign before succession or redirect the reserve");
            RankerCareerManager.recordGateClear(player.player,UUID.randomUUID(),1,false,true);
            CommerceService.advance(f.server,f.data,f.commerce,f.cycle+1,8);
            helper.assertTrue(CommerceService.claimProceeds(player.player,f.data,f.commerce).ok()
                            &&PlayerGuildFunds.balance(player.player)==6000&&GuildTreasuryManager.balance(business,f.data)==starting-5000,
                    "The actual native gate-clear owner advances the contract checkpoint; the organization-funded reward transfers once without minted gold");
            helper.assertTrue(!CommerceService.claimProceeds(player.player,f.data,f.commerce).ok()
                            && PlayerGuildFunds.balance(player.player)==6000
                            && GuildTreasuryManager.balance(business,f.data)==starting-5000,
                    "A second claim during a vacancy cannot duplicate the earned payout");
            GuildData unused=f.guild(null,"Unused campaign master");f.data.getProfile(unused.id).strategy=GuildStrategy.ECONOMIC;
            f.member(unused,"Unused campaign master",GuildMemberGrade.MEMBER,5);f.reconcile(unused,0);
            long unusedBefore=GuildTreasuryManager.balance(unused,f.data);
            helper.assertTrue(CommerceService.requestGuildSponsorship(player.player,f.data,f.commerce,unused.id).ok(),"A second native business funds its own finite contract");
            CommerceService.advance(f.server,f.data,f.commerce,f.cycle+14,8);CommerceService.advance(f.server,f.data,f.commerce,f.cycle+14,8);
            helper.assertTrue(GuildTreasuryManager.balance(unused,f.data)==unusedBefore&&!CommerceService.claimProceeds(player.player,f.data,f.commerce).ok(),
                    "A campaign with no subsequent native clear returns its exact unused reserve to the original native organization treasury");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void competingRegionalOfficesPayOneRecruitAfterReload(GameTestHelper helper) throws Exception {
        regionalBids(helper, BidScenario.FUNDED);
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void lostFundingCannotPublishCompetitionAfterReload(GameTestHelper helper) throws Exception {
        regionalBids(helper, BidScenario.SHORTFALL);
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void lostFundingCannotBlockAlliedBidAfterReload(GameTestHelper helper) throws Exception {
        regionalBids(helper, BidScenario.ALLIED_SHORTFALL);
        helper.succeed();
    }

    private enum BidScenario { FUNDED, SHORTFALL, ALLIED_SHORTFALL }

    private static void regionalBids(GameTestHelper helper, BidScenario scenario) throws Exception {
        try (Fixture f = new Fixture(helper)) {
            var carrier = (ChronicleCarrier)(Object)f.data;
            var prior = carrier.hg$getChronicleSnapshot();
            var clock = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
            clock.setAccessible(true);
            long original = clock.getLong(f.data);
            try {
                var region = CivicChronicleSource.countryRegion(f.countries.seed(), 0);
                var history = WorldChronicle.existingWorld(f.countries.seed(), f.cycle, WorldChronicle.Era.ESTABLISHED,
                        List.of(region, CivicChronicleSource.countryRegion(f.countries.seed(), 1)));
                carrier.hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
                var first = f.guild(null, "Harbor master");
                var second = f.guild(null, "Hill master");
                var harbor = f.member(first, first.ownerName, GuildMemberGrade.GUILD_MASTER, 0);
                var hill = f.member(second, second.ownerName, GuildMemberGrade.GUILD_MASTER, 0);
                var recruit = f.localRecruit("Shared applicant");
                long gold = recruit.marketGold;
                var pair = new GuildPolitics.Pair(region, first.id, second.id);
                var open = GuildOrganizationService.class.getDeclaredMethod("openBranch", MinecraftServer.class,
                        HunterSocietySavedData.class, CommerceState.class, GuildData.class, int.class, long.class);
                open.setAccessible(true);
                long beforeFirst = GuildTreasuryManager.balance(first, f.data);
                long beforeSecond = GuildTreasuryManager.balance(second, f.data);
                for (var guild : List.of(first, second)) {
                    var result = (CommerceService.Result)open.invoke(null, f.server, f.data, f.commerce, guild, 1, f.cycle);
                    helper.assertTrue(result.ok(), "Each NPC guild pays for its own regional office");
                }
                if (scenario != BidScenario.FUNDED) {
                    // Establish both NPC leaders before the first offer. Opening day has no upkeep.
                    f.reconcile(first, 0);
                    f.reconcile(second, 0);
                    boolean allied = scenario == BidScenario.ALLIED_SHORTFALL;
                    if (allied) {
                        for (int i = 0; i < 3; i++)
                            GuildPolitics.observe(history, pair, f.cycle + i, GuildPolitics.Signal.COOPERATION, true);
                    }
                    clock.setLong(f.data, f.cycle + 3);
                    f.reconcile(first, 3);
                    verifyShortfallBeforeBid(helper, f, first, second, harbor, recruit, pair, allied);
                    return;
                }
                clock.setLong(f.data, f.cycle + 1);
                f.reconcile(first, 1);
                f.reconcile(second, 1);
                var a = f.data.getHunterRecruitmentOffer(f.commerce.organizations().organization(first.id).branches().getFirst().offerId());
                var b = f.data.getHunterRecruitmentOffer(f.commerce.organizations().organization(second.id).branches().getFirst().offerId());
                helper.assertTrue(a != null && b != null && !a.id.equals(b.id)
                                && a.isOpen() && b.isOpen() && first.id.equals(a.guildId) && second.id.equals(b.guildId)
                                && recruit.hunterId.equals(a.hunterId) && recruit.hunterId.equals(b.hunterId)
                                && GuildOrganizationService.permitsOffer(f.server, f.data, first, recruit, a, a.decisionCycle)
                                && GuildOrganizationService.permitsOffer(f.server, f.data, second, recruit, b, b.decisionCycle),
                        "Both paid offices offer the same free agent an independently funded contract");
                var contest = singleContest(helper, history, pair);
                long decision = Math.max(a.decisionCycle, b.decisionCycle);
                clock.setLong(f.data, decision);
                for (var guild : List.of(first, second))
                    GuildOrganizationService.reconcileGuild(f.server, f.data, f.commerce, guild.id, decision);
                long cost = GuildOrganizationService.BRANCH_SETUP
                        + (decision == f.cycle + 1 ? 1 : 2) * GuildOrganizationService.BRANCH_DAILY;
                helper.assertTrue(GuildTreasuryManager.balance(first, f.data) == beforeFirst - cost
                                && GuildTreasuryManager.balance(second, f.data) == beforeSecond - cost && recruit.marketGold == gold,
                        "Only setup and the distinct office reviews have charged either treasury");
                HunterRecruitmentContractManager.runDaily(f.server, decision);
                var winner = first.id.equals(recruit.slrGuildId) ? first : second;
                var loser = winner == first ? second : first;
                var signed = winner == first ? a : b;
                var other = winner == first ? b : a;
                long paid = (winner == first ? beforeFirst : beforeSecond) - cost - signed.signingBonus;
                long retained = (winner == first ? beforeSecond : beforeFirst) - cost;
                helper.assertTrue(winner.id.equals(recruit.slrGuildId) && signed.status == HunterRecruitmentOfferStatus.ACCEPTED
                                && signed.signingBonus > 0 && recruit.marketGold == gold + signed.signingBonus
                                && recruit.dailySalary == signed.salaryOffer && other.status != HunterRecruitmentOfferStatus.ACCEPTED
                                && GuildTreasuryManager.balance(winner, f.data) == paid && GuildTreasuryManager.balance(loser, f.data) == retained,
                        "The native manager picks one employer and transfers exactly its signing bonus");

                var registries = helper.getLevel().registryAccess();
                var loaded = load(f.data.save(new CompoundTag(), registries), registries);
                var savedWinner = GuildData.load(winner.save(registries), registries);
                var savedLoser = GuildData.load(loser.save(registries), registries);
                helper.assertTrue(savedWinner.hunters.stream().filter(h -> recruit.hunterId.equals(h.id)).count() == 1
                                && savedLoser.getHunter(recruit.hunterId) == null,
                        "Only one native roster contains the saved recruit");
                // Resolve the existing key by identity. The callback must see the reloaded society
                // through its own getter. Restore the disposable fixture synchronously, even on failure.
                var storage = f.server.overworld().getDataStorage();
                String key = societyKey(f);
                try {
                    storage.set(key, loaded);
                    helper.assertTrue(SocietyServices.nativeData(f.server) == loaded, "Replay uses the restored owner");
                    var commerce = SocietyServices.state(f.server).commerce();
                    var current = loaded.getHunterProfile(recruit.hunterId);
                    helper.assertTrue(winner.id.equals(current.slrGuildId) && current.marketGold == gold + signed.signingBonus
                                    && current.dailySalary == signed.salaryOffer
                                    && GuildTreasuryManager.balance(winner, loaded) == paid && GuildTreasuryManager.balance(loser, loaded) == retained
                                    && !GuildOrganizationService.permitsOffer(f.server, loaded, loser, current,
                                            loaded.getHunterRecruitmentOffer(other.id), decision),
                            "The saved winner is paid and the competing contract cannot settle again");
                    var master = loaded.getHunterProfile((loser == first ? harbor : hill).hunterId);
                    long free = retained - master.dailySalary;
                    helper.assertTrue(GuildOrganizationService.permitsDiscretionarySpending(f.server, loaded, loser, free)
                                    && !GuildOrganizationService.permitsDiscretionarySpending(f.server, loaded, loser, free + 1),
                            "The lost quote is released immediately while existing payroll stays reserved");
                    for (int retry = 0; retry < 2; retry++) {
                        GuildOrganizationService.reconcileGuild(f.server, loaded, commerce, loser.id, decision);
                        GuildOrganizationService.reconcileGuild(f.server, loaded, commerce, winner.id, decision);
                        HunterRecruitmentContractManager.runDaily(f.server, decision);
                    }
                    var after = load(loaded.save(new CompoundTag(), registries), registries);
                    var applicant = after.getHunterProfile(recruit.hunterId);
                    var losingOffer = after.getHunterRecruitmentOffer(other.id);
                    helper.assertTrue(after.getHunterRecruitmentOffer(signed.id).status == HunterRecruitmentOfferStatus.ACCEPTED
                                    && !losingOffer.isOpen() && losingOffer.status != HunterRecruitmentOfferStatus.ACCEPTED
                                    && winner.id.equals(applicant.slrGuildId) && applicant.dailySalary == signed.salaryOffer
                                    && winner.hunters.stream().filter(h -> recruit.hunterId.equals(h.id)).count() == 1
                                    && loser.getHunter(recruit.hunterId) == null && applicant.marketGold == gold + signed.signingBonus
                                    && GuildTreasuryManager.balance(winner, after) == paid && GuildTreasuryManager.balance(loser, after) == retained,
                            "The second save retains one salary and bonus, no extra office charge and a closed competing offer");
                    var savedHistory = ((ChronicleCarrier)(Object)after).hg$getChronicleSnapshot().chronicle();
                    helper.assertTrue(contest.equals(singleContest(helper, savedHistory, pair)),
                            "The original competition survives both saves without a new event on signing or replay");
                } finally {
                    storage.set(key, f.data);
                    SocietyServices.nativeData(f.server);
                }
            } finally {
                clock.setLong(f.data, original);
                carrier.hg$setChronicleSnapshot(prior);
            }
        }
    }

    private static String societyKey(Fixture f) {
        var storage = f.server.overworld().getDataStorage();
        var cache = ((WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
        return cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                .map(Map.Entry::getKey).findFirst().orElseThrow();
    }

    private static void verifyShortfallBeforeBid(GameTestHelper helper, Fixture f, GuildData first, GuildData second,
                                                  SocietyHunterProfile master, SocietyHunterProfile recruit,
                                                  GuildPolitics.Pair pair, boolean allied) throws Exception {
        long day = f.data.getSimulationCycle();
        var office = f.commerce.organizations().organization(first.id).branches().getFirst();
        var original = f.data.getHunterRecruitmentOffer(office.offerId());
        helper.assertTrue(original != null && original.isOpen() && recruit.hunterId.equals(original.hunterId)
                        && GuildOrganizationService.permitsOffer(f.server, f.data, first, recruit, original, day),
                "The original office starts with a valid paid quote");
        long retained = master.dailySalary + original.signingBonus + original.salaryOffer - 1;
        long spend = GuildTreasuryManager.balance(first, f.data) - retained;
        helper.assertTrue(retained >= GuildOrganizationService.BRANCH_DAILY && spend > 0
                        && GuildTreasuryManager.spend(first, spend, f.data, GuildTreasuryManager.FlowKind.OPERATIONS),
                "A treasury expense leaves upkeep available but the quoted commitment one gold short");
        long bidder = GuildTreasuryManager.balance(second, f.data);
        long gold = recruit.marketGold;
        var registries = helper.getLevel().registryAccess();
        var loaded = load(f.data.save(new CompoundTag(), registries), registries);
        var storage = f.server.overworld().getDataStorage();
        String key = societyKey(f);
        try {
            storage.set(key, loaded);
            helper.assertTrue(SocietyServices.nativeData(f.server) == loaded, "The new bid uses the saved treasury");
            var commerce = SocietyServices.state(f.server).commerce();
            var prior = commerce.organizations().organization(first.id).branches().getFirst();
            var stale = loaded.getHunterRecruitmentOffer(prior.offerId());
            var applicant = loaded.getHunterProfile(recruit.hunterId);
            helper.assertTrue(prior.funded() && stale.isOpen() && GuildTreasuryManager.balance(first, loaded) == retained
                            && GuildTreasuryManager.canSpend(first, GuildOrganizationService.BRANCH_DAILY, loaded)
                            && !GuildOrganizationService.permitsOffer(f.server, loaded, first, applicant, stale, day),
                    "A paid office can no longer afford its saved quote");
            helper.assertTrue(NativeGuildPolitics.allied(f.server, loaded, first.id, second.id) == allied,
                    "Both active leaders and the configured relationship survive the save");
            for (int retry = 0; retry < 2; retry++)
                GuildOrganizationService.reconcileGuild(f.server, loaded, commerce, second.id, day);
            var next = commerce.organizations().organization(second.id).branches().getFirst();
            helper.assertTrue(next.offerId() != null, "The valid bidder can proceed even when allied to the first guild");
            var bid = loaded.getHunterRecruitmentOffer(next.offerId());
            long operating = bidder - GuildOrganizationService.BRANCH_DAILY;
            helper.assertTrue(bid.isOpen() && applicant.hunterId.equals(bid.hunterId)
                            && GuildOrganizationService.permitsOffer(f.server, loaded, second, applicant, bid, day)
                            && GuildTreasuryManager.balance(second, loaded) == operating && applicant.marketGold == gold,
                    "A single review charge and a real native offer precede any transfer");
            var clock = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
            clock.setAccessible(true);
            clock.setLong(loaded, bid.decisionCycle);
            for (int retry = 0; retry < 2; retry++)
                HunterRecruitmentContractManager.runDaily(f.server, bid.decisionCycle);
            var after = load(loaded.save(new CompoundTag(), registries), registries);
            var signed = after.getHunterProfile(recruit.hunterId);
            helper.assertTrue(after.getHunterRecruitmentOffer(bid.id).status == HunterRecruitmentOfferStatus.ACCEPTED
                            && after.getHunterRecruitmentOffer(stale.id).status != HunterRecruitmentOfferStatus.ACCEPTED
                            && second.id.equals(signed.slrGuildId) && first.getHunter(signed.hunterId) == null
                            && second.hunters.stream().filter(h -> signed.hunterId.equals(h.id)).count() == 1
                            && signed.marketGold == gold + bid.signingBonus && signed.dailySalary == bid.salaryOffer
                            && GuildTreasuryManager.balance(first, after) == retained
                            && GuildTreasuryManager.balance(second, after) == operating - bid.signingBonus,
                    "Only the funded contract enrolls, reserves a salary and pays a bonus across callback replay");
            var history = ((ChronicleCarrier)(Object)after).hg$getChronicleSnapshot().chronicle();
            helper.assertTrue(GuildPolitics.current(history, pair) == (allied ? GuildPolitics.Relation.ALLIED : GuildPolitics.Relation.NEUTRAL)
                            && history.snapshot().events().stream().noneMatch(e -> e.kind() == WorldChronicle.Kind.GUILD_CONTEST_OBSERVED
                                    || e.kind() == WorldChronicle.Kind.RIVALRY),
                    "An unsupported quote produces no public competition and preserves the existing relationship");
        } finally {
            storage.set(key, f.data);
            SocietyServices.nativeData(f.server);
        }
    }

    private static WorldChronicle.Event singleContest(GameTestHelper helper, WorldChronicle history, GuildPolitics.Pair pair) {
        var events = history.snapshot().events();
        var contests = events.stream().filter(e -> e.kind() == WorldChronicle.Kind.GUILD_CONTEST_OBSERVED).toList();
        helper.assertTrue(contests.size() == 1 && contests.getFirst().region().equals(pair.region())
                        && contests.getFirst().visibility() == WorldChronicle.Visibility.PUBLIC
                        && contests.getFirst().subjects().equals(List.of(pair.first(), pair.second()))
                        && events.stream().noneMatch(e -> e.kind() == WorldChronicle.Kind.RIVALRY)
                        && GuildPolitics.current(history, pair) == GuildPolitics.Relation.NEUTRAL,
                "One public contest names only the two NPC guilds and cannot declare a rivalry");
        return contests.getFirst();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void restoredRegionalOfferCannotHireFromAnotherRoster(GameTestHelper helper) throws Exception {
        try (Fixture f = new Fixture(helper); var player = TestHunters.unawakened(helper)) {
            var guild = f.guild(player, "Regional employer");
            var rival = f.guild(null, "New employer");
            var recruit = f.localRecruit("Regional applicant");
            helper.assertTrue(GuildOrganizationService.openBranch(player.player, f.data, f.commerce, guild.id, 1).ok(),
                    "Fund one regional office");
            f.reconcile(guild, 1);
            var office = f.commerce.organizations().organization(guild.id).branches().getFirst();
            var offer = f.data.getHunterRecruitmentOffer(office.offerId());
            helper.assertTrue(offer != null && recruit.hunterId.equals(offer.hunterId) && offer.isOpen()
                            && GuildOrganizationService.permitsOffer(f.server, f.data, guild, recruit, offer, offer.decisionCycle),
                    "A funded offer has a valid free agent before the roster change");
            helper.assertTrue(HunterRecruitmentContractManager.interestScore(guild, recruit, offer, f.data, offer.expiresCycle + 1) == 1
                            && HunterRecruitmentContractManager.interestScore(rival, recruit, offer, f.data, offer.decisionCycle) == 1,
                    "An expired decision or substituted guild cannot use this quote");

            // Stage an existing rival membership without resolving or paying the pending offer.
            recruit.joinGuild(rival.id, f.cycle + 1);
            rival.hunters.add(new GuildHunter(recruit.hunterId, recruit.name, recruit.rank, recruit.hunterClass));
            long balance = GuildTreasuryManager.balance(guild, f.data);
            long rivalBalance = GuildTreasuryManager.balance(rival, f.data);
            long wallet = recruit.marketGold, salary = recruit.dailySalary;
            var registries = helper.getLevel().registryAccess();
            var loaded = load(f.data.save(new CompoundTag(), registries), registries);
            var saved = ((SocietyServicesCarrier)(Object) loaded).hg$getServices();
            var restoredOffer = loaded.getHunterRecruitmentOffer(offer.id);
            var restoredRival = GuildData.load(rival.save(registries), registries);
            helper.assertTrue(restoredOffer != null && restoredOffer.isOpen()
                            && rival.id.equals(loaded.getHunterProfile(recruit.hunterId).slrGuildId)
                            && restoredRival.getHunter(recruit.hunterId) != null
                            && offer.id.equals(saved.commerce().organizations().organization(guild.id).branches().getFirst().offerId()),
                    "The original offer reference and rival roster survive both save owners");

            // The manager must use the live registry even when the matching office checkpoint has been restored.
            f.carrier.hg$setServices(saved);
            helper.assertTrue(HunterRecruitmentContractManager.interestScore(guild, recruit, offer, f.data, offer.decisionCycle) == 1
                            && !GuildOrganizationService.permitsOffer(f.server, f.data, guild, recruit, restoredOffer, offer.decisionCycle),
                    "Neither a changed allegiance nor a detached quote authorizes signing");
            for (int attempt = 0; attempt < 2; attempt++)
                GuildOrganizationService.reconcileGuild(f.server, f.data, saved.commerce(), guild.id, f.cycle + 2);
            helper.assertTrue(offer.status == HunterRecruitmentOfferStatus.WITHDRAWN,
                    "The issuing office withdraws its stale offer at its next review");
            for (int attempt = 0; attempt < 2; attempt++)
                HunterRecruitmentContractManager.runDaily(f.server, offer.decisionCycle);
            helper.assertTrue(GuildTreasuryManager.balance(guild, f.data) == balance - GuildOrganizationService.BRANCH_DAILY
                            && GuildTreasuryManager.balance(rival, f.data) == rivalBalance
                            && recruit.marketGold == wallet && recruit.dailySalary == salary
                            && rival.id.equals(recruit.slrGuildId) && guild.getHunter(recruit.hunterId) == null
                            && rival.hunters.stream().filter(h -> recruit.hunterId.equals(h.id)).count() == 1,
                    "Exactly one office day, no bonus, salary replacement or second membership");
            var finalSave = load(f.data.save(new CompoundTag(), registries), registries);
            helper.assertTrue(finalSave.getHunterRecruitmentOffer(offer.id).status == HunterRecruitmentOfferStatus.WITHDRAWN
                            && finalSave.getGuildEconomyAccount(guild.id).treasury == balance - GuildOrganizationService.BRANCH_DAILY,
                    "Withdrawal and the single operating charge remain settled after another load");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void closedBordersAndUnpaidOfficesCannotBypassNativeRecruitmentDecision(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var player=TestHunters.unawakened(helper)){
            GuildData guild=f.guild(player,"Policy-aware guild");var candidate=f.localRecruit("Protected resident");
            helper.assertTrue(GuildOrganizationService.openBranch(player.player,f.data,f.commerce,guild.id,1).ok(),"Lawful regional office opens");
            f.reconcile(guild,1);var branch=f.commerce.organizations().organization(guild.id).branches().getFirst();
            var offer=f.data.getHunterRecruitmentOffer(branch.offerId());helper.assertTrue(offer!=null,"A funded real recruitment offer exists before the policy change");
            var region=f.countries.country(1);f.countries.edit(1,region.name(),region.cities().getFirst().name(),new CountryModel.Policy(CountryModel.BorderPolicy.RESIDENTS,true,true));
            long balance=GuildTreasuryManager.balance(guild,f.data);long wallet=candidate.marketGold;
            helper.assertTrue(HunterRecruitmentContractManager.interestScore(guild,candidate,offer,f.data,offer.decisionCycle)==1,
                    "The transformed native acceptance path rechecks current regional policy instead of trusting a stale office label");
            HunterRecruitmentContractManager.runDaily(f.server,offer.decisionCycle);f.reconcile(guild,3);
            helper.assertTrue(candidate.slrGuildId==null&&candidate.marketGold==wallet&&GuildTreasuryManager.balance(guild,f.data)==balance&&!branch.funded(),
                    "Closed borders prevent hiring, payment and further office charges; the office is actually suspended");
            f.countries.edit(1,region.name(),region.cities().getFirst().name(),CountryModel.Policy.defaults());
            helper.assertTrue(GuildTreasuryManager.spend(guild,balance,f.data,GuildTreasuryManager.FlowKind.OPERATIONS),"Fixture spends the remaining real treasury through its owner");
            f.reconcile(guild,4);
            helper.assertTrue(!branch.funded()&&GuildTreasuryManager.balance(guild,f.data)==0
                            &&GuildOrganizationService.closeBranch(player.player,f.data,f.commerce,guild.id,1).ok(),
                    "Restored travel permission cannot fund an empty treasury; the native owner may close the suspended office");
        }helper.succeed();
    }

    private static HunterSocietySavedData load(CompoundTag tag,HolderLookup.Provider registries)throws Exception{
        var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);method.setAccessible(true);
        return(HunterSocietySavedData)method.invoke(null,tag,registries);
    }
    private static final class Fixture implements AutoCloseable{
        final MinecraftServer server;final HunterSocietySavedData data;final GuildSavedData guilds;final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;final Tag quarantine;final CommerceState commerce;final long cycle;
        final Map<MinecraftServer,CountrySavedData> cache;final CountrySavedData priorCountries;final CountryState countries;
        final List<GuildData> createdGuilds=new ArrayList<>();final List<SocietyHunterProfile> hunters=new ArrayList<>();final List<SocietyPlayerProfile> players=new ArrayList<>();
        @SuppressWarnings("unchecked")Fixture(GameTestHelper helper){
            server=helper.getLevel().getServer();data=HunterSocietySavedData.get(server.overworld());guilds=GuildSavedData.get(server.overworld());
            carrier=(SocietyServicesCarrier)(Object)data;previous=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);commerce=SocietyServices.state(server).commerce();
            SocietyServices.state(server).life().settings(false,true);cycle=Math.max(0,data.getSimulationCycle());
            try{var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);cache=(Map<MinecraftServer,CountrySavedData>)field.get(null);}
            catch(ReflectiveOperationException exception){throw new AssertionError(exception);}
            priorCountries=CountryServer.data(server);countries=new CountryState(56,new CountryConfig(2,4096,1));cache.put(server,new CountrySavedData(countries));
        }
        GuildData guild(TestHunters player,String ownerName){
            GuildData guild=guilds.createGuild("Disposable guild "+UUID.randomUUID().toString().substring(0,6),player==null?UUID.randomUUID():player.player.getUUID(),ownerName);
            guild.level=10;createdGuilds.add(guild);var profile=new SocietyGuildProfile(guild.id,"hg_test_"+guild.id,GuildStrategy.BALANCED,1_000_000,90);
            profile.targetRosterSize=50;data.putProfile(profile);countries.registerGuild(guild.id,0);
            if(player!=null){var account=new SocietyPlayerProfile(player.player.getUUID());account.guildId=guild.id;account.role=PlayerGuildRole.OWNER;account.guildReputation=90;
                data.putPlayerProfile(account);players.add(account);data.getOrCreateGuildEconomyAccount(guild.id).treasury=1_000_000;}
            return guild;
        }
        SocietyHunterProfile hunter(String name){
            return hunter(name,UUID.randomUUID());
        }
        SocietyHunterProfile hunter(String name,UUID id){
            var p=new SocietyHunterProfile(id,null,name,"E","Fighter");p.level=1;p.potential=50;p.awakeningPower=100;p.powerCeiling=500;
            p.marketGold=10;p.marketValue=100;p.dailySalary=20;p.reliability=80;p.discipline=80;p.professionalReputation=80;p.loyalty=30;
            p.markFreeAgent("",cycle);HunterProgressionRules.recalculatePower(p);data.putHunterProfile(p);hunters.add(p);
            var life=SocietyServices.state(server).life();life.enroll(p.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,25,false,cycle,0,0);
            life.observe(p.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);return p;
        }
        SocietyHunterProfile member(GuildData guild,String name,GuildMemberGrade grade,long wins){
            var p=hunter(name);p.joinGuild(guild.id,0);p.guildGrade=grade;p.wins=wins;guild.hunters.add(new GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass));return p;
        }
        SocietyHunterProfile localRecruit(String name){var p=hunter(name,new UUID(Long.MIN_VALUE,UUID.randomUUID().getLeastSignificantBits()));var capital=countries.country(1).cities().getFirst();
            countries.enroll(p.hunterId,false,"Test",capital.x(),capital.z(),true,null,cycle);return p;}
        void reconcile(GuildData guild,int days){GuildOrganizationService.reconcileGuild(server,data,commerce,guild.id,cycle+days);}
        @Override public void close(){
            for(var guild:createdGuilds){((GuildOffersAccessor)(Object)data).huntersgates$recruitmentOffers().values().removeIf(offer->guild.id.equals(offer.guildId));data.removeGuildEconomyAccount(guild.id);data.removeProfile(guild.id);guilds.deleteGuild(guild.id);}
            for(var p:hunters)data.allHunterProfiles().remove(p);for(var p:players)data.allPlayerProfiles().remove(p);
            cache.put(server,priorCountries);carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();guilds.markDirty();
        }
    }
}
