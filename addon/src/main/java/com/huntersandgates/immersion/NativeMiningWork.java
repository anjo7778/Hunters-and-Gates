package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.citylife.CityFreightService;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeLocalLogisticsReceipt;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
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
        if(server==null||!server.isSameThread()||body==null||country<0)return false;
        var data=SocietyServices.nativeData(server);
        if(!autonomousGuild(server,data,guild))return false;
        var services=ProfessionDutyService.existingServices(data);
        if(services==null)return false;
        var profile=HunterPresenceManager.profileFor(data,body);
        if(profile==null||profile.canonical||profile.hunterId==null||!guild.id.equals(profile.slrGuildId)
                ||guild.getHunter(profile.hunterId)==null
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.PORTER
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle())
                ||ProfessionDutyService.availableBody(server,data,profile,country)!=body
                ||services.civic().registration(profile.hunterId).country()!=country
                ||body.getLastDamageSource()!=null||body.isOnFire()||body.isPassenger()
                ||CommerceService.securityReserved(profile.hunterId))return false;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        return journey==null||journey.terminal();
    }

    /** Called after the single server-thread freight transaction has committed. */
    public static void recordPorterDispatch(MinecraftServer server,HunterEntity body){
        var data=SocietyServices.nativeData(server);var services=ProfessionDutyService.existingServices(data);
        var profile=HunterPresenceManager.profileFor(data,body);
        if(services!=null&&profile!=null&&services.life().recordProfessionalWork(profile.hunterId,data.getSimulationCycle()))
            data.setDirty();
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
        if(dispatched<0){
            var learning=LocalWork.begin(server,data,services,profile,body,guild,op,country,cycle);
            if(transferStored(server,data,guild,op,learning)>0
                    &&services.life().recordProfessionalWork(profile.hunterId,cycle)){
                data.setDirty();
                if(learning!=null)learning.completed();
            }
        }
    }

    /** The native operation already owns these crystals. Debit exactly the measured native insertion.
     * No call to a player-only management method, no fake player and no extra extraction tick. */
    public static boolean validStoredOperation(MinecraftServer server,HunterSocietySavedData data,GuildData guild,GateMiningOperation op){
        if(server==null||!server.isSameThread()||data==null||op==null||op.gateId==null
                ||!autonomousGuild(server,data,guild)||!guild.id.equals(op.guildId)
                ||data.getGateMiningOperation(op.gateId)!=op)return false;
        Entity gate=server.overworld().getEntity(op.gateId);
        return gate!=null&&!gate.isRemoved()&&secure(server,gate)&&GateOperationsManager.isOwnedBy(gate,guild);
    }

    public static int transferStored(MinecraftServer server,HunterSocietySavedData data,GuildData guild,GateMiningOperation op){
        // Public/manual callers have no authenticated professional-work completion.
        return transferStored(server,data,guild,op,null);
    }

    private static int transferStored(MinecraftServer server,HunterSocietySavedData data,GuildData guild,
                                      GateMiningOperation op,LocalWork learning){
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
        if(delivered>0){
            op.stored-=delivered;data.setDirty();GuildSavedData.get(server.overworld()).markDirty();
            if(learning!=null)learning.transferred(offered,delivered,before,after,
                    BuiltInRegistries.ITEM.getKey(crystal).toString());
        }
        return delivered;
    }

    /** Ephemeral evidence around one synchronous original local transfer and work commit. */
    private static final class LocalWork {
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final SocietyServicesState services;
        final LifeState life;
        final LifeState.Person person;
        final SocietyHunterProfile profile;
        final NativeGrowthState growth;
        final HunterEntity body;
        final GuildSavedData guilds;
        final GuildData guild;
        final GuildHunter member;
        final SocietyGuildProfile account;
        final GateMiningOperation operation;
        final Entity gate;
        final EvolutionPolicyServer.LogisticsView policy;
        final int country,storedBefore,workDaysBefore,reserve,sessionCrystals,rank;
        final long cycle,previousWorkCycle,tick,claimTick,sessionCycle,lastMineTick,treasury;
        final CompoundTag beforeOperation;
        CompoundTag expectedOperation;
        NativeLocalLogisticsReceipt receipt;
        boolean completed,invalidated;

        private LocalWork(MinecraftServer server,HunterSocietySavedData data,SocietyServicesState services,
                          SocietyHunterProfile profile,HunterEntity body,GuildData guild,GateMiningOperation operation,
                          int country,long cycle,EvolutionPolicyServer.LogisticsView policy,NativeGrowthState growth){
            this.server=server;this.data=data;this.services=services;this.life=services.life();
            this.person=life.person(profile.hunterId);this.profile=profile;this.body=body;this.guild=guild;
            this.guilds=GuildSavedData.get(server.overworld());this.member=guild.getHunter(profile.hunterId);
            this.account=data.getProfile(guild.id);this.operation=operation;
            this.gate=server.overworld().getEntity(operation.gateId);this.country=country;this.cycle=cycle;
            this.policy=policy;this.growth=growth;this.tick=server.overworld().getGameTime();
            this.previousWorkCycle=person.lastWorkCycle();this.workDaysBefore=person.workDays();
            this.storedBefore=operation.stored;this.reserve=operation.reserve;this.sessionCrystals=operation.sessionCrystals;
            this.rank=operation.gateRank;this.claimTick=operation.claimedAtTick;
            this.sessionCycle=operation.startCycle;this.lastMineTick=operation.lastMineTick;
            this.treasury=GuildTreasuryManager.balance(guild,data);this.beforeOperation=operation.save().copy();
        }

        static LocalWork begin(MinecraftServer server,HunterSocietySavedData data,SocietyServicesState services,
                               SocietyHunterProfile profile,HunterEntity body,GuildData guild,GateMiningOperation operation,
                               int country,long cycle){
            var policy=EvolutionPolicyServer.logistics(server);
            if(!policy.healthy()||!policy.adopted()||profile==null||operation==null)return null;
            var carrier=(NativeGrowthCarrier)(Object)profile;
            var growth=carrier.hg$getGrowth();
            if(carrier.hg$getQuarantinedGrowth()!=null||growth==null||growth.evolution()==null
                    ||!profile.hunterId.equals(growth.hunterId())||services.life().person(profile.hunterId)==null)return null;
            var work=new LocalWork(server,data,services,profile,body,guild,operation,country,cycle,policy,growth);
            if(!work.current(false)||work.account==null||work.gate==null||work.claimTick<0
                    ||work.lastMineTick<work.claimTick||work.tick<work.lastMineTick
                    ||work.sessionCycle< -1||work.sessionCycle>cycle||work.treasury<0
                    ||work.reserve<0||work.sessionCrystals<0||work.rank<1||work.rank>6)return null;
            return work;
        }

        /** Every failed observation is terminal; restoring an owner cannot revive this capability. */
        boolean current(boolean committed){
            if(invalidated)return false;
            boolean valid=server.isSameThread()&&server.overworld()!=null
                    &&data==SocietyServices.nativeData(server)&&ProfessionDutyService.existingServices(data)==services
                    &&services.life()==life&&life.person(profile.hunterId)==person
                    &&data.getSimulationCycle()==cycle&&server.overworld().getGameTime()==tick
                    &&data.getHunterProfile(profile.hunterId)==profile&&!profile.canonical
                    &&((NativeGrowthCarrier)(Object)profile).hg$getGrowth()==growth
                    &&((NativeGrowthCarrier)(Object)profile).hg$getQuarantinedGrowth()==null
                    &&GuildSavedData.get(server.overworld())==guilds&&guilds.getGuild(guild.id)==guild
                    &&guild.getHunter(profile.hunterId)==member&&member!=null
                    &&data.getProfile(guild.id)==account&&account!=null
                    &&guild.id.equals(profile.slrGuildId)&&autonomousGuild(server,data,guild)
                    &&ProfessionDutyService.publicDuty(services,profile.hunterId)==ProfessionDutyService.Duty.PORTER
                    &&services.civic().registration(profile.hunterId).country()==country
                    &&ProfessionDutyService.availableBody(server,data,profile,country)==body
                    &&body.getLastDamageSource()==null&&!body.isOnFire()&&!body.isPassenger()
                    &&!CommerceService.securityReserved(profile.hunterId)
                    &&data.getGateMiningOperation(operation.gateId)==operation
                    &&server.overworld().getEntity(operation.gateId)==gate&&gate!=null
                    &&validStoredOperation(server,data,guild,operation)
                    &&GuildTreasuryManager.balance(guild,data)==treasury
                    &&(committed?person.lastWorkCycle()==cycle
                        &&person.workDays()==Math.min((long)Integer.MAX_VALUE,(long)workDaysBefore+1)
                        :person.lastWorkCycle()==previousWorkCycle&&life.canRecordProfessionalWork(profile.hunterId,cycle))
                    &&(expectedOperation==null?beforeOperation:expectedOperation).equals(operation.save());
            var journey=services.cityLife().hunterJourney(profile.hunterId);
            valid=valid&&(journey==null||journey.terminal());
            if(valid){
                var countries=CountryServer.data(server);
                // Storage insertion can invoke native container callbacks. Re-observe
                // the exact original gate's range, sight and native rank at every
                // consumption boundary; another nearby gate cannot replace it.
                var measured=countries.healthy()?GateScannerService.forInspector(body,countries.state(),country,
                        candidate -> candidate.gate()==gate&&candidate.threat()==rank):null;
                valid=measured!=null;
            }
            if(!valid)invalidated=true;
            return valid;
        }

        void transferred(int offered,int delivered,int storageBefore,int storageAfter,String item){
            if(invalidated||receipt!=null)return;
            expectedOperation=beforeOperation.copy();expectedOperation.putInt("stored",storedBefore-delivered);
            if(!current(false))return;
            try{
                receipt=new NativeLocalLogisticsReceipt(profile.hunterId,body.getUUID(),guild.id,operation.gateId,
                        claimTick,sessionCycle,lastMineTick,tick,cycle,previousWorkCycle,policy.revision(),rank,item,
                        offered,delivered,storedBefore,operation.stored,storageBefore,storageAfter,reserve,sessionCrystals,treasury);
            }catch(IllegalArgumentException invalid){invalidated=true;}
        }

        void completed(){
            if(completed)return;
            completed=true;
            if(receipt!=null&&current(true))NativeSocietyGrowthBridge.localLogisticsCompleted(new LocalCompletion(this));
        }
    }

    /** Only the measured, completed original local work transaction can construct this one-use capability. */
    public static final class LocalCompletion {
        private final LocalWork work;
        private boolean consumed,mayLearn;
        private LocalCompletion(LocalWork work){this.work=work;}
        public MinecraftServer server(){return work.server;}
        public HunterSocietySavedData owner(){return work.data;}
        public SocietyHunterProfile hunter(){return work.profile;}
        public NativeGrowthState baseline(){return work.growth;}
        public boolean mayLearn(){return consumed&&mayLearn;}
        public NativeLocalLogisticsReceipt consume(){
            if(consumed)return null;
            consumed=true;
            if(!work.completed||work.receipt==null||!work.current(true))return null;
            var current=EvolutionPolicyServer.logistics(work.server);
            mayLearn=work.policy.enabled()&&current.healthy()&&current.adopted()&&current.enabled()
                    &&current.revision()==work.policy.revision();
            return work.receipt;
        }
    }
}
