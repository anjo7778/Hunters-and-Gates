package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.immersion.NativeMiningWork;
import com.huntersandgates.immersion.NativeNpcMiningAdmission;
import com.huntersandgates.immersion.NativeNpcMiningCarrier;
import com.huntersandgates.immersion.NativeNpcMiningSession;
import com.huntersandgates.immersion.NativeNpcMiningStorage;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.compat.NativeNpcMiningBytecode;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.guild.GuildTeam;
import net.solocraft.init.SololevelingModEntities;

/** Native identities and paid work; dedicated continuation never calls fixture setup or clears bindings. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyNpcMiningGameTests {
    private static final String BATCH = "huntersgates_npc_mining";
    private static final List<String> STAGES = List.of("capture", "resume", "cold-roster", "cold-missing");
    private static final String BODY_SHA = "c22d021446b22d8c56cf8a59d28f22a480f7709c403bef2d636ae17de49f1c56";
    private static final String BILLING_BODY_SHA = "8cae81c2d95e208249427d08fd60866765c9f4d8895cdc407d1d413f006fd496";
    private static Scenario active;
    private static UUID omittedGate;

    @BeforeBatch(batch = BATCH) public static void prepareRegion(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch = BATCH) public static void releaseRegion(ServerLevel level) {
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void originalBillingDefaultsStayNativeOutsideAdmittedNpcClaims(GameTestHelper helper) {
        prepared(helper,()->{
            try(var fixture=new Fixture(helper)){
                var f=fixture.original;
                var legacy=fixture.claim(false);Entity legacyGate=f.server.overworld().getEntity(legacy.gateId);
                check(legacy.billingPlayerId==null&&read(legacy).absent(),"The default-off paid claim starts with its actual native empty biller");
                check(GateOperationsManager.isOwnedBy(legacyGate,fixture.guild)&&fixture.guild.ownerUUID.equals(legacy.billingPlayerId)
                        &&read(legacy).absent()&&!legacy.active,"An unmarked NPC claim retains the original ownership getter's owner-default assignment");

                var unknown=fixture.claim(false);Entity unknownGate=f.server.overworld().getEntity(unknown.gateId);
                var future=new CompoundTag();future.putInt("schema",99);future.putString("opaque","future permission negative control");
                ((NativeNpcMiningCarrier)(Object)unknown).hg$setNpcMining(NativeNpcMiningStorage.read(future));
                check(GateOperationsManager.isOwnedBy(unknownGate,fixture.guild)&&fixture.guild.ownerUUID.equals(unknown.billingPlayerId)
                        &&read(unknown).quarantined()&&future.equals(read(unknown).raw())&&!unknown.active,
                        "Unknown permission retains its exact raw bytes and cannot borrow the NPC billing exception");

                var owner=f.player(true);var humanGuild=f.guild(owner);Entity humanGate=f.gate();f.claim(owner,humanGuild,humanGate);
                var human=f.operation(humanGate);var humanBefore=human.save().copy();
                check(!NativeMiningWork.autonomousGuild(f.server,f.data,humanGuild)&&humanGuild.ownerUUID.equals(owner.player.getUUID())
                        &&human.billingPlayerId.equals(owner.player.getUUID()),"The original player-owned claim uses the real native player identity");
                check(GateOperationsManager.isOwnedBy(humanGate,humanGuild)&&human.save().equals(humanBefore)&&read(human).absent(),
                        "An existing genuine player biller remains unchanged by the original ownership getter");

                fixture.services.autonomousMining(true);f.data.setDirty();
                var admitted=fixture.claim(true);Entity gate=f.server.overworld().getEntity(admitted.gateId);
                long paid=fixture.balance();var progress=fixture.progress();var original=admitted.save().copy();
                check(NativeNpcMiningAdmission.preserveNpcBilling(gate,f.data,admitted,fixture.guild),
                        "The exact current NPC claim is recognized without conferring work permission");
                check(GateOperationsManager.isOwnedBy(gate,fixture.guild),"The original owner query still returns the native ownership result");
                GateOperationsManager.maintainOwnedGate(gate,f.server.overworld().getGameTime());
                check(admitted.billingPlayerId==null&&admitted.save().equals(original)&&fixture.balance()==paid
                        &&fixture.progress().equals(progress),"Real native lookup and maintenance retain the unbilled admitted claim without premature payment or work");
                check(!NativeNpcMiningAdmission.preserveNpcBilling(gate,f.data,admitted,humanGuild),
                        "A different current native guild cannot borrow the admitted operation's exception");

                // Malformed permission is a disclosed negative input on a separate
                // actual paid claim, never a receipt used to qualify positive work.
                var foreign=fixture.claim(false);Entity foreignGate=f.server.overworld().getEntity(foreign.gateId);
                check(read(foreign).absent()&&!foreign.active,"The already-busy original team cannot be admitted to another claim");
                ((NativeNpcMiningCarrier)(Object)foreign).hg$setNpcMining(NativeNpcMiningStorage.issued(read(admitted).session()));
                var foreignMarker=NativeNpcMiningStorage.write(read(foreign).session());
                check(GateOperationsManager.isOwnedBy(foreignGate,fixture.guild)&&fixture.guild.ownerUUID.equals(foreign.billingPlayerId)
                        &&foreignMarker.equals(NativeNpcMiningStorage.write(read(foreign).session())),
                        "An exact marker for another original gate cannot suppress this native default or be silently rewritten");

                fixture.services.autonomousMining(false);NativeNpcMiningAdmission.policyChanged(f.server);
                var terminal=admitted.save().copy();paid=fixture.balance();progress=fixture.progress();
                check(!admitted.active&&read(admitted).session().end()==NativeNpcMiningSession.End.POLICY_CHANGED,
                        "Original policy invalidation has actually closed the admitted session");
                check(GateOperationsManager.isOwnedBy(gate,fixture.guild)&&admitted.billingPlayerId==null&&admitted.save().equals(terminal),
                        "The same understood terminal claim preserves its empty biller without becoming another session");
                rejected(f.server,admitted);
                check(fixture.balance()==paid&&fixture.progress().equals(progress),"Terminal ownership queries cannot pay, credit or replay work");
                check(NativeNpcMiningBytecode.installedBilling()!=null
                        &&NativeNpcMiningBytecode.installedBilling().beforeSha256().equals(BILLING_BODY_SHA)
                        &&NativeNpcMiningBytecode.installedBilling().guardedDefaults()==1,
                        "Actual native class loading installs only the reviewed existing-operation billing guard");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void ownerPolicyAdmitsOnlyFreshPaidOriginalClaims(GameTestHelper helper) {
        prepared(helper, () -> {
            try (var fixture = new Fixture(helper); var owner = TestHunters.unawakened(helper);
                 var visitor = TestHunters.unawakened(helper)) {
                var f=fixture.original; var oldOwner=f.server.getSingleplayerProfile();
                f.server.setSingleplayerProfile(owner.player.getGameProfile());
                try {
                    long balance=fixture.balance(); var legacy=fixture.claim(false);
                    check(fixture.balance()==balance-GateOperationsManager.claimCost(legacy.gateRank)
                            && !legacy.active && read(legacy).absent(), "Default-off real paid NPC claim stays original and unadopted");
                    var shown=SocietyPortal.handle(owner.player,new SocietyNetwork.Request(1,0,SocietyView.Page.SETTINGS,0,"browse","simulation","NPC mining"));
                    var row=shown.rows().stream().filter(value->value.id().startsWith("npc-mining:")).findFirst().orElseThrow();
                    check(row.actions().stream().anyMatch(action->action.verb().equals("npc_mining_toggle")), "The actual owner sees the separate bounded policy action");
                    check(SocietyPortal.handle(visitor.player,request(shown.revision(),row.id())).status().equals("denied")
                            && !fixture.services.autonomousMining(), "An unrelated player cannot adopt native NPC mining");
                    var applied=SocietyPortal.handle(owner.player,request(shown.revision(),row.id()));
                    check(applied.status().equals("applied") && fixture.services.autonomousMining(), "The actual owner explicitly adopts the policy");
                    check(SocietyPortal.handle(owner.player,request(shown.revision(),row.id())).status().equals("conflict"), "An old phone request cannot replay adoption");
                    GateOperationsManager.restorePersistentMiningAssignments(f.server);
                    check(!legacy.active && read(legacy).absent(), "Adoption does not manufacture a session from the previous paid claim");
                    var admitted=fixture.claim(true); CompoundTag progress=fixture.progress(); long paid=fixture.balance();
                    var pause=SocietyPortal.handle(owner.player,request(applied.revision(),"npc-mining:"+fixture.services.policyRevision()));
                    check(pause.status().equals("applied") && !fixture.services.autonomousMining() && !admitted.active
                            && read(admitted).session().end()==NativeNpcMiningSession.End.POLICY_CHANGED,
                            "Pausing settles only the genuinely admitted native session and persists its terminal marker");
                    check(fixture.balance()==paid && fixture.progress().equals(progress) && admitted.stored==0,
                            "Policy pause grants no money, mined resources or XP");
                    fixture.services.autonomousMining(true); f.data.setDirty();
                    rejected(f.server,admitted);
                    check(!admitted.active && read(legacy).absent(), "Re-enable cannot revive a consumed admission or backfill the legacy claim");
                } finally { f.server.setSingleplayerProfile(oldOwner); }
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void observedOwnerReplacementCannotReviveNativePaymentScope(GameTestHelper helper) {
        prepared(helper, () -> {
            try (var fixture=new Fixture(helper)) {
                var f=fixture.original; fixture.services.autonomousMining(true); f.data.setDirty();
                var op=fixture.claim(true); var original=fixture.profile; long balance=fixture.balance();
                CompoundTag progress=fixture.progress();
                var replacement=SocietyGuildProfile.load(original.save());
                var foreign=replacement.save().copy(); var scope=NativeNpcMiningAdmission.enter(f.server,op);
                check(scope!=null && scope.permitted(), "A genuinely admitted original session opens its exact current native scope");
                try {
                    f.data.putProfile(replacement);
                    check(!NativeNpcMiningAdmission.permitsNotifier(null,f.server,op), "The actual public notifier seam observes the replaced original owner");
                    check(replacement.save().equals(foreign), "Invalidation cannot settle or credit the replacement Society guild profile");
                    f.data.putProfile(original);
                    CompoundTag terminal=op.save().copy();
                    check(!NativeNpcMiningAdmission.permitsNotifier(null,f.server,op), "Restoring A after observed B cannot revive the same scope");
                    NativeNpcMiningAdmission.exit(scope); scope=null;
                    check(op.save().equals(terminal), "Scope exit cannot settle a retired session a second time");
                } finally {
                    f.data.putProfile(original); if(scope!=null)NativeNpcMiningAdmission.exit(scope);
                }
                check(fixture.balance()==balance && fixture.progress().equals(progress) && op.stored==0,
                        "The same-process lifetime control creates no native payment, extraction or XP");
                rejected(f.server,op);
            }
            helper.succeed();
        });
    }

    private static SocietyNetwork.Request request(long revision,String row) {
        return new SocietyNetwork.Request(2,revision,SocietyView.Page.SETTINGS,0,"npc_mining_toggle",row,"");
    }
    private static void rejected(MinecraftServer server,GateMiningOperation op) {
        var scope=NativeNpcMiningAdmission.enter(server,op);
        try { check(scope!=null && !scope.permitted(), "The recognized rejected native admission cannot enter another advance scope"); }
        finally { NativeNpcMiningAdmission.exit(scope); }
    }
    @FunctionalInterface private interface Checked { void run() throws Exception; }
    private static void checked(Checked action) { try {action.run();} catch(Exception failure){throw new IllegalStateException(failure);} }
    private static void prepared(GameTestHelper helper,Checked action) {
        await(helper,9_000,()->ownersReady(helper.getLevel().getServer())&&regionReady(helper.getLevel()),action);
    }
    private static void await(GameTestHelper helper,int remaining,BooleanSupplier ready,Checked action) {
        if(ready.getAsBoolean()){checked(action);return;}
        check(remaining>0,"Original owners and actual native fixture chunks must become ready within the bounded wait");
        helper.runAfterDelay(1,()->await(helper,remaining-1,ready,action));
    }
    private static boolean ownersReady(MinecraftServer server) {
        var data=HunterSocietySavedData.get(server.overworld());
        return NpcGuildBootstrap.isComplete(server)&&data.isWorldAgeInitialized()&&data.getInitialWorldDay()==-1;
    }
    private static BlockPos capital() {
        var country=new com.huntersandgates.country.CountryState(56,new com.huntersandgates.country.CountryConfig(1,65_536,0));
        var city=country.country(0).cities().getFirst();return new ChunkPos(new BlockPos(city.x(),80,city.z())).getMiddleBlockPosition(80);
    }
    private static boolean regionReady(ServerLevel level) {
        ChunkPos center=new ChunkPos(capital());
        for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++)
            if(!level.areEntitiesLoaded(ChunkPos.asLong(x,z))||!level.isPositionEntityTicking(new ChunkPos(x,z).getMiddleBlockPosition(80)))return false;
        return true;
    }

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyGateRightsGameTests.Fixture original;
        final SocietyServicesState services;
        final GuildData guild;
        final SocietyGuildProfile profile;
        final GuildTeam team;
        final List<SocietyHunterProfile> people=new ArrayList<>();
        HunterEntity porterBody; SocietyHunterProfile porter; BlockPos chest;

        Fixture(GameTestHelper helper) throws Exception {
            original=new NativeSocietyGateRightsGameTests.Fixture(helper);var f=original;
            services=f.carrier.hg$getServices();
            guild=f.guilds.createGuild("Paid NPC mining "+UUID.randomUUID().toString().substring(0,8),UUID.randomUUID(),"Original NPC fixture master");
            check(guild!=null&&guild.hunters.isEmpty()&&!guild.teams.isEmpty(),"The original native factory supplies an empty guild and its own existing teams");
            f.createdGuilds.add(guild);guild.level=10;
            profile=new SocietyGuildProfile(guild.id,"hg_paid_mining_fixture_"+guild.id,GuildStrategy.ECONOMIC,1_000_000,90);
            profile.targetRosterSize=4;f.data.putProfile(profile);f.countries.registerGuild(guild.id,0);team=guild.teams.getFirst();
            check(team.memberIds.isEmpty(),"The chosen original team has no borrowed pre-existing crew");
            for(int i=0;i<4;i++){var member=person("Native miner "+i,LifeState.Career.GATE_MINER);team.memberIds.add(member.hunterId);}
            check(NativeMiningWork.autonomousGuild(f.server,f.data,guild)&&f.server.getPlayerList().getPlayer(guild.ownerUUID)==null,
                    "The original guild owner is an NPC identity, never a real or fake billing player");
            f.guilds.markDirty();f.data.setDirty();
        }
        SocietyHunterProfile person(String name,LifeState.Career career) {
            var f=original;var p=new SocietyHunterProfile(UUID.randomUUID(),null,name,"E","Fighter");
            p.createdCycle=f.cycle();p.level=1;p.potential=50;p.awakeningPower=100;p.powerCeiling=200;
            HunterReputationManager.ensureNpcDossier(p);p.ambition=1;p.discipline=10;p.joinGuild(guild.id,f.cycle());
            HunterProgressionRules.recalculatePower(p);f.data.putHunterProfile(p);NativeSocietyGrowthBridge.enroll(p);
            var entry=new GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass);entry.status="idle";guild.hunters.add(entry);
            services.life().enroll(p.hunterId,career,LifeState.Specialty.GENERAL,"Native work fixture",false,25,false,f.cycle(),0,0);
            f.countries.enroll(p.hunterId,false,"",f.fixtureOrigin.getX(),f.fixtureOrigin.getZ(),true,null,f.cycle());
            f.countries.observe(p.hunterId,guild.id,true,true,p.ambition,0);
            services.civic().observe(p.hunterId,false,p.name,0,p.rank,CivicState.LicenseStatus.ACTIVE,f.cycle());
            people.add(p);return p;
        }
        GateMiningOperation claim(boolean admitted) {
            var f=original;Entity gate=f.gate();long before=balance();
            diagnose("before-original-claim",gate,null);
            check(GateOperationsManager.claimForNpc(f.server,guild,profile,gate),"The original paid NPC claim succeeds");
            var op=f.operation(gate);
            diagnose("after-original-claim",gate,op);
            check(before-balance()==GateOperationsManager.claimCost(op.gateRank)&&op.stored==0&&op.sessionCrystals==0,
                    "The genuine original claim has its exact debit and no produced or seeded cargo");
            if(admitted)check(op.active&&op.billingPlayerId==null&&op.teamId.equals(team.id)&&op.crewIds.equals(team.memberIds)
                            &&read(op).session()!=null&&read(op).session().active(),"Only the successful new paid claim owns this original team admission");
            return op;
        }
        void diagnose(String phase,Entity gate,GateMiningOperation op){
            checked(()->{
                var f=original;var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",f.server.overworld().getGameTime());row.put("cycle",f.data.getSimulationCycle());
                row.put("guild",guild.id.toString());row.put("gate",gate.getUUID().toString());row.put("balance",balance());
                row.put("enabled",services.autonomousMining());row.put("policy_revision",services.policyRevision());row.put("mining_revision",services.miningPolicyRevision());
                row.put("ready",inspection("ready",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class},f.server,f.data));
                row.put("current_guild",f.guilds.getGuild(guild.id)==guild);row.put("current_profile",f.data.getProfile(guild.id)==profile);
                row.put("current_services",f.carrier.hg$getServices()==services);row.put("autonomous",NativeMiningWork.autonomousGuild(f.server,f.data,guild));
                row.put("operation_count",f.data.allGateMiningOperations().size());
                row.put("capacity",inspection("capacity",new Class<?>[]{MinecraftServer.class,UUID.class},f.server,gate.getUUID()));
                row.put("gate_available",inspection("gateAvailable",new Class<?>[]{MinecraftServer.class,Entity.class,SocietyServicesState.class},f.server,gate,services));
                int rank=com.nexshey.huntersociety.compat.DungeonExpansionCompatibility.gateRank(gate);row.put("rank",rank);
                row.put("supported",inspection("supported",new Class<?>[]{int.class},rank));row.put("minimum_crew",GateOperationsManager.miningTeamMinimumForRank(rank));
                row.put("operation",op==null?"absent":op.save().toString());row.put("gate_native_fields",gate.getPersistentData().toString());
                row.put("owner_notice",NativeNpcMiningAdmission.status(f.server));
                if(op!=null)row.put("current_gate",inspection("currentGate",new Class<?>[]{MinecraftServer.class,GateMiningOperation.class,GuildData.class,SocietyServicesState.class},f.server,op,guild,services));
                var previous=NativeMiningWork.enter(f.server,guild);
                try{
                    row.put("selection_exists",inspection("select",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,SocietyServicesState.class,GuildData.class,int.class},
                            f.server,f.data,services,guild,rank)!=null);
                    var people=new ArrayList<Map<String,Object>>();
                    for(UUID id:List.copyOf(team.memberIds)){
                        var p=f.data.getHunterProfile(id);var entry=guild.getHunter(id);var person=services.life().person(id);var registration=services.civic().registration(id);
                        var detail=new LinkedHashMap<String,Object>();detail.put("id",id.toString());detail.put("entry",entry==null?"absent":entry.status);
                        detail.put("native_status",p==null?"absent":String.valueOf(p.status));detail.put("native_operation",p==null?"absent":String.valueOf(p.operationalState));
                        detail.put("native_available_in_mining_scope",p!=null&&p.isAvailable());detail.put("mining_candidate",NativeMiningWork.miningCandidate(p));
                        detail.put("entry_busy",entry!=null&&com.huntersandgates.society.mixin.NativeNpcMiningInvokers.hg$isBusy(entry));
                        detail.put("worker",inspection("worker",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,SocietyServicesState.class,GuildData.class,SocietyHunterProfile.class},
                                f.server,f.data,services,guild,p));
                        detail.put("life_active",person!=null&&person.active());detail.put("life_dead",person!=null&&person.dead());detail.put("career",person==null?"absent":person.career().name());
                        detail.put("public_duty",com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,id).name());
                        detail.put("registration",registration==null?"absent":registration.status().name());detail.put("concealed",registration!=null&&registration.concealed());
                        people.add(detail);
                    }
                    row.put("crew",people);row.put("team",team.id.toString());row.put("team_count",guild.teams.size());row.put("deployment",guild.getDeploymentForTeam(team.id)!=null);
                }finally{NativeMiningWork.exit(previous);}
                String text=new GsonBuilder().create().toJson(row);check(text.length()<32_768,"Mining prerequisite diagnostics remain bounded");
                System.out.println("HG_NATIVE_NPC_MINING_ADMISSION "+text);
            });
        }
        void physicalPorterAndFullStorage(Entity gate) {
            var f=original;porter=person("Native local porter",LifeState.Career.PORTER);
            profile.targetRosterSize=5;
            // Capture-only physical workspace: an ordinary floor and walls keep
            // a later naturally rematerialized worker within the local scanner.
            // No terrain, position or AI is rewritten by the resume process.
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)for(int y=-1;y<=3;y++){
                boolean solid=y==-1||Math.abs(x)==5||Math.abs(z)==5;
                f.server.overworld().setBlockAndUpdate(f.fixtureOrigin.offset(x,y,z),
                        solid?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
            }
            porterBody=(HunterEntity)SololevelingModEntities.HUNTER.get().create(f.server.overworld());
            check(porterBody!=null,"The actual native porter body factory exists");
            porterBody.setPos(gate.getX()-1.5,gate.getY(),gate.getZ()+1);porterBody.setNoAi(true);porterBody.setNoGravity(true);porterBody.setPersistenceRequired();
            porter.presenceEntityId=porterBody.getUUID();porter.presenceAnchored=true;porter.presenceAmbient=false;
            porter.presenceX=porterBody.getX();porter.presenceY=porterBody.getY();porter.presenceZ=porterBody.getZ();
            porter.presenceLastSeenTick=f.server.overworld().getGameTime();porter.presenceExpiresTick=0;
            HunterPresenceManager.syncIdentity(porter,porterBody,f.server.overworld().getGameTime());
            check(f.server.overworld().addFreshEntity(porterBody),"The original physical porter joins the same loaded claimed gate area");
            check(!guild.storageItems.isEmpty()&&guild.storageItems.size()<=256,"Original bounded internal guild storage exists");
            for(int i=0;i<guild.storageItems.size();i++)GuildStorageManager.insert(f.server,guild,new ItemStack(Items.STONE,64));
            check(guild.storageItems.stream().allMatch(stack->stack.is(Items.STONE)&&stack.getCount()==64),
                    "Disclosed ordinary stone inputs occupy every native storage slot before mining, without any seeded operation cargo");
            chest=f.fixtureOrigin.offset(-3,0,1);f.server.overworld().setBlockAndUpdate(chest,Blocks.CHEST.defaultBlockState());
            check(f.server.overworld().getBlockEntity(chest) instanceof ChestBlockEntity,"An actual saved chest will hold the original capacity-prerequisite stone");
            f.guilds.markDirty();f.data.setDirty();
        }
        long balance(){return GuildTreasuryManager.balance(guild,original.data);}
        CompoundTag progress(){return NativeSocietyNpcMiningGameTests.progress(original.data,people.stream().map(p->p.hunterId).toList());}
        @Override public void close() throws Exception {
            if(porterBody!=null)porterBody.discard();
            for(var p:people)original.data.allHunterProfiles().removeIf(row->row.hunterId.equals(p.hunterId));
            original.close();
        }
    }

    private static NativeNpcMiningStorage.Read read(GateMiningOperation op){return ((NativeNpcMiningCarrier)(Object)op).hg$getNpcMining();}
    private static CompoundTag progress(HunterSocietySavedData data,List<UUID> ids) {
        var root=new CompoundTag();
        for(UUID id:ids){
            var p=data.getHunterProfile(id);check(p!=null,"Every original progress owner remains present");
            var tag=new CompoundTag();tag.putInt("level",p.level);tag.putLong("xp",p.xp);tag.putString("rank",p.rank);
            tag.putLong("training",p.trainingSessions);tag.putLong("raids",p.raids);tag.putLong("wins",p.wins);
            var growth=((NativeGrowthCarrier)(Object)p).hg$getGrowth();check(growth!=null,"The same original adopted growth owner is present");
            tag.putLong("growth_training",growth.growth().trainingProgress());
            if(growth.evolution()!=null)tag.put("evolution",NativeGrowthCodec.write(growth).getCompound("evolution"));
            root.put(id.toString(),tag);
        }
        return root;
    }

    public static void start(MinecraftServer server) throws Exception {
        check(server.isDedicatedServer()&&!(server instanceof GameTestServer),"Only the ordinary dedicated native loader can qualify a process restart");
        check(active==null,"Exactly one mining restart scenario may run per process");
        active=new Scenario(server);
        // This changes wall-clock speed only: every original server, entity,
        // operation and Life cursor tick still runs. No clock is assigned.
        server.tickRateManager().setTickRate(100F);
        var test=new TestFunction("npc_mining_restart","huntersgates:npc_mining_"+active.stage,
                "huntersgates:empty",20_000,0,true,helper->active.run(helper));
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),
                server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo value){}
            @Override public void testPassed(GameTestInfo value,GameTestRunner owner){
                try{check(active.verified,"The native scenario must finish its assertions before the runner completes");
                    GlobalTestReporter.finish();server.halt(false);}catch(Throwable failure){active.fail(failure);}
            }
            @Override public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("A failed process may not rerun in place"));}
        });
        runner.start();
    }

    /** A disclosed negative prerequisite, limited to the one saved original gate. */
    public static void missingGateControl(EntityJoinLevelEvent event) throws Exception {
        if(event.getLevel().isClientSide()||!Boolean.getBoolean("huntersgates.npcMiningRestart")
                ||!System.getProperty("huntersgates.npcMiningStage","").equals("cold-missing"))return;
        Path dir=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        String run=System.getProperty("huntersgates.npcMiningRun","");UUID.fromString(run);
        check(Files.readString(dir.resolve("npc-mining-run.marker")).trim().equals(run),"The host explicitly scopes the missing-gate negative fixture");
        CompoundTag fixture=readNbt(dir.resolve("fixture.nbt"));
        check(fixture.getString("run").equals(run),"The negative uses the same original capture receipt");
        if(event.getEntity().getUUID().equals(fixture.getUUID("gate"))){
            check(!event.isCanceled(),"Another owner may not pre-cancel the saved gate prerequisite");
            omittedGate=event.getEntity().getUUID();event.setCanceled(true);
        }
    }

    public static void stopped(MinecraftServer server) throws Exception {
        if(active!=null&&active.server==server)active.afterNativeStop();
    }

    private static final class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;
        final String stage,run;final long bootTime;
        final Map<String,Object> report=new LinkedHashMap<>();
        final List<Map<String,Object>> readiness=new ArrayList<>();
        final Map<String,String> snapshots=new LinkedHashMap<>();
        final List<UUID> actors=new ArrayList<>();
        final List<Path> nativeOwnerPaths=new ArrayList<>();
        HunterSocietySavedData data;GuildSavedData guilds;SocietyServicesState services;
        GuildData guild;SocietyGuildProfile guildProfile;GuildTeam team;GateMiningOperation operation;
        CompoundTag fixture,baselineProgress,coldCrew;Fixture preparation;GameTestHelper helper;
        UUID porter,porterBody,rematerializedBody;BlockPos chest;List<UUID> originalTeam;
        SocietyHunterProfile porterIdentity;TestHunters observer;
        long claimTick,paidBalance,operatingCost,claimCost,initialCycle,initialMiningCrystals,initialExpenses;
        long preparedAt=-1,producedAt=-1,deliveredAt=-1,negativeAt=-1,dematerializedAt=-1,presenceObservedAt=-1;
        int initialReserve,produced;long initialWork;boolean initialized,capacityMoved,cycleAdvanced,verified,failed;

        Scenario(MinecraftServer server) throws Exception {
            this.server=server;level=server.overworld();bootTime=level.getGameTime();
            directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.npcMiningStage","");run=System.getProperty("huntersgates.npcMiningRun","");
            check(STAGES.contains(stage),"An exact bounded mining process stage is required");UUID.fromString(run);
            check(Files.readString(directory.resolve("npc-mining-run.marker")).trim().equals(run),"The original host run marker matches this process");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only the host's disposable original world is in scope");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("status","running");
            report.put("pid",ProcessHandle.current().pid());report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("started",Instant.now().toString());report.put("boot_time",bootTime);report.put("native_seed",level.getSeed());
            report.put("world",world.toString());report.put("os",System.getProperty("os.name"));report.put("java",System.getProperty("java.version"));
            report.put("readiness",readiness);report.put("snapshots",snapshots);
            if(stage.equals("capture"))check(!Files.exists(directory.resolve("fixture.nbt")),"Capture cannot adopt an existing fixture");
            else loadOriginal();
        }

        void run(GameTestHelper helper){
            this.helper=helper;
            try{
                if(stage.equals("capture"))prepareRegion(level);
                else requestOriginalRegion();
                helper.onEachTick(()->{try{observe();}catch(Throwable failure){fail(failure);}});
            }catch(Throwable failure){fail(failure);}
        }

        void requestOriginalRegion(){
            check(operation!=null&&data.getGateMiningOperation(operation.gateId)==operation
                            &&operation.gateId.equals(fixture.getUUID("gate")),
                    "Only the exact original saved operation supplies this fixture's chunk coordinates");
            check(!report.containsKey("chunk_loading"),"The fixture requests one bounded original region per cold process");
            unchangedBeforeProduction();
            var loading=new LinkedHashMap<String,Object>();
            loading.put("gate",operation.gateId.toString());
            loading.put("dimension",level.dimension().location().toString());
            loading.put("requested_tick",level.getGameTime());
            loading.put("chunk_x",operation.x>>4);loading.put("chunk_z",operation.z>>4);
            loading.put("api","ServerLevel.setChunkForced/getChunk");
            var chunks=new ArrayList<Map<String,Object>>();loading.put("chunks",chunks);
            report.put("chunk_loading",loading);
            // Native GameTestRunner clears every forced ticket when its batch
            // finishes. The next JVM therefore requests the recorded operation's
            // region as a disclosed loaded-work fixture prerequisite. Production
            // never force-loads it, and normal entity loading/readiness still owns
            // admission. No native owner, entity, time or resource is assigned.
            for(int x=(operation.x>>4)-1;x<=(operation.x>>4)+1;x++){
                for(int z=(operation.z>>4)-1;z<=(operation.z>>4)+1;z++){
                    boolean before=level.getForcedChunks().contains(ChunkPos.asLong(x,z));
                    level.setChunkForced(x,z,true);level.getChunk(x,z);
                    boolean after=level.getForcedChunks().contains(ChunkPos.asLong(x,z));
                    chunks.add(Map.of("x",x,"z",z,"forced_before",before,"forced_after",after));
                    check(after,"The native fixture ticket must actually retain each requested original region chunk");
                }
            }
            unchangedBeforeProduction();observeReadiness();
            report.put("chunk_loading_disclosure","This fixture requests only the saved operation's 3x3 region through original chunk APIs, then waits for actual entity-loaded and ticking state. It proves loaded-operation continuation, not automatic production residency or unloaded extraction. Native batch completion removes these temporary tickets again.");
        }

        void prepare() throws Exception {
            preparation=new Fixture(helper);var original=preparation.original;
            data=original.data;guilds=original.guilds;services=preparation.services;
            guild=preparation.guild;guildProfile=preparation.profile;team=preparation.team;
            // The ordinary owner phone gate is exercised by the separate native
            // policy case. A dedicated server has no single-player owner UI.
            services.autonomousMining(true);data.setDirty();
            operation=preparation.claim(true);Entity gate=level.getEntity(operation.gateId);
            check(gate!=null,"Capture uses the actual original claimed gate body");
            preparation.physicalPorterAndFullStorage(gate);
            porter=preparation.porter.hunterId;porterBody=preparation.porterBody.getUUID();chest=preparation.chest;
            porterIdentity=preparation.porter;
            actors.addAll(preparation.people.stream().map(p->p.hunterId).toList());
            level.getDataStorage().set(CountrySavedData.NAME,original.countryCache.get(server));
            original.countryCache.get(server).setDirty();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            claimTick=operation.claimedAtTick;paidBalance=balance();initialReserve=operation.reserve;
            operatingCost=GateOperationsManager.miningOperatingCost(operation.gateRank,operation.crewIds.size());
            claimCost=GateOperationsManager.claimCost(operation.gateRank);initialCycle=data.getSimulationCycle();
            initialMiningCrystals=guildProfile.miningCrystals;initialExpenses=guildProfile.totalOperatingExpenses;
            initialWork=services.life().person(porter).workDays();
            check(operation.lastMineTick==claimTick&&operation.stored==0&&operation.sessionCrystals==0
                    &&initialReserve==GateOperationsManager.reserveForRank(operation.gateRank),"The native paid admission begins with its original clock, finite reserve and no output");
            check(server.getPlayerList().getPlayers().isEmpty()&&operation.billingPlayerId==null,"There is no real or fake billing player in this dedicated fixture");
            fixture=new CompoundTag();fixture.putInt("schema",1);fixture.putString("run",run);fixture.putLong("seed",level.getSeed());
            fixture.putUUID("guild",guild.id);fixture.putUUID("guild_owner",guild.ownerUUID);fixture.putUUID("gate",operation.gateId);fixture.putUUID("team",team.id);
            fixture.putUUID("session",read(operation).session().id());fixture.putUUID("porter",porter);fixture.putUUID("porter_body",porterBody);fixture.putLong("chest",chest.asLong());
            var anchor=new CompoundTag();anchor.putDouble("x",porterIdentity.presenceX);anchor.putDouble("y",porterIdentity.presenceY);anchor.putDouble("z",porterIdentity.presenceZ);
            fixture.put("porter_anchor",anchor);fixture.put("porter_profile_admitted",porterIdentity.save().copy());
            // Observe the initial body immediately. The original 40-tick
            // reconciliation may discard it before the +2-tick growth baseline.
            var presence=new CompoundTag();presence.putLong("game_time",level.getGameTime());
            presence.put("porter_profile",porterIdentity.save().copy());presence.put("connected_players",new ListTag());
            presence.putBoolean("observer_connection_registered",false);presence.putBoolean("original_porter_body_present",true);
            var initialBody=new CompoundTag();check(preparation.porterBody.save(initialBody),"The initial native porter body can be observed before ordinary presence cleanup");
            presence.put("porter_body_entity",initialBody);fixture.put("porter_initial_presence",presence);
            fixture.putLong("claim_tick",claimTick);fixture.putLong("paid_balance",paidBalance);fixture.putLong("operating_cost",operatingCost);fixture.putLong("claim_cost",claimCost);
            fixture.putLong("initial_cycle",initialCycle);fixture.putInt("initial_reserve",initialReserve);fixture.putInt("gate_rank",operation.gateRank);
            fixture.putLong("initial_mining_crystals",initialMiningCrystals);fixture.putLong("initial_expenses",initialExpenses);fixture.putLong("initial_porter_work",initialWork);
            fixture.putInt("stone_slots",guild.storageItems.size());fixture.put("admission",NativeNpcMiningStorage.write(read(operation).session()));
            fixture.put("actors",uuidList(actors));fixture.put("crew",uuidList(List.copyOf(operation.crewIds)));
            fixture.put("claim_operation",operation.save().copy());fixture.put("claim_guild_profile",guildProfile.save().copy());
            preparedAt=level.getGameTime();initialized=true;
            report.put("setup","Capture alone creates the disclosed native guild, original existing team, finite treasury, licensed careers, original portal, initial porter body, stone work enclosure and stone-filled native storage. No operation cargo or mining counter is assigned. Original headless presence cleanup is allowed to discard that transient body.");
            report.put("scheduler","Every original tick executes at a requested 100 ticks per wall-clock second; native game time and mining timestamps are never assigned.");
        }

        void loadOriginal() throws Exception {
            fixture=readNbt(directory.resolve("fixture.nbt"));
            check(fixture.getInt("schema")==1&&fixture.getString("run").equals(run)&&fixture.getLong("seed")==level.getSeed(),"The same captured native fixture identity and world seed are required");
            data=HunterSocietySavedData.get(level);guilds=GuildSavedData.get(level);
            var carrier=(SocietyServicesCarrier)(Object)data;services=carrier.hg$getServices();
            check(carrier.hg$getQuarantinedServices()==null&&services!=null&&services.autonomousMining(),"Original saved services must load without replacement or quarantine");
            guild=guilds.getGuild(fixture.getUUID("guild"));check(guild!=null&&guild.ownerUUID.equals(fixture.getUUID("guild_owner")),"The same original saved NPC guild owner is required");
            guildProfile=data.getProfile(guild.id);team=guild.getTeam(fixture.getUUID("team"));operation=data.getGateMiningOperation(fixture.getUUID("gate"));
            check(guildProfile!=null&&team!=null&&operation!=null,"All three original saved mining owners must exist before recovery");
            actors.addAll(uuidValues(fixture.getList("actors",Tag.TAG_COMPOUND)));porter=fixture.getUUID("porter");porterBody=fixture.getUUID("porter_body");chest=BlockPos.of(fixture.getLong("chest"));
            porterIdentity=data.getHunterProfile(porter);
            claimTick=fixture.getLong("claim_tick");paidBalance=fixture.getLong("paid_balance");operatingCost=fixture.getLong("operating_cost");claimCost=fixture.getLong("claim_cost");
            initialCycle=fixture.getLong("initial_cycle");initialReserve=fixture.getInt("initial_reserve");initialMiningCrystals=fixture.getLong("initial_mining_crystals");
            initialExpenses=fixture.getLong("initial_expenses");initialWork=fixture.getLong("initial_porter_work");baselineProgress=fixture.getCompound("baseline_progress").copy();
            check(!baselineProgress.isEmpty()&&NativeSocietyNpcMiningGameTests.progress(data,actors).equals(baselineProgress),"The native profile load preserves all earned level, XP and original growth inputs");
            check(operation.save().equals(fixture.getCompound("captured_operation"))&&balance()==paidBalance
                    &&team.memberIds.equals(uuidValues(fixture.getList("crew",Tag.TAG_COMPOUND))),"The exact captured original operation, team and post-claim funds survive a real process exit");
            check(bootTime>=fixture.getLong("captured_time")&&bootTime-claimTick<6_000&&operation.lastMineTick==claimTick,"Native saved time resumes before the first real paid interval, without rewriting its departure");
            check(coldRegistryEmpty(server,operation.gateId),"A fresh JVM has no binding or rejection for this original saved gate; the fixture never clears registries");
            headlessPorter(false);
            report.put("fresh_jvm_registry_empty",true);report.put("fixture_sha256",sha(directory.resolve("fixture.nbt")));
            snapshot("entry");observeReadiness();
            if(stage.equals("cold-roster")){
                originalTeam=List.copyOf(team.memberIds);coldCrew=crewState();team.memberIds.removeLast();guilds.markDirty();
                report.put("negative_prerequisite","Remove exactly one actual saved team member before the first cold validation, then restore the same original list only after terminal denial.");
            }
            if(stage.equals("cold-missing"))report.put("negative_prerequisite","Cancel only the captured original gate's actual entity-load event; then require its original recorded chunk to be entity-loaded and ticking before denial.");
            initialized=true;
        }

        long balance(){return GuildTreasuryManager.balance(guild,data);}
        CompoundTag crewState(){var result=new CompoundTag();for(UUID id:uuidValues(fixture.getList("crew",Tag.TAG_COMPOUND)))result.put(id.toString(),data.getHunterProfile(id).save());return result;}

        void observe() throws Exception {
            if(failed||verified)return;
            long now=level.getGameTime();
            if(!initialized){
                if(!ownersReady(server)||!regionReady(level))return;
                prepare();return;
            }
            if(stage.equals("capture")){
                unchangedBeforeProduction();
                headlessPorter(true);
                if(baselineProgress==null&&now>=preparedAt+2){
                    baselineProgress=NativeSocietyNpcMiningGameTests.progress(data,actors);
                    fixture.put("baseline_progress",baselineProgress.copy());snapshot("admitted");
                }
                if(now-claimTick>=3_000){
                    check(now-claimTick<6_000&&baselineProgress!=null,"The first process must stop inside the real original interval");
                    check(dematerializedAt>=0&&porterIdentity.presenceEntityId==null,
                            "The original headless presence owner must dematerialize the initial body before capture");
                    check(NativeSocietyNpcMiningGameTests.progress(data,actors).equals(baselineProgress),"Waiting through the first half of mining grants no XP, training or evolution awards");
                    fixture.putLong("captured_time",now);fixture.put("captured_operation",operation.save().copy());
                    fixture.put("captured_guild_profile",guildProfile.save().copy());fixture.put("captured_crew",crewState());
                    writeNbt(directory.resolve("fixture.nbt"),fixture);report.put("fixture_sha256",sha(directory.resolve("fixture.nbt")));
                    report.put("actual_wait_ticks",now-claimTick);complete();
                }
                return;
            }
            observeReadiness();
            if(!ownersReady(server)||!operationChunkReady()){
                unchangedBeforeProduction();return;
            }
            if(stage.equals("resume"))observeResume(now);else {headlessPorter(false);observeNegative(now);}
        }

        void headlessPorter(boolean initialBodyAllowed){
            check(observer==null&&server.getPlayerList().getPlayers().isEmpty()&&operation.billingPlayerId==null,
                    "Original partial work, paid extraction and cold controls remain genuinely headless and unbilled");
            var anchor=fixture.getCompound("porter_anchor");
            check(porterIdentity!=null&&data.getHunterProfile(porter)==porterIdentity&&porterIdentity.hunterId.equals(porter)
                            &&guild.id.equals(porterIdentity.slrGuildId)&&guild.getHunter(porter)!=null
                            &&porterIdentity.status==HunterLifeStatus.ACTIVE&&porterIdentity.presenceAnchored&&!porterIdentity.presenceAmbient
                            &&Double.compare(porterIdentity.presenceX,anchor.getDouble("x"))==0
                            &&Double.compare(porterIdentity.presenceY,anchor.getDouble("y"))==0
                            &&Double.compare(porterIdentity.presenceZ,anchor.getDouble("z"))==0,
                    "The exact original active porter profile and saved nonambient anchor survive headless native work");
            Entity current=level.getEntity(porterBody);
            if(current!=null){
                check(initialBodyAllowed&&dematerializedAt<0&&current==preparation.porterBody
                                &&porterBody.equals(porterIdentity.presenceEntityId)
                                &&HunterPresenceManager.profileFor(data,preparation.porterBody)==porterIdentity,
                        "Only the capture's original transient body may precede native headless dematerialization");
                return;
            }
            check(porterIdentity.presenceEntityId==null,
                    "A headless saved anchor cannot retain a dangling physical body identity");
            if(initialBodyAllowed&&dematerializedAt<0){
                check(preparation.porterBody.isRemoved()&&preparation.porterBody.getRemovalReason()==Entity.RemovalReason.DISCARDED
                                &&porterIdentity.presenceLastSeenTick>=claimTick&&porterIdentity.presenceLastSeenTick<=level.getGameTime(),
                        "The actual native presence owner records physical state and discards the initial body without a death");
                dematerializedAt=level.getGameTime();fixture.putLong("porter_dematerialized_tick",dematerializedAt);
                report.put("porter_dematerialized_tick",dematerializedAt);
                report.put("porter_presence_disclosure","With no connected players, original HunterPresenceManager saves the original anchor, discards the transient body and clears its physical UUID. The canonical Hunter profile remains active.");
            }
        }

        void unchangedBeforeProduction(){
            check(operation.reserve==initialReserve&&operation.stored==0&&operation.sessionCrystals==0
                    &&operation.lastMineTick==claimTick&&balance()==paidBalance
                    &&guildProfile.miningCrystals==initialMiningCrystals&&guildProfile.totalOperatingExpenses==initialExpenses,
                    "No expense, extraction, stored cargo or timestamp reset may occur before the original interval is complete or while cold owners are pending");
        }

        boolean operationChunkReady(){return level.areEntitiesLoaded(ChunkPos.asLong(operation.x>>4,operation.z>>4))
                &&level.isPositionEntityTicking(new BlockPos(operation.x,operation.y,operation.z));}

        void observeReadiness(){
            var entry=new LinkedHashMap<String,Object>();entry.put("game_time",level.getGameTime());
            entry.put("fixture_chunk_request",report.containsKey("chunk_loading"));
            entry.put("owners_ready",ownersReady(server));entry.put("entities_loaded",level.areEntitiesLoaded(ChunkPos.asLong(operation.x>>4,operation.z>>4)));
            entry.put("position_ticking",level.isPositionEntityTicking(new BlockPos(operation.x,operation.y,operation.z)));
            Entity gate=level.getEntity(operation.gateId);entry.put("gate_present",gate!=null&&!gate.isRemoved());
            if(gate!=null&&!gate.isRemoved()){
                var before=operation.save().copy();
                check(GateOperationsManager.isOwnedBy(gate,guild)&&operation.billingPlayerId==null&&operation.save().equals(before),
                        "A real native owner lookup preserves this saved pending or terminal NPC claim without assigning a player or changing work");
                entry.put("original_ownership_query_preserved",true);
            }else entry.put("original_ownership_query_preserved",false);
            entry.put("billing_null",operation.billingPlayerId==null);
            entry.put("porter_present",porterIdentity.presenceEntityId!=null&&level.getEntity(porterIdentity.presenceEntityId) instanceof HunterEntity);entry.put("last_mine_tick",operation.lastMineTick);
            entry.put("reserve",operation.reserve);entry.put("stored",operation.stored);entry.put("balance",balance());
            if(readiness.isEmpty()||!readiness.getLast().entrySet().stream().filter(e->!e.getKey().equals("game_time"))
                    .allMatch(e->Objects.equals(e.getValue(),entry.get(e.getKey())))){
                check(readiness.size()<16,"Native startup readiness observations remain bounded");readiness.add(entry);
            }
        }

        void observeResume(long now) throws Exception {
            if(producedAt<0){
                headlessPorter(false);
                check(level.getEntity(operation.gateId)!=null,
                        "The actual original saved gate loads while the original porter profile remains correctly dematerialized");
                if(now-claimTick<6_000){unchangedBeforeProduction();return;}
                if(operation.reserve==initialReserve){
                    check(now-claimTick<6_400,"The original 6,000-tick scheduler must reach real extraction without a direct fixture advance call");return;
                }
                produced=initialReserve-operation.reserve;producedAt=now;
                check(produced>0&&produced<=64&&operation.stored==produced
                        &&GuildStorageManager.countCrystals(server,guild,operation.gateRank)==0,
                        "The native producer owns finite actual overflow because original storage is physically full");
                check(now-claimTick>=6_000&&now-claimTick<6_400&&operation.lastMineTick==claimTick+6_000
                        &&paidBalance-balance()==operatingCost&&guildProfile.totalOperatingExpenses-initialExpenses==operatingCost,
                        "Exactly one original paid 6,000-tick interval, including time saved by the first process, funds this output");
                check(guildProfile.miningCrystals-initialMiningCrystals==produced,"The original native guild counter measures the same finite extraction");
                for(UUID id:uuidValues(fixture.getList("crew",Tag.TAG_COMPOUND))){
                    long before=fixture.getCompound("captured_crew").getCompound(id.toString()).getLong("crystalsMined");
                    check(data.getHunterProfile(id).crystalsMined-before==Math.max(1,produced/fixture.getList("crew",Tag.TAG_COMPOUND).size()),
                            "Each original miner receives only the original native mined-material accounting");
                }
                check(NativeSocietyNpcMiningGameTests.progress(data,actors).equals(baselineProgress),
                        "Actual paid mining grants no second XP award, activity-derived training or evolution points");
                report.put("production_observed_tick",producedAt);report.put("produced_crystals",produced);
                report.put("paid_operating_cost",operatingCost);report.put("actual_total_native_ticks",producedAt-claimTick);
                snapshot("extracted");return;
            }
            if(!cycleAdvanced){
                if(!observeConsumerPresence(now))return;
                moveOriginalCapacity();
                // This is a separate consumer prerequisite, not an elapsed day:
                // the original Life cursor is allowed one new original cycle
                // only after actual paid native extraction has been observed.
                long before=data.getSimulationCycle();data.nextSimulationCycle();data.setDirty();
                check(data.getSimulationCycle()==before+1,"Exactly one disclosed original consumer-cycle prerequisite advances");
                cycleAdvanced=true;report.put("porter_control_cycle_before",before);report.put("porter_control_cycle_after",data.getSimulationCycle());
                report.put("porter_cycle_disclosure","One original nextSimulationCycle call after real production permits the ordinary Life cursor to visit the actual porter. This does not qualify the natural 24,000-tick cycle cadence or delivery XP.");
                return;
            }
            currentConsumerPresence();
            check(capacityMoved&&cycleAdvanced,"Only original capacity custody and the disclosed consumer prerequisite precede collection");
            check(paidBalance-balance()==operatingCost&&operation.reserve==initialReserve-produced
                    &&operation.lastMineTick==claimTick+6_000,"Porter observation cannot extract again, advance the mining clock or charge another interval");
            int stored=GuildStorageManager.countCrystals(server,guild,operation.gateRank);
            check(stored+operation.stored==produced,"Actual original storage and original operation retain exact crystal conservation");
            check(NativeSocietyNpcMiningGameTests.progress(data,actors).equals(baselineProgress),"The real porter consumer must leave native XP, level and original training awards unchanged");
            if(deliveredAt<0){
                if(operation.stored!=0){check(now-producedAt<2_000,"The real physical porter must be visited by the ordinary bounded Life cursor");return;}
                check(stored==produced&&services.life().person(porter).workDays()==initialWork+1,
                        "The actual same-ID original porter moves only mined cargo and records exactly one original professional day");
                deliveredAt=now;report.put("porter_observed_tick",now);report.put("porter_work_before",initialWork);
                report.put("porter_work_after",services.life().person(porter).workDays());snapshot("delivered");
            }
            check(services.life().person(porter).workDays()==initialWork+1,"Repeated ordinary cursor observations cannot replay the porter work checkpoint");
            if(now>=deliveredAt+40){
                check(operation.stored==0&&stored==produced&&now-claimTick<12_000,
                        "The bounded replay observation completes before another mining interval becomes due");
                report.put("unchanged_replay_ticks",now-deliveredAt);complete();
            }
        }

        boolean observeConsumerPresence(long now) throws Exception {
            check(producedAt>=0&&now>producedAt&&operation.billingPlayerId==null&&operation.stored==produced,
                    "A nearby observer is admitted only after the original headless paid interval has produced its real overflow");
            if(observer==null){
                observer=TestHunters.unawakened(helper);observer.observeNativePresences();observer.observeNativePlayerTicks();
                observer.player.setGameMode(GameType.SURVIVAL);
                observer.player.connection.teleport(operation.x+.5,operation.y,operation.z+3.5,0,0);
                observer.acknowledgeNativeTeleports();
                check(!observer.player.getUUID().equals(guild.ownerUUID)&&!actors.contains(observer.player.getUUID()),
                        "The separate real connected observer is neither the NPC guild owner nor an original worker or billing surrogate");
                report.put("porter_observer",observer.player.getUUID().toString());report.put("porter_observer_joined_tick",now);
                report.put("porter_consumer_disclosure","After actual headless paid extraction, a separate unawakened survival ServerPlayer joins through the original login and ticking connection using the official GameTest in-memory transport, then acknowledges its actual native teleport near the saved anchor. Only ordinary HunterPresenceManager ticks may create the current body for the same original porter profile.");
                return false;
            }
            observer.acknowledgeNativeTeleports();currentObserver();
            check(now-producedAt<240,"The original presence owner must rematerialize the saved anchored profile near the connected observer within its bounded native cadence");
            if(porterIdentity.presenceEntityId==null)return false;
            Entity current=level.getEntity(porterIdentity.presenceEntityId);
            if(!(current instanceof HunterEntity body))return false;
            check(!body.getUUID().equals(porterBody)&&level.getEntity(porterBody)==null&&body.isAlive()&&!body.isRemoved()
                            &&data.getHunterProfile(porter)==porterIdentity&&HunterPresenceManager.profileFor(data,body)==porterIdentity
                            &&body.getPersistentData().getBoolean("hs_managed_presence")
                            &&body.distanceToSqr(level.getEntity(operation.gateId))<=16*16
                            &&body.hasLineOfSight(level.getEntity(operation.gateId)),
                    "The original presence owner rematerializes one new physical UUID for the same current saved porter profile inside the genuine local collection range");
            rematerializedBody=body.getUUID();presenceObservedAt=now;
            report.put("porter_rematerialized_body",rematerializedBody.toString());report.put("porter_rematerialized_tick",now);
            snapshot("rematerialized");return true;
        }

        void currentObserver(){
            check(observer!=null&&server.getPlayerList().getPlayers().size()==1
                            &&server.getPlayerList().getPlayer(observer.player.getUUID())==observer.player
                            &&observer.player.serverLevel()==level&&observer.player.isAlive()&&!observer.player.isRemoved()
                            &&!observer.player.isSpectator()&&!observer.player.isCreative()
                            &&server.getConnection().getConnections().stream().filter(c->c.getPacketListener()==observer.player.connection).count()==1
                            &&observer.player.distanceToSqr(operation.x+.5,operation.y,operation.z+.5)<16*16
                            &&operation.billingPlayerId==null,
                    "The exact unrelated survival observer remains canonically connected nearby; original mining remains unbilled");
        }

        void currentConsumerPresence(){
            currentObserver();
            Entity current=rematerializedBody==null?null:level.getEntity(rematerializedBody);
            check(current instanceof HunterEntity body&&body.isAlive()&&!body.isRemoved()
                            &&rematerializedBody.equals(porterIdentity.presenceEntityId)
                            &&data.getHunterProfile(porter)==porterIdentity&&HunterPresenceManager.profileFor(data,body)==porterIdentity
                            &&level.getEntity(porterBody)==null,
                    "The actual original consumer retains the same canonical profile and newly rematerialized body without resurrecting its discarded predecessor");
        }

        void moveOriginalCapacity(){
            check(!capacityMoved&&level.getBlockEntity(chest) instanceof ChestBlockEntity,"The same saved original capacity chest exists after the real restart");
            var inventory=(ChestBlockEntity)level.getBlockEntity(chest);
            check(inventory.isEmpty()&&guild.storageItems.getFirst().is(Items.STONE)&&guild.storageItems.getFirst().getCount()==64,
                    "Only one original complete stone stack is available for the disclosed manual capacity prerequisite");
            ItemStack original=guild.storageItems.getFirst();guild.storageItems.set(0,ItemStack.EMPTY);inventory.setItem(0,original);inventory.setChanged();guilds.markDirty();
            check(inventory.getItem(0)==original&&guild.storageItems.getFirst().isEmpty(),"The capacity input moves to real saved chest custody without copying or discarding a stack");
            capacityMoved=true;report.put("capacity_prerequisite","After real extraction, move the original 64-stone stack from slot zero to slot zero of the original saved chest. No crystal is inserted or assigned by the fixture.");
        }

        void observeNegative(long now) throws Exception {
            check(operation.reserve==initialReserve&&operation.stored==0&&operation.sessionCrystals==0
                    &&balance()==paidBalance&&guildProfile.miningCrystals==initialMiningCrystals
                    &&guildProfile.totalOperatingExpenses==initialExpenses,
                    "Terminal denial cannot produce cargo, spend another interval or alter the original finite reserve");
            check(NativeSocietyNpcMiningGameTests.progress(data,actors).equals(baselineProgress),"Cold denial cannot mint progress or rewrite original XP");
            var permission=read(operation);check(permission.session()!=null&&!permission.quarantined(),"The negative control retains the understood original admission");
            if(negativeAt<0){
                if(permission.session().active()){
                    check(now-bootTime<1_000,"Settled native owners must observe the deliberately invalid cold admission");return;
                }
                negativeAt=now;
                if(stage.equals("cold-roster")){
                    check(permission.session().end()==NativeNpcMiningSession.End.IDENTITY_CHANGED&&crewState().equals(coldCrew)
                                    &&operation.lastMineTick==claimTick,
                            "Incomplete cold identity must terminally deny without releasing or crediting any original crew record");
                    team.memberIds.clear();team.memberIds.addAll(originalTeam);guilds.markDirty();
                    report.put("restored_original_team",true);snapshot("terminal-before-retry");
                    GateOperationsManager.restorePersistentMiningAssignments(server);rejected(server,operation);
                    check(!read(operation).session().active()&&crewState().equals(coldCrew),
                            "Restoring the same original team cannot renew an already observed rejected saved admission");
                }else{
                    check(operationChunkReady()&&omittedGate!=null&&omittedGate.equals(operation.gateId)&&level.getEntity(operation.gateId)==null,
                            "The original gate is genuinely absent from an entity-loaded ticking original chunk under the disclosed negative fixture");
                    check(permission.session().end()==NativeNpcMiningSession.End.RIGHTS_CHANGED,
                            "The actual loaded missing gate ends the same original admission through its native rights guard");
                    check(!operation.active&&operation.lastMineTick>=bootTime&&operation.lastMineTick<=now,
                            "Authenticated original close records its real native stop time without rebasing a new mining interval");
                    report.put("omitted_gate",omittedGate.toString());rejected(server,operation);
                }
                report.put("terminal_reason",read(operation).session().end().name());report.put("terminal_tick",now);
            }
            check(!read(operation).session().active(),"No observed cold rejection may revive during later ordinary native ticks");
            if(now>=negativeAt+40){report.put("unchanged_replay_ticks",now-negativeAt);complete();}
        }

        void complete() throws Exception {
            check(!verified,"One completion per original native process");
            var proof=NativeNpcMiningBytecode.installed();
            check(proof!=null&&proof.beforeSha256().equals(BODY_SHA)&&!proof.afterSha256().equals(BODY_SHA)&&proof.patchedComparisons()==1,
                    "Actual native class loading installed exactly the reviewed original bytecode seam");
            report.put("transform",Map.of("method",proof.method(),"before_sha256",proof.beforeSha256(),"after_sha256",proof.afterSha256(),
                    "original_calls_sha256",proof.originalCallsSha256(),"patched_comparisons",proof.patchedComparisons()));
            var billing=NativeNpcMiningBytecode.installedBilling();
            check(billing!=null&&billing.beforeSha256().equals(BILLING_BODY_SHA)
                            &&!billing.afterSha256().equals(BILLING_BODY_SHA)&&billing.guardedDefaults()==1,
                    "Actual native class loading also installed the exact reviewed existing-operation default guard");
            report.put("billing_transform",Map.of("method",billing.method(),"before_sha256",billing.beforeSha256(),"after_sha256",billing.afterSha256(),
                    "original_calls_sha256",billing.originalCallsSha256(),"guarded_defaults",billing.guardedDefaults()));
            nativeOwnerPaths.addAll(List.of(world.resolve("level.dat"),ownerFile(data),ownerFile(guilds),ownerFile(CountryServer.data(server))));
            snapshot("verified");report.put("verified_time",level.getGameTime());report.put("claim_tick",claimTick);
            report.put("status","verified_awaiting_native_shutdown");writeReport();verified=true;
            // This callback runs inside GameTestInfo.tick, so its original pass
            // listener is dispatched before the ordinary server stops.
            helper.succeed();
        }

        void snapshot(String name) throws Exception {
            var result=new CompoundTag();result.putInt("schema",1);result.putString("run",run);result.putString("stage",stage);result.putString("name",name);
            result.putLong("game_time",level.getGameTime());result.putLong("cycle",data.getSimulationCycle());result.putLong("balance",balance());
            result.put("operation",operation.save().copy());result.put("guild",guild.save(level.registryAccess()));result.put("guild_profile",guildProfile.save().copy());
            result.put("profiles",crewState());result.put("progress",NativeSocietyNpcMiningGameTests.progress(data,actors));
            result.putLong("porter_work",services.life().person(porter).workDays());
            result.put("porter_profile",porterIdentity.save().copy());
            result.put("connected_players",uuidList(server.getPlayerList().getPlayers().stream().map(p->p.getUUID()).toList()));
            result.putBoolean("original_porter_body_present",level.getEntity(porterBody)!=null);
            result.putBoolean("observer_connection_registered",observer!=null&&server.getConnection().getConnections().stream()
                    .anyMatch(c->c.getPacketListener()==observer.player.connection));
            if(level.getBlockEntity(chest) instanceof ChestBlockEntity inventory)result.put("chest",inventory.saveWithFullMetadata(level.registryAccess()));
            Entity gate=level.getEntity(operation.gateId);
            if(gate!=null){var tag=new CompoundTag();gate.save(tag);result.put("gate_entity",tag);}
            Entity body=porterIdentity.presenceEntityId==null?null:level.getEntity(porterIdentity.presenceEntityId);
            if(body!=null){var tag=new CompoundTag();body.save(tag);result.put("porter_body_entity",tag);}
            String filename=stage+"-"+name+".nbt";writeNbt(directory.resolve(filename),result);snapshots.put(filename,sha(directory.resolve(filename)));
        }

        void afterNativeStop() throws Exception {
            check(verified&&!failed,"Only an asserted native scenario may report final saved evidence");IOUtilities.waitUntilIOWorkerComplete();
            var nativeFiles=new LinkedHashMap<String,String>();
            for(Path file:nativeOwnerPaths)
                nativeFiles.put(world.relativize(file.toAbsolutePath().normalize()).toString().replace('\\','/'),sha(file));
            var region=new ChunkPos(new BlockPos(operation.x,operation.y,operation.z));String regionName="r."+region.getRegionX()+"."+region.getRegionZ()+".mca";
            for(String folder:List.of("region","entities")){Path file=world.resolve(folder).resolve(regionName);nativeFiles.put(folder+"/"+regionName,sha(file));}
            if(observer!=null){String relative="playerdata/"+observer.player.getUUID()+".dat";nativeFiles.put(relative,sha(world.resolve(relative)));}
            CompoundTag saved=readNbt(world.resolve("level.dat")).getCompound("Data");
            check(saved.getLong("Time")>=((Number)report.get("verified_time")).longValue(),"Normal native shutdown saves its actual final game clock");
            report.put("final_native_time",saved.getLong("Time"));report.put("native_files",nativeFiles);
            report.put("status","success");report.put("normal_native_shutdown",true);report.put("completed",Instant.now().toString());writeReport();
        }

        Path ownerFile(Object owner){
            var storage=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
            var names=storage.huntersgates$cachedData().entrySet().stream().filter(entry->entry.getValue()==owner).map(Map.Entry::getKey).toList();
            check(names.size()==1,"Exactly one original native saved file owns this live owner");return storage.huntersgates$dataFile(names.getFirst()).toPath();
        }
        void writeReport() throws Exception {Files.writeString(directory.resolve(stage+"-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");}
        void fail(Throwable failure){
            if(failed)return;failed=true;if(failure==null)failure=new AssertionError("Unknown native mining restart failure");failure.printStackTrace();
            report.put("status","failed");report.put("failure",failure.toString());report.put("failure_tick",level.getGameTime());
            try{writeReport();}catch(Exception error){failure.addSuppressed(error);}Runtime.getRuntime().halt(74);
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean coldRegistryEmpty(MinecraftServer server,UUID gate) throws Exception {
        for(String name:List.of("BINDINGS","REJECTED")){
            var field=NativeNpcMiningAdmission.class.getDeclaredField(name);field.setAccessible(true);
            var registry=(Map<MinecraftServer,Map<UUID,?>>)field.get(null);var existing=registry.get(server);
            if(existing!=null&&existing.containsKey(gate))return false;
        }
        return true;
    }
    /** Read-only original adapter predicates, scoped only to bounded test observations. */
    private static Object inspection(String name,Class<?>[] parameters,Object... arguments) throws Exception {
        var method=NativeNpcMiningAdmission.class.getDeclaredMethod(name,parameters);method.setAccessible(true);return method.invoke(null,arguments);
    }
    private static ListTag uuidList(List<UUID> values){var list=new ListTag();for(UUID id:values){var row=new CompoundTag();row.putUUID("id",id);list.add(row);}return list;}
    private static List<UUID> uuidValues(ListTag values){var result=new ArrayList<UUID>();for(Tag value:values)result.add(((CompoundTag)value).getUUID("id"));return List.copyOf(result);}
    private static CompoundTag readNbt(Path path) throws Exception {return NbtIo.readCompressed(path,NbtAccounter.create(64L*1024*1024));}
    private static void writeNbt(Path path,CompoundTag value) throws Exception {NbtIo.writeCompressed(value,path);}
    private static String sha(Path path) throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean valid,String reason){if(!valid)throw new IllegalStateException(reason);}
}
