package com.huntersandgates.test;

import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.HunterRescueRequests;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterGuardRuntime;
import com.huntersandgates.monster.MonsterSettlementEntity;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.huntersandgates.monster.NativeMonsterIncident;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateBreakResponseManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** Runs the pinned native escape, dispatch and result methods with an isolated ecology checkpoint. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonsterGateGameTests {
    private static final String BATCH = "huntersgates_native_monster_gates";
    private static final TicketType<UUID> REGIONAL_TERRAIN = TicketType.create("huntersgates_native_gate_test",UUID::compareTo);

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void actualNativeEscapeCannotClearOnUnloadOrCancelledDeath(GameTestHelper helper) {
        traceFailures(helper);
        try (var f = new Fixture(helper)) {
            Mob mob = f.mob(); UUID id = UUID.randomUUID();
            tag(mob, id, 7, f.origin);
            tag(mob, id, 7, f.origin);
            var outbreak = f.saved.state().disasters().incident(id).orElseThrow();
            helper.assertTrue(outbreak.members().size() == 1 && outbreak.tracked() == 1
                            && f.saved.state().summary().population() == 0,
                    "A real native tagged escape is observed once and is not copied into a free colony");
            Object distantScan = invoke("escapedMobsNear",new Class<?>[]{ServerLevel.class,BlockPos.class,double.class,UUID.class},
                    f.level,f.origin.offset(1024,0,0),192.0,id);
            helper.assertTrue(distantScan instanceof List<?> threats && threats.contains(mob),
                    "The native incident threat query includes a verified loaded survivor outside the old gate radius");
            Object nativeIncident = incident(id, f.origin, 7, f.level.getGameTime());
            helper.assertTrue(nativeIncident instanceof NativeMonsterIncident, "The exact native private incident has the compatibility accessor");
            resolve(f, nativeIncident);
            helper.assertTrue(!((NativeMonsterIncident)nativeIncident).hg$monsterResolved(),
                    "The native result owner cannot clear a living known escape even when its local scan is empty");
            CompoundTag originalTag = mob.getPersistentData().copy(); UUID originalId = mob.getUUID();
            mob.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            resolve(f, nativeIncident);
            helper.assertTrue(outbreak.tracked() == 1 && outbreak.confirmedLosses() == 0
                            && !((NativeMonsterIncident)nativeIncident).hg$monsterResolved(),
                    "An actual entity chunk-unload removal neither confirms a kill nor clears the native incident");
            Mob rejoined = SololevelingModEntities.GOBLIN_CLUB.get().create(f.level);
            rejoined.setUUID(originalId); rejoined.getPersistentData().merge(originalTag);
            rejoined.moveTo(f.origin.getX()+.5, f.origin.getY(), f.origin.getZ()+.5, 0, 0);
            rejoined.setNoAi(true); f.entities.add(rejoined);
            helper.assertTrue(f.level.addFreshEntity(rejoined), "The original native UUID can rejoin after unloading");
            final Mob victim = rejoined;
            Consumer<LivingDeathEvent> cancel = event -> {
                if (event.getEntity() == victim) { event.setCanceled(true); victim.setHealth(1); }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, cancel);
            try {
                victim.setHealth(1); victim.hurt(f.level.damageSources().generic(), 100_000);
                NativeMonsterGateBridge.tick(f.server);
                helper.assertTrue(victim.isAlive() && outbreak.tracked() == 1 && outbreak.confirmedLosses() == 0,
                        "A later listener cancelling native death leaves the escaped population and crisis intact");
            } finally { NeoForge.EVENT_BUS.unregister(cancel); }
            victim.invulnerableTime = 0; victim.setHealth(1);
            victim.hurt(f.level.damageSources().generic(), 100_000);
            NativeMonsterGateBridge.tick(f.server);
            helper.assertTrue(victim.isDeadOrDying() && outbreak.tracked() == 0 && outbreak.confirmedLosses() == 1,
                    "Actual lethal native damage confirms exactly one loss");
            resolve(f, nativeIncident); resolve(f, nativeIncident);
            helper.assertTrue(((NativeMonsterIncident)nativeIncident).hg$monsterResolved()
                            && outbreak.nativeResolved() && outbreak.confirmedLosses() == 1,
                    "Only the real native resolution marks the cleared incident; duplicate calls cannot duplicate kills");
            var restored = MonsterSocietySavedData.load(f.saved.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            helper.assertTrue(restored.healthy(f.level.getSeed())
                            && restored.state().disasters().incident(id).orElseThrow().confirmedLosses() == 1,
                    "Native SavedData preserves actual escape/death/clearance evidence");
            var staleTags = victim.getPersistentData().copy(); UUID deadId = victim.getUUID(); victim.discard();
            helper.assertTrue(f.level.getEntity(deadId)==null,"The actually killed source has left the loaded level");
            f.cache.put(f.server,restored);
            Mob stale = SololevelingModEntities.GOBLIN_CLUB.get().create(f.level);
            stale.setUUID(deadId); stale.getPersistentData().merge(staleTags);
            stale.moveTo(f.origin.getX()+.5,f.origin.getY(),f.origin.getZ()+.5,0,0); stale.setNoAi(true); f.entities.add(stale);
            helper.assertTrue(!f.level.addFreshEntity(stale) && f.level.getEntity(deadId)==null
                            && restored.state().disasters().incident(id).orElseThrow().confirmedLosses()==1,
                    "A persisted actual-death tombstone rejects an older living native snapshot before combat or loot can replay");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void privateEmergencyObjectiveRequiresConfirmedAttributedNativeEscape(GameTestHelper helper) {
        traceFailures(helper);
        try(var f=new Fixture(helper);var owner=TestHunters.awakened(helper);var outsider=TestHunters.awakened(helper)){
            var player=owner.player;
            owner.state().Player=true;outsider.state().Player=true;
            player.setPos(f.origin.getX()+2.5,f.origin.getY(),f.origin.getZ()+.5);
            UUID id=UUID.randomUUID();Mob a=f.mob(),b=f.mob();
            tag(a,id,7,f.origin);tag(b,id,7,f.origin);
            var disasters=f.saved.state().disasters();
            disasters.witness(id,f.level.getGameTime()/24_000L);
            var kind=com.huntersandgates.endgame.SystemObjectiveState.Kind.EMERGENCY;
            var status=com.huntersandgates.endgame.SystemObjectiveState.Status.ACTIVE;
            helper.assertTrue(com.huntersandgates.endgame.PrivateSystemObjectives.accept(player,kind)
                    &&!com.huntersandgates.endgame.PrivateSystemObjectives.accept(player,kind),
                "One explicit private acceptance of the actual witnessed nearby incident");
            helper.assertTrue(com.huntersandgates.endgame.PrivateSystemObjectives.own(outsider.player)
                    .orElseThrow().entries().isEmpty(),"No quest is shared with another player");
            Consumer<LivingDeathEvent> cancel=event->{if(event.getEntity()==a){event.setCanceled(true);a.setHealth(1);}};
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,cancel);
            try{
                a.setHealth(1);a.hurt(f.level.damageSources().playerAttack(player),100_000);
                NativeMonsterGateBridge.tick(f.server);
                helper.assertTrue(a.isAlive()&&com.huntersandgates.endgame.PrivateSystemObjectives.own(player)
                    .orElseThrow().active(kind).orElseThrow().status()==status,"Cancelled native death cannot complete the objective");
            }finally{NeoForge.EVENT_BUS.unregister(cancel);}
            a.invulnerableTime=0;a.setHealth(1);a.hurt(f.level.damageSources().generic(),100_000);
            NativeMonsterGateBridge.tick(f.server);
            helper.assertTrue(a.isDeadOrDying()&&com.huntersandgates.endgame.PrivateSystemObjectives.own(player)
                .orElseThrow().active(kind).isPresent(),"Unattributed real death grants no personal credit");
            b.invulnerableTime=0;b.setHealth(1);b.hurt(f.level.damageSources().playerAttack(player),100_000);
            NativeMonsterGateBridge.tick(f.server);
            var record=com.huntersandgates.endgame.PrivateSystemObjectives.own(player).orElseThrow().entries().getFirst();
            helper.assertTrue(b.isDeadOrDying()&&record.key().target().equals(id)
                    &&record.status()==com.huntersandgates.endgame.SystemObjectiveState.Status.COMPLETED
                    &&disasters.incident(id).orElseThrow().confirmedLosses()==2,
                "Actual native tracked-to-dead transition with player attribution completes once");
            NativeMonsterGateBridge.tick(f.server);
            helper.assertTrue(com.huntersandgates.endgame.PrivateSystemObjectives.own(player).orElseThrow().entries().equals(List.of(record))
                    &&!com.huntersandgates.endgame.PrivateSystemObjectives.accept(player,kind),"No repeat completion or replay acceptance");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void actualWorldClassSwarmChangesNativeCoalitionRequirementWithoutChangingGateRank(GameTestHelper helper){
        traceFailures(helper);
        try(var f=new Fixture(helper)){
            UUID id=UUID.randomUUID();var state=f.saved.state();
            var members=new ArrayList<Mob>();
            for(int n=0;n<32;n++){
                var body=f.mob();tag(body,id,8,f.origin);members.add(body);
            }
            var nativeIncident=(NativeMonsterIncident)incident(id,f.origin,8,f.level.getGameTime());
            var ledger=state.disasters();
            ledger.witness(id,f.level.getGameTime()/24_000L);
            var report=com.huntersandgates.monster.WorldClassThreats.assess(state,id).orElseThrow();
            helper.assertTrue(report.trackedEscapes()==32&&nativeIncident.hg$monsterRank()==8
                    &&NativeMonsterGateBridge.responseRank(f.server,nativeIncident)==9,
                "Actual witnessed National swarm escalates only the native coalition power requirement");
            byte[] before=state.encode();
            helper.assertTrue(com.huntersandgates.monster.WorldClassThreats.reports(state).size()==1
                    &&java.util.Arrays.equals(before,state.encode()),
                "World-class reporting creates no entity, population or separate incident state");
            var first=members.getFirst();first.invulnerableTime=0;first.setHealth(1);
            first.hurt(f.level.damageSources().generic(),100_000);NativeMonsterGateBridge.tick(f.server);
            helper.assertTrue(first.isDeadOrDying()&&ledger.incident(id).orElseThrow().tracked()==31
                    &&com.huntersandgates.monster.WorldClassThreats.assess(state,id).isEmpty()
                    &&NativeMonsterGateBridge.responseRank(f.server,nativeIncident)==8
                    &&nativeIncident.hg$monsterRank()==8,
                "An actual confirmed death removes the threshold escalation without fabricating clearance");
            var restored=MonsterSocietyState.decode(state.encode());
            helper.assertTrue(com.huntersandgates.monster.WorldClassThreats.assess(restored,id).isEmpty()
                    &&!restored.disasters().canResolve(restored,id),"Saved living threats remain real, with no invented victory");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void transferredNativeSnapshotCannotDuplicateAColonyMember(GameTestHelper helper) {
        traceFailures(helper);
        try (var f = new Fixture(helper)) {
            Mob original = f.mob(); UUID incident = UUID.randomUUID(); tag(original, incident, 2, f.origin);
            UUID source = original.getUUID(); var tags = original.getPersistentData().copy();
            var state = f.saved.state(); long day = f.level.getGameTime()/24_000L;
            var home = MonsterSocietyState.Region.atBlock(f.origin.getX(), f.origin.getZ());
            helper.assertTrue(!MonsterSocietyServer.tryAdoptEscape(f.level, original, incident)
                            && original.isAlive() && state.summary().population() == 0,
                    "A newly escaped native creature remains physical during the survival delay");
            helper.assertTrue(state.disasters().transfer(state, incident, source, home, day+2),
                    "After the conserved domain handoff exactly one verified source identity can enter a colony");
            original.discard();
            Mob stale = SololevelingModEntities.GOBLIN_CLUB.get().create(f.level);
            stale.setUUID(source); stale.getPersistentData().merge(tags);
            stale.moveTo(f.origin.getX()+.5, f.origin.getY(), f.origin.getZ()+.5, 0, 0); stale.setNoAi(true);
            f.entities.add(stale); helper.assertTrue(!f.level.addFreshEntity(stale)
                            && f.level.getEntity(source)==null,
                    "A stale native chunk snapshot is rejected by the actual join event before it can fight or drop loot");
            helper.assertTrue(state.summary().population() == 1
                            && state.disasters().incident(incident).orElseThrow().members().size() == 1
                            && !MonsterSocietyServer.canResolveIncident(f.server, incident),
                    "The persisted transfer tombstone retires a replayed native entity without a second body or false reclamation");
            var nether = f.server.getLevel(Level.NETHER);
            helper.assertTrue(nether != null, "The native server has its normal Nether dimension");
            Mob otherDimension = SololevelingModEntities.GOBLIN_CLUB.get().create(nether);
            otherDimension.setUUID(source); otherDimension.getPersistentData().merge(tags);
            otherDimension.moveTo(f.origin.getX()+.5,64,f.origin.getZ()+.5,0,0);
            otherDimension.setNoAi(true); f.entities.add(otherDimension);
            helper.assertTrue(!nether.addFreshEntity(otherDimension) && nether.getEntity(source)==null
                            && state.summary().population()==1,
                    "The same persisted transfer identity is rejected before admission in another dimension too");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void nativeRegistryAliasesPreserveActualEscapedSpecies(GameTestHelper helper) {
        traceFailures(helper);
        try (var f = new Fixture(helper)) {
            var expected = Map.of(
                    "beru_boss", MonsterSocietyState.Species.INSECTOID,
                    "kamish", MonsterSocietyState.Species.DRAGON,
                    "kargalgan", MonsterSocietyState.Species.ORC,
                    "esil_radiru", MonsterSocietyState.Species.DEMON,
                    "fire_fly", MonsterSocietyState.Species.INSECTOID,
                    "red_ants", MonsterSocietyState.Species.INSECTOID);
            UUID incident = UUID.randomUUID();
            var sourceSpecies = new HashMap<UUID,MonsterSocietyState.Species>();
            for (var entry : expected.entrySet()) {
                var key = ResourceLocation.fromNamespaceAndPath("sololeveling",entry.getKey());
                var type = BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElseThrow();
                var entity = type.create(f.level);
                helper.assertTrue(entity instanceof Mob, "The pinned native registry contains the real creature " + key);
                Mob mob = (Mob)entity; mob.setNoAi(true); mob.setNoGravity(true);
                mob.moveTo(f.origin.getX()+.5,f.origin.getY(),f.origin.getZ()+.5,0,0); f.entities.add(mob);
                helper.assertTrue(f.level.addFreshEntity(mob), "The actual native creature is admitted before its escape is observed");
                tag(mob,incident,7,f.origin); sourceSpecies.put(mob.getUUID(),entry.getValue());
                var member = f.saved.state().disasters().incident(incident).orElseThrow().members().stream()
                        .filter(row -> row.id().equals(mob.getUUID())).findFirst().orElseThrow();
                helper.assertTrue(member.species()==entry.getValue(),
                        "Native escape provenance classifies " + key + " as " + entry.getValue());
                mob.discard();
            }
            var restored = MonsterSocietySavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            var outbreak = restored.state().disasters().incident(incident).orElseThrow();
            helper.assertTrue(restored.healthy(f.level.getSeed()) && outbreak.tracked()==expected.size()
                            && outbreak.members().stream().allMatch(member -> member.species()==sourceSpecies.get(member.id()))
                            && restored.state().summary().population()==0,
                    "Each actual native species survives save/load with one source identity and no speculative abstract population");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeSsResponsePoolsLawfulGuildsAndKeepsNativeOutcomes(GameTestHelper helper) {
        traceFailures(helper);
        withRegionalTerrain(helper, () -> nativeSsResponseAfterLoaded(helper));
    }
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void requestedEmergencyReinforcementUsesNativeResponseAndLoadedTerrain(GameTestHelper helper){
        traceFailures(helper);
        withRegionalTerrain(helper,()->{
            try(var f=new Fixture(helper,true)){
                var countries=CountryServer.data(f.server).state();int origin=countries.countryAt(f.origin.getX(),f.origin.getZ());
                helper.assertTrue(origin>=0&&countries.config().countryCount()>=3,"Three native regional policies are available");
                int aid=(origin+1)%countries.config().countryCount(),closed=(origin+2)%countries.config().countryCount();
                f.configureAid(origin,aid,closed);f.floor();
                var local=f.team(origin,7,100);var lawful=f.team(aid,4,10_000);var forbidden=f.team(closed,7,100_000);
                UUID id=UUID.randomUUID();var mob=f.mob();tag(mob,id,7,f.origin);
                var ledger=f.saved.state().disasters();ledger.witness(id,f.level.getGameTime()/24_000L);
                helper.assertTrue(ledger.incident(id).orElseThrow().detected(),"Actual tagged escape has a reported incident");
                var nativeIncident=incident(id,f.origin,7,f.level.getGameTime());var view=(NativeMonsterIncident)nativeIncident;
                NativeMonsterGateBridge.beginResponse(f.server,view);NativeMonsterGateBridge.endResponse();
                try(var stranger=TestHunters.unawakened(helper)){
                    var request=new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                            com.huntersandgates.society.network.SocietyView.Page.ASSOCIATION,0,"incident_dispatch","outbreak-"+id,"0");
                    var denied=com.huntersandgates.monster.IncidentOperationsService.handle(stranger.player,request,0,0);
                    helper.assertTrue(!CountryServer.canEdit(stranger.player)&&denied.status().equals("denied")&&denied.rows().isEmpty()
                            &&NativeMonsterGateBridge.responseView(f.server,id).status()==com.huntersandgates.monster.EmergencyDispatchQueue.Status.READY,
                            "A non-owner cannot request dispatch or obtain live operations telemetry");
                    var cancel=new com.huntersandgates.society.network.SocietyNetwork.Request(3,0,
                            com.huntersandgates.society.network.SocietyView.Page.ASSOCIATION,0,"incident_cancel","outbreak-"+id,"0");
                    helper.assertTrue(com.huntersandgates.monster.IncidentOperationsService.handle(stranger.player,cancel,0,0).status().equals("denied"),
                            "A non-owner cannot cancel native emergency requests");
                    var read=new com.huntersandgates.society.network.SocietyNetwork.Request(2,0,
                            com.huntersandgates.society.network.SocietyView.Page.ASSOCIATION,0,"incident_live","outbreak-"+id,"0");
                    helper.assertTrue(com.huntersandgates.monster.IncidentOperationsService.handle(stranger.player,read,0,0).rows().isEmpty(),
                            "Non-owner live telemetry is unavailable");
                }
                int cx=Math.floorDiv(f.origin.getX(),16)*16+8,cz=Math.floorDiv(f.origin.getZ(),16)*16+8;
                var home=MonsterSocietyState.Region.atBlock(f.origin.getX(),f.origin.getZ());
                var terrain=com.huntersandgates.monster.IncidentOperationsService.sampleTerrain(f.level,cx,cz,java.util.Set.of(home));
                helper.assertTrue(!terrain.isEmpty()&&com.huntersandgates.monster.IncidentOperationsService.sampleTerrain(
                        f.level,cx,cz,java.util.Set.of()).isEmpty(),"Live terrain includes loaded reported regions only");
                for(var sample:terrain){
                    int x=cx+(sample.index()%11-5)*16,z=cz+(sample.index()/11-5)*16;
                    var chunk=f.level.getChunkSource().getChunkNow(Math.floorDiv(x,16),Math.floorDiv(z,16));
                    helper.assertTrue(chunk!=null&&MonsterSocietyState.Region.atBlock(x,z).equals(home)
                            &&sample.height()==chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x&15,z&15),
                            "Each displayed sample is an actual loaded native surface column");
                }
                helper.assertTrue(NativeMonsterGateBridge.requestReinforcement(f.server,id)&&!NativeMonsterGateBridge.requestReinforcement(f.server,id),
                        "The same reported incident accepts only one outstanding reinforcement request");
                invoke("ensureResponse",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,nativeIncident.getClass(),long.class},
                        f.server,f.society,nativeIncident,f.level.getGameTime());
                var observed=NativeMonsterGateBridge.responseView(f.server,id);
                helper.assertTrue(observed.status()==com.huntersandgates.monster.EmergencyDispatchQueue.Status.DISPATCHED&&observed.added()>0
                        &&view.hg$monsterResponders().containsAll(local.stream().map(p->p.hunterId).toList())
                        &&lawful.stream().anyMatch(p->view.hg$monsterResponders().contains(p.hunterId))
                        &&forbidden.stream().noneMatch(p->view.hg$monsterResponders().contains(p.hunterId))
                        &&observed.roster().size()==view.hg$monsterResponders().size()
                        &&view.hg$monsterResponders().size()<=NativeMonsterGateBridge.COALITION_LIMIT,
                        "A request is fulfilled through the real native roster and lawful coalition selection only");
                helper.assertTrue(!NativeMonsterGateBridge.requestReinforcement(f.server,id)
                        &&!NativeMonsterGateBridge.cancelReinforcement(f.server,id)
                        &&f.hunters.stream().allMatch(p->p.wins==0&&p.raids==0),
                        "Repeated commands neither duplicate teams nor create rewards");
            }
            helper.succeed();
        });
    }
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void requestedIndividualHunterUsesExactNativeIdentity(GameTestHelper helper){
        traceFailures(helper);
        withRegionalTerrain(helper,()->{
            try(var f=new Fixture(helper,true)){
                var countries=CountryServer.data(f.server).state();int origin=countries.countryAt(f.origin.getX(),f.origin.getZ());
                helper.assertTrue(origin>=0&&countries.config().countryCount()>=3,"Three native regional policies are available");
                int aid=(origin+1)%countries.config().countryCount(),closed=(origin+2)%countries.config().countryCount();
                f.configureAid(origin,aid,closed);f.floor();
                var local=f.team(origin,7,100);var lawful=f.team(aid,4,10_000);var forbidden=f.team(closed,7,100_000);
                UUID id=UUID.randomUUID();var mob=f.mob();tag(mob,id,7,f.origin);
                var ledger=f.saved.state().disasters();ledger.witness(id,f.level.getGameTime()/24_000L);
                var nativeIncident=incident(id,f.origin,7,f.level.getGameTime());var view=(NativeMonsterIncident)nativeIncident;
                NativeMonsterGateBridge.beginResponse(f.server,view);NativeMonsterGateBridge.endResponse();
                var choices=NativeMonsterGateBridge.reinforcementChoices(f.server,ledger.incident(id).orElseThrow());
                var selected=lawful.getFirst().hunterId;
                helper.assertTrue(choices.stream().anyMatch(c->c.id().equals(selected))
                        &&choices.stream().noneMatch(c->forbidden.stream().anyMatch(p->p.hunterId.equals(c.id()))),
                        "The picker contains available lawful identities, never a closed-border Hunter");
                helper.assertTrue(!NativeMonsterGateBridge.requestReinforcement(f.server,id,forbidden.getFirst().hunterId)
                        &&NativeMonsterGateBridge.requestReinforcement(f.server,id,selected),
                        "An exact lawful selection queues; a forbidden identity cannot");
                invoke("ensureResponse",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,nativeIncident.getClass(),long.class},
                        f.server,f.society,nativeIncident,f.level.getGameTime());
                var receipt=NativeMonsterGateBridge.responseView(f.server,id);
                helper.assertTrue(receipt.status()==com.huntersandgates.monster.EmergencyDispatchQueue.Status.DISPATCHED&&receipt.added()==1
                        &&view.hg$monsterResponders().contains(selected)
                        &&lawful.stream().filter(p->!p.hunterId.equals(selected)).noneMatch(p->view.hg$monsterResponders().contains(p.hunterId))
                        &&forbidden.stream().noneMatch(p->view.hg$monsterResponders().contains(p.hunterId)),
                        "The confirmed individual request appends exactly the selected lawful native identity, without substitutions");
                helper.assertTrue(f.hunters.stream().allMatch(p->p.wins==0&&p.raids==0),"Assignment grants no fabricated outcome");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeRecallPreservesActualInjuryAndHistoricalSettlement(GameTestHelper helper){
        traceFailures(helper);
        withRegionalTerrain(helper,()->{
            try(var f=new Fixture(helper,true);var observer=TestHunters.unawakened(helper)){
                f.floor();
                int country=CountryServer.data(f.server).state().countryAt(f.origin.getX(),f.origin.getZ());
                helper.assertTrue(country>=0,"Real regional policy is available");
                var team=f.team(country,7,10_000);
                observer.player.moveTo(f.origin.getX()+2.5,f.origin.getY(),f.origin.getZ()+2.5,0,0);
                f.level.addNewPlayer(observer.player);
                UUID id=UUID.randomUUID();var mob=f.mob();tag(mob,id,7,f.origin);
                var ledger=f.saved.state().disasters();ledger.witness(id,f.level.getGameTime()/24_000L);
                var nativeIncident=incident(id,f.origin,7,f.level.getGameTime());var view=(NativeMonsterIncident)nativeIncident;
                invoke("ensureResponse",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,nativeIncident.getClass(),long.class},
                        f.server,f.society,nativeIncident,f.level.getGameTime());
                invoke("ensureOperationRecord",new Class<?>[]{HunterSocietySavedData.class,nativeIncident.getClass()},f.society,nativeIncident);
                var eligible=com.huntersandgates.monster.NativeWithdrawalService.recallable(f.server,id,
                        NativeMonsterGateBridge.responseView(f.server,id).roster());
                var wounded=team.getFirst();
                helper.assertTrue(eligible.contains(wounded.hunterId)&&!eligible.isEmpty(),"Actual native roster has loaded responders to withdraw; "+f.responderDiagnostic(id));
                var body=(net.solocraft.entity.HunterEntity)f.level.getEntity(wounded.presenceEntityId);
                helper.assertTrue(body!=null&&body.isAlive(),"Recall target is a real living native body");
                body.setHealth(body.getMaxHealth()*.5f);UUID bodyId=body.getUUID();
                var forged=new com.huntersandgates.society.network.SocietyNetwork.Request(1,0,
                        com.huntersandgates.society.network.SocietyView.Page.ASSOCIATION,0,"incident_recall","outbreak-"+id,"0");
                helper.assertTrue(com.huntersandgates.monster.IncidentOperationsService.handle(observer.player,forged,0,0).status().equals("denied"),
                        "A non-owner cannot withdraw a native response");
                helper.assertTrue(NativeMonsterGateBridge.requestWithdrawal(f.server,id)&&!NativeMonsterGateBridge.requestWithdrawal(f.server,id),
                        "One actual frozen withdrawal request is accepted, duplicate is refused");
                invoke("driveCombat",new Class<?>[]{MinecraftServer.class,ServerLevel.class,HunterSocietySavedData.class,nativeIncident.getClass(),List.class},
                        f.server,f.level,f.society,nativeIncident,List.of(mob));
                var receipt=NativeMonsterGateBridge.responseView(f.server,id);
                var held=com.huntersandgates.monster.NativeWithdrawalService.reservation(wounded);
                helper.assertTrue(receipt.status()==com.huntersandgates.monster.EmergencyDispatchQueue.Status.WITHDRAWN
                        &&receipt.withdrawn()==eligible.size()&&held!=null&&held.incident().equals(id)&&Math.abs(held.healthRatio()-.5)<.001
                        &&f.level.getEntity(bodyId)==null&&!wounded.isAvailable()&&!wounded.isOperationallyIdle()
                        &&!HunterPresenceManager.canMaterialize(wounded)&&wounded.presenceGroupId==null
                        &&!view.hg$monsterResponders().contains(wounded.hunterId)
                        &&view.hg$monsterHistoricalResponders().contains(wounded.hunterId)&&wounded.wins==0&&wounded.raids==0,
                        "Recall releases the physical body through the native owner while conserving injury evidence and historical participation");
                var decoded=SocietyHunterProfile.load(wounded.save());
                helper.assertTrue(held.equals(com.huntersandgates.monster.NativeWithdrawalService.reservation(decoded))
                        &&!decoded.isAvailable()&&!HunterPresenceManager.canMaterialize(decoded),
                        "Native profile save/load retains withdrawal and prevents an early new assignment");
                var rebuilt=(NativeMonsterIncident)incident(id,f.origin,7,f.level.getGameTime());
                com.huntersandgates.monster.NativeWithdrawalService.restoreHistory(f.server,f.society,rebuilt);
                helper.assertTrue(rebuilt.hg$monsterHistoricalResponders().contains(wounded.hunterId)
                        &&!rebuilt.hg$monsterResponders().contains(wounded.hunterId),
                        "Reconstructed incident retains held historical identity without redeploying it");
                resolve(f,nativeIncident);
                helper.assertTrue(!view.hg$monsterResolved()&&wounded.wins==0,"Recall is not clearance and does not award victory");
                mob.kill();NativeMonsterGateBridge.tick(f.server);
                resolve(f,nativeIncident);resolve(f,nativeIncident);
                helper.assertTrue(view.hg$monsterResolved()&&wounded.wins==1&&wounded.raids==1
                        &&wounded.status==HunterLifeStatus.INJURED&&wounded.injuryDaysRemaining>0
                        &&com.huntersandgates.monster.NativeWithdrawalService.held(wounded),
                        "Actual native clearance settles recalled Hunter's measured wound and participation exactly once");
                invoke("releaseResponders",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,nativeIncident.getClass()},
                        f.server,f.society,nativeIncident);
                helper.assertTrue(!com.huntersandgates.monster.NativeWithdrawalService.held(wounded)
                        &&wounded.status==HunterLifeStatus.INJURED&&wounded.injuryDaysRemaining>0
                        &&wounded.operationalState==HunterOperationalState.RECOVERING&&wounded.wins==1,
                        "The native release lifecycle ends the hold without healing the wound or paying again");
            }
            helper.succeed();
        });
    }

    private static void nativeSsResponseAfterLoaded(GameTestHelper helper) {
        try (var f = new Fixture(helper,true);var caller=TestHunters.unawakened(helper)) {
            var countries = CountryServer.data(f.server).state(); int origin = countries.countryAt(f.origin.getX(),f.origin.getZ());
            helper.assertTrue(origin >= 0 && countries.config().countryCount() >= 3, "Three native regional policies are available");
            int aid = (origin+1)%countries.config().countryCount(), closed = (origin+2)%countries.config().countryCount();
            f.configureAid(origin, aid, closed); f.floor();
            List<SocietyHunterProfile> local = f.team(origin, 7, 100);
            List<SocietyHunterProfile> lawful = f.team(aid, 4, 10_000);
            List<SocietyHunterProfile> forbidden = f.team(closed, 7, 100_000);
            UUID id = UUID.randomUUID(); Mob mob = f.mob();
            caller.player.setPos(f.origin.getX()+3.5,f.origin.getY()+.5,f.origin.getZ()+.5);
            mob.setTarget(caller.player);
            helper.assertTrue(HunterRescueRequests.quote(caller.player)==null,"An ordinary untagged native mob cannot fabricate a gate-break SOS");
            tag(mob,id,7,f.origin);
            var rescue=HunterRescueRequests.quote(caller.player);
            helper.assertTrue(rescue!=null&&rescue.incident().equals(id)&&rescue.threat().equals(mob.getUUID())
                    &&HunterRescueRequests.request(caller.player,rescue),"Actual witnessed targeted escape authorizes one Hunter SOS");
            helper.assertTrue(!HunterRescueRequests.request(caller.player,rescue)&&HunterRescueRequests.pending(caller.player)!=null,
                    "Repeating the same request does not allocate an extra request or responder");
            Object nativeIncident = incident(id,f.origin,7,f.level.getGameTime());
            invoke("ensureResponse", new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,
                    nativeIncident.getClass(),long.class}, f.server,f.society,nativeIncident,f.level.getGameTime());
            invoke("ensureOperationRecord",new Class<?>[]{HunterSocietySavedData.class,nativeIncident.getClass()},f.society,nativeIncident);
            var view = (NativeMonsterIncident)nativeIncident;
            helper.assertTrue(view.hg$monsterResponders().containsAll(local.stream().map(p->p.hunterId).toList())
                            && lawful.stream().anyMatch(p->view.hg$monsterResponders().contains(p.hunterId))
                            && forbidden.stream().noneMatch(p->view.hg$monsterResponders().contains(p.hunterId))
                            && view.hg$monsterResponders().size() <= NativeMonsterGateBridge.COALITION_LIMIT,
                    "The real native chooser retains its local unit and admits existing allied profiles while excluding stronger closed-border guilds");
            int roster = view.hg$monsterResponders().size();
            var personal=HunterRescueRequests.pending(caller.player);
            helper.assertTrue(personal!=null&&personal.acknowledged()&&personal.assigned()==roster,
                    "SOS reports the actual native selected roster, not a fabricated assignment");
            helper.assertTrue(HunterRescueRequests.cancel(caller.player,personal.id())
                    &&view.hg$monsterResponders().size()==roster&&HunterRescueRequests.pending(caller.player)==null,
                    "Cancelling personal priority does not cancel the public native response");
            invoke("ensureResponse", new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,
                    nativeIncident.getClass(),long.class}, f.server,f.society,nativeIncident,f.level.getGameTime());
            helper.assertTrue(view.hg$monsterResponders().size() == roster
                            && f.hunters.stream().allMatch(p->p.wins==0 && p.raids==0),
                    "Repeated dispatch cannot duplicate native identities or award fabricated combat success");
            mob.kill(); NativeMonsterGateBridge.tick(f.server);
            resolve(f,nativeIncident); resolve(f,nativeIncident);
            for (SocietyHunterProfile p : f.hunters) {
                boolean sent = view.hg$monsterHistoricalResponders().contains(p.hunterId);
                helper.assertTrue(p.wins == (sent?1:0) && p.raids == (sent?1:0),
                        "The original native completion alone settles each participating hunter exactly once");
            }
            var nativeResults = f.hunters.stream().map(SocietyHunterProfile::save).toList();
            var checkpoint = MonsterSocietySavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            helper.assertTrue(checkpoint.healthy(f.level.getSeed()),"The proven native result checkpoint decodes before a reload replay");
            f.cache.put(f.server,checkpoint);
            Object rebuilt = incident(id,f.origin,7,f.level.getGameTime());
            invoke("recoverResponderIds",new Class<?>[]{HunterSocietySavedData.class,rebuilt.getClass()},f.society,rebuilt);
            invoke("ensureResponse",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,rebuilt.getClass(),long.class},
                    f.server,f.society,rebuilt,f.level.getGameTime());
            invoke("maybeAddRareCanonResponder",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,rebuilt.getClass(),long.class},
                    f.server,f.society,rebuilt,f.level.getGameTime());
            invoke("ensureOperationRecord",new Class<?>[]{HunterSocietySavedData.class,rebuilt.getClass()},f.society,rebuilt);
            resolve(f,rebuilt); resolve(f,rebuilt);
            var records = f.society.operationHistory().stream().filter(record -> id.equals(record.gateId)&&"GATE_BREAK".equals(record.type)).toList();
            helper.assertTrue(((NativeMonsterIncident)rebuilt).hg$monsterResolved()
                            && f.hunters.stream().map(SocietyHunterProfile::save).toList().equals(nativeResults)
                            && records.size()==1 && "SUCCESS".equals(records.getFirst().outcome),
                    "A reconstructed native incident restores its already observed resolution and normal release lifecycle without redispatch, duplicate operations or a second reward");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeSurvivorsBuildOneNestAndRealCoreDeathAllowsOneNativeClear(GameTestHelper helper) {
        traceFailures(helper);
        withRegionalTerrain(helper, () -> nativeSurvivorsAfterLoaded(helper));
    }
    private static void nativeSurvivorsAfterLoaded(GameTestHelper helper) {
        try (var f = new Fixture(helper,true); var observer = TestHunters.unawakened(helper)) {
            f.floor(); UUID id=UUID.randomUUID(); var originals=new ArrayList<Mob>();
            for(int i=0;i<9;i++){var mob=f.mob();tag(mob,id,7,f.origin);originals.add(mob);}
            var state=f.saved.state();var home=MonsterSocietyState.Region.atBlock(f.origin.getX(),f.origin.getZ());
            helper.assertTrue(state.disasters().incident(id).orElseThrow().tracked()==9 && state.summary().population()==0,
                    "Nine actually spawned native escapees begin as nine tracked bodies, with no duplicate abstract colony");
            long start=f.level.getGameTime()/24_000L;f.day(start+2);
            for(var mob:originals) {
                String eligibility = "health="+mob.getHealth()+"/"+mob.getMaxHealth()+" target="+mob.getTarget()
                        +" hurt="+mob.hurtTime+" admitted="+(f.level.getEntity(mob.getUUID())==mob)
                        +" nearbyPlayers="+f.level.players().stream().filter(player -> player.distanceToSqr(mob)<=48*48).count()
                        +" completedDay="+state.completedDay()+" transferDay="+(start+2);
                helper.assertTrue(adoptAtDay(f.level,mob,id,start+2) && mob.isRemoved(),
                        "Each verified idle survivor transfers through the real server handoff and retires its original entity: "+eligibility);
            }
            helper.assertTrue(state.summary().population()==9 && state.disasters().incident(id).orElseThrow().tracked()==0,
                    "The gate-backed founding census contains exactly the nine original survivors");
            for(long day=start+3;day<=start+40 && state.settlement(home).isEmpty();day++)f.day(day);
            helper.assertTrue(state.settlement(home).isPresent() && state.colony(home).orElseThrow().guards()>0,
                    "Fed native survivors earn development and a settlement through the real bounded ecology scheduler");
            observer.player.moveTo(f.origin.getX()+2.5,f.origin.getY(),f.origin.getZ()+2.5,0,0);
            f.level.addNewPlayer(observer.player);
            MonsterSettlementEntity core=(MonsterSettlementEntity)admit("admitCore",observer.player,f.saved,home,f.origin);
            MonsterGuardEntity guard=(MonsterGuardEntity)admit("admitGuard",observer.player,f.saved,home,f.origin);
            helper.assertTrue(core!=null && guard!=null && f.level.getEntity(core.getUUID())==core
                            && f.level.getEntity(guard.getUUID())==guard && core.getPersistentData().getUUID(NativeMonsterGateBridge.INCIDENT).equals(id)
                            && guard.getPersistentData().getUUID(NativeMonsterGateBridge.INCIDENT).equals(id),
                    "Automatic native runtime admission creates the actual registered nest and a conserved leased defender with their original gate provenance");
            f.entities.add(core);f.entities.add(guard);guard.setNoAi(true);
            int before=state.totalRegionPopulation(home);
            int country=CountryServer.data(f.server).state().countryAt(f.origin.getX(),f.origin.getZ());
            helper.assertTrue(country>=0,"The real breach has a known regional response policy");
            var responders=f.team(country,7,10_000);
            Object nativeIncident=incident(id,f.origin,7,f.level.getGameTime());
            invoke("ensureResponse",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,nativeIncident.getClass(),long.class},
                    f.server,f.society,nativeIncident,f.level.getGameTime());
            invoke("ensureOperationRecord",new Class<?>[]{HunterSocietySavedData.class,nativeIncident.getClass()},f.society,nativeIncident);
            var view=(NativeMonsterIncident)nativeIncident;
            helper.assertTrue(view.hg$monsterResponders().containsAll(responders.stream().map(p->p.hunterId).toList()),
                    "The actual native gate owner deploys its existing local Hunter profiles against the physical infestation");
            helper.assertTrue(responders.stream().allMatch(p->p.presenceEntityId!=null
                            && f.level.getEntity(p.presenceEntityId) instanceof net.solocraft.entity.HunterEntity),
                    "The native responders materialize as their actual registered Hunter entities near the live observer; "+f.responderDiagnostic(id));
            var actualHunter=(net.solocraft.entity.HunterEntity)f.level.getEntity(responders.getFirst().presenceEntityId);
            var tracked=com.huntersandgates.monster.IncidentOperationsService.loadedResponders(f.level,f.society,id,
                    NativeMonsterGateBridge.responseView(f.server,id).roster());
            helper.assertTrue(tracked.contains(new com.huntersandgates.society.network.IncidentOperationsView.Responder(
                    actualHunter.blockPosition().getX(),actualHunter.blockPosition().getZ()))
                    &&com.huntersandgates.monster.IncidentOperationsService.loadedResponders(f.level,f.society,UUID.randomUUID(),
                    NativeMonsterGateBridge.responseView(f.server,id).roster()).isEmpty(),
                    "Live tracking comes from actual physical native responder identity and matching incident");
            invoke("driveCombat",new Class<?>[]{MinecraftServer.class,ServerLevel.class,HunterSocietySavedData.class,nativeIncident.getClass(),List.class},
                    f.server,f.level,f.society,nativeIncident,List.of(core));
            helper.assertTrue(actualHunter.getTarget()==core
                            && com.nexshey.huntersociety.combat.HunterThreatRules.isHostile(actualHunter,core),
                    "The real native combat dispatcher and hostility rule both accept the physical colony core as a combat target");
            resolve(f,nativeIncident);
            helper.assertTrue(!view.hg$monsterResolved() && responders.stream().allMatch(p->p.wins==0),
                    "No native victory is awarded while a real colony core and leased defender still exist");
            core.setHealth(1);core.hurt(f.level.damageSources().mobAttack(actualHunter),100_000);
            helper.assertTrue(core.confirmedDead() && MonsterGuardRuntime.synchronizeCore(state,core),
                    "Actual accepted native damage destroys and synchronizes the colony's one existing leader");
            helper.assertTrue(state.colony(home).orElseThrow().extinct() && state.totalRegionPopulation(home)==1
                            && !MonsterSocietyServer.canResolveIncident(f.server,id),
                    "The destroyed core cannot clear an outstanding living defender lease");
            helper.assertTrue(guard.isAlive() && MonsterGuardRuntime.finish(state,guard)
                            && !MonsterGuardRuntime.finish(state,guard),
                    "Releasing the surviving physical defender settles its conserved lease once");
            guard.discard();NativeMonsterGateBridge.tick(f.server);
            helper.assertTrue(state.dispersedSurvivors()==before-1 && state.totalRegionPopulation(home)==0
                            && state.disasters().incident(id).orElseThrow().confirmedLosses()==1,
                    "Only the actually killed core is a confirmed loss; every other inhabitant is retained as a dispersed survivor");
            resolve(f,nativeIncident);resolve(f,nativeIncident);
            state.disasters().refresh(state,state.completedDay());
            var records=f.society.operationHistory().stream().filter(record->id.equals(record.gateId)&&"GATE_BREAK".equals(record.type)).toList();
            helper.assertTrue(view.hg$monsterResolved() && responders.stream().allMatch(p->p.wins==1 && p.raids==1)
                            && records.size()==1 && "SUCCESS".equals(records.getFirst().outcome),
                    "The original native completion produces exactly one operation result and one outcome per native responder");
            var restored=MonsterSocietySavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            helper.assertTrue(restored.healthy(f.level.getSeed()) && restored.state().dispersedSurvivors()==before-1
                            && restored.state().disasters().incident(id).orElseThrow().nativeResolved()
                            && restored.state().disasters().incident(id).orElseThrow().confirmedLosses()==1,
                    "The native checkpoint preserves the complete escape, adoption, nest destruction, survivor and actual resolution chain");
        }
        helper.succeed();
    }

    private static BlockPos regionalOrigin(GameTestHelper helper) {
        var city = CountryServer.data(helper.getLevel().getServer()).state().country(0).cities().getFirst();
        return new BlockPos(city.x(),helper.absolutePos(new BlockPos(2,8,2)).getY(),city.z());
    }
    private static void traceFailures(GameTestHelper helper) {
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info,GameTestRunner runner) {}
            public void testFailed(GameTestInfo info,GameTestRunner runner) {
                com.mojang.logging.LogUtils.getLogger().error("Native monster gate test failed: "+info.getTestName(),info.getError());
            }
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner) {}
        });
    }
    private static void withRegionalTerrain(GameTestHelper helper,Runnable task) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        var level = helper.getLevel(); var origin = regionalOrigin(helper); UUID token = UUID.randomUUID();
        var chunks = new ArrayList<ChunkPos>();
        for (int cx=(origin.getX()-12)>>4;cx<=(origin.getX()+12)>>4;cx++)
            for (int cz=(origin.getZ()-12)>>4;cz<=(origin.getZ()+12)>>4;cz++) {
                var chunk = new ChunkPos(cx,cz); chunks.add(chunk);
                level.getChunkSource().addRegionTicket(REGIONAL_TERRAIN,chunk,2,token,true);
            }
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close() {
                if (closed) return; closed = true;
                for (var chunk : chunks) level.getChunkSource().removeRegionTicket(REGIONAL_TERRAIN,chunk,2,token,true);
            }
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info,GameTestRunner runner) { close(); }
            public void testFailed(GameTestInfo info,GameTestRunner runner) { close(); }
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner) { close(); }
        });
        // Keep server ticking while this tiny disposable fixture area loads; replace no shared state during the wait.
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(MonsterTerrain.loadedArea(level,origin,12),"The scoped regional response fixture has loaded terrain");
            for (var chunk : chunks) helper.assertTrue(level.isPositionEntityTicking(chunk.getWorldPosition()),
                    "The regional fixture's entity sections are authoritative before native creatures join");
        }).thenExecute(task);
    }

    private static Object admit(String name,ServerPlayer player,MonsterSocietySavedData saved,MonsterSocietyState.Region home,BlockPos origin){
        try{
            var method=MonsterGuardRuntime.class.getDeclaredMethod(name,ServerPlayer.class,MonsterSocietySavedData.class,
                    MonsterSocietyState.Region.class,BlockPos.class,boolean.class);method.setAccessible(true);
            return method.invoke(null,player,saved,home,origin,true);
        }catch(ReflectiveOperationException e){throw new AssertionError("Physical admission seam changed",e);}
    }
    private static boolean adoptAtDay(ServerLevel level,Mob mob,UUID incident,long day){
        try{
            var method=MonsterSocietyServer.class.getDeclaredMethod("tryAdoptEscapeAt",ServerLevel.class,Mob.class,UUID.class,long.class);
            method.setAccessible(true);return (boolean)method.invoke(null,level,mob,incident,day);
        }catch(ReflectiveOperationException e){throw new AssertionError("Guarded native survivor handoff changed",e);}
    }

    private static void tag(Mob mob, UUID incident, int rank, BlockPos origin) {
        invoke("tagEscapedMob",new Class<?>[]{Mob.class,UUID.class,int.class,String.class,BlockPos.class},
                mob,incident,rank,"HG native escape",origin);
    }
    private static Object incident(UUID id, BlockPos origin, int rank, long tick) {
        try {
            Class<?> type = Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager$Incident");
            var ctor = type.getDeclaredConstructor(UUID.class,UUID.class,BlockPos.class,int.class,String.class,long.class);
            ctor.setAccessible(true); return ctor.newInstance(id,id,origin,rank,"HG native escape",tick);
        } catch (ReflectiveOperationException e) { throw new AssertionError("Pinned native incident API changed",e); }
    }
    private static void resolve(Fixture f,Object incident) {
        invoke("resolveIncident",new Class<?>[]{MinecraftServer.class,HunterSocietySavedData.class,incident.getClass(),long.class},
                f.server,f.society,incident,f.level.getGameTime());
    }
    private static Object invoke(String name,Class<?>[] types,Object...args) {
        try { Method method=GateBreakResponseManager.class.getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(null,args); }
        catch (ReflectiveOperationException e) { throw new AssertionError("Pinned native method changed: "+name,e); }
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final ServerLevel level;
        final BlockPos origin;
        final HunterSocietySavedData society;
        final GuildSavedData guilds;
        final MonsterSocietySavedData saved, previous;
        final Map<MinecraftServer,MonsterSocietySavedData> cache;
        final boolean cached;
        final List<Entity> entities=new ArrayList<>();
        final List<SocietyHunterProfile> hunters=new ArrayList<>();
        final List<GuildData> createdGuilds=new ArrayList<>();
        final Map<SocietyGuildProfile,Integer> paused=new LinkedHashMap<>();
        final Map<Integer,CountryModel.Policy> policies=new HashMap<>();
        final Map<List<Integer>,CountryModel.Relation> relations=new HashMap<>();
        final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        Fixture(GameTestHelper helper) { this(helper,false); }
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper,boolean regional) {
            this.helper=helper;NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            server=helper.getLevel().getServer();level=server.overworld();
            BlockPos testPosition=helper.absolutePos(new BlockPos(2,8,2));
            if(regional){
                testPosition=regionalOrigin(helper);
                helper.assertTrue(MonsterTerrain.loadedArea(level,testPosition,12),"Regional fixtures are entered only after their asynchronous terrain wait");
            }
            origin=testPosition;
            society=HunterSocietySavedData.get(level);guilds=GuildSavedData.get(level);
            for(var profile:society.allProfiles()){paused.put(profile,profile.recoveryDaysRemaining);profile.recoveryDaysRemaining=1;}
            try { Field field=MonsterSocietyServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
                cache=(Map<MinecraftServer,MonsterSocietySavedData>)field.get(null);
            } catch(ReflectiveOperationException e){throw new AssertionError(e);}
            cached=cache.containsKey(server);previous=cache.get(server);
            saved=new MonsterSocietySavedData(new MonsterSocietyState(level.getSeed(),level.getGameTime()/24_000L));cache.put(server,saved);
        }
        Mob mob(){
            Mob mob=SololevelingModEntities.GOBLIN_CLUB.get().create(level);mob.setNoAi(true);mob.setNoGravity(true);
            mob.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0);entities.add(mob);
            helper.assertTrue(level.addFreshEntity(mob) && level.getEntity(mob.getUUID())==mob,
                    "Registered native goblin is admitted to the actual level entity lookup before native provenance is recorded");return mob;
        }
        List<SocietyHunterProfile> team(int country,int size,long power){
            var state=CountryServer.data(server).state();
            var guild=guilds.createGuild("HG monster aid "+UUID.randomUUID(),UUID.randomUUID(),"HG test");createdGuilds.add(guild);
            society.putProfile(new SocietyGuildProfile(guild.id,"hg_monster_response",GuildStrategy.BALANCED,1000000,50));state.registerGuild(guild.id,country);
            var result=new ArrayList<SocietyHunterProfile>();
            for(int i=0;i<size;i++){
                var p=new SocietyHunterProfile(UUID.randomUUID(),guild.id,"HG emergency hunter","S",i%3==0?"Healer":"Fighter");
                p.level=65;p.awakeningPower=power;p.powerCeiling=power*2;p.potential=50;
                p.status=HunterLifeStatus.ACTIVE;p.operationalState=HunterOperationalState.IDLE;
                society.putHunterProfile(p);NativeSocietyGrowthBridge.enroll(p);p.power=power;
                var row=new GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass);row.status="idle";
                guild.hunters.add(row);guild.teams.getFirst().memberIds.add(p.hunterId);result.add(p);hunters.add(p);
            }
            return result;
        }
        /** Read-only bounded owner observations at the unchanged assertion.
         * No presence, travel, profile, readiness or terrain is created here. */
        String responderDiagnostic(UUID incident){
            var city=com.huntersandgates.society.SocietyServices.publishedCityState(server).orElse(null);
            var plan=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(level).orElse(null);
            var rows=new ArrayList<String>();
            for(var p:hunters.stream().limit(16).toList()){
                var body=p.presenceEntityId==null?null:level.getEntity(p.presenceEntityId);
                var journey=city==null?null:city.hunterJourney(p.hunterId);
                rows.add("hunter="+p.hunterId+",available="+p.isAvailable()+",status="+p.status+",operation="+p.operationalState
                        +",group="+p.presenceGroupId+",anchored="+p.presenceAnchored
                        +",anchor="+p.presenceX+","+p.presenceY+","+p.presenceZ+",entity="+p.presenceEntityId
                        +",loaded_body="+(body==null?null:BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()))
                        +",journey="+(journey==null?null:journey.stage())+",journey_operation="+(journey==null?null:journey.operation())
                        +",journey_origin="+(journey==null?null:journey.origin())+",journey_destination="+(journey==null?null:journey.destination()));
            }
            return "incident="+incident+" origin="+origin+" plan="+(plan==null?null:plan.fingerprint())
                    +" city="+(city==null?null:city.infrastructureFingerprint())+" roster="+rows;
        }
        void configureAid(int origin,int aid,int closed){
            var state=CountryServer.data(server).state();
            for(int id:new int[]{origin,aid,closed}){var country=state.country(id);policies.put(id,country.policy());
                state.edit(id,country.name(),country.cities().getFirst().name(),new CountryModel.Policy(CountryModel.BorderPolicy.OPEN,true,true));}
            relations.put(List.of(origin,aid),state.relation(origin,aid));relations.put(List.of(origin,closed),state.relation(origin,closed));
            state.diplomacy(origin,aid,CountryModel.Relation.COOPERATIVE);state.diplomacy(origin,closed,CountryModel.Relation.CLOSED);
        }
        void floor(){
            for(int x=-9;x<=9;x++)for(int z=-9;z<=9;z++)for(int y=-1;y<=2;y++){
                var pos=origin.offset(x,y,z);if(!level.hasChunkAt(pos))continue;blocks.put(pos,level.getBlockState(pos));
                level.setBlock(pos,y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
        }
        void day(long day){
            int budget=100_000;
            while(saved.state().completedDay()<day && budget-->0)saved.state().advance(day,32);
            helper.assertTrue(saved.state().completedDay()==day,"The isolated ecology consumes its complete deterministic day budget");
        }
        @Override public void close(){
            for(var entity:entities)entity.discard();NativeMonsterGateBridge.stopped(server);MonsterGuardRuntime.stopped(server);
            if(cached)cache.put(server,previous);else cache.remove(server);
            for(var p:hunters){HunterPresenceManager.clearProfile(server,p);society.allHunterProfiles().removeIf(v->v.hunterId.equals(p.hunterId));}
            for(var guild:createdGuilds){society.removeProfile(guild.id);society.removeGuildEconomyAccount(guild.id);guilds.deleteGuild(guild.id);}
            paused.forEach((p,days)->p.recoveryDaysRemaining=days);
            var state=CountryServer.data(server).state();policies.forEach((id,policy)->{var country=state.country(id);state.edit(id,country.name(),country.cities().getFirst().name(),policy);});
            relations.forEach((pair,relation)->state.diplomacy(pair.getFirst(),pair.getLast(),relation));
            blocks.forEach((pos,block)->level.setBlock(pos,block,3));
            society.setDirty();guilds.markDirty();CountryServer.data(server).setDirty();
        }
    }
}
