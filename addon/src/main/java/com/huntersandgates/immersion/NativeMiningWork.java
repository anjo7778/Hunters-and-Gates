package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.citylife.CityFreightService;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;

/** Native SLHS remains the only extraction, crew, billing and guild storage owner. */
public final class NativeMiningWork {
    public record Scope(MinecraftServer server,GuildData guild){}
    private static final ThreadLocal<Scope> SELECTION=new ThreadLocal<>();
    public record Before(UUID gate,UUID guild,long claim,long started,long tick,int reserve,int total,List<UUID> crew){}
    private NativeMiningWork(){}

    /** Context is installed only inside native claim/mining actions, not raid or contract selection. */
    public static Scope enter(MinecraftServer server,GuildData guild){
        Scope previous=SELECTION.get();SELECTION.set(new Scope(server,guild));return previous;
    }
    public static void exit(Scope previous){if(previous==null)SELECTION.remove();else SELECTION.set(previous);}
    public static boolean miningCandidate(SocietyHunterProfile profile){
        Scope context=SELECTION.get();
        if(context==null||context.server()==null||!context.server().isSameThread()||context.guild()==null
                ||profile==null||profile.hunterId==null||profile.canonical
                ||!context.guild().id.equals(profile.slrGuildId)
                ||context.guild().getHunter(profile.hunterId)==null)return false;
        var services=SocietyServices.state(context.server());
        var person=services==null?null:services.life().person(profile.hunterId);
        return person!=null&&person.career()==LifeState.Career.GATE_MINER
                &&ProfessionDutyService.publicDuty(services,profile.hunterId)==ProfessionDutyService.Duty.GATE_RESOURCES;
    }

    /** Capture bounded actual counters immediately before the existing native extraction call. */
    public static List<Before> before(MinecraftServer server){
        if(server==null||!server.isSameThread())return List.of();
        var data=SocietyServices.nativeData(server);
        if(ProfessionDutyService.existingServices(data)==null)return List.of();
        return data.allGateMiningOperations().stream().limit(128)
                .filter(op->op!=null&&op.active&&op.gateId!=null&&op.guildId!=null&&!op.crewIds.isEmpty())
                .map(op->new Before(op.gateId,op.guildId,op.claimedAtTick,op.startCycle,op.lastMineTick,
                        op.reserve,op.sessionCrystals,op.crewIds.stream().filter(java.util.Objects::nonNull).distinct().limit(64).toList()))
                .toList();
    }
    public static void after(MinecraftServer server,List<Before> snapshots){
        if(snapshots.isEmpty()||server==null||!server.isSameThread())return;
        var data=SocietyServices.nativeData(server);var services=ProfessionDutyService.existingServices(data);
        if(services==null)return;
        var guilds=GuildSavedData.get(server.overworld());long cycle=data.getSimulationCycle();
        if(cycle<0)return;
        boolean changed=false;
        for(var old:snapshots){
            var op=data.getGateMiningOperation(old.gate());
            if(op==null||!old.guild().equals(op.guildId)||old.claim()!=op.claimedAtTick||old.started()!=op.startCycle
                    ||!MiningWorkPolicy.extracted(old.reserve(),op.reserve,old.total(),op.sessionCrystals,old.tick(),op.lastMineTick))continue;
            var guild=guilds.getGuild(old.guild());
            if(guild==null)continue;
            for(UUID id:old.crew()){
                if(!op.crewIds.contains(id)||guild.getHunter(id)==null)continue;
                var profile=data.getHunterProfile(id);var person=services.life().person(id);
                if(profile==null||profile.status!=HunterLifeStatus.ACTIVE||!guild.id.equals(profile.slrGuildId)
                        ||person==null||person.career()!=LifeState.Career.GATE_MINER
                        ||ProfessionDutyService.publicDuty(services,id)!=ProfessionDutyService.Duty.GATE_RESOURCES)continue;
                changed|=services.life().recordProfessionalWork(id,cycle);
            }
        }
        if(changed)data.setDirty();
    }

