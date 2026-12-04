package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.transport.roads.NativeStreetStrip.Point;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Bounded operator drafts are transient, not a second saved endpoint owner.
 * Only the reviewed manifest hash can enter InfrastructureSavedData. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class NativeParkingCommands {
    private NativeParkingCommands(){}
    private static final UUID CONSOLE=new UUID(0,0);
    private static final Map<ServerLevel,Map<UUID,List<NativeParkingEndpoint>>> DRAFTS=new WeakHashMap<>();
    private static UUID actor(CommandSourceStack source){return source.getEntity() instanceof ServerPlayer player?player.getUUID():CONSOLE;}
    private static List<NativeParkingEndpoint> selection(CommandSourceStack source){return DRAFTS.getOrDefault(source.getLevel(),Map.of()).getOrDefault(actor(source),List.of());}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("nativeparking").requires(NativeParkingCommissioning::authorized)
                .then(Commands.literal("clear").executes(c->{var drafts=DRAFTS.get(c.getSource().getLevel());if(drafts!=null)drafts.remove(actor(c.getSource()));return message(c.getSource(),true,"Cleared the uncommitted native parking selection.");}))
                .then(Commands.literal("add").then(Commands.argument("service_x",IntegerArgumentType.integer(-1_999_984,1_999_984))
                        .then(Commands.argument("service_z",IntegerArgumentType.integer(-1_999_984,1_999_984))
                        .then(Commands.argument("berth_x",IntegerArgumentType.integer(-1_999_984,1_999_984))
                        .then(Commands.argument("berth_z",IntegerArgumentType.integer(-1_999_984,1_999_984)).executes(c->add(c.getSource(),
                                new Point(IntegerArgumentType.getInteger(c,"service_x"),IntegerArgumentType.getInteger(c,"service_z")),
                                new Point(IntegerArgumentType.getInteger(c,"berth_x"),IntegerArgumentType.getInteger(c,"berth_z")))))))))
                .then(Commands.literal("review").executes(c->review(c.getSource())))
                .then(Commands.literal("commission").then(Commands.argument("manifest",StringArgumentType.word()).executes(c->commission(c.getSource(),StringArgumentType.getString(c,"manifest"))))));
    }
    private static int add(CommandSourceStack source,Point service,Point berth){
        if(InfrastructureServer.planFor(source.getLevel()).isPresent())return message(source,false,"The infrastructure manifest is already frozen; it cannot be extended by this command.");
        var existing=selection(source);if(existing.size()>=NativeParkingEndpoint.MAX_ENDPOINTS)return message(source,false,"The bounded draft already contains 16 endpoints.");
        var observed=NativeParkingObservation.observe(source.getLevel(),service,berth).orElse(null);
        if(observed==null)return message(source,false,"No complete loaded native ParkingLot, walkable connector and adjacent original road berth at those coordinates. No chunks were requested.");
        if(existing.stream().anyMatch(e->e.chunkX()==observed.chunkX()&&e.chunkZ()==observed.chunkZ()))return message(source,false,"That actual parking lot is already selected.");
        var next=new ArrayList<>(existing);next.add(observed);
        var perWorld=DRAFTS.computeIfAbsent(source.getLevel(),ignored->new HashMap<>());
        if(perWorld.size()>=16&&!perWorld.containsKey(actor(source)))return message(source,false,"The bounded operator draft registry is full.");
        perWorld.put(actor(source),List.copyOf(next));
        return message(source,true,"Selected "+observed.facilityId()+"; service "+service.x()+","+service.z()+" at "+observed.service().y()+", road berth "+berth.x()+","+berth.z()+" at "+observed.berth().y()+". "+next.size()+" endpoints selected.");
    }
    private static int review(CommandSourceStack source){
        try{
            var plan=NativeParkingCommissioning.draft(source.getLevel(),selection(source));
            message(source,true,"Frozen draft "+plan.fingerprint()+"; "+plan.facilities().size()+" actual PUBLIC ParkingLot endpoints. Supported services: TAXI and FREIGHT_ROAD, subject to current loaded access and road clearance.");
            for(var f:plan.facilities())message(source,true,f.id()+" — "+f.address()+"; pedestrian service "+f.nativeEndpoint().service().x()+","+f.nativeEndpoint().service().z()+" at "+f.nativeEndpoint().service().y()+"; distinct road berth "+f.nativeEndpoint().berth().x()+","+f.nativeEndpoint().berth().z());
            return message(source,true,"Commissioning uses the existing CityLife public bootstrap once (1,000,000 gold for each newly initialized country); it grants no business, residence, owned-car storage or other transport capability. Confirm with /nativeparking commission "+plan.fingerprint());
        }catch(IllegalArgumentException|IllegalStateException unavailable){return message(source,false,"Select 2–16 complete native parking endpoints before review: "+unavailable.getMessage());}
    }
    private static int commission(CommandSourceStack source,String fingerprint){
        try{
            var selected=selection(source);
            // Drafts are deliberately transient. After a real restart an
            // owner can re-confirm the same immutable published manifest;
            // empty selection is never permission to create or extend one.
            var plan=selected.isEmpty()?InfrastructureServer.planFor(source.getLevel()).filter(InfrastructurePlan::nativePlan)
                    .orElseThrow(()->new IllegalStateException("Select and review the complete native endpoint manifest first."))
                    :NativeParkingCommissioning.draft(source.getLevel(),selected);
            var result=NativeParkingCommissioning.commission(source,plan,fingerprint);
            return message(source,result.ok(),result.message());
        }catch(IllegalArgumentException|IllegalStateException unavailable){return message(source,false,unavailable.getMessage());}
    }
    private static int message(CommandSourceStack source,boolean success,String text){if(success)source.sendSuccess(()->Component.literal(text),false);else source.sendFailure(Component.literal(text));return success?1:0;}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){DRAFTS.keySet().removeIf(level->level.getServer()==event.getServer());}
}
