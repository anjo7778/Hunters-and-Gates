package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityServiceDiscovery;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native command/access regressions with disposable facility fixtures. Explicit
 * placement and player positioning are component setup, not a walked-city claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityServiceDiscoveryGameTests {
    @GameTest(template="empty",batch="huntersgates_city_terminal",timeoutTicks=100)
    public static void servicesCommandOpensOriginalDirectoryAtUnlistedShopAndHospital(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var counters=new PreparedCounters(fixture.level,fixture.shop.terminal(),fixture.hospital.terminal());
            var activation=new Activation(fixture.level);
            var actor=TestHunters.unawakened(helper)){
            actor.state().golds=1_000;
            for(var facility:List.of(fixture.shop,fixture.hospital)){
                var property=fixture.state.property(facility.id());
                helper.assertTrue(!property.listed()&&property.equipment().isEmpty()&&!property.mayManage(actor.player.getUUID()),
                        "Ordinary shop and hospital registrations are omitted by the property-list filter");
                fixture.level.setBlock(facility.terminal(),Blocks.LECTERN.defaultBlockState(),3);
                actor.player.setPos(Vec3.atCenterOf(facility.terminal()));
                String before=CityLifeCodec.encode(fixture.state);
                int chunks=fixture.level.getChunkSource().getLoadedChunksCount();
                var replies=replies(command(actor));
                helper.assertTrue(replies.size()==1&&replies.getFirst().snapshot().facility().equals(facility.id())
                                &&replies.getFirst().snapshot().section()==CityTerminalNetwork.Section.DIRECTORY
                                &&!replies.getFirst().snapshot().rows().isEmpty(),
                        "The registered command sends the original DIRECTORY reply at the actual local lectern");
                helper.assertTrue(before.equals(CityLifeCodec.encode(fixture.state))&&actor.state().golds==1_000,
                        "Directory entry does not create property, seed capital, settle purchases or debit native gold");
                helper.assertTrue(fixture.level.getChunkSource().getLoadedChunksCount()==chunks,
                        "Opening the directory does not load additional chunks");
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_city_terminal",timeoutTicks=100)
    public static void unloadedRecordedTerminalsGiveBoundedDirectionsWithoutOpeningOrMutation(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
            var activation=new Activation(fixture.level);
            var actor=TestHunters.unawakened(helper)){
            // Disposable saved metadata deliberately has completion records but no
            // loaded blocks. It must never stand in for physical terminal access.
            var facilities=new ArrayList<InfrastructurePlan.Facility>();
            for(int index=0;index<4;index++){
                var kind=FacilityKind.SHOP;
                int x=1_700_000+(3-index)*128,z=1_700_000;
                var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
                facilities.add(new InfrastructurePlan.Facility("f/0/0/shop/"+index,new SiteKey(0,0),kind,box,80,
                        Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,box,80)));
            }
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
            constructor.setAccessible(true);
            var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
            var checkpoint=InfrastructureSavedData.create(plan);
            fixture.state.bind(plan.fingerprint());
            for(var facility:facilities){
                fixture.state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
                for(int x=Math.floorDiv(facility.footprint().minX(),16);x<=Math.floorDiv(facility.footprint().maxX(),16);x++)
                    for(int z=Math.floorDiv(facility.footprint().minZ(),16);z<=Math.floorDiv(facility.footprint().maxZ(),16);z++)checkpoint.markComplete(x,z);
                helper.assertTrue(!fixture.level.hasChunkAt(facility.terminal()),"The far fixture terminal must start unloaded");
            }
            fixture.active.put(fixture.level,checkpoint);
            actor.player.setPos(Vec3.atCenterOf(facilities.getLast().terminal()));
            actor.state().golds=1_000;
            fixture.data.setDirty(false);
            String before=CityLifeCodec.encode(fixture.state);
            int chunks=fixture.level.getChunkSource().getLoadedChunksCount();
            var lookup=CityServiceDiscovery.locate(actor.player);
            helper.assertTrue(lookup.nearby().isEmpty()&&lookup.recorded().size()==CityServiceDiscovery.MAX_LOCATIONS
                            &&lookup.recorded().getFirst().id().equals(facilities.getLast().id()),
                    "Saved metadata returns at most three nearest records and cannot open an unloaded terminal");
            var packets=command(actor);
            helper.assertTrue(replies(packets).isEmpty(),"Coordinate proximity alone must never send a directory page");
            var messages=packets.stream().filter(ClientboundSystemChatPacket.class::isInstance)
                    .map(ClientboundSystemChatPacket.class::cast).map(packet->packet.content().getString()).toList();
            helper.assertTrue(messages.stream().anyMatch(text->text.contains("availability is unverified"))
                            &&messages.stream().filter(text->text.contains("blocks straight-line")).count()==CityServiceDiscovery.MAX_LOCATIONS,
                    "Fallback presents bounded saved coordinates and explicitly leaves current service availability unverified");
            helper.assertTrue(before.equals(CityLifeCodec.encode(fixture.state))&&!fixture.data.isDirty()&&actor.state().golds==1_000,
                    "Fallback never invokes binding, registration, capital, stock or native settlement owners");
            helper.assertTrue(fixture.level.getChunkSource().getLoadedChunksCount()==chunks
                            &&facilities.stream().noneMatch(f->fixture.level.hasChunkAt(f.terminal())),
                    "Discovery does not generate or load the far recorded chunks");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_city_terminal",timeoutTicks=100)
    public static void discoveryPreservesPhysicalAccessRegistrationAndSavedStateBoundaries(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var counters=new PreparedCounters(fixture.level,fixture.shop.terminal(),CityTerminalAccess.interiorPosition(fixture.shop).orElseThrow());
            var activation=new Activation(fixture.level);
            var actor=TestHunters.unawakened(helper)){
            var shop=fixture.shop;var property=fixture.state.property(shop.id());
            var inside=CityTerminalAccess.interiorPosition(shop).orElseThrow();
            fixture.level.setBlock(shop.terminal(),Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(inside,Blocks.AIR.defaultBlockState(),3);
            actor.player.setPos(Vec3.atCenterOf(inside));
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).nearby().isEmpty(),
                    "A completed building without its actual terminal cannot open a directory");
            fixture.level.setBlock(inside,Blocks.LECTERN.defaultBlockState(),3);
            field(property,"owner",CityLifeState.Owner.player(UUID.randomUUID()));field(property,"locked",true);
            helper.assertTrue(replies(command(actor)).isEmpty(),"A locked private interior does not substitute for a missing public terminal");
            field(property,"locked",false);
            helper.assertTrue(replies(command(actor)).size()==1,"The existing accessible authored interior can open the directory");
            field(property,"locked",true);
            fixture.level.setBlock(shop.terminal(),Blocks.LECTERN.defaultBlockState(),3);
            actor.player.setPos(Vec3.atCenterOf(shop.terminal()));
            helper.assertTrue(replies(command(actor)).size()==1,
                    "A private deed does not close its separate public exterior civic terminal");

            // Corrupt/stale identity is test input only; lookup must not repair it.
            field(property,"address","Stale saved address");
            String before=CityLifeCodec.encode(fixture.state);
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).recorded().stream().noneMatch(f->f.id().equals(shop.id()))
                            &&replies(command(actor)).isEmpty()&&before.equals(CityLifeCodec.encode(fixture.state)),
                    "Address identity mismatch is omitted without invoking registerFacility or replacing saved data");
            field(property,"address",shop.address());
            var propertiesField=CityLifeState.class.getDeclaredField("properties");propertiesField.setAccessible(true);
            @SuppressWarnings("unchecked") var properties=(Map<String,CityLifeState.Property>)propertiesField.get(fixture.state);
            properties.remove(shop.id());before=CityLifeCodec.encode(fixture.state);
            helper.assertTrue(replies(command(actor)).isEmpty()&&before.equals(CityLifeCodec.encode(fixture.state))&&fixture.state.property(shop.id())==null,
                    "Discovering an unregistered physical facility does not commission it or seed new funds");
            properties.put(shop.id(),property);

            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();
            var completed=fixture.active.get(fixture.level);
            fixture.active.put(fixture.level,InfrastructureSavedData.create(plan));
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).recorded().isEmpty(),
                    "Physical lecterns and property metadata cannot override an incomplete construction ledger");
            var storage=(WorkshopDataStorageAccessor)(Object)actor.player.server.overworld().getDataStorage();
            var cached=storage.huntersgates$cachedData();var nativeOwner=cached.remove("hunter_society");
            try{
                helper.assertTrue(nativeOwner==fixture.data,"The disposable test uses the original cached native owner");
                helper.assertTrue(replies(command(actor)).isEmpty()&&!cached.containsKey("hunter_society"),
                        "A cold native cache remains absent; discovery does not invoke a loading or creating getter");
            }finally{cached.put("hunter_society",nativeOwner);}
            var services=fixture.carrier.hg$getServices();fixture.carrier.hg$setServices(null);fixture.data.setDirty(false);
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).recorded().isEmpty()
                            &&fixture.carrier.hg$getServices()==null&&!fixture.data.isDirty(),
                    "Missing extension state is left missing instead of synthesizing and binding a new owner");
            fixture.carrier.hg$setServices(services);
            field(fixture.state,"infrastructureFingerprint","");before=CityLifeCodec.encode(fixture.state);
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).recorded().isEmpty()&&before.equals(CityLifeCodec.encode(fixture.state)),
                    "Discovery does not bind previously unbound city records");
            field(fixture.state,"infrastructureFingerprint",plan.fingerprint());fixture.active.put(fixture.level,completed);
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).nearby().filter(f->f.id().equals(shop.id())).isPresent(),
                    "A valid local terminal remains available before disabling the current world");
            activation.active.remove(fixture.level);
            helper.assertTrue(CityServiceDiscovery.locate(actor.player).recorded().isEmpty(),
                    "A disabled current world cannot borrow terminal metadata from another active world");
        }
        helper.succeed();
    }

    private static List<Packet<?>> command(TestHunters actor){
        actor.drainOutboundPackets();
        actor.player.server.getCommands().performPrefixedCommand(actor.player.createCommandSourceStack(),"huntercity services");
        return actor.drainOutboundPackets();
    }
    private static List<CityTerminalNetwork.Reply> replies(List<Packet<?>> packets){
        return packets.stream().filter(ClientboundCustomPayloadPacket.class::isInstance).map(ClientboundCustomPayloadPacket.class::cast)
                .map(ClientboundCustomPayloadPacket::payload).filter(CityTerminalNetwork.Reply.class::isInstance)
                .map(CityTerminalNetwork.Reply.class::cast).toList();
    }
    private static void field(Object target,String name,Object value)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
    /** Exercise the exact lectern/air neighbor updates under the world's original
     * generation settings, before Activation sets the temporary Modern flag.
     * Declared before Activation so original blocks are restored after its flag. */
    private static final class PreparedCounters implements AutoCloseable{
        final ServerLevel level;final Map<BlockPos,BlockState> originals=new LinkedHashMap<>();
        PreparedCounters(ServerLevel level,BlockPos... positions){
            this.level=level;
            // Validate every cell before changing any; state-only restoration must
            // never discard an original book, inventory or other block-entity data.
            for(var position:positions){
                var pos=position.immutable();var state=level.getBlockState(pos);
                if(state.hasBlockEntity()||level.getBlockEntity(pos)!=null)
                    throw new IllegalStateException("Controlled service counters do not replace pre-existing block entities: "+pos);
                originals.putIfAbsent(pos,state);
            }
            try{
                for(var pos:originals.keySet()){
                    level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
                    level.setBlock(pos,Blocks.LECTERN.defaultBlockState(),3);
                    level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
                }
            }catch(RuntimeException|Error failure){
                try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        @Override public void close(){for(var entry:originals.entrySet())level.setBlock(entry.getKey(),entry.getValue(),3);}
    }
    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable{
        final ServerLevel level;final Map<ServerLevel,Boolean> active;final Boolean previous;
        Activation(ServerLevel level)throws Exception{
            this.level=level;var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        @Override public void close(){if(previous==null)active.remove(level);else active.put(level,previous);}
    }
}
