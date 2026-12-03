package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.data.GuildMemberGrade;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.PlayerGuildRole;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.data.SocietyPlayerProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;

/** Disposable native guild fixture; the grade change itself must arrive through the actual reviewed UI packet. */
public final class NativeGuildAdministrationClientProbe {
    private static WorldMoneyClientWitness money;
    public static final String GUILD_NAME="Academy Wardens UI Guild";
    private static final String MEMBER_NAME="Disclosed administration member";
    private static final String HIDDEN_NAME="Concealed administration member";
    private static final Map<String,Object> evidence=new LinkedHashMap<>();
    private static UUID guildId,memberId,hiddenId,owner,previousGuild;
    private static PlayerGuildRole previousRole;
    private static SocietyPlayerProfile originalPlayer;
    private static SocietyHunterProfile originalMember,savedMember;
    private static GuildData savedGuild;
    private static long treasury,salary,wallet,cycle;
    private static String rank;
    private static int roster;
    private static boolean affiliated,rejoined,saved;

    private NativeGuildAdministrationClientProbe(){}
    public static String guildId(){return guildId.toString();}
    public static String memberId(){return memberId.toString();}
    public static long treasury(){return treasury;}
    public static int roster(){return roster;}
    public static Map<String,Object> evidence(){return Map.copyOf(evidence);}

    public static void prepare(ServerPlayer player){
        money = new WorldMoneyClientWitness(player, evidence);
        require(guildId==null&&player.server.isSameThread(),"Guild UI fixture may be created once on the native server thread");
        var data=SocietyServices.nativeData(player.server);var services=SocietyServices.state(player.server);
        var countryData=CountryServer.data(player.server);
        require(services!=null&&countryData.healthy(),"Native guild fixture needs healthy society and country owners");
        originalPlayer=data.getPlayerProfile(player.getUUID());
        require(originalPlayer!=null,"Keep the actual existing native player profile; do not replace progression for a guild fixture");
        previousGuild=originalPlayer.guildId;previousRole=originalPlayer.role;
        owner=player.getUUID();cycle=Math.max(0,data.getSimulationCycle());wallet=money.balance(player);
        var guilds=GuildSavedData.get(player.server.overworld());
        var guild=guilds.createGuild(GUILD_NAME,owner,player.getGameProfile().getName());
        require(guild!=null,"Native guild fixture name must be unique in this disposable world");
        guildId=guild.id;guild.level=10;
        var profile=new SocietyGuildProfile(guildId,"hg_ui_administration_"+guildId,GuildStrategy.BALANCED,25_000,90);
        profile.targetRosterSize=2;data.putProfile(profile);
        var citizen=countryData.state().citizen(owner);
        int home=citizen!=null&&citizen.residence()>=0?citizen.residence():0;
        countryData.state().registerGuild(guildId,home);
        originalPlayer.guildId=guildId;originalPlayer.role=PlayerGuildRole.OWNER;affiliated=true;
        data.getOrCreateGuildEconomyAccount(guildId).treasury=25_000;
        for(boolean concealed:new boolean[]{false,true}){
            var member=new SocietyHunterProfile(UUID.randomUUID(),null,concealed?HIDDEN_NAME:MEMBER_NAME,"E","Fighter");
            member.level=1;member.potential=50;member.awakeningPower=100;member.powerCeiling=500;
            member.marketGold=10;member.dailySalary=concealed?41:23;member.contractSalaryCustomized=true;
            member.reliability=80;member.discipline=80;member.professionalReputation=80;member.loyalty=80;
            member.status=HunterLifeStatus.ACTIVE;member.operationalState=HunterOperationalState.IDLE;
            member.markFreeAgent("",cycle);HunterProgressionRules.recalculatePower(member);data.putHunterProfile(member);
            member.joinGuild(guildId,cycle);member.guildGrade=GuildMemberGrade.MEMBER;
            guild.hunters.add(new GuildHunter(member.hunterId,member.name,member.rank,member.hunterClass));
            var capital=countryData.state().country(home).cities().getFirst();
            countryData.state().enroll(member.hunterId,false,"UI fixture",capital.x(),capital.z(),true,guildId,cycle);
            services.life().enroll(member.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,
                    "Guild service",false,25,false,cycle,member.trainingSessions,member.raids);
            services.life().observe(member.hunterId,cycle,member.trainingSessions,member.raids,true,false,home,LifeState.Routine.AVAILABLE);
            services.civic().observe(member.hunterId,false,member.name,home,member.rank,CivicState.LicenseStatus.ACTIVE,cycle);
            if(concealed){hiddenId=member.hunterId;services.civic().conceal(hiddenId,true);}
            else{memberId=member.hunterId;originalMember=member;}
        }
        GuildOrganizationService.reconcileGuild(player.server,data,services.commerce(),guildId,cycle);
        treasury=GuildTreasuryManager.balance(guild,data);salary=originalMember.dailySalary;rank=originalMember.rank;roster=guild.hunters.size();
        require(roster==2&&treasury>0&&originalMember.isAvailable(),"Native guild fixture must expose two real entries and one available disclosed member");
        var dashboard=GuildOrganizationService.dashboard(player,data,services.commerce(),services.civic(),guildId);
        require(dashboard!=null&&dashboard.owner()&&dashboard.members().size()==1
                        &&dashboard.members().getFirst().managementTarget().equals(memberId.toString()),
                "Exact native owner must receive the disclosed member's administrative target");
        evidence.put("fixture","Test-only native guild, 25000 treasury and two real member profiles (one concealed); only actual authenticated reviewed UI changes the member grade.");
        evidence.put("guild_uuid",guildId.toString());evidence.put("member_uuid",memberId.toString());evidence.put("hidden_member_uuid",hiddenId.toString());
        evidence.put("grade_before",originalMember.guildGrade.name());
        evidence.put("treasury_before",treasury);evidence.put("salary_before",salary);evidence.put("rank_before",rank);
        evidence.put("wallet_before",wallet);evidence.put("owner_before",owner.toString());evidence.put("roster_before",roster);
        countryData.setDirty();data.setDirty();guilds.markDirty();SocietyServices.changed(player.server);
    }

