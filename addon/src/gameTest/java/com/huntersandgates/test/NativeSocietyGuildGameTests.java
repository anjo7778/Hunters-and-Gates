package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.mixin.GuildOffersAccessor;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.civic.CivicState;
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
import net.solocraft.guild.GuildSavedData;

/** Actual native owner/grades, contract acceptance, guild treasury and extension save checkpoints. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGuildGameTests {
    private static final String BATCH="huntersgates_society_guilds";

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
            master.status=HunterLifeStatus.DEAD;f.reconcile(guild,21);
            helper.assertTrue(successor.hunterId.equals(GuildOrganizationService.leaderId(f.server,guild.id))
                            &&guild.ownerName.equals(successor.name)&&successor.guildGrade==GuildMemberGrade.GUILD_MASTER&&guild.ownerUUID.equals(owner),
                    "A genuine native vacancy appoints one living roster member and projects its actual identity into the existing guild");
            CompoundTag before=f.commerce.toTag();f.reconcile(guild,21);
            helper.assertTrue(before.equals(f.commerce.toTag()),"The same society day cannot replay succession or its history");
            HunterSocietySavedData restored=load(f.data.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            var state=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce();
            GuildData restoredGuild=GuildData.load(guild.save(helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
            helper.assertTrue(state.organizations().organization(guild.id).leaderId().equals(successor.hunterId)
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
            f.member(business,"Commercial master",GuildMemberGrade.MEMBER,5);f.reconcile(business,0);
            long starting=GuildTreasuryManager.balance(business,f.data);
            var sponsored=CommerceService.requestGuildSponsorship(player.player,f.data,f.commerce,business.id);
            helper.assertTrue(sponsored.ok()&&GuildTreasuryManager.balance(business,f.data)==starting-5000
                            &&PlayerGuildFunds.balance(player.player)==1000,
                    "A native economic guild's real business treasury funds a finite 5000-gold campaign, held in escrow until an earned outcome");
            helper.assertTrue(!CommerceService.requestGuildSponsorship(player.player,f.data,f.commerce,business.id).ok(),
                    "A business cannot be charged for a duplicate campaign within its persisted cooldown");
            RankerCareerManager.recordGateClear(player.player,UUID.randomUUID(),1,false,true);
            CommerceService.advance(f.server,f.data,f.commerce,f.cycle+1,8);
            helper.assertTrue(CommerceService.claimProceeds(player.player,f.data,f.commerce).ok()
                            &&PlayerGuildFunds.balance(player.player)==6000&&GuildTreasuryManager.balance(business,f.data)==starting-5000,
                    "The actual native gate-clear owner advances the contract checkpoint; the organization-funded reward transfers once without minted gold");
            GuildData unused=f.guild(null,"Unused campaign master");f.data.getProfile(unused.id).strategy=GuildStrategy.ECONOMIC;
            f.member(unused,"Unused campaign master",GuildMemberGrade.MEMBER,5);f.reconcile(unused,0);
            long unusedBefore=GuildTreasuryManager.balance(unused,f.data);
            helper.assertTrue(CommerceService.requestGuildSponsorship(player.player,f.data,f.commerce,unused.id).ok(),"A second native business funds its own finite contract");
            CommerceService.advance(f.server,f.data,f.commerce,f.cycle+14,8);CommerceService.advance(f.server,f.data,f.commerce,f.cycle+14,8);
            helper.assertTrue(GuildTreasuryManager.balance(unused,f.data)==unusedBefore&&!CommerceService.claimProceeds(player.player,f.data,f.commerce).ok(),
                    "A campaign with no subsequent native clear returns its exact unused reserve to the original native organization treasury");
        }helper.succeed();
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
