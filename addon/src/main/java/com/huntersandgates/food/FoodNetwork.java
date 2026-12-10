package com.huntersandgates.food;

import com.huntersandgates.HuntersGates;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The client selects a row in a short-lived server quote; it never supplies price or identity. */
public final class FoodNetwork {
    public record Row(String item,String name,int price,int stock) {}
    public record Shop(String business,String name,long wallet,List<Row> rows,UUID token,String notice) {
        public Shop { rows=List.copyOf(rows); if(rows.size()>24)throw new IllegalArgumentException("Menu too long"); }
    }
    private static volatile Consumer<Shop> receiver=ignored->{};
    private FoodNetwork() {}
    public static void receiver(Consumer<Shop> next) { receiver=next==null?ignored->{}:next; }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("food1");
        registrar.playToClient(Open.TYPE,Open.CODEC,(message,context)->receiver.accept(message.shop()));
        registrar.playToServer(Buy.TYPE,Buy.CODEC,(message,context)->{
            if(context.player() instanceof ServerPlayer player)
                FoodRuntime.purchase(player,message.token(),message.row());
        });
    }
    public static void open(ServerPlayer player,Shop shop) {
        if(player.connection!=null && player.connection.hasChannel(Open.TYPE))
            PacketDistributor.sendToPlayer(player,new Open(shop));
    }
    public record Open(Shop shop) implements CustomPacketPayload {
        public static final Type<Open> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"food_menu"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC=new StreamCodec<>() {
            public Open decode(RegistryFriendlyByteBuf b) {
                String id=b.readUtf(96),name=b.readUtf(96);long balance=b.readVarLong();
                UUID token=b.readUUID();String notice=b.readUtf(256);int count=b.readVarInt();
                if(count<0||count>24||balance<0)throw new io.netty.handler.codec.DecoderException("Invalid food menu");
                var rows=new ArrayList<Row>();
                for(int i=0;i<count;i++) {
                    String item=b.readUtf(128),label=b.readUtf(96);int price=b.readVarInt(),stock=b.readVarInt();
                    if(price<1||price>1_000_000||stock<0||stock>1_000_000)throw new io.netty.handler.codec.DecoderException("Invalid food offer");
                    rows.add(new Row(item,label,price,stock));
                }
                return new Open(new Shop(id,name,balance,rows,token,notice));
            }
            public void encode(RegistryFriendlyByteBuf b,Open message) {
                Shop s=message.shop();b.writeUtf(s.business(),96);b.writeUtf(s.name(),96);b.writeVarLong(s.wallet());
                b.writeUUID(s.token());b.writeUtf(s.notice(),256);b.writeVarInt(s.rows().size());
                for(var row:s.rows()) { b.writeUtf(row.item(),128);b.writeUtf(row.name(),96);b.writeVarInt(row.price());b.writeVarInt(row.stock()); }
            }
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Buy(UUID token,int row) implements CustomPacketPayload {
        public static final Type<Buy> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"food_purchase"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Buy> CODEC=new StreamCodec<>() {
            public Buy decode(RegistryFriendlyByteBuf b) {
                UUID token=b.readUUID();int row=b.readVarInt();
                if(row<0||row>=24)throw new io.netty.handler.codec.DecoderException("Invalid food row");
                return new Buy(token,row);
            }
            public void encode(RegistryFriendlyByteBuf b,Buy p){b.writeUUID(p.token());b.writeVarInt(p.row());}
        };
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
}