    public static boolean autonomousGuild(MinecraftServer server,HunterSocietySavedData data,GuildData guild){
        return server!=null&&data!=null&&guild!=null&&guild.ownerUUID!=null&&data.getProfile(guild.id)!=null
                &&!GuildTreasuryManager.isPlayerOwned(guild.id,data)
                &&data.getPlayerProfile(guild.ownerUUID)==null&&server.getPlayerList().getPlayer(guild.ownerUUID)==null;
    }
    private static boolean secure(MinecraftServer server,Entity gate){
        return GateAccessService.autonomousAccess(server,gate)&&!TournamentService.protectedEntity(gate)
                &&!GateEntryManager.isOccupied(gate)&&!GuildGateHelper.isGateInteracted(gate)
                &&!gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                &&!gate.getPersistentData().getBoolean("hs_live_npc_raid");
    }
    /** Reuse the exact native public-duty/body identity and daily work receipt at the freight boundary. */
    public static boolean eligiblePorter(MinecraftServer server,GuildData guild,HunterEntity body,int country){
        return availablePorter(server,guild,body,country)!=null;
    }

    private static UUID availablePorter(MinecraftServer server,GuildData guild,HunterEntity body,int country){
        if(server==null||!server.isSameThread()||body==null||country<0)return null;
        var data=SocietyServices.nativeData(server);
        if(!autonomousGuild(server,data,guild))return null;
        var services=ProfessionDutyService.existingServices(data);
        if(services==null)return null;
        var profile=HunterPresenceManager.profileFor(data,body);
        if(profile==null||profile.canonical||profile.hunterId==null||!guild.id.equals(profile.slrGuildId)
                ||data.getHunterProfile(profile.hunterId)!=profile||guild.getHunter(profile.hunterId)==null
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.PORTER
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle())
                ||ProfessionDutyService.availableBody(server,data,profile,country)!=body
                ||services.civic().registration(profile.hunterId).country()!=country
                ||body.getLastDamageSource()!=null||body.isOnFire()||body.isPassenger()
                ||CommerceService.securityReserved(profile.hunterId))return null;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        return journey==null||journey.terminal()?profile.hunterId:null;
    }

    /** Resolve again immediately before booking. A quote cannot transfer to another worker or claim. */
    public static MiningWorkPolicy.PorterHandoff porterHandoff(MinecraftServer server,HunterSocietySavedData data,
            GuildData guild,GateMiningOperation op,HunterEntity body,int country){
        if(!validStoredOperation(server,data,guild,op)||op.stored<=0)return null;
        UUID worker=availablePorter(server,guild,body,country);
        if(worker==null)return null;
        return new MiningWorkPolicy.PorterHandoff(worker,guild.id,op.gateId,op.claimedAtTick,op.startCycle,
                data.getSimulationCycle(),op.gateRank,op.stored);
    }

    /** Only after successful booking. A replacement body cannot inherit the committed day's work. */
    public static void recordPorterDispatch(MinecraftServer server,HunterSocietySavedData data,
                                            MiningWorkPolicy.PorterHandoff duty){
        if(server==null||!server.isSameThread()||duty==null||data==null
                ||data!=HunterSocietySavedData.get(server.overworld())||data.getSimulationCycle()!=duty.cycle())return;
        var services=ProfessionDutyService.existingServices(data);
        if(services!=null&&services.life().recordProfessionalWork(duty.worker(),duty.cycle()))data.setDirty();
    }

    /** Physical local worker, current native claim, actual extracted stock. Player-owned guilds stay manual. */
    static void observeWorker(MinecraftServer server,HunterSocietySavedData data,SocietyServicesState services,
                              SocietyHunterProfile profile,HunterEntity body,int country,long cycle){
        if(profile==null||profile.slrGuildId==null||profile.canonical
                ||cycle!=data.getSimulationCycle()||!services.life().canRecordProfessionalWork(profile.hunterId,cycle)
                ||body.getLastDamageSource()!=null||body.isOnFire()||body.isPassenger()
                ||CommerceService.securityReserved(profile.hunterId))return;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        if(journey!=null&&!journey.terminal())return;
        var guilds=GuildSavedData.get(server.overworld());var guild=guilds.getGuild(profile.slrGuildId);
        if(!autonomousGuild(server,data,guild)||guild.getHunter(profile.hunterId)==null)return;
        var saved=CountryServer.data(server);
        if(!saved.healthy())return;
        var career=services.life().person(profile.hunterId).career();
        // Actual native extraction occurs in the existing mining scheduler.
        // The worker cannot credit an idle inspection as successful extraction.
        if(career!=LifeState.Career.PORTER)return;
        var measured=GateScannerService.forInspector(body,saved.state(),country,candidate -> {
            var gate=candidate.gate();
            if(!secure(server,gate))return false;
            var operation=data.getGateMiningOperation(gate.getUUID());
            return operation!=null&&guild.id.equals(operation.guildId)&&operation.stored>0
                    &&operation.gateRank==candidate.threat()&&GateOperationsManager.isOwnedBy(gate,guild);
        });
        if(measured==null)return;
        var op=data.getGateMiningOperation(measured.gate().getUUID());
        int dispatched=CityFreightService.tryDispatchNearby(server,guild,op,body,country);
        if(dispatched<0&&transferStored(server,data,guild,op)>0
                &&services.life().recordProfessionalWork(profile.hunterId,cycle))data.setDirty();
    }

    /** The native operation already owns these crystals. Debit exactly the measured native insertion.
     * No call to a player-only management method, no fake player and no extra extraction tick. */
    public static boolean validStoredOperation(MinecraftServer server,HunterSocietySavedData data,GuildData guild,GateMiningOperation op){
        // A detached save can still own its old operation after the live stock has been spent.
        if(server==null||!server.isSameThread()||data==null||op==null||op.gateId==null||guild==null||guild.id==null
                ||data!=HunterSocietySavedData.get(server.overworld())
                ||GuildSavedData.get(server.overworld()).getGuild(guild.id)!=guild
                ||!autonomousGuild(server,data,guild)||!guild.id.equals(op.guildId)
                ||data.getGateMiningOperation(op.gateId)!=op)return false;
        Entity gate=server.overworld().getEntity(op.gateId);
        return gate!=null&&!gate.isRemoved()&&secure(server,gate)&&GateOperationsManager.isOwnedBy(gate,guild);
    }

    public static int transferStored(MinecraftServer server,HunterSocietySavedData data,GuildData guild,GateMiningOperation op){
        if(!validStoredOperation(server,data,guild,op))return 0;
        var crystal=GuildStorageManager.crystalForRank(op.gateRank);
        if(crystal==null||crystal==Items.AIR)return 0;
        var stack=new ItemStack(crystal);
        if(GuildStorageManager.crystalRank(stack)!=op.gateRank)return 0;
        int offered=MiningWorkPolicy.offer(op.stored,stack.getMaxStackSize());
        if(offered==0)return 0;
        int before=GuildStorageManager.countCrystals(server,guild,op.gateRank);
        if(before<0||before>Integer.MAX_VALUE-offered)return 0;
        stack.setCount(offered);
        // Native insertion determines actual capacity. Observe storage rather
        // than assuming the meaning of the optional method's return value.
        GuildStorageManager.insert(server,guild,stack);
        int after=GuildStorageManager.countCrystals(server,guild,op.gateRank);
        int delivered=MiningWorkPolicy.delivered(offered,before,after);
        if(delivered>0){op.stored-=delivered;data.setDirty();GuildSavedData.get(server.overworld()).markDirty();}
        return delivered;
    }
}
