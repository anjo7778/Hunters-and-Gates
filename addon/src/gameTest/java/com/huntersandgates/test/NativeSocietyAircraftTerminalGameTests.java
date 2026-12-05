package com.huntersandgates.test;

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
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.PrivateAircraftService;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import com.huntersandgates.transport.service.TransportState.Vehicle;
import com.huntersandgates.transport.service.TransportState.VehicleStatus;
import com.nexshey.huntersociety.data.PlayerGuildRole;
import com.nexshey.huntersociety.data.SocietyPlayerProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;

/** Native repair transactions through the registered terminal handler and real
 * payload codecs. Commissioned hangars and captured native stored data are
 * explicit fixture inputs, not flight, storage, packet-delivery or rejoin proof.
 * Optional aircraft entity types are confined to the guarded nested helper. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAircraftTerminalGameTests {
    private static final String BATCH="society_aircraft_terminal";
    private static final String PLANE="simpleplanes:large_plane";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void aircraftTerminalLaterPageRepairPaysExactNativeFeeAndPreservesStoredParts(GameTestHelper helper)throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(helper,false)) {
            var sites=facilities(helper,city);
            try(var activation=new Activation(city.level);var owner=TestHunters.unawakened(helper)) {
                prepare(city,owner,sites.primary());var client=new Client(helper,owner.player);
                if(!absentProvider(helper,city,client,sites.primary())) {
                    purchase(helper,owner.player,sites.primary(),null); // A healthy earlier registration puts the requested repair on a later page.
                    var id=purchase(helper,owner.player,sites.primary(),null);var state=TransportService.state(owner.player.server);
                    var data=NativeAircraftData.damaged(city.level,state.vehicle(id));
                    state.captureVehicle(id,data.toString(),777,100,VehicleStatus.STORED);
                    var original=state.vehicle(id);long fee=PrivateAircraftService.repairQuote(owner.player,id);
                    helper.assertTrue(original.condition()==100&&fee>0,
                            "The authoritative native health quote remains payable even when the saved display condition says one hundred percent");
                    var before=unchanged(city,owner.player);var page=client.read(sites.primary().id(),CityTerminalNetwork.PAGE_SIZE);
                    var repair=repair(helper,page,id,fee);
                    int nativeCondition=PrivateAircraftService.status(owner.player,id).condition();
                    helper.assertTrue(page.offset()>=CityTerminalNetwork.PAGE_SIZE&&nativeCondition<100
                                    &&page.rows().stream().anyMatch(row->row.lines().contains("Registration "+id)
                                    &&row.lines().stream().anyMatch(line->line.contains("condition "+nativeCondition+"%"))),
                            "The later Garage page binds the repair to this registration and displays actual native damage despite its stale saved condition");
                    before.check(helper,city,owner.player,"Reading native repair cost cannot capture, repair, charge or move the registration");
                    long wallet=PlayerGuildFunds.balance(owner.player),revenue=state.revenue(0),publicGold=city.state.publicBalance(0);
                    var repaired=client.act(page,repair);
                    helper.assertTrue(repaired.snapshot().message().contains("Repaired native aircraft")
                                    &&PlayerGuildFunds.balance(owner.player)==wallet-fee&&state.revenue(0)==revenue+fee
                                    &&city.state.publicBalance(0)==publicGold,
                            "One displayed exact fee debits the original personal wallet and enters the existing transport revenue account once");
                    assertRepair(helper,original,state.vehicle(id),data);
                    helper.assertTrue(actions(repaired.snapshot(),id,"aircraft_repair").isEmpty(),
                            "The now-healthy registration no longer advertises another paid repair");
                    var after=unchanged(city,owner.player);var paidRequest=client.last;
                    helper.assertTrue(submit(helper,owner.player,paidRequest)==null,"The original network budget rejects the identical request replay");
                    client.post(sites.primary().id(),"aircraft_repair",id.toString(),Long.toString(fee));
                    after.check(helper,city,owner.player,"A fresh replay of the old quote cannot debit or repair the healthy registration again");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void aircraftTerminalStaleMissingForgedAndRoadRepairActionsCannotCharge(GameTestHelper helper)throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(helper,false)) {
            var sites=facilities(helper,city);
            try(var activation=new Activation(city.level);var owner=TestHunters.unawakened(helper)) {
                prepare(city,owner,sites.primary());var client=new Client(helper,owner.player);
                if(!absentProvider(helper,city,client,sites.primary())) {
                    var id=purchase(helper,owner.player,sites.primary(),null);var state=TransportService.state(owner.player.server);
                    var data=NativeAircraftData.damaged(city.level,state.vehicle(id));state.captureVehicle(id,data.toString(),777,70,VehicleStatus.STORED);
                    long oldFee=PrivateAircraftService.repairQuote(owner.player,id);var page=client.read(sites.primary().id(),0);
                    var old=repair(helper,page,id,oldFee);
                    // Explicit changed stored-health input makes the original owner's current quote differ from the displayed one.
                    var changed=data.copy();changed.putInt("health",Math.max(1,changed.getInt("health")-2));
                    state.captureVehicle(id,changed.toString(),777,50,VehicleStatus.STORED);
                    long currentFee=PrivateAircraftService.repairQuote(owner.player,id);var before=unchanged(city,owner.player);
                    helper.assertTrue(currentFee>oldFee,"The native stored-health change raises the existing owner's repair quote");
                    client.act(page,old);before.check(helper,city,owner.player,"A stale displayed amount cannot pay a different current native repair fee");
                    for(String value:List.of("", "not-a-price", "-1", Long.toString(currentFee+1),Long.toString(TransportState.MAX_MONEY+1))) {
                        client.post(sites.primary().id(),"aircraft_repair",id.toString(),value);
                        before.check(helper,city,owner.player,"Missing or forged repair consent preserves exact native data and both funded accounts: "+value);
                    }
                    client.post(sites.primary().id(),"aircraft_repair","not-a-registration",Long.toString(currentFee));
                    before.check(helper,city,owner.player,"A malformed registration cannot select or charge any aircraft");
                    client.post(sites.primary().id(),"vehicle_repair",id.toString(),Long.toString(currentFee));
                    before.check(helper,city,owner.player,"The road repair verb cannot bypass aircraft consent or repair only its display condition");
                    var fresh=client.read(sites.primary().id(),0);var accepted=repair(helper,fresh,id,currentFee);
                    var original=state.vehicle(id);long wallet=PlayerGuildFunds.balance(owner.player),revenue=state.revenue(0);
                    client.act(fresh,accepted);
                    helper.assertTrue(PlayerGuildFunds.balance(owner.player)==wallet-currentFee&&state.revenue(0)==revenue+currentFee,
                            "Refreshing and accepting the new displayed quote still permits exactly one original repair");
                    assertRepair(helper,original,state.vehicle(id),changed);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void aircraftTerminalUnavailableAndUnauthorizedRegistrationsExposeNoRepairOrBodylessStore(GameTestHelper helper)throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(helper,false)) {
            var sites=facilities(helper,city);
            try(var activation=new Activation(city.level);var owner=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)) {
                prepare(city,owner,sites.primary());prepare(city,stranger,sites.primary());
                var client=new Client(helper,owner.player);var foreign=new Client(helper,stranger.player);
                if(!absentProvider(helper,city,client,sites.primary())) {
                    var id=purchase(helper,owner.player,sites.primary(),null);var state=TransportService.state(owner.player.server);
                    var data=NativeAircraftData.damaged(city.level,state.vehicle(id));state.captureVehicle(id,data.toString(),777,70,VehicleStatus.STORED);
                    var original=state.vehicle(id);long fee=PrivateAircraftService.repairQuote(owner.player,id);
                    owner.player.setPos(Vec3.atCenterOf(sites.alternate().terminal()));
                    helper.assertTrue(owner.player.blockPosition().distSqr(sites.alternate().terminal())<=24*24
                                    &&InfrastructureServer.isReady(city.level,sites.alternate().id())
                                    &&PrivateAircraftService.supports(PLANE,sites.alternate())&&PrivateAircraftService.repairQuote(owner.player,id)==fee&&fee>0,
                            "Both adjacent completed air terminals are in range and support this model; the alternate request isolates facility identity");
                    var alternate=client.read(sites.alternate().id(),0);noControls(helper,alternate,id);
                    helper.assertTrue(!alternate.rows().isEmpty(),"The alternate terminal was admitted to the real Portal, not rejected by the network's distance guard");
                    var before=unchanged(city,owner.player);client.post(sites.alternate().id(),"aircraft_repair",id.toString(),Long.toString(fee));
                    before.check(helper,city,owner.player,"A locally admitted different terminal cannot repair a registration stored at the original hangar");
                    var foreignBefore=unchanged(city,stranger.player);noControls(helper,foreign.read(sites.primary().id(),0),id);
                    foreign.post(sites.primary().id(),"aircraft_repair",id.toString(),Long.toString(fee));
                    foreignBefore.check(helper,city,stranger.player,"Another native actor cannot expose or spend on the owner's aircraft");
                    before.check(helper,city,owner.player,"Foreign requests also preserve the registered owner's wallet and exact aircraft");
                    owner.player.setPos(Vec3.atCenterOf(sites.primary().terminal()));
                    var healthy=data.copy();healthy.putInt("health",healthy.getInt("max_health"));
                    state.captureVehicle(id,healthy.toString(),777,100,VehicleStatus.STORED);
                    unavailable(helper,city,client,sites.primary(),id,fee,"healthy stored aircraft");
                    state.captureVehicle(id,"{broken",777,70,VehicleStatus.STORED);
                    unavailable(helper,city,client,sites.primary(),id,fee,"malformed stored native data");
                    state.registerVehicle(new Vehicle(original.id(),original.owner(),original.model(),original.garage(),VehicleStatus.RENTED,
                            original.entityId(),null,stranger.player.getUUID(),Math.max(0,SocietyServices.nativeData(owner.player.server).getSimulationCycle())+1,
                            original.purchasePrice(),original.locked(),original.keys(),original.odometer(),70,data.toString()));
                    helper.assertTrue(city.level.getEntity(original.entityId())==null,"Stored-record inputs have not published a native aircraft body");
                    unavailable(helper,city,client,sites.primary(),id,fee,"explicit rented record without a live native body");
                    state.registerVehicle(original);state.captureVehicle(id,data.toString(),777,70,VehicleStatus.PARKED);
                    unavailable(helper,city,client,sites.primary(),id,fee,"explicit parked record without a live native body");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void aircraftTerminalGuildRepairUsesOnlyTheOriginalOwnerTreasury(GameTestHelper helper)throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(helper,false)) {
            var sites=facilities(helper,city);
            try(var activation=new Activation(city.level);var owner=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)) {
                prepare(city,owner,sites.primary());prepare(city,stranger,sites.primary());
                var client=new Client(helper,owner.player);
                if(!absentProvider(helper,city,client,sites.primary()))try(var guild=new GuildFixture(city,owner.player)) {
                    var id=purchase(helper,owner.player,sites.primary(),guild.guild.id);var state=TransportService.state(owner.player.server);
                    var data=NativeAircraftData.damaged(city.level,state.vehicle(id));state.captureVehicle(id,data.toString(),777,70,VehicleStatus.STORED);
                    var original=state.vehicle(id);long fee=PrivateAircraftService.repairQuote(owner.player,id);
                    var page=client.read(sites.primary().id(),16384);var repair=repair(helper,page,id,fee);
                    long personal=PlayerGuildFunds.balance(owner.player),foreignGold=PlayerGuildFunds.balance(stranger.player),treasury=TransportService.balance(owner.player.server,original.owner());
                    long revenue=state.revenue(0),publicGold=city.state.publicBalance(0);var saved=TransportCodec.encode(state);
                    new Client(helper,stranger.player).post(sites.primary().id(),"aircraft_repair",id.toString(),Long.toString(fee));
                    helper.assertTrue(saved.equals(TransportCodec.encode(state))&&TransportService.balance(owner.player.server,original.owner())==treasury
                                    &&PlayerGuildFunds.balance(stranger.player)==foreignGold,
                            "A forged foreign request cannot charge the native guild's original repair account");
                    client.act(page,repair);
                    helper.assertTrue(original.owner().equals(new Actor(ActorKind.GUILD,guild.guild.id))
                                    &&TransportService.balance(owner.player.server,original.owner())==treasury-fee
                                    &&city.data.getGuildEconomyAccount(guild.guild.id).treasury==treasury-fee
                                    &&PlayerGuildFunds.balance(owner.player)==personal&&PlayerGuildFunds.balance(stranger.player)==foreignGold
                                    &&state.revenue(0)==revenue+fee&&city.state.publicBalance(0)==publicGold,
                            "The authenticated guild owner pays exactly the displayed fee from the native treasury, preserving both personal wallets");
                    assertRepair(helper,original,state.vehicle(id),data);
                    var after=TransportCodec.encode(state);client.act(page,repair);
                    helper.assertTrue(after.equals(TransportCodec.encode(state))&&TransportService.balance(owner.player.server,original.owner())==treasury-fee,
                            "Repeating a completed guild repair cannot charge the treasury twice");
                }
            }
        }
        helper.succeed();
    }

    private static void prepare(NativeSocietyCityLifeGameTests.Fixture city,TestHunters actor,InfrastructurePlan.Facility hangar)throws Exception {
        city.registerPlayer(actor.player);actor.state().golds=100_000;actor.player.setPos(Vec3.atCenterOf(hangar.terminal()));
    }
    private record Sites(InfrastructurePlan.Facility primary,InfrastructurePlan.Facility alternate){}
    /** Finish ordinary fixture chunks before scoped terminal admission; this fixture does not initialize modern world generation. */
    private static Sites facilities(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture city)throws Exception {
        int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512;
        int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512;var kind=FacilityKind.HANGAR;
        var firstBox=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        var secondBox=new InfrastructurePlan.Footprint(x,z-kind.depth(),x+kind.width()-1,z-1);
        var first=new InfrastructurePlan.Facility("f/0/0/hangar/0",new SiteKey(0,0),kind,firstBox,80,Direction.NORTH,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,firstBox,80));
        var second=new InfrastructurePlan.Facility("f/0/0/hangar/1",new SiteKey(0,0),kind,secondBox,80,Direction.SOUTH,
                InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,secondBox,80));
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(first,second),List.of(),List.of());
        var checkpoint=InfrastructureSavedData.create(plan);city.state.bind(plan.fingerprint());
        for(var facility:plan.facilities()) {
            var box=facility.footprint();for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)
                for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){city.level.getChunk(cx,cz);checkpoint.markComplete(cx,cz);}
            city.state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
            var entrance=facility.entrance();city.level.setBlock(entrance.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            city.level.setBlock(entrance,Blocks.AIR.defaultBlockState(),3);city.level.setBlock(entrance.above(),Blocks.AIR.defaultBlockState(),3);
        }
        city.active.put(city.level,checkpoint);return new Sites(first,second);
    }
    private static UUID purchase(GameTestHelper helper,ServerPlayer owner,InfrastructurePlan.Facility hangar,UUID guild) {
        var offer=PrivateAircraftService.offers().stream().filter(o->o.model().equals(PLANE)).findFirst().orElseThrow();
        var outcome=guild==null?PrivateAircraftService.purchase(owner,hangar.id(),PLANE,offer.price())
                :PrivateAircraftService.purchaseGuild(owner,guild,hangar.id(),PLANE,offer.price());
        helper.assertTrue(outcome.ok(),"Original paid acquisition supplies the repair registration: "+outcome.message());return outcome.tripId();
    }
    private static List<Action> actions(Snapshot page,UUID id,String verb) {
        return page.rows().stream().flatMap(row->row.actions().stream()).filter(a->a.target().equals(id.toString())&&a.verb().equals(verb)).toList();
    }
    private static Action repair(GameTestHelper helper,Snapshot page,UUID id,long fee) {
        var choices=actions(page,id,"aircraft_repair");helper.assertTrue(fee>0&&choices.size()==1,"This page exposes exactly one payable native quote for the selected registration");
        var action=choices.getFirst();helper.assertTrue(action.value().equals(Long.toString(fee))
                        &&(action.label().contains(Long.toString(fee))||page.rows().stream().filter(row->row.actions().contains(action))
                        .flatMap(row->row.lines().stream()).anyMatch(line->line.contains(Long.toString(fee))&&line.contains("gold"))),
                "The action carries and visibly displays the original owner's exact repair fee");return action;
    }
    private static void noControls(GameTestHelper helper,Snapshot page,UUID id) {
        helper.assertTrue(page.offset()==0&&page.rows().size()==page.total()
                        &&actions(page,id,"aircraft_repair").isEmpty()&&actions(page,id,"vehicle_store").isEmpty(),
                "Unavailable repair or absent native storage body cannot advertise a payable Repair or Store action");
    }
    private static void unavailable(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture city,Client client,
                                    InfrastructurePlan.Facility facility,UUID id,long oldFee,String reason) {
        var before=unchanged(city,client.player);noControls(helper,client.read(facility.id(),0),id);
        client.post(facility.id(),"aircraft_repair",id.toString(),Long.toString(oldFee));before.check(helper,city,client.player,"Unavailable "+reason+" preserves the exact registration and balances");
    }
    private record Unchanged(CompoundTag transport,String city,long wallet,Vec3 position) {
        void check(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,ServerPlayer player,String message) {
            helper.assertTrue(transport.equals(TransportCodec.encode(TransportService.state(player.server)))
                            &&city.equals(CityLifeCodec.encode(fixture.state))&&wallet==PlayerGuildFunds.balance(player)&&position.equals(player.position()),message);
        }
    }
    private static Unchanged unchanged(NativeSocietyCityLifeGameTests.Fixture city,ServerPlayer player) {
        return new Unchanged(TransportCodec.encode(TransportService.state(player.server)),CityLifeCodec.encode(city.state),PlayerGuildFunds.balance(player),player.position());
    }
    private static void assertRepair(GameTestHelper helper,Vehicle original,Vehicle actual,CompoundTag data)throws Exception {
        var expected=data.copy();expected.putInt("health",expected.getInt("max_health"));var repaired=TagParser.parseTag(actual.nativeData());
        helper.assertTrue(repaired.equals(expected)&&repaired.getCompound("upgrades").equals(data.getCompound("upgrades"))
                        &&actual.equals(new Vehicle(original.id(),original.owner(),original.model(),original.garage(),VehicleStatus.STORED,
                        original.entityId(),original.trip(),original.renter(),original.rentalUntil(),original.purchasePrice(),original.locked(),
                        original.keys(),original.odometer(),100,actual.nativeData())),
                "Repair changes only native health and registered condition; native fuel, partially burned fuel, exact cargo, installed parts and identity remain intact");
    }
    private static boolean absentProvider(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture city,Client client,InfrastructurePlan.Facility hangar) {
        boolean loaded=ModList.get().isLoaded("simpleplanes");
        com.mojang.logging.LogUtils.getLogger().info("Aircraft terminal native control: simpleplanes loaded={}, branch={}",loaded,
                loaded?"native aircraft repair":"unavailable provider rejection");
        if(loaded)return false;
        var id=UUID.randomUUID();var state=TransportService.state(client.player.server);
        state.registerVehicle(new Vehicle(id,new Actor(ActorKind.PLAYER,client.player.getUUID()),PLANE,hangar.id(),VehicleStatus.STORED,
                UUID.randomUUID(),null,null,-1,12_800,true,Set.of(),777,70,"{health:7,max_health:10}"));
        var before=unchanged(city,client.player);var page=client.read(hangar.id(),0);noControls(helper,page,id);
        helper.assertTrue(page.rows().stream().flatMap(row->row.actions().stream()).noneMatch(action->action.verb().equals("vehicle_recover")),
                "The Garage exposes no recovery action while the native road vehicle provider is absent");
        client.post(hangar.id(),"aircraft_repair",id.toString(),"768");client.post(hangar.id(),"vehicle_repair",id.toString(),"768");
        var recovery=client.post(hangar.id(),"vehicle_recover",id.toString(),hangar.id()+"|1");noControls(helper,recovery.snapshot(),id);
        helper.assertTrue(recovery.snapshot().rows().stream().flatMap(row->row.actions().stream()).noneMatch(action->action.verb().equals("vehicle_recover")),
                "A forged recovery request cannot expose a recovery action without its native provider");
        before.check(helper,city,client.player,"With native transport providers absent, actual Garage reads and forged repair and recovery verbs preserve wallet, position and exact stored state");
        return true;
    }
    private static final class Client {
        final GameTestHelper helper;final ServerPlayer player;long sequence;Request last;
        Client(GameTestHelper helper,ServerPlayer player){this.helper=helper;this.player=player;}
        Snapshot read(String facility,int offset){return send(facility,offset,"read","","",0).snapshot();}
        Reply act(Snapshot page,Action action){return send(page.facility(),page.offset(),action.verb(),action.target(),action.value(),page.revision());}
        Reply post(String facility,String verb,String target,String value){return send(facility,0,verb,target,value,0);}
        private Reply send(String facility,int offset,String verb,String target,String value,long revision) {
            helper.assertTrue(++sequence<=12,"This synchronous transaction case stays within the original request budget");
            last=new Request(sequence,facility,Section.GARAGE,offset,verb,target,value,revision);var reply=submit(helper,player,last);
            helper.assertTrue(reply!=null,"A fresh request inside the unchanged budget receives an explicit response");return reply;
        }
    }
    private static Reply submit(GameTestHelper helper,ServerPlayer player,Request request) {
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),player.serverLevel().registryAccess());
        try {
            Request.CODEC.encode(wire,request);var decoded=Request.CODEC.decode(wire);helper.assertTrue(request.equals(decoded)&&wire.readableBytes()==0,"Original request codec retains the actual quote and registration");
            var reply=CityTerminalNetwork.handle(player,decoded);if(reply==null)return null;
            wire.clear();Reply.CODEC.encode(wire,reply);var received=Reply.CODEC.decode(wire);
            helper.assertTrue(reply.equals(received)&&received.request()==request.request()&&wire.readableBytes()==0,"Original reply codec retains the matching bounded terminal result");return received;
        } finally {wire.release();}
    }
    /** Native construction is reached only when the installed provider exists. The entity is never published or flown. */
    private static final class NativeAircraftData {
        static CompoundTag damaged(ServerLevel level,Vehicle vehicle) {
            var aircraft=com.huntersandgates.transport.aircraft.SimplePlanesAdapter.create(level,vehicle.entityId(),vehicle.model(),Vec3.ZERO,0);
            try {
                var serial=UUID.randomUUID();aircraft.getPersistentData().putUUID("fixture_original_aircraft",serial);
                var cargo=new ItemStack(Items.DIAMOND_PICKAXE);cargo.setDamageValue(37);cargo.set(DataComponents.CUSTOM_NAME,Component.literal("Original repair-counter luggage"));
                var custom=new CompoundTag();custom.putUUID("serial",serial);cargo.set(DataComponents.CUSTOM_DATA,CustomData.of(custom));
                var chest=(xyz.przemyk.simpleplanes.upgrades.storage.ChestUpgrade)aircraft.upgrades.get(
                        xyz.przemyk.simpleplanes.setup.SimplePlanesRegistries.UPGRADE_TYPE.getKey(xyz.przemyk.simpleplanes.setup.SimplePlanesUpgrades.CHEST.get()));
                chest.itemStackHandler.setStackInSlot(0,cargo);
                var engine=(xyz.przemyk.simpleplanes.upgrades.engines.furnace.FurnaceEngineUpgrade)aircraft.engineUpgrade;
                engine.itemStackHandler.setStackInSlot(0,new ItemStack(Items.COAL,11));engine.burnTime=733;engine.burnTimeTotal=1600;aircraft.setHealth(7);
                return com.huntersandgates.transport.aircraft.SimplePlanesAdapter.capture(aircraft);
            } finally {aircraft.discard();}
        }
    }
    private static final class GuildFixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture city;final GuildData guild;final SocietyPlayerProfile profile,previous;
        GuildFixture(NativeSocietyCityLifeGameTests.Fixture city,ServerPlayer owner) {
            this.city=city;guild=GuildSavedData.get(city.level).createGuild("Aircraft repair "+UUID.randomUUID(),owner.getUUID(),owner.getGameProfile().getName());
            previous=city.data.getPlayerProfile(owner.getUUID());profile=new SocietyPlayerProfile(owner.getUUID());profile.guildId=guild.id;profile.role=PlayerGuildRole.OWNER;
            city.data.putPlayerProfile(profile);city.data.getOrCreateGuildEconomyAccount(guild.id).treasury=100_000;
        }
        @Override public void close() {
            city.data.allPlayerProfiles().remove(profile);if(previous!=null)city.data.putPlayerProfile(previous);
            city.data.removeGuildEconomyAccount(guild.id);city.data.removeProfile(guild.id);GuildSavedData.get(city.level).deleteGuild(guild.id);GuildSavedData.get(city.level).markDirty();
        }
    }
    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable {
        private final ServerLevel level;private final Map<ServerLevel,Boolean> active;private final Boolean previous;
        Activation(ServerLevel level)throws Exception {
            this.level=level;var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        @Override public void close(){active.remove(level);if(previous!=null)active.put(level,previous);}
    }
}