    /** Called on the received row, not on a fabricated replacement for the client packet. */
    public static void received(SocietyView.Row row,boolean afterGrade){
        require(row.id().equals(guildId.toString())&&row.card() instanceof SocietyView.GuildPanel,"Actual guild row must carry the native dashboard");
        var card=(SocietyView.GuildPanel)row.card();
        require(card.owner()&&card.administration()!=null&&card.treasury()==treasury&&card.administration().roster()==roster,
                "Client guild dashboard must match measured native ownership, treasury and roster");
        require(card.members().size()==1&&card.members().getFirst().name().equals(MEMBER_NAME)
                        &&card.members().getFirst().grade().equals(afterGrade?"OFFICER":"MEMBER")
                        &&card.members().getFirst().managementTarget().equals(memberId.toString())
                        &&!card.toString().contains(HIDDEN_NAME)&&!card.toString().contains(hiddenId.toString()),
                "The authoritative card must disclose the exact member and exclude the concealed identity");
        evidence.put("concealed_member_excluded",true);
        evidence.put(rejoined?"rejoined_snapshot_received":afterGrade?"grade_snapshot_received":"owner_snapshot_received",true);
    }

    public static void reviewed(ServerPlayer player){
        unchanged(player,GuildMemberGrade.MEMBER);evidence.put("review_read_only",true);
    }
    public static void cancelled(ServerPlayer player){
        unchanged(player,GuildMemberGrade.MEMBER);evidence.put("cancel_read_only",true);
    }
    public static void applied(ServerPlayer player){
        require(evidence.get("review_read_only")==Boolean.TRUE&&evidence.get("cancel_read_only")==Boolean.TRUE,
                "The actual grade review must be opened and dismissed before the confirmed request");
        unchanged(player,GuildMemberGrade.OFFICER);
        var data=SocietyServices.nativeData(player.server);var guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        var member=data.getHunterProfile(memberId);
        require(member.lastPromotionCycle==Math.max(0,data.getSimulationCycle()),"Confirmed native grade must record its real promotion day");
        evidence.put("grade_after",member.guildGrade.name());evidence.put("grade_packet",true);
        evidence.put("treasury_after",GuildTreasuryManager.balance(guild,data));evidence.put("salary_after",member.dailySalary);
        evidence.put("rank_after",member.rank);evidence.put("wallet_after",money.balance(player));
        evidence.put("owner_after",guild.ownerUUID.toString());evidence.put("roster_after",guild.hunters.size());
    }
    private static void unchanged(ServerPlayer player,GuildMemberGrade expected){
        var data=SocietyServices.nativeData(player.server);var guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        var member=data.getHunterProfile(memberId);var account=data.getPlayerProfile(owner);
        require(affiliated&&account!=null&&guildId.equals(account.guildId)&&account.role==PlayerGuildRole.OWNER,
                "Real player affiliation must remain exact during the native administration request");
        require(guild!=null&&member!=null&&member.guildGrade==expected&&guildId.equals(member.slrGuildId)
                        &&guild.getHunter(memberId)!=null&&owner.equals(guild.ownerUUID)&&guild.hunters.size()==roster
                        &&member.dailySalary==salary&&rank.equals(member.rank)&&GuildTreasuryManager.balance(guild,data)==treasury
                        &&money.balance(player)==wallet&&data.getSimulationCycle()==cycle,
                "Guild review/action changed native salary, rank, ownership, roster, treasury, wallet or society day unexpectedly");
        require(data.getHunterProfile(hiddenId).guildGrade==GuildMemberGrade.MEMBER,
                "The confirmed administrative action must not change a concealed member");
    }

