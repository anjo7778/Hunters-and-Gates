package com.huntersandgates.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Reply;
import com.huntersandgates.city.ui.CityTerminalNetwork.Request;
import com.huntersandgates.city.ui.CityTerminalNetwork.Section;
import com.huntersandgates.city.ui.CityTerminalNetwork.Snapshot;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native paid-session and terminal-admission regression coverage. Requests use
 * the registered handler's server entry point and both payload codecs, without
 * claiming packet delivery. Saved-reservation and secondary-level inputs are
 * explicit controls, not process-restart or dimension-travel evidence. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyTrainingTerminalGameTests {
    private static final String BATCH="society_training_terminal";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void trainingTerminalPaidLatePageSessionKeepsEmergencyStopAndCleansNativeTarget(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var activation=new Activation(fixture.level);var actor=TestHunters.awakened(helper);
            var cleanup=new SessionCleanup(actor.player)) {
            prepare(fixture,actor);long publicGold=fixture.state.publicBalance(0);
            double gravity=actor.player.getAttributeValue(Attributes.GRAVITY);
            var page=read(helper,actor.player,fixture.training.id(),1,16384).snapshot();
            var practice=action(page,"train",CityLifeState.Equipment.POWER_TEST.name());
            var grade=CityLifeState.Grade.valueOf(practice.value());long fee=20+grade.ordinal()*10L;
            helper.assertTrue(page.offset()>0&&page.offset()==page.total()-1,
                    "The paid session is selected from the actual final difficulty page, retaining its nonzero offset");
            var started=submit(helper,actor.player,new Request(2,page.facility(),Section.TRAINING,page.offset(),
                    practice.verb(),practice.target(),practice.value(),page.revision()));
            activePage(helper,started,fixture.training.id());assertNativeArena(helper,fixture,actor.player);
            var reservation=fixture.state.trainingSessions().iterator().next();
            var arena=arena(fixture);var arenaPosition=actor.player.position();
            var targets=fixture.level.getEntitiesOfClass(Husk.class,arena.bounds(),
                    target->target.getPersistentData().getBoolean(TrainingService.SIMULATION)
                            &&target.getPersistentData().hasUUID(TrainingService.OWNER)
                            &&target.getPersistentData().getUUID(TrainingService.OWNER).equals(actor.player.getUUID()));
            helper.assertTrue(targets.size()==1&&fixture.state.trainingSessions().size()==1&&reservation.actor().equals(actor.player.getUUID())
                            &&reservation.facility().equals(fixture.training.id())&&reservation.scenario()==CityLifeState.Equipment.POWER_TEST
                            &&reservation.grade()==grade&&PlayerGuildFunds.balance(actor.player)==1_000-fee
                            &&fixture.state.publicBalance(0)==publicGold+fee&&fixture.state.reports().isEmpty(),
                    "The terminal starts one original paid reservation, native simulation target and exact public fee settlement");
            var target=targets.getFirst();var saved=CityLifeCodec.encode(fixture.state);
            var refreshed=read(helper,actor.player,fixture.training.id(),3,page.offset());
            activePage(helper,refreshed,fixture.training.id());
            helper.assertTrue(saved.equals(CityLifeCodec.encode(fixture.state))&&actor.player.position().equals(arenaPosition)
                            &&PlayerGuildFunds.balance(actor.player)==1_000-fee,
                    "The same participant can read the live session outside normal terminal range without another fee or move");
            var stop=action(refreshed.snapshot(),"stop_training","");
            var stopRequest=new Request(4,fixture.training.id(),Section.TRAINING,page.offset(),stop.verb(),stop.target(),stop.value(),refreshed.snapshot().revision());
            var stopped=submit(helper,actor.player,stopRequest);
            helper.assertTrue(stopped!=null&&stopped.snapshot().message().contains("stopped safely")&&target.isRemoved()
                            &&fixture.level.getEntitiesOfClass(ItemEntity.class,arena.bounds()).isEmpty(),
                    "The admitted remote Stop uses the original cleanup owner to remove the actual target without loot");
            stoppedOnce(helper,fixture,actor,fee,publicGold,gravity,reservation.id());
            var completed=CityLifeCodec.encode(fixture.state);
            helper.assertTrue(submit(helper,actor.player,stopRequest)==null,
                    "Replaying the same request remains rejected by the original request budget");
            var repeated=submit(helper,actor.player,new Request(5,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
            helper.assertTrue(repeated!=null&&repeated.snapshot().message().contains("no active training session")
                            &&completed.equals(CityLifeCodec.encode(fixture.state)),
                    "A fresh Stop at the exit reports the ended session without a second report, fee or reward");
            // Explicit position input checks ended-session authorization; the real start and exit above supply the movement evidence.
            actor.player.setPos(arenaPosition);
            denied(helper,actor.player,new Request(6,fixture.training.id(),Section.TRAINING,16384,"read","","",0));
            denied(helper,actor.player,new Request(7,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
            helper.assertTrue(completed.equals(CityLifeCodec.encode(fixture.state))&&PlayerGuildFunds.balance(actor.player)==1_000-fee,
                    "An ended session cannot retain the remote exception or mutate its recorded outcome");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void trainingTerminalGravityControlsRejectOtherActorsFacilitiesAndRemotePurchases(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.ACADEMY);
            var activation=new Activation(fixture.level);var actor=TestHunters.awakened(helper);
            var stranger=TestHunters.awakened(helper);var cleanup=new SessionCleanup(actor.player)) {
            prepare(fixture,actor);long publicGold=fixture.state.publicBalance(0);
            double gravity=actor.player.getAttributeValue(Attributes.GRAVITY);startGravity(helper,fixture,actor.player);
            helper.assertTrue(actor.player.getAttributeValue(Attributes.GRAVITY)>gravity,
                    "The admitted paid gravity scenario changes the participant's native movement attribute");
            var reservation=fixture.state.trainingSessions().iterator().next();var saved=CityLifeCodec.encode(fixture.state);
            stranger.state().golds=1_000;stranger.player.setPos(actor.player.position());
            denied(helper,stranger.player,new Request(1,fixture.training.id(),Section.TRAINING,0,"read","","",0));
            denied(helper,stranger.player,new Request(2,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
            var academy=InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream()
                    .filter(f->f.kind()==FacilityKind.ACADEMY).findFirst().orElseThrow();
            denied(helper,actor.player,new Request(3,academy.id(),Section.TRAINING,0,"read","","",0));
            denied(helper,actor.player,new Request(4,academy.id(),Section.TRAINING,0,"stop_training","","",0));
            denied(helper,actor.player,new Request(5,fixture.training.id(),Section.SERVICES,0,"read","","",0));
            denied(helper,actor.player,new Request(6,fixture.training.id(),Section.PROPERTY,0,"buy_property","","",
                    fixture.state.property(fixture.training.id()).version()));
            denied(helper,actor.player,new Request(7,fixture.training.id(),Section.TRAINING,0,"train","DUMMY","E",0));
            helper.assertTrue(saved.equals(CityLifeCodec.encode(fixture.state))&&TrainingService.activeAt(actor.player,fixture.training.id())
                            &&!TrainingService.activeAt(stranger.player,fixture.training.id())
                            &&PlayerGuildFunds.balance(actor.player)==980&&PlayerGuildFunds.balance(stranger.player)==1_000
                            &&actor.player.getAttributeValue(Attributes.GRAVITY)>gravity,
                    "Actor/facility identity and the read-or-stop allowlist preserve the same paid session and reject unrelated remote actions");
            var refreshed=read(helper,actor.player,fixture.training.id(),8,16384);activePage(helper,refreshed,fixture.training.id());
            var stop=action(refreshed.snapshot(),"stop_training","");
            submit(helper,actor.player,new Request(9,fixture.training.id(),Section.TRAINING,16384,stop.verb(),stop.target(),stop.value(),refreshed.snapshot().revision()));
            stoppedOnce(helper,fixture,actor,20,publicGold,gravity,reservation.id());
            helper.assertTrue(PlayerGuildFunds.balance(stranger.player)==1_000,
                    "Stopping the participant's session leaves the foreign actor's native wallet untouched");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void trainingTerminalLiveControlsStillRequireModernReadySameLevelFacility(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var activation=new Activation(fixture.level);var actor=TestHunters.awakened(helper);
            var cleanup=new SessionCleanup(actor.player)) {
            prepare(fixture,actor);long publicGold=fixture.state.publicBalance(0);
            double gravity=actor.player.getAttributeValue(Attributes.GRAVITY);startGravity(helper,fixture,actor.player);
            var reservation=fixture.state.trainingSessions().iterator().next();var saved=CityLifeCodec.encode(fixture.state);
            activation.enabled(false);
            try{denied(helper,actor.player,new Request(3,fixture.training.id(),Section.TRAINING,0,"read","","",0));}
            finally{activation.enabled(true);}
            var checkpoint=fixture.active.get(fixture.level);
            fixture.active.put(fixture.level,InfrastructureSavedData.create(checkpoint.plan()));
            try{denied(helper,actor.player,new Request(4,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));}
            finally{fixture.active.put(fixture.level,checkpoint);}
            denied(helper,actor.player,new Request(5,"f/0/0/training_center/99",Section.TRAINING,0,"read","","",0));
            var nether=fixture.level.getServer().getLevel(Level.NETHER);
            helper.assertTrue(nether!=null,"The original native server supplies its Nether for a controlled level-boundary check");
            var previousNether=fixture.active.put(nether,checkpoint);
            try(var netherActivation=new Activation(nether)) {
                // Match modern activation and the same ready facility deliberately, isolating the live session's level check.
                actor.player.setServerLevel(nether);
                try {
                    helper.assertTrue(ModernWorldServer.enabled(nether)&&InfrastructureServer.isReady(nether,fixture.training.id())
                                    &&TrainingService.active(actor.player)&&!TrainingService.activeAt(actor.player,fixture.training.id()),
                            "A live reservation in the original level does not authorize controls in another native ServerLevel");
                    denied(helper,actor.player,new Request(6,fixture.training.id(),Section.TRAINING,0,"read","","",0));
                    denied(helper,actor.player,new Request(7,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
                } finally {actor.player.setServerLevel(fixture.level);}
            } finally {fixture.active.remove(nether);if(previousNether!=null)fixture.active.put(nether,previousNether);}
            helper.assertTrue(saved.equals(CityLifeCodec.encode(fixture.state))&&PlayerGuildFunds.balance(actor.player)==980
                            &&TrainingService.activeAt(actor.player,fixture.training.id()),
                    "Disabled, unfinished, absent and other-level terminal denials preserve the original session for its valid controls");
            submit(helper,actor.player,new Request(8,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
            stoppedOnce(helper,fixture,actor,20,publicGold,gravity,reservation.id());
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void trainingTerminalSavedReservationAloneNeverGrantsRemoteControls(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var activation=new Activation(fixture.level);var actor=TestHunters.awakened(helper);
            var cleanup=new SessionCleanup(actor.player)) {
            prepare(fixture,actor);double gravity=actor.player.getAttributeValue(Attributes.GRAVITY);
            long publicGold=fixture.state.publicBalance(0);var id=UUID.randomUUID();
            var city=JsonParser.parseString(CityLifeCodec.encode(fixture.state)).getAsJsonObject();var record=new JsonObject();
            record.addProperty("id",id.toString());record.addProperty("actor",actor.player.getUUID().toString());
            record.addProperty("facility",fixture.training.id());record.addProperty("scenario","GRAVITY");
            record.addProperty("grade","E");record.addProperty("startedTick",fixture.level.getGameTime());
            city.getAsJsonArray("trainingSessions").add(record);var services=fixture.carrier.hg$getServices();
            fixture.carrier.hg$setServices(new SocietyServicesState(services.life(),services.commerce(),services.civic(),services.policyRevision(),
                    services.autonomousSummits(),services.autonomousTactics(),services.raidDebriefs(),CityLifeCodec.decode(city.toString()),services.transport()));
            // Native envelope codec reload of explicit stale input; no running session or process reopen is synthesized.
            var loaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            fixture.carrier.hg$setServices(loaded.hg$getServices());var state=CityLifeService.state(fixture.level.getServer());
            actor.player.setPos(Vec3.atBottomCenterOf(arena(fixture).center()));var position=actor.player.position();
            helper.assertTrue(state.trainingSessions().size()==1&&state.trainingSessions().iterator().next().id().equals(id)
                            &&!TrainingService.active(actor.player)&&!TrainingService.activeAt(actor.player,fixture.training.id())
                            &&actor.player.blockPosition().distSqr(fixture.training.terminal())>24*24,
                    "The actual native save codec retains the stale reservation without creating an authoritative runtime session");
            var saved=CityLifeCodec.encode(state);
            denied(helper,actor.player,new Request(1,fixture.training.id(),Section.TRAINING,0,"read","","",0));
            denied(helper,actor.player,new Request(2,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
            denied(helper,actor.player,new Request(3,fixture.training.id(),Section.TRAINING,0,"train","GRAVITY","E",0));
            helper.assertTrue(saved.equals(CityLifeCodec.encode(state))&&PlayerGuildFunds.balance(actor.player)==1_000
                            &&actor.player.position().equals(position)&&actor.player.getAttributeValue(Attributes.GRAVITY)==gravity,
                    "A saved reservation cannot authorize remote reads, stop or further paid practice, or alter the actor");
            TrainingService.tick(fixture.level.getServer(),state);var report=state.reports().iterator().next();
            helper.assertTrue(state.trainingSessions().isEmpty()&&state.reports().size()==1&&report.id().equals(id)
                            &&!report.completed()&&report.reason().contains("no rewards issued")
                            &&state.publicBalance(0)==publicGold&&PlayerGuildFunds.balance(actor.player)==1_000
                            &&actor.player.totalExperience==0&&actor.state().Level==20,
                    "The existing lifecycle owner retires the orphan once without a terminal fee or training reward");
            var closed=CityLifeCodec.encode(state);
            denied(helper,actor.player,new Request(4,fixture.training.id(),Section.TRAINING,0,"read","","",0));
            denied(helper,actor.player,new Request(5,fixture.training.id(),Section.TRAINING,0,"stop_training","","",0));
            helper.assertTrue(closed.equals(CityLifeCodec.encode(state)),
                    "The closed saved report also grants no remote control exception and cannot be replayed into another report");
            actor.player.setPos(Vec3.atCenterOf(fixture.training.terminal()));
            var local=read(helper,actor.player,fixture.training.id(),6,0).snapshot();
            helper.assertTrue(!local.rows().isEmpty()&&local.rows().stream().flatMap(row->row.actions().stream()).noneMatch(a->a.verb().equals("stop_training"))
                            &&PlayerGuildFunds.balance(actor.player)==1_000,
                    "Ordinary terminal proximity still admits the training catalogue without a fictitious active-session Stop");
        }
        helper.succeed();
    }

    private static void prepare(NativeSocietyCityLifeGameTests.Fixture fixture,TestHunters actor)throws Exception {
        fixture.buildArena();fixture.registerPlayer(actor.player);actor.state().Player=true;actor.state().Level=20;actor.state().golds=1_000;
        actor.player.setPos(Vec3.atCenterOf(fixture.training.terminal()));
    }
    private static InfrastructurePlan.Room arena(NativeSocietyCityLifeGameTests.Fixture fixture) {
        return fixture.training.rooms().stream().filter(room->room.kind().equals("combat_arena")).findFirst().orElseThrow();
    }
    private static void assertNativeArena(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,ServerPlayer actor) {
        helper.assertTrue(TrainingService.activeAt(actor,fixture.training.id())&&actor.position().equals(Vec3.atBottomCenterOf(arena(fixture).center()))
                        &&actor.blockPosition().distSqr(fixture.training.terminal())>24*24,
                "The original paid start itself places this participant in the actual arena beyond the terminal's normal 24-block range");
    }
    private static void startGravity(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,ServerPlayer actor) {
        var page=read(helper,actor,fixture.training.id(),1,5).snapshot();var practice=page.rows().stream().flatMap(row->row.actions().stream())
                .filter(a->a.verb().equals("train")&&a.target().equals("GRAVITY")&&a.value().equals("E")).findFirst().orElseThrow();
        var started=submit(helper,actor,new Request(2,fixture.training.id(),Section.TRAINING,page.offset(),practice.verb(),practice.target(),practice.value(),page.revision()));
        activePage(helper,started,fixture.training.id());assertNativeArena(helper,fixture,actor);
        helper.assertTrue(PlayerGuildFunds.balance(actor)==980,"The displayed public grade-E scenario charges the original twenty-gold session fee");
    }
    private static void stoppedOnce(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,TestHunters actor,
                                    long fee,long publicGold,double gravity,UUID id) {
        helper.assertTrue(!TrainingService.active(actor.player)&&!TrainingService.activeAt(actor.player,fixture.training.id())
                        &&fixture.state.trainingSessions().isEmpty()&&fixture.state.reports().size()==1,
                "Stop removes the authoritative runtime and saved reservation and records exactly one result");
        var report=fixture.state.reports().iterator().next();
        helper.assertTrue(report.id().equals(id)&&report.actor().equals(actor.player.getUUID())&&report.facility().equals(fixture.training.id())
                        &&!report.completed()&&report.reason().equals("Participant ended the session at the terminal")
                        &&actor.player.position().equals(Vec3.atBottomCenterOf(fixture.training.entrance()))
                        &&actor.player.getAttributeValue(Attributes.GRAVITY)==gravity&&actor.player.getDeltaMovement().equals(Vec3.ZERO)
                        &&actor.player.fallDistance==0&&PlayerGuildFunds.balance(actor.player)==1_000-fee
                        &&fixture.state.publicBalance(0)==publicGold+fee&&actor.player.totalExperience==0&&actor.state().Level==20,
                "Original Stop returns the participant to the safe entrance, restores native gravity and motion, and adds no second fee or reward");
    }
    private static void activePage(GameTestHelper helper,Reply reply,String facility) {
        helper.assertTrue(reply!=null&&reply.snapshot().facility().equals(facility)&&reply.snapshot().section()==Section.TRAINING
                        &&reply.snapshot().offset()==0&&reply.snapshot().total()==1&&reply.snapshot().rows().size()==1
                        &&reply.snapshot().rows().getFirst().actions().size()==1
                        &&reply.snapshot().rows().getFirst().actions().getFirst().verb().equals("stop_training"),
                "Every retained offset clamps to the sole active-session Stop, with no competing start or install actions");
    }
    private static Action action(Snapshot page,String verb,String target) {
        return page.rows().stream().flatMap(row->row.actions().stream()).filter(a->a.verb().equals(verb)&&a.target().equals(target)).findFirst().orElseThrow();
    }
    private static Reply read(GameTestHelper helper,ServerPlayer actor,String facility,long request,int offset) {
        return submit(helper,actor,new Request(request,facility,Section.TRAINING,offset,"read","","",0));
    }
    private static void denied(GameTestHelper helper,ServerPlayer actor,Request request) {
        var reply=submit(helper,actor,request);
        helper.assertTrue(reply!=null&&reply.request()==request.request()&&reply.snapshot().facility().equals(request.facility())
                        &&reply.snapshot().section()==request.section()&&reply.snapshot().rows().isEmpty()
                        &&reply.snapshot().total()==0&&reply.snapshot().offset()==0&&!reply.snapshot().message().isBlank()
                        &&reply.snapshot().gold()==PlayerGuildFunds.balance(actor),
                "Denied terminal request returns its matching bounded empty reply without exposing or executing portal actions");
    }
    private static Reply submit(GameTestHelper helper,ServerPlayer actor,Request request) {
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),actor.serverLevel().registryAccess());
        try {
            Request.CODEC.encode(wire,request);var decoded=Request.CODEC.decode(wire);
            helper.assertTrue(request.equals(decoded),"The actual request codec preserves identity, page offset and action");
            var reply=CityTerminalNetwork.handle(actor,decoded);if(reply==null)return null;
            wire.clear();Reply.CODEC.encode(wire,reply);var received=Reply.CODEC.decode(wire);
            helper.assertTrue(reply.equals(received)&&received.request()==request.request(),
                    "The actual reply codec preserves the matching request ID and complete bounded server response");
            return received;
        } finally {wire.release();}
    }
    private record SessionCleanup(ServerPlayer actor) implements AutoCloseable {
        @Override public void close(){if(TrainingService.active(actor))TrainingService.stop(actor,false,"Native terminal fixture cleanup");}
    }
    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable {
        private final ServerLevel level;private final Map<ServerLevel,Boolean> active;private final Boolean previous;
        Activation(ServerLevel level)throws Exception {
            this.level=level;var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        void enabled(boolean enabled){active.put(level,enabled);}
        @Override public void close(){active.remove(level);if(previous!=null)active.put(level,previous);}
    }
}
