package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.city.ui.CityInstitutionService;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.life.PlayerAcademyService;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native block events, packets and payment components on declared disposable geometry.
 * These cases do not certify natural generation, physical travel or a second JVM reopen. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyFunctionalBuildingGameTests {
    private static final String BATCH="huntersgates_citylife";
    private NativeSocietyFunctionalBuildingGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void airportDeskClickSendsTravelOnlyForTheExactNearbyAuthoredDesk(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.AIRPORT);
                var traveler=TestHunters.unawakened(helper);var enabled=new ModernAccess(fixture.level)){
            var airport=InfrastructureServer.planFor(fixture.level).orElseThrow()
                    .facility("f/0/0/airport/0").orElseThrow();
            var desks=CityTerminalAccess.travelCounterPositions(airport);
            var first=desks.getFirst();var distant=desks.getLast();
            installDesk(fixture.level,airport,first);installDesk(fixture.level,airport,distant);
            traveler.player.setPos(Vec3.atBottomCenterOf(first.offset(1,0,0)));
            helper.assertTrue(traveler.player.blockPosition().distSqr(airport.terminal())>24*24,
                    "This native click exercises the indoor endpoint beyond the exterior terminal radius");
            traveler.drainOutboundPackets();
            var click=click(traveler,first);
            var replies=replies(traveler);
            helper.assertTrue(click.isCanceled()&&click.getCancellationResult()==InteractionResult.SUCCESS
                    &&replies.size()==1&&replies.getFirst().snapshot().section()==CityTerminalNetwork.Section.TRAVEL
                    &&replies.getFirst().snapshot().facility().equals(airport.id()),
                    "Actual NeoForge block event emits one existing Travel reply for this airport");

            var unrelated=first.offset(2,0,0);
            fixture.level.setBlock(unrelated,Blocks.LECTERN.defaultBlockState(),3);
            helper.assertTrue(!click(traveler,unrelated).isCanceled()&&replies(traveler).isEmpty(),
                    "A nearby ordinary lectern cannot open a terminal through another valid desk");
            helper.assertTrue(!click(traveler,distant).isCanceled()&&replies(traveler).isEmpty(),
                    "Standing at one real desk cannot authorize a different distant airport desk click");
            fixture.level.setBlock(first,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!click(traveler,first).isCanceled()&&replies(traveler).isEmpty()
                    &&!CityTerminalAccess.permitted(traveler.player,airport.id()),
                    "A removed desk emits no reply and revokes the distant terminal session");
            fixture.level.setBlock(first,ModernFacilityTemplates.block(airport,first.getX(),first.getY(),first.getZ()),3);
            traveler.player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            helper.assertTrue(!click(traveler,first).isCanceled()&&replies(traveler).isEmpty(),
                    "Spectators cannot gain the extra indoor booking endpoint");
            traveler.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            InfrastructureServer.clear(fixture.level);
            helper.assertTrue(!click(traveler,first).isCanceled()&&replies(traveler).isEmpty(),
                    "An intact authored desk cannot replace the construction checkpoint");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void indoorFerryTicketPaysOnceKeepsNativeCustodyAndRefundsAfterSaveLoad(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.PORT,FacilityKind.ISLAND_ESTATE);
                var traveler=TestHunters.unawakened(helper);var enabled=new ModernAccess(fixture.level)){
            fixture.registerPlayer(traveler.player);traveler.state().golds=100;
            var level=fixture.level;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var port=plan.facility("f/0/0/port/0").orElseThrow();
            var island=plan.facility("f/0/0/island_estate/0").orElseThrow();
            var desk=CityTerminalAccess.travelCounterPositions(port).getFirst();
            installDesk(level,port,desk);
            traveler.player.setPos(Vec3.atBottomCenterOf(desk.offset(1,0,0)));
            helper.assertTrue(traveler.player.distanceToSqr(Vec3.atCenterOf(port.entrance()))>24*24
                    &&traveler.player.blockPosition().distSqr(port.terminal())>24*24,
                    "The paid fixture requires the new interior admission at both existing boundaries");
            var state=TransportService.state(server);
            // Deliberate route component input. No native ferry, timetable or
            // movement is supplied, and no arrival is manufactured by this test.
            var route=new TransportState.Route("fixture/indoor-passenger-ferry",port.id(),island.id(),
                    TransportState.Mode.FERRY,0,256,7,32,1,TransportState.ServiceStatus.READY,
                    "declared_booking_component",List.of());
            for(String prefix:List.of("rescue/","charter/","owned/","ownedwalk/"))
                state.register(new TransportState.Route(prefix+route.id(),port.id(),island.id(),
                        TransportState.Mode.FERRY,0,256,0,1,1,TransportState.ServiceStatus.READY,
                        "declared_private_booking_component",List.of()));
            state.register(route.withStatus(TransportState.ServiceStatus.CLOSED,route.verification()));
            helper.assertTrue(TransportService.quote(server,port.id(),island.id(),100,Set.of(TransportState.Mode.FERRY)).available()
                    &&!TransportService.quotePassenger(server,port.id(),island.id(),100,Set.of(TransportState.Mode.FERRY)).available(),
                    "Private routes remain registered for their original owners but cannot supply a public quote");
            var closed=CityTerminalPortal.handle(traveler.player,new CityTerminalNetwork.Request(1,port.id(),
                    CityTerminalNetwork.Section.TRAVEL,0,"travel_mode","","FERRY",0));
            helper.assertTrue(closed.rows().stream().flatMap(row->row.actions().stream())
                    .noneMatch(a->a.verb().equals("ticket")&&a.target().equals(island.id())),
                    "The actual terminal offers no public ticket when only private routes are available");
            helper.assertTrue(!buy(traveler,port,island).ok()&&PlayerGuildFunds.balance(traveler.player)==100
                    &&state.trips().isEmpty(),"A real desk cannot replace a closed public route with a private service");
            state.register(route);
            level.setBlock(desk,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!buy(traveler,port,island).ok()&&PlayerGuildFunds.balance(traveler.player)==100
                    &&state.trips().isEmpty(),"The payment owner rechecks the actual desk before spending");
            level.setBlock(desk,ModernFacilityTemplates.block(port,desk.getX(),desk.getY(),desk.getZ()),3);
            traveler.player.setPos(Vec3.atBottomCenterOf(desk.offset(0,0,10)));
            helper.assertTrue(!buy(traveler,port,island).ok()&&PlayerGuildFunds.balance(traveler.player)==100
                    &&state.trips().isEmpty(),"Leaving the local desk cannot debit a remote booking");
            traveler.player.setPos(Vec3.atBottomCenterOf(desk.offset(1,0,0)));
            var before=traveler.player.position();
            var displayed=CityTerminalPortal.handle(traveler.player,new CityTerminalNetwork.Request(1,port.id(),
                    CityTerminalNetwork.Section.TRAVEL,0,"travel_mode","","FERRY",0));
            var action=displayed.rows().stream().flatMap(row->row.actions().stream())
                    .filter(a->a.verb().equals("ticket")&&a.target().equals(island.id())).findFirst().orElseThrow();
            helper.assertTrue(action.value().equals("FERRY:7"),
                    "The displayed fare uses the public route despite cheaper, faster private competitors");
            var request=new CityTerminalNetwork.Request(2,port.id(),CityTerminalNetwork.Section.TRAVEL,0,
                    action.verb(),action.target(),action.value(),0);
            var booked=CityTerminalPortal.handle(traveler.player,request);
            var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,traveler.player.getUUID());
            var ticket=state.trips().stream().filter(t->t.actor().equals(actor)).findFirst().orElseThrow();
            helper.assertTrue(booked.message().startsWith("Ticket reserved")&&PlayerGuildFunds.balance(traveler.player)==93
                    &&ticket.purpose()==TransportState.Purpose.PERSONAL&&ticket.routes().equals(List.of(route.id()))
                    &&ticket.paid()==7&&ticket.refundable()==7&&ticket.status()==TransportState.Status.WAITING
                    &&!ticket.materialized()&&ticket.vehicle()==null&&ticket.elapsed()==0
                    &&traveler.player.position().equals(before)&&!traveler.player.isPassenger(),
                    "The displayed ticket debits seven native gold into one original unboarded reservation");
            helper.assertTrue(!CityTerminalPortal.handle(traveler.player,request).message().startsWith("Ticket reserved")
                    &&PlayerGuildFunds.balance(traveler.player)==93&&state.trips().size()==1,
                    "Repeating the purchase cannot add a second active ticket or debit");

            var loaded=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            fixture.carrier.hg$setServices(loaded.hg$getServices());
            var restored=SocietyServices.state(server).transport();
            helper.assertTrue(ticket.equals(restored.trip(ticket.id()))&&restored.revenue(0)==0
                    &&restored.refund(actor)==0,"Actual Society save/load keeps the same paid, unearned native custody");
            helper.assertTrue(TransportService.cancelTrip(server,traveler.player.getUUID(),ticket.id()).ok()
                    &&PlayerGuildFunds.balance(traveler.player)==100
                    &&restored.trip(ticket.id()).status()==TransportState.Status.CANCELLED
                    &&restored.refund(actor)==0&&restored.revenue(0)==0,
                    "The original cancellation owner returns the entire unused fare once after reload");
            TransportService.cancelTrip(server,traveler.player.getUUID(),ticket.id());
            helper.assertTrue(PlayerGuildFunds.balance(traveler.player)==100&&restored.refund(actor)==0,
                    "Repeated cancellation cannot replay the refund");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void observationConsoleOpensTrainingAndUsesTheOriginalPaidPracticeOwner(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
                var trainee=TestHunters.awakened(helper);var enabled=prepareTrainingAccess(fixture,helper)){
            var facilities=InfrastructureServer.planFor(fixture.level).orElseThrow().facilities();
            for(var facility:facilities){
                var console=CityTerminalAccess.trainingConsolePosition(facility).orElseThrow();
                helper.assertTrue(CityTerminalAccess.interiorPosition(facility).isEmpty()
                        &&CityTerminalAccess.travelCounterPositions(facility).isEmpty(),
                        "Authored training equipment stays separate from reception and passenger staff targeting");
                installDesk(fixture.level,facility,console);
                trainee.player.setPos(Vec3.atBottomCenterOf(console.offset(1,0,0)));trainee.drainOutboundPackets();
                var event=click(trainee,console);var opened=replies(trainee);
                helper.assertTrue(event.isCanceled()&&event.getCancellationResult()==InteractionResult.SUCCESS
                        &&opened.size()==1&&opened.getFirst().snapshot().section()==CityTerminalNetwork.Section.TRAINING
                        &&opened.getFirst().snapshot().facility().equals(facility.id()),
                        "The exact observation console opens the existing Training section in "+facility.kind());
                var ordinary=console.offset(0,0,2);fixture.level.setBlock(ordinary,Blocks.LECTERN.defaultBlockState(),3);
                helper.assertTrue(!click(trainee,ordinary).isCanceled()&&replies(trainee).isEmpty(),
                        "An ordinary nearby lectern cannot borrow this training console's admission");
            }
            var facility=fixture.training;var console=CityTerminalAccess.trainingConsolePosition(facility).orElseThrow();
            trainee.player.setPos(Vec3.atBottomCenterOf(console.offset(1,0,0)));
            helper.assertTrue(trainee.player.blockPosition().distSqr(facility.terminal())>24*24
                    &&CityTerminalAccess.permitted(trainee.player,facility.id()),
                    "A south-facing center has a usable indoor session beyond the original exterior radius");
            fixture.level.setBlock(console,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!click(trainee,console).isCanceled()&&replies(trainee).isEmpty()
                    &&!CityTerminalAccess.permitted(trainee.player,facility.id()),
                    "Removing the actual console revokes the extended indoor endpoint");
            installDesk(fixture.level,facility,console);
            trainee.player.setPos(Vec3.atBottomCenterOf(console.offset(0,0,8)));
            helper.assertTrue(!click(trainee,console).isCanceled()&&replies(trainee).isEmpty(),
                    "A distant click cannot operate an otherwise valid console");
            trainee.player.setPos(Vec3.atBottomCenterOf(console.offset(1,0,0)));
            trainee.player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            helper.assertTrue(!click(trainee,console).isCanceled()&&replies(trainee).isEmpty(),
                    "A spectator cannot use an indoor training console");
            trainee.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            fixture.buildArena();fixture.registerPlayer(trainee.player);
            trainee.state().Player=true;trainee.state().Level=20;trainee.state().golds=100;
            long publicGold=fixture.state.publicBalance(0);
            click(trainee,console);
            var opened=replies(trainee).getFirst().snapshot();
            var practice=opened.rows().stream().flatMap(row->row.actions().stream())
                    .filter(a->a.verb().equals("train")&&a.target().equals("DUMMY")&&a.value().equals("E"))
                    .findFirst().orElseThrow();
            var started=CityTerminalPortal.handle(trainee.player,new CityTerminalNetwork.Request(1,facility.id(),
                    CityTerminalNetwork.Section.TRAINING,0,practice.verb(),practice.target(),practice.value(),opened.revision()));
            var arena=facility.rooms().stream().filter(room->room.kind().equals("combat_arena")).findFirst().orElseThrow();
            helper.assertTrue(started.message().startsWith("Training started")&&TrainingService.active(trainee.player)
                    &&fixture.state.trainingSessions().size()==1&&PlayerGuildFunds.balance(trainee.player)==80
                    &&fixture.state.publicBalance(0)==publicGold+20&&arena.bounds().contains(trainee.player.position())
                    &&fixture.level.getEntitiesOfClass(Husk.class,arena.bounds(),
                        mob->mob.getPersistentData().getBoolean(TrainingService.SIMULATION)).size()==1,
                    "The displayed console action uses one original paid session and one native practice target");
            helper.assertTrue(TrainingService.stop(trainee.player,false,"Console component complete").ok()
                    &&!TrainingService.active(trainee.player)&&fixture.state.trainingSessions().isEmpty()
                    &&fixture.level.getEntitiesOfClass(Husk.class,arena.bounds(),
                        mob->mob.getPersistentData().getBoolean(TrainingService.SIMULATION)).isEmpty()
                    &&trainee.state().Level==20&&trainee.player.totalExperience==0&&PlayerGuildFunds.balance(trainee.player)==80,
                    "Original cleanup removes the reservation and practice entity without adding progression or rewards");
            trainee.player.setPos(Vec3.atBottomCenterOf(console.offset(1,0,0)));trainee.drainOutboundPackets();
            InfrastructureServer.clear(fixture.level);
            helper.assertTrue(!click(trainee,console).isCanceled()&&replies(trainee).isEmpty(),
                    "An authored training block cannot replace the construction ledger");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void physicalAcademyKeepsPersonalCoursesAndOriginalEligibilityChecks(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
                var student=TestHunters.awakened(helper);var visitor=TestHunters.awakened(helper);
                var enabled=prepareTrainingAccess(fixture,helper)){
            var facility=fixture.training;var console=CityTerminalAccess.trainingConsolePosition(facility).orElseThrow();
            installDesk(fixture.level,facility,console);
            try(var countries=new AcademyCountries(fixture)){
                var services=SocietyServices.state(fixture.level.getServer());
                registerStudent(student,Vec3.atBottomCenterOf(console.offset(1,0,0)));
                helper.assertTrue(student.player.blockPosition().distSqr(facility.terminal())>24*24,
                        "This course page requires the real indoor training console admission");
                var unavailable=academy(student,facility,0,"browse","player_training");
                var missingInstructor=personalCourse(unavailable);
                helper.assertTrue(missingInstructor.card() instanceof SocietyView.PlayerAcademy
                        &&missingInstructor.actions().isEmpty()
                        &&!academy(student,facility,unavailable.revision(),"academy_enroll",missingInstructor.id()).status().equals("applied")
                        &&services.life().playerAcademy(student.player.getUUID()).enrollment()==null,
                        "The physical page retains the player's own card but cannot invent an instructor or enrollment");
                var teacher=countries.instructor(0);
                helper.assertTrue(LifeService.hasAvailablePlayerInstructor(fixture.level.getServer(),0),
                        "A real available local native instructor supplies the original academy eligibility");
                var offered=academy(student,facility,0,"browse","player_training");var course=personalCourse(offered);
                helper.assertTrue(course.actions().stream().anyMatch(action->action.verb().equals("academy_enroll")),
                        "The scoped physical institution exposes the original personal enrollment action");
                long gold=PlayerGuildFunds.balance(student.player);double rank=student.state().HunterRank;
                var enrolled=academy(student,facility,offered.revision(),"academy_enroll",course.id());
                var current=PlayerAcademyService.view(student.player,services);
                helper.assertTrue(enrolled.status().equals("applied")&&current.card().enrolled()&&current.card().progress()==0
                        &&PlayerGuildFunds.balance(student.player)==gold&&student.state().HunterRank==rank
                        &&!academy(student,facility,enrolled.revision(),"academy_enroll",course.id()).status().equals("applied"),
                        "One original personal enrollment is recorded; stale card identity cannot replay it");
                helper.assertTrue(!academy(student,facility,enrolled.revision(),"academy_exam",current.target()).status().equals("applied")
                        &&services.life().playerAcademy(student.player.getUUID()).certificates().isEmpty(),
                        "A forged early examination cannot manufacture a qualification");
                // Explicit native-recorder component input, not a claim that a
                // playable gate run or a physical journey occurred in this case.
                RankerCareerManager.recordGateClear(student.player,UUID.randomUUID(),1,false,true);
                var ready=academy(student,facility,0,"browse","player_training");var examination=personalCourse(ready);
                helper.assertTrue(examination.actions().stream().anyMatch(action->action.verb().equals("academy_exam")),
                        "The unchanged native clear recorder unlocks the original examination action");
                teacher.injuryDaysRemaining=1;
                helper.assertTrue(!academy(student,facility,ready.revision(),"academy_exam",examination.id()).status().equals("applied")
                        &&services.life().playerAcademy(student.player.getUUID()).certificates().isEmpty(),
                        "The owner rechecks instructor availability after the action was displayed");
                teacher.injuryDaysRemaining=0;
                fixture.level.setBlock(console,Blocks.AIR.defaultBlockState(),3);
                helper.assertTrue(!academy(student,facility,ready.revision(),"academy_exam",examination.id()).status().equals("applied")
                        &&services.life().playerAcademy(student.player.getUUID()).certificates().isEmpty(),
                        "A removed indoor console invalidates the outstanding institution action before mutation");
                installDesk(fixture.level,facility,console);
                long clears=services.civic().registration(student.player.getUUID()).raids();
                var passed=academy(student,facility,ready.revision(),"academy_exam",examination.id());
                helper.assertTrue(passed.status().equals("applied")
                        &&services.life().playerAcademy(student.player.getUUID()).certificates().size()==1
                        &&PlayerGuildFunds.balance(student.player)==gold&&student.state().HunterRank==rank
                        &&services.civic().registration(student.player.getUUID()).raids()==clears
                        &&!academy(student,facility,passed.revision(),"academy_exam",examination.id()).status().equals("applied"),
                        "One existing-owner certificate is recorded without another clear, payment, rank change or replay");
                var next=academy(student,facility,0,"browse","player_training");
                var restarted=academy(student,facility,next.revision(),"academy_enroll",personalCourse(next).id());
                var withdrawal=PlayerAcademyService.view(student.player,services);
                helper.assertTrue(restarted.status().equals("applied")
                        &&academy(student,facility,restarted.revision(),"academy_withdraw",withdrawal.target()).status().equals("applied")
                        &&services.life().playerAcademy(student.player.getUUID()).enrollment()==null
                        &&services.life().playerAcademy(student.player.getUUID()).certificates().size()==1,
                        "The physical withdrawal action preserves the previously earned original certificate");

                var foreignCity=countries.state.country(1).cities().getFirst();countries.instructor(1);
                registerStudent(visitor,new Vec3(foreignCity.x()+.5,81,foreignCity.z()+.5));
                var foreignCourse=PlayerAcademyService.view(visitor.player,services);
                helper.assertTrue(foreignCourse.canEnroll()&&PlayerAcademyService.act(visitor.player,services,
                        "academy_enroll",foreignCourse.target(),"").ok(),"The second student's native owner enrolls them in their own region");
                visitor.player.setPos(Vec3.atBottomCenterOf(console.offset(1,0,0)));
                var foreign=academy(visitor,facility,0,"browse","player_training");var foreignCard=personalCourse(foreign);
                helper.assertTrue(PlayerAcademyService.view(visitor.player,services).canWithdraw()
                        &&foreignCard.actions().isEmpty()
                        &&!academy(visitor,facility,foreign.revision(),"academy_withdraw",foreignCard.id()).status().equals("applied")
                        &&services.life().playerAcademy(visitor.player.getUUID()).enrollment()!=null,
                        "A foreign regional counter may show the student's own record but cannot mutate that other academy's enrollment");
            }
        }helper.succeed();
    }

    private static SocietyView.Snapshot academy(TestHunters student,InfrastructurePlan.Facility facility,long revision,String verb,String target){
        return CityInstitutionService.handle(student.player,facility.id(),new SocietyNetwork.Request(1,revision,
                SocietyView.Page.ACADEMY,0,verb,target,""));
    }
    private static SocietyView.Row personalCourse(SocietyView.Snapshot snapshot){
        return snapshot.rows().stream().filter(row->row.card() instanceof SocietyView.PlayerAcademy).findFirst().orElseThrow();
    }
    private static void registerStudent(TestHunters student,Vec3 position){
        student.state().HunterRank=student.state().prevRank=student.state().rankingnum=1;
        student.state().ranking=net.solocraft.util.HunterEvaluationRules.rankName(1);
        student.player.setPos(position);CivicService.registerPlayer(student.player);
    }
    private static ModernAccess prepareTrainingAccess(NativeSocietyCityLifeGameTests.Fixture fixture,GameTestHelper helper)throws Exception{
        // Load the declared disposable geometry before enabling the terminal
        // component. This fixture does not initialize production generation.
        declareTrainingFacilities(fixture,helper);
        return new ModernAccess(fixture.level);
    }
    /** Declared, completed component geometry; no production generation or chunk scheduler receipt is asserted. */
    private static List<InfrastructurePlan.Facility> declareTrainingFacilities(NativeSocietyCityLifeGameTests.Fixture fixture,GameTestHelper helper)throws Exception{
        int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512;
        int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512;
        List<InfrastructurePlan.Facility> facilities=new ArrayList<>();
        for(var kind:List.of(FacilityKind.TRAINING_CENTER,FacilityKind.ACADEMY,FacilityKind.ARENA,FacilityKind.LABORATORY)){
            int minX=x+facilities.size()*128;
            var footprint=new InfrastructurePlan.Footprint(minX,z,minX+kind.width()-1,z+kind.depth()-1);
            facilities.add(new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",
                    new SiteKey(0,0),kind,footprint,80,Direction.SOUTH,InfrastructurePlan.TEMPLATE_POLICY,
                    InfrastructurePlan.rooms(kind,footprint,80)));
        }
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
        var checkpoint=InfrastructureSavedData.create(plan);fixture.state.bind(plan.fingerprint());
        for(var facility:facilities){
            for(int cx=Math.floorDiv(facility.footprint().minX(),16);cx<=Math.floorDiv(facility.footprint().maxX(),16);cx++)
                for(int cz=Math.floorDiv(facility.footprint().minZ(),16);cz<=Math.floorDiv(facility.footprint().maxZ(),16);cz++){
                    fixture.level.getChunk(cx,cz);checkpoint.markComplete(cx,cz);
                }
            fixture.state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
            var entry=facility.entrance();fixture.level.setBlock(entry.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            fixture.level.setBlock(entry,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(entry.above(),Blocks.AIR.defaultBlockState(),3);
        }
        fixture.training=facilities.getFirst();fixture.active.put(fixture.level,checkpoint);return List.copyOf(facilities);
    }

    private static final class AcademyCountries implements AutoCloseable{
        private final NativeSocietyCityLifeGameTests.Fixture fixture;
        private final MinecraftServer server;
        private final Map<MinecraftServer,CountrySavedData> active;
        private final CountrySavedData previous;
        private final List<SocietyHunterProfile> instructors=new ArrayList<>();
        final CountryState state;
        @SuppressWarnings("unchecked") AcademyCountries(NativeSocietyCityLifeGameTests.Fixture fixture)throws Exception{
            this.fixture=fixture;server=fixture.level.getServer();previous=CountryServer.data(server);
            var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<MinecraftServer,CountrySavedData>)field.get(null);
            var box=fixture.training.footprint();
            state=new CountryState(56,new CountryConfig(2,4096,0,(box.minX()+box.maxX())/2+2048,(box.minZ()+box.maxZ())/2));
            active.put(server,new CountrySavedData(state));SocietyServices.state(server).life().settings(false,true);
        }
        SocietyHunterProfile instructor(int country){
            var profile=new SocietyHunterProfile(UUID.randomUUID(),null,"Local academy examiner "+country,"E","Fighter");
            profile.level=90;profile.potential=50;profile.awakeningPower=100;profile.powerCeiling=500;
            profile.marketGold=100;profile.combatFatigue=0;profile.injuryDaysRemaining=0;profile.markIndependent();
            profile.status=HunterLifeStatus.ACTIVE;profile.operationalState=HunterOperationalState.IDLE;
            HunterProgressionRules.recalculatePower(profile);fixture.data.putHunterProfile(profile);instructors.add(profile);
            long cycle=Math.max(0,fixture.data.getSimulationCycle());var city=state.country(country).cities().getFirst();
            state.enroll(profile.hunterId,false,"",city.x(),city.z(),true,null,cycle);
            var services=SocietyServices.state(server);
            services.civic().observe(profile.hunterId,false,profile.name,country,"E",CivicState.LicenseStatus.ACTIVE,cycle);
            services.life().enroll(profile.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Teach",false,25,false,cycle,0,0);
            services.life().observe(profile.hunterId,cycle,0,0,true,false,country,LifeState.Routine.AVAILABLE);
            if(!LifeService.changeCareer(server,profile.hunterId,LifeState.Career.INSTRUCTOR))throw new AssertionError("Native instructor career setup failed");
            services.life().registerInstructor(profile.hunterId);return profile;
        }
        @Override public void close(){
            for(var profile:instructors)fixture.data.allHunterProfiles().remove(profile);
            active.put(server,previous);
        }
    }

    private static TransportService.TripResult buy(TestHunters traveler,InfrastructurePlan.Facility from,InfrastructurePlan.Facility to){
        return TransportService.requestPassengerTrip(traveler.player,from.id(),to.id(),Set.of(TransportState.Mode.FERRY),100);
    }
    private static void installDesk(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos desk){
        level.setBlock(desk.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        level.setBlock(desk,ModernFacilityTemplates.block(facility,desk.getX(),desk.getY(),desk.getZ()),3);
        var stand=desk.offset(1,0,0);
        level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        level.setBlock(stand,Blocks.AIR.defaultBlockState(),3);level.setBlock(stand.above(),Blocks.AIR.defaultBlockState(),3);
    }
    private static PlayerInteractEvent.RightClickBlock click(TestHunters traveler,BlockPos pos){
        var event=new PlayerInteractEvent.RightClickBlock(traveler.player,InteractionHand.MAIN_HAND,pos,
                new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
        NeoForge.EVENT_BUS.post(event);return event;
    }
    private static List<CityTerminalNetwork.Reply> replies(TestHunters traveler){
        return traveler.drainOutboundPackets().stream()
                .filter(packet->packet instanceof ClientboundCustomPayloadPacket payload&&payload.payload() instanceof CityTerminalNetwork.Reply)
                .map(packet->(CityTerminalNetwork.Reply)((ClientboundCustomPayloadPacket)packet).payload()).toList();
    }
    private static final class ModernAccess implements AutoCloseable{
        private final ServerLevel level;
        private final Map<ServerLevel,Boolean> active;
        private final Boolean previous;
        @SuppressWarnings("unchecked") ModernAccess(ServerLevel level)throws Exception{
            this.level=level;var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        @Override public void close(){if(previous==null)active.remove(level);else active.put(level,previous);}
    }
}
