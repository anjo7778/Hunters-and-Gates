package com.huntersandgates.city.ui;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.network.SocietyNetwork;
import io.netty.handler.codec.DecoderException;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Facility-local menus: the connection supplies identity and every mutation rechecks server state. */
public final class CityTerminalNetwork {
    public static final int PAGE_SIZE=5;
    public enum Section { OVERVIEW, TRAVEL, PROPERTY, TRAINING, GARAGE, SERVICES, DIRECTORY }
    public record Action(String label,String verb,String target,String value){}
    public record Row(String title,List<String> lines,List<Action> actions){public Row{lines=List.copyOf(lines);actions=List.copyOf(actions);if(lines.size()>3||actions.size()>3)throw new IllegalArgumentException("Terminal row exceeds its display budget");}}
    public record Snapshot(String facility,String title,String address,Section section,String message,long gold,long revision,int offset,int total,List<Row> rows){public Snapshot{rows=List.copyOf(rows);if(rows.size()>PAGE_SIZE)throw new IllegalArgumentException("Terminal page exceeds its display budget");}}
    private static volatile Consumer<Reply> RECEIVER=ignored->{};
    private static final Map<ServerPlayer,Budget> BUDGET=new WeakHashMap<>();
    private static final Map<ServerPlayer,Budget> INSTITUTION_BUDGET=new WeakHashMap<>();
    private CityTerminalNetwork(){}
    public static void setReceiver(Consumer<Reply> receiver){RECEIVER=Objects.requireNonNull(receiver);}
    public static void open(ServerPlayer player,String facility){
        open(player,facility,Section.OVERVIEW);
    }
    static void open(ServerPlayer player,String facility,Section section){
        if(!CityTerminalAccess.permitted(player,facility))return;
        PacketDistributor.sendToPlayer(player,new Reply(0,CityTerminalPortal.handle(player,new Request(0,facility,section,0,"read","","",0))));
    }
    /** The original stock barrel is a limited intake counter only while
     * the original workshop terminal is physically absent. No other terminal
     * section, registration or institution permission follows from this. */
    private static boolean supplyRecovery(ServerPlayer player,String facility){
        return net.neoforged.fml.ModList.get().isLoaded("hunter_society")
                &&com.huntersandgates.city.infrastructure.ModernWorldServer.enabled(player.serverLevel())
                &&com.huntersandgates.citylife.MunicipalSupplyIntake.recoveryCounter(player,facility);
    }
    public static boolean openSupplyRecovery(ServerPlayer player,String facility){
        if(!supplyRecovery(player,facility))return false;
        PacketDistributor.sendToPlayer(player,new Reply(0,CityTerminalPortal.supplyRecovery(player,
                new Request(0,facility,Section.SERVICES,0,"read","","",0))));
        return true;
    }
    public static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("1");
        registrar.playToServer(Request.TYPE,Request.CODEC,(request,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!BUDGET.computeIfAbsent(player,ignored->new Budget()).take(request.request()))return;
            if(supplyRecovery(player,request.facility())){
                context.reply(new Reply(request.request(),CityTerminalPortal.supplyRecovery(player,request)));
                return;
            }
            if(!CityTerminalAccess.permitted(player,request.facility()))return;
            context.reply(new Reply(request.request(),CityTerminalPortal.handle(player,request)));
        });
        registrar.playToClient(Reply.TYPE,Reply.CODEC,(reply,context)->RECEIVER.accept(reply));
        registrar.playToServer(InstitutionRequest.TYPE,InstitutionRequest.CODEC,(request,context)->{
            if(!(context.player() instanceof ServerPlayer player)||!INSTITUTION_BUDGET.computeIfAbsent(player,ignored->new Budget()).take(request.action().requestId()))return;
            context.reply(new SocietyNetwork.Reply(request.action().requestId(),CityInstitutionService.handle(player,request.facility(),request.action())));
        });
    }
    private static final class Budget{
        long previous=-1,updated=System.nanoTime();double tokens=12;
        boolean take(long request){long now=System.nanoTime();tokens=Math.min(12,tokens+Math.max(0,now-updated)/250_000_000.0);updated=now;if(request<=previous||tokens<1)return false;previous=request;tokens--;return true;}
    }
    public record InstitutionRequest(String facility,SocietyNetwork.Request action) implements CustomPacketPayload {
        public static final Type<InstitutionRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"city_institution_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,InstitutionRequest> CODEC=new StreamCodec<>(){
            public InstitutionRequest decode(RegistryFriendlyByteBuf b){return new InstitutionRequest(b.readUtf(96),SocietyNetwork.Request.CODEC.decode(b));}
            public void encode(RegistryFriendlyByteBuf b,InstitutionRequest r){b.writeUtf(r.facility(),96);SocietyNetwork.Request.CODEC.encode(b,r.action());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Request(long request,String facility,Section section,int offset,String verb,String target,String value,long revision)implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"city_terminal_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=new StreamCodec<>(){
            public Request decode(RegistryFriendlyByteBuf b){return new Request(nonnegative(b.readVarLong()),b.readUtf(96),CityTerminalNetwork.section(b),bounded(b.readVarInt(),0,16384),b.readUtf(32),b.readUtf(192),b.readUtf(192),nonnegative(b.readVarLong()));}
            public void encode(RegistryFriendlyByteBuf b,Request r){b.writeVarLong(r.request);b.writeUtf(r.facility,96);b.writeByte(r.section.ordinal());b.writeVarInt(r.offset);b.writeUtf(r.verb,32);b.writeUtf(r.target,192);b.writeUtf(r.value,192);b.writeVarLong(r.revision);}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Reply(long request,Snapshot snapshot)implements CustomPacketPayload{
        public static final Type<Reply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"city_terminal_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Reply> CODEC=new StreamCodec<>(){
            public Reply decode(RegistryFriendlyByteBuf b){
                long request=nonnegative(b.readVarLong());String id=b.readUtf(96),title=b.readUtf(128),address=b.readUtf(192);Section section=section(b);String message=b.readUtf(512);
                long gold=nonnegative(b.readVarLong()),revision=nonnegative(b.readVarLong());int offset=bounded(b.readVarInt(),0,16384),total=bounded(b.readVarInt(),0,16384),count=bounded(b.readVarInt(),0,PAGE_SIZE);
                List<Row> rows=new ArrayList<>();for(int i=0;i<count;i++){String heading=b.readUtf(160);int lineCount=bounded(b.readVarInt(),0,3);List<String> lines=new ArrayList<>();for(int j=0;j<lineCount;j++)lines.add(b.readUtf(256));int actionCount=bounded(b.readVarInt(),0,3);List<Action> actions=new ArrayList<>();for(int j=0;j<actionCount;j++)actions.add(new Action(b.readUtf(48),b.readUtf(32),b.readUtf(192),b.readUtf(192)));rows.add(new Row(heading,lines,actions));}
                return new Reply(request,new Snapshot(id,title,address,section,message,gold,revision,offset,total,rows));
            }
            public void encode(RegistryFriendlyByteBuf b,Reply reply){
                Snapshot s=reply.snapshot;b.writeVarLong(reply.request);b.writeUtf(s.facility,96);b.writeUtf(s.title,128);b.writeUtf(s.address,192);b.writeByte(s.section.ordinal());b.writeUtf(s.message,512);b.writeVarLong(s.gold);b.writeVarLong(s.revision);b.writeVarInt(s.offset);b.writeVarInt(s.total);b.writeVarInt(s.rows.size());
                for(Row row:s.rows){b.writeUtf(row.title,160);b.writeVarInt(row.lines.size());for(String line:row.lines)b.writeUtf(line,256);b.writeVarInt(row.actions.size());for(Action action:row.actions){b.writeUtf(action.label,48);b.writeUtf(action.verb,32);b.writeUtf(action.target,192);b.writeUtf(action.value,192);}}
            }
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private static int bounded(int value,int min,int max){if(value<min||value>max)throw new DecoderException("Terminal value out of range");return value;}
    private static long nonnegative(long value){if(value<0)throw new DecoderException("Negative terminal value");return value;}
    private static Section section(RegistryFriendlyByteBuf b){return Section.values()[bounded(b.readUnsignedByte(),0,Section.values().length-1)];}
}