    /** Return only the two temporarily borrowed fields, retaining all real course/market progression on the same object. */
    public static void restoreMembership(ServerPlayer player){
        require(affiliated&&evidence.get("grade_packet")==Boolean.TRUE,"Guild administration must finish before restoring the fixture affiliation");
        unchanged(player,GuildMemberGrade.OFFICER);
        var data=SocietyServices.nativeData(player.server);var account=data.getPlayerProfile(owner);
        require(rejoined||account==originalPlayer,"Administration must not replace the native player profile");
        account.guildId=previousGuild;account.role=previousRole;affiliated=false;
        require(Objects.equals(account.guildId,previousGuild)&&account.role==previousRole,"Original player guild membership must be restored exactly");
        evidence.put("player_membership_restored",true);
        if(rejoined)evidence.put("rejoin_membership_restored",true);
        data.setDirty();
    }
    public static void beforeSave(ServerPlayer player){
        require(!affiliated&&evidence.get("grade_snapshot_received")==Boolean.TRUE,"Actual accepted grade must be read before saving");
        var data=SocietyServices.nativeData(player.server);var account=data.getPlayerProfile(owner);
        require(account==originalPlayer&&Objects.equals(account.guildId,previousGuild)&&account.role==previousRole,
                "Guild fixture must leave original player membership in the real save");
        savedMember=data.getHunterProfile(memberId);savedGuild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        require(savedMember!=null&&savedMember.guildGrade==GuildMemberGrade.OFFICER&&data.getGuildEconomyAccount(guildId).treasury==treasury,
                "Confirmed grade and account treasury must remain native before world closure");
        evidence.put("saved_treasury",data.getGuildEconomyAccount(guildId).treasury);saved=true;
        data.setDirty();GuildSavedData.get(player.server.overworld()).markDirty();
    }
    public static void afterReconnect(ServerPlayer player){
        money.afterRejoin(player);
        require(saved&&!affiliated,"Guild persistence requires actual world closure with original membership restored");
        var data=SocietyServices.nativeData(player.server);var guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        var member=data.getHunterProfile(memberId);var account=data.getPlayerProfile(owner);
        require(guild!=null&&guild!=savedGuild&&member!=null&&member!=savedMember&&account!=null&&account!=originalPlayer,
                "Guild persistence must inspect reloaded native objects, not retained fixture references");
        require(Objects.equals(account.guildId,previousGuild)&&account.role==previousRole&&owner.equals(guild.ownerUUID)
                        &&member.guildGrade==GuildMemberGrade.OFFICER&&guildId.equals(member.slrGuildId)
                        &&member.dailySalary==salary&&rank.equals(member.rank)&&guild.getHunter(memberId)!=null
                        &&guild.hunters.size()==roster&&data.getGuildEconomyAccount(guildId)!=null
                        &&data.getGuildEconomyAccount(guildId).treasury==treasury,
                "Actual world save/rejoin must retain grade, guild identity, salary, rank, roster, account Credits and original player membership");
        evidence.put("save_rejoin_verified",true);evidence.put("rejoined_grade",member.guildGrade.name());
        evidence.put("rejoined_treasury",data.getGuildEconomyAccount(guildId).treasury);rejoined=true;
    }
    /** Reacquire just the disposable guild's native account for a fresh owner-screen read after persistence was checked. */
    public static void reopen(ServerPlayer player){
        require(rejoined&&!affiliated&&evidence.get("save_rejoin_verified")==Boolean.TRUE,"Rejoined owner UI must follow the actual persistence check");
        var data=SocietyServices.nativeData(player.server);var account=data.getPlayerProfile(owner);
        require(Objects.equals(account.guildId,previousGuild)&&account.role==previousRole,"A different native membership cannot be overwritten during a rejoined read");
        account.guildId=guildId;account.role=PlayerGuildRole.OWNER;affiliated=true;
        // Other independent gameplay can legitimately alter the wallet before this later read.
        // Capture a new read-only baseline; the before/after grade evidence remains unchanged.
        wallet=money.balance(player);cycle=Math.max(0,data.getSimulationCycle());data.setDirty();
        unchanged(player,GuildMemberGrade.OFFICER);
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
