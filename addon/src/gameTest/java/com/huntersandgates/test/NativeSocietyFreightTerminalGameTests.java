package com.huntersandgates.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalPortal;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native terminal transactions over explicit commissioned facility and route
 * fixtures. Saved arrival/history inputs are projection controls, not physical
 * cargo movement; native codec reload is not a process restart or world rejoin. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyFreightTerminalGameTests {
    private static final String BATCH="society_freight_terminal";
    private static final List<Mode> FREIGHT_MODES=List.of(Mode.FREIGHT_ROAD,Mode.FREIGHT_RAIL,Mode.FREIGHT_WATER,Mode.FREIGHT_AIR);

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void freightTerminalQuotesEveryFreightModeAndHonorsTheDisplayedFareCap(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);var sender=TestHunters.unawakened(helper)) {
            var terminals=terminals(helper,fixture);fixture.registerPlayer(sender.player);
            sender.state().golds=1_000;at(sender.player,terminals.origin());var original=original("Quoted native parcel");
            sender.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());var transport=TransportService.state(fixture.level.getServer());
            Route previous=null;CityTerminalNetwork.Snapshot quoted=null;
            for(var mode:FREIGHT_MODES) {
                if(previous!=null)transport.register(previous.withStatus(ServiceStatus.CLOSED,"explicit_closed_fixture_service"));
                previous=route("fixture/freight/"+mode.name().toLowerCase(java.util.Locale.ROOT),terminals,mode,7);
                transport.register(previous);var saved=TransportCodec.encode(transport);var city=CityLifeCodec.encode(fixture.state);
                // Exercise the same stale-offset clamp used by real terminal paging.
                quoted=read(sender.player,terminals.origin(),16384);var send=action(quoted,"freight_send");
                helper.assertTrue(quoted.offset()==quoted.total()-1&&quoted.rows().size()==1
                                &&quoted.rows().getFirst().lines().stream().noneMatch(String::isBlank)
                                &&send.target().equals(terminals.destination().id())&&send.value().equals(sender.player.getUUID()+"|7"),
                        "The visible clamped row quotes the actual "+mode+" service and includes the self-recipient and exact displayed cap");
                helper.assertTrue(saved.equals(TransportCodec.encode(transport))&&city.equals(CityLifeCodec.encode(fixture.state))
                                &&ItemStack.matches(original,sender.player.getMainHandItem())&&PlayerGuildFunds.balance(sender.player)==1_000,
                        "Reading a freight quote cannot book a trip, take cargo or debit the native wallet");
            }
            var oldAction=action(quoted,"freight_send");
            transport.register(previous.withStatus(ServiceStatus.CLOSED,"explicit_superseded_fixture_service"));
            var raised=route("fixture/freight/raised",terminals,Mode.FREIGHT_AIR,9);transport.register(raised);
            var before=TransportCodec.encode(transport);var cityBefore=CityLifeCodec.encode(fixture.state);
            var refused=act(sender.player,quoted,oldAction);
            unchanged(helper,sender.player,original,1_000,fixture,before,cityBefore,
                    "A higher replacement fare cannot consume the exact held stack or exceed the earlier displayed consent");
            helper.assertTrue(!refused.message().isBlank(),"A rejected old fare gives terminal feedback");
            var fresh=read(sender.player,terminals.origin(),0);var freshAction=action(fresh,"freight_send");
            helper.assertTrue(freshAction.value().equals(sender.player.getUUID()+"|9"),"Refresh displays the replacement route's actual fare");
            var sent=act(sender.player,fresh,freshAction);var parcel=fixture.state.parcels().iterator().next();var trip=transport.trip(parcel.trip());
            helper.assertTrue(sent.message().contains("dispatched")&&sender.player.getMainHandItem().isEmpty()
                            &&PlayerGuildFunds.balance(sender.player)==991&&fixture.state.parcels().size()==1&&transport.trips().size()==1
                            &&trip.actor().equals(new Actor(ActorKind.PLAYER,sender.player.getUUID()))&&trip.purpose()==Purpose.FREIGHT
                            &&trip.paid()==9&&trip.refundable()==9&&trip.cargo().equals(parcel.id().toString())
                            &&trip.routes().equals(List.of(raised.id()))&&trip.status()==Status.WAITING&&!trip.materialized(),
                    "One terminal dispatch pays precisely the accepted native fare and links one original parcel to one waiting freight trip");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void freightTerminalUnavailableEmptyAndMalformedRequestsPreserveItemAndWallet(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);var sender=TestHunters.unawakened(helper)) {
            var terminals=terminals(helper,fixture);fixture.registerPlayer(sender.player);sender.state().golds=1_000;
            at(sender.player,terminals.origin());var original=original("Undispatched exact parcel");sender.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var transport=TransportService.state(fixture.level.getServer());var unavailable=read(sender.player,terminals.origin(),0);
            helper.assertTrue(unavailable.rows().stream().flatMap(row->row.actions().stream()).noneMatch(a->a.verb().equals("freight_send"))
                            &&unavailable.rows().stream().filter(row->row.title().startsWith("Delivery to "))
                                    .anyMatch(row->row.lines().stream().anyMatch(line->line.contains("No verified operational service"))),
                    "An unavailable destination explains the missing route and has no dispatch action");
            var before=TransportCodec.encode(transport);var cityBefore=CityLifeCodec.encode(fixture.state);
            act(sender.player,unavailable,send(terminals.destination(),sender.player.getUUID()+"|7"));
            unchanged(helper,sender.player,original,1_000,fixture,before,cityBefore,"A forged unavailable dispatch cannot pay or escrow cargo");
            transport.register(route("fixture/freight/available",terminals,Mode.FREIGHT_ROAD,7));
            sender.player.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var empty=read(sender.player,terminals.origin(),0);
            helper.assertTrue(empty.rows().stream().flatMap(row->row.actions().stream()).noneMatch(a->a.verb().equals("freight_send"))
                            &&empty.rows().stream().flatMap(row->row.lines().stream()).anyMatch(line->line.contains("Hold an item stack")),
                    "An operational service still requires the original held stack before showing dispatch");
            before=TransportCodec.encode(transport);cityBefore=CityLifeCodec.encode(fixture.state);
            act(sender.player,empty,send(terminals.destination(),sender.player.getUUID()+"|7"));
            unchanged(helper,sender.player,ItemStack.EMPTY,1_000,fixture,before,cityBefore,"Posting an empty-hand dispatch cannot debit the native wallet");
            sender.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());var page=read(sender.player,terminals.origin(),0);
            String recipient=sender.player.getUUID().toString();
            for(String invalid:List.of("",recipient,recipient+"|-1",recipient+"|"+(TransportState.MAX_MONEY+1),
                    recipient+"|not-a-fare","not-a-uuid|7",recipient+"|7|extra")) {
                var denied=act(sender.player,page,send(terminals.destination(),invalid));
                helper.assertTrue(!denied.message().isBlank(),"Malformed fare consent returns an explanation");
                unchanged(helper,sender.player,original,1_000,fixture,before,cityBefore,"Malformed recipient/fare input cannot create a parcel or charge native gold: "+invalid);
            }
            sender.state().golds=6;act(sender.player,page,action(page,"freight_send"));
            unchanged(helper,sender.player,original,6,fixture,before,cityBefore,"The actual wallet is also a cap when it falls below the displayed fare");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void freightTerminalCancellationRefundAndReturnSurviveNativeCodecReload(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);var sender=TestHunters.unawakened(helper);
                var recipient=TestHunters.unawakened(helper)) {
            var terminals=terminals(helper,fixture);fixture.registerPlayer(sender.player);fixture.registerPlayer(recipient.player);
            sender.state().golds=1_000;recipient.state().golds=200;at(sender.player,terminals.origin());at(recipient.player,terminals.origin());
            var original=original("Returned original parcel");sender.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var transport=TransportService.state(fixture.level.getServer());transport.register(route("fixture/freight/return",terminals,Mode.FREIGHT_ROAD,7));
            var page=read(sender.player,terminals.origin(),0);
            act(sender.player,page,send(terminals.destination(),recipient.player.getUUID()+"|7"));
            var parcel=fixture.state.parcels().iterator().next();UUID parcelId=parcel.id(),tripId=parcel.trip();
            var waiting=read(sender.player,terminals.origin(),0);var cancel=action(waiting,"freight_cancel");
            helper.assertTrue(cancel.target().equals(parcelId.toString())&&PlayerGuildFunds.balance(sender.player)==993
                            &&parcelRow(allRows(recipient.player,terminals.origin()),parcelId).actions().isEmpty(),
                    "Only the original sender can cancel the matching waiting, unmaterialized freight ticket");
            var cancelled=act(sender.player,waiting,cancel);
            helper.assertTrue(cancelled.message().contains("Dispatch cancelled")&&PlayerGuildFunds.balance(sender.player)==1_000
                            &&transport.refund(new Actor(ActorKind.PLAYER,sender.player.getUUID()))==0
                            &&transport.trip(tripId).status()==Status.CANCELLED&&parcel.status()==CityLifeState.ParcelStatus.RETURNED
                            &&parcel.collectionFacility().equals(terminals.origin().id())&&sender.player.getMainHandItem().isEmpty(),
                    "Actual cancellation refunds unused native fare and keeps the original item in return custody");
            var returned=reload(fixture);
            helper.assertTrue(returned.cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.RETURNED
                            &&returned.cityLife().parcel(parcelId).trip().equals(tripId)&&returned.transport().trip(tripId).status()==Status.CANCELLED,
                    "The native save codec retains the exact returned parcel and its original cancelled trip");
            at(sender.player,terminals.destination());var before=TransportCodec.encode(returned.transport());var cityBefore=CityLifeCodec.encode(returned.cityLife());
            var remote=parcelRow(allRows(sender.player,terminals.destination()),parcelId);
            helper.assertTrue(remote.actions().stream().anyMatch(a->a.verb().equals("navigate")&&a.target().equals(terminals.origin().id()))
                            &&remote.actions().stream().noneMatch(a->Set.of("freight_claim","freight_cancel").contains(a.verb()))
                            &&remote.lines().contains("Collect at "+terminals.origin().address()),
                    "Returned-cargo directions identify its real departure collection facility instead of the outbound destination");
            helper.assertTrue(before.equals(TransportCodec.encode(returned.transport()))&&cityBefore.equals(CityLifeCodec.encode(returned.cityLife())),
                    "Reading the returned parcel does not move cargo or alter its completed transport record");
            var wrongCollector=read(recipient.player,terminals.origin(),0);
            helper.assertTrue(parcelRow(allRows(recipient.player,terminals.origin()),parcelId).actions().isEmpty(),
                    "The former destination recipient cannot collect cargo returned to its sender");
            act(recipient.player,wrongCollector,new CityTerminalNetwork.Action("Collect","freight_claim",parcelId.toString(),""));
            helper.assertTrue(recipient.player.getMainHandItem().isEmpty()&&PlayerGuildFunds.balance(recipient.player)==200
                            &&returned.cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.RETURNED,
                    "The original claim owner also rejects a forged return collection by the wrong actor");
            at(sender.player,terminals.origin());var collection=read(sender.player,terminals.origin(),0);var claim=action(collection,"freight_claim");
            act(sender.player,collection,claim);
            helper.assertTrue(ItemStack.matches(original,sender.player.getMainHandItem())&&PlayerGuildFunds.balance(sender.player)==1_000
                            &&returned.cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.CLAIMED&&returned.transport().trip(tripId)==null,
                    "Local collection releases the original wear and custom serial once and retires only its matching terminal freight trip");
            var claimed=reload(fixture);act(sender.player,collection,claim);act(sender.player,waiting,cancel);
            helper.assertTrue(claimed.cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.CLAIMED
                            &&claimed.transport().trip(tripId)==null&&PlayerGuildFunds.balance(sender.player)==1_000
                            &&sender.player.getInventory().items.stream().filter(stack->ItemStack.matches(original,stack)).count()==1
                            &&parcelRow(allRows(sender.player,terminals.origin()),parcelId).actions().isEmpty(),
                    "A second codec reload preserves the claim tombstone; old collection and cancellation actions cannot replay");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void freightTerminalSavedArrivalKeepsRecipientPrivacyReadinessAndBoundedHistory(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);var sender=TestHunters.unawakened(helper);
                var recipient=TestHunters.unawakened(helper)) {
            var terminals=terminals(helper,fixture);fixture.registerPlayer(sender.player);fixture.registerPlayer(recipient.player);
            sender.state().golds=1_000;recipient.state().golds=200;at(sender.player,terminals.origin());at(recipient.player,terminals.origin());
            var original=original("Recipient's original parcel");sender.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var transport=TransportService.state(fixture.level.getServer());var route=route("fixture/freight/saved-arrival",terminals,Mode.FREIGHT_RAIL,7);transport.register(route);
            act(sender.player,read(sender.player,terminals.origin(),0),send(terminals.destination(),recipient.player.getUUID()+"|7"));
            var parcel=fixture.state.parcels().iterator().next();UUID parcelId=parcel.id();
            var cityJson=JsonParser.parseString(CityLifeCodec.encode(fixture.state)).getAsJsonObject();
            long cycle=CityLifeService.cycle(fixture.level.getServer());long now=TransportService.clock(fixture.level.getServer());
            // Explicit saved outcomes only: no server clock, vehicle body or travel advancement is changed.
            var savedTrip=TransportCodec.encode(transport);
            var tripTag=savedTrip.getList("trips",Tag.TAG_COMPOUND).getCompound(0);
            tripTag.putString("status",Status.ARRIVED.name());tripTag.putLong("refund",0);tripTag.putLong("elapsed",route.duration());
            tripTag.putLong("last",now);tripTag.putLong("completed",now);
            var earned=new CompoundTag();earned.putInt("country",0);earned.putLong("amount",7);savedTrip.getList("revenue",Tag.TAG_COMPOUND).add(earned);
            installSavedFixture(fixture,cityJson,savedTrip);
            String inTransit=CityLifeCodec.encode(SocietyServices.state(fixture.level.getServer()).cityLife());
            var awaiting=parcelRow(allRows(sender.player,terminals.origin()),parcelId);
            helper.assertTrue(awaiting.title().contains("In transit")&&awaiting.actions().isEmpty()
                            &&CityLifeCodec.encode(SocietyServices.state(fixture.level.getServer()).cityLife()).equals(inTransit),
                    "Reading an arrived ticket neither cancels it nor promotes its still-in-transit parcel before the original freight owner records arrival");
            var actual=cityJson.getAsJsonArray("parcels").get(0).getAsJsonObject();
            actual.addProperty("status",CityLifeState.ParcelStatus.READY.name());actual.addProperty("completedCycle",cycle);
            var history=new ArrayList<UUID>();
            for(int index=1;index<=4;index++) {
                UUID id=UUID.fromString(index+"0000000-0000-0000-0000-000000000001");history.add(id);
                cityJson.getAsJsonArray("parcels").add(claimed(id,UUID.randomUUID(),recipient.player.getUUID(),terminals.origin(),terminals.destination(),cycle));
            }
            UUID foreign=UUID.fromString("50000000-0000-0000-0000-000000000001"),guild=UUID.fromString("60000000-0000-0000-0000-000000000001");
            cityJson.getAsJsonArray("parcels").add(claimed(foreign,UUID.randomUUID(),UUID.randomUUID(),terminals.origin(),terminals.destination(),cycle));
            var guildParcel=claimed(guild,recipient.player.getUUID(),recipient.player.getUUID(),terminals.origin(),terminals.depot(),cycle);
            guildParcel.addProperty("guildCrystalRank",1);cityJson.getAsJsonArray("parcels").add(guildParcel);
            installSavedFixture(fixture,cityJson,savedTrip);
            var restored=reload(fixture);var cityBefore=CityLifeCodec.encode(restored.cityLife());var before=TransportCodec.encode(restored.transport());
            var rows=allRows(recipient.player,terminals.origin());var parcels=rows.stream().filter(row->row.title().startsWith("Parcel · ")).toList();
            helper.assertTrue(parcels.size()==4&&parcels.stream().anyMatch(row->row.title().endsWith(shortId(parcelId)))
                            &&history.subList(0,3).stream().allMatch(id->parcels.stream().anyMatch(row->row.title().endsWith(shortId(id))))
                            &&List.of(history.getLast(),foreign,guild).stream().noneMatch(id->parcels.stream().anyMatch(row->row.title().endsWith(shortId(id))))
                            &&parcels.stream().filter(row->row.title().contains("Claimed")).allMatch(row->row.actions().isEmpty()),
                    "The exact player sees its active parcel and only three claimed outcomes with stable tied-cycle order; unrelated and guild custody stays private");
            var remote=parcelRow(rows,parcelId);
            helper.assertTrue(remote.actions().stream().anyMatch(a->a.verb().equals("navigate")&&a.target().equals(terminals.destination().id()))
                            &&remote.actions().stream().noneMatch(a->a.verb().equals("freight_claim")),
                    "The saved recipient gets directions to the actual arrival facility while away from collection");
            at(sender.player,terminals.destination());
            helper.assertTrue(parcelRow(allRows(sender.player,terminals.destination()),parcelId).actions().isEmpty(),
                    "A sender cannot collect or cancel an arrived parcel designated for another player");
            helper.assertTrue(cityBefore.equals(CityLifeCodec.encode(restored.cityLife()))&&before.equals(TransportCodec.encode(restored.transport()))
                            &&PlayerGuildFunds.balance(sender.player)==993&&PlayerGuildFunds.balance(recipient.player)==200,
                    "Saved-arrival and history reads do not advance freight or move native funds");
            at(recipient.player,terminals.destination());var ready=fixture.active.get(fixture.level);
            try {
                fixture.active.put(fixture.level,InfrastructureSavedData.create(ready.plan()));
                var uncommissioned=read(recipient.player,terminals.destination(),0);
                helper.assertTrue(parcelRow(allRows(recipient.player,terminals.destination()),parcelId).actions().isEmpty(),
                        "A nearby but uncommissioned collection facility has no collection action");
                act(recipient.player,uncommissioned,new CityTerminalNetwork.Action("Collect","freight_claim",parcelId.toString(),""));
                helper.assertTrue(recipient.player.getMainHandItem().isEmpty()&&restored.cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.READY,
                        "The original claim owner also rejects an uncommissioned terminal");
            } finally {fixture.active.put(fixture.level,ready);}
            var local=read(recipient.player,terminals.destination(),0);var claim=action(local,"freight_claim");
            act(recipient.player,local,claim);act(recipient.player,local,claim);
            helper.assertTrue(ItemStack.matches(original,recipient.player.getMainHandItem())
                            &&recipient.player.getInventory().items.stream().filter(stack->ItemStack.matches(original,stack)).count()==1
                            &&PlayerGuildFunds.balance(recipient.player)==200&&restored.transport().revenue(0)==7,
                    "Only the commissioned local recipient receives the original arrived stack, once, without a second fare or revenue credit");
        }
        helper.succeed();
    }

    private record Terminals(InfrastructurePlan.Facility origin,InfrastructurePlan.Facility destination,InfrastructurePlan.Facility depot){}
    private static Terminals terminals(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture)throws Exception {
        int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512;
        int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512;
        var origin=facility(FacilityKind.FREIGHT_TERMINAL,0,x,z);
        var destination=facility(FacilityKind.FREIGHT_TERMINAL,1,x+192,z);
        var depot=facility(FacilityKind.RESOURCE_DEPOT,0,x+384,z);
        var facilities=List.of(origin,destination,depot);
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
        var checkpoint=InfrastructureSavedData.create(plan);helper.assertTrue(fixture.state.bind(plan.fingerprint()),"Disposable freight state binds the actual fixture infrastructure plan");
        // Same explicit completion setup as the existing native city-service fixture; no world-generation claim.
        for(var facility:facilities) {
            var bounds=facility.footprint();
            for(int cx=Math.floorDiv(bounds.minX(),16);cx<=Math.floorDiv(bounds.maxX(),16);cx++)
                for(int cz=Math.floorDiv(bounds.minZ(),16);cz<=Math.floorDiv(bounds.maxZ(),16);cz++) {
                    fixture.level.getChunk(cx,cz);checkpoint.markComplete(cx,cz);
                }
            fixture.state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
            var entry=facility.entrance();fixture.level.setBlock(entry.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            fixture.level.setBlock(entry,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(entry.above(),Blocks.AIR.defaultBlockState(),3);
        }
        fixture.active.put(fixture.level,checkpoint);return new Terminals(origin,destination,depot);
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int index,int x,int z) {
        var footprint=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/"+index,new SiteKey(0,0),kind,
                footprint,80,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,80));
    }
    private static Route route(String id,Terminals terminals,Mode mode,long fare) {
        return new Route(id,terminals.origin().id(),terminals.destination().id(),mode,0,192,fare,10,1,ServiceStatus.READY,"explicit_terminal_freight_fixture",List.of());
    }
    private static ItemStack original(String name) {
        var stack=new ItemStack(Items.DIAMOND_SWORD);stack.setDamageValue(37);stack.set(DataComponents.CUSTOM_NAME,Component.literal(name));
        var data=new CompoundTag();data.putString("serial",UUID.randomUUID().toString());stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));return stack;
    }
    private static void at(ServerPlayer player,InfrastructurePlan.Facility facility){player.setPos(Vec3.atCenterOf(facility.entrance()));}
    private static CityTerminalNetwork.Action send(InfrastructurePlan.Facility destination,String accepted){return new CityTerminalNetwork.Action("Send","freight_send",destination.id(),accepted);}
    private static CityTerminalNetwork.Snapshot read(ServerPlayer player,InfrastructurePlan.Facility facility,int offset) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,facility.id(),CityTerminalNetwork.Section.SERVICES,offset,"read","","",0));
    }
    private static CityTerminalNetwork.Snapshot act(ServerPlayer player,CityTerminalNetwork.Snapshot page,CityTerminalNetwork.Action action) {
        return CityTerminalPortal.handle(player,new CityTerminalNetwork.Request(0,page.facility(),page.section(),page.offset(),action.verb(),action.target(),action.value(),page.revision()));
    }
    private static CityTerminalNetwork.Action action(CityTerminalNetwork.Snapshot page,String verb) {
        return page.rows().stream().flatMap(row->row.actions().stream()).filter(a->a.verb().equals(verb)).findFirst().orElseThrow();
    }
    private static List<CityTerminalNetwork.Row> allRows(ServerPlayer player,InfrastructurePlan.Facility facility) {
        var first=read(player,facility,0);var rows=new ArrayList<>(first.rows());
        for(int offset=CityTerminalNetwork.PAGE_SIZE;offset<first.total();offset+=CityTerminalNetwork.PAGE_SIZE)rows.addAll(read(player,facility,offset).rows());
        return List.copyOf(rows);
    }
    private static String shortId(UUID id){return id.toString().substring(0,8);}
    private static CityTerminalNetwork.Row parcelRow(List<CityTerminalNetwork.Row> rows,UUID parcel) {
        return rows.stream().filter(row->row.title().startsWith("Parcel · ")&&row.title().endsWith(shortId(parcel))).findFirst().orElseThrow();
    }
    private static void unchanged(GameTestHelper helper,ServerPlayer player,ItemStack held,long gold,
            NativeSocietyCityLifeGameTests.Fixture fixture,CompoundTag transport,String city,String message) {
        var services=SocietyServices.state(fixture.level.getServer());
        helper.assertTrue(ItemStack.matches(held,player.getMainHandItem())&&PlayerGuildFunds.balance(player)==gold
                        &&transport.equals(TransportCodec.encode(services.transport()))&&city.equals(CityLifeCodec.encode(services.cityLife())),message);
    }
    private static SocietyServicesState reload(NativeSocietyCityLifeGameTests.Fixture fixture)throws Exception {
        var loaded=NativeSocietyCityLifeGameTests.load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
        var services=((SocietyServicesCarrier)(Object)loaded).hg$getServices();fixture.carrier.hg$setServices(services);return services;
    }
    private static void installSavedFixture(NativeSocietyCityLifeGameTests.Fixture fixture,JsonObject city,CompoundTag transport) {
        var saved=SocietyServices.state(fixture.level.getServer());
        fixture.carrier.hg$setServices(new SocietyServicesState(saved.life(),saved.commerce(),saved.civic(),saved.policyRevision(),
                saved.autonomousSummits(),saved.autonomousTactics(),saved.raidDebriefs(),CityLifeCodec.decode(city.toString()),TransportCodec.decode(transport)));
    }
    private static JsonObject claimed(UUID id,UUID sender,UUID recipient,InfrastructurePlan.Facility origin,InfrastructurePlan.Facility destination,long cycle) {
        var value=new JsonObject();value.addProperty("id",id.toString());value.addProperty("sender",sender.toString());value.addProperty("recipient",recipient.toString());
        value.addProperty("origin",origin.id());value.addProperty("destination",destination.id());value.addProperty("openedCycle",cycle);
        value.addProperty("trip",UUID.randomUUID().toString());value.addProperty("item","");value.addProperty("status",CityLifeState.ParcelStatus.CLAIMED.name());value.addProperty("completedCycle",cycle);
        return value;
    }
}
