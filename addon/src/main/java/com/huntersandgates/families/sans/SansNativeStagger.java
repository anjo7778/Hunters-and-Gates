package com.huntersandgates.families.sans;

import com.huntersandgates.policy.PowerMastery;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.types.HitAnimation;
import yesman.epicfight.api.animation.types.LongHitAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.entity.ApplyStunEvent;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.StunType;

/** Short/long native stagger duration resistance. The pinned ApplyStunEvent drops
 * its time constructor argument and that value is only a transition modifier.
 * Advance this one actual hit-animation player at 1/.85 instead; never mutate a
 * shared animation or speed ordinary attacks, knockdown, falls or neutralization. */
public final class SansNativeStagger {
    private static final class Active {
        final AssetAccessor<? extends StaticAnimation> animation;final AnimationPlayer player;final long start,until;
        boolean seen;
        Active(AssetAccessor<? extends StaticAnimation> animation,AnimationPlayer player,long start){
            this.animation=animation;this.player=player;this.start=start;until=start+200;
        }
    }
    private static final WeakHashMap<ServerPlayer,Active> SERVER=new WeakHashMap<>();
    @FunctionalInterface public interface ClientRate {float rate(LivingEntityPatch<?> patch,AnimationPlayer player);}
    private static ClientRate clientRate=(patch,player)->1;
    private static Consumer<Sync> receiver=value->{};
    private static boolean registered;
    private SansNativeStagger() {}
    static void register(IEventBus bus){
        if(registered)return;registered=true;bus.addListener(SansNativeStagger::setup);bus.addListener(SansNativeStagger::network);
    }
    private static void setup(FMLCommonSetupEvent event){event.enqueueWork(()->
            EpicFightEventHooks.Entity.APPLY_STUN.registerEvent(SansNativeStagger::applied,"huntersgates:sans_stagger",Integer.MIN_VALUE));}
    private static void applied(ApplyStunEvent event){
        if(!(event.getEntityPatch() instanceof ServerPlayerPatch patch))return;
        var p=patch.getOriginal();SERVER.remove(p);
        var animation=event.getStunAnimation();
        if(!SansPassiveRules.qualified(p,78,PowerMastery.EXPERT)||animation==null
                ||event.getStunType()!=StunType.SHORT&&event.getStunType()!=StunType.LONG
                ||!(animation.get() instanceof HitAnimation||animation.get() instanceof LongHitAnimation))return;
        SERVER.put(p,new Active(animation,patch.getServerAnimator().animationPlayer,p.level().getGameTime()));
        var state=new Sync(p.getId(),p.getUUID(),animation.registryName());
        for(var viewer:p.serverLevel().players())if(viewer.connection!=null&&viewer.connection.hasChannel(Sync.TYPE.id())
                &&viewer.distanceToSqr(p)<=128*128)PacketDistributor.sendToPlayer(viewer,state);
    }
    /** Called only at the original AnimationPlayer.tick timestep constant. */
    public static float tickStep(float original,LivingEntityPatch<?> patch,AnimationPlayer player){
        if(patch.getOriginal() instanceof ServerPlayer p){
            var active=SERVER.get(p);if(active==null||active.player!=player)return original;
            long now=p.level().getGameTime();
            if(!p.isAlive()||p.isRemoved()||now>=active.until||!SansPassiveRules.qualified(p,78,PowerMastery.EXPERT)){
                SERVER.remove(p);return original;
            }
            if(player.getRealAnimation()!=active.animation){
                if(active.seen||now>active.start+2)SERVER.remove(p);return original;
            }
            active.seen=true;return original/.85f;
        }
        return patch.isLogicalClient()?original*clientRate.rate(patch,player):original;
    }
    public record Sync(int entityId,UUID owner,ResourceLocation animation) implements CustomPacketPayload {
        public static final Type<Sync> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("huntersgates","sans_native_stagger"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Sync> CODEC=new StreamCodec<>(){
            public Sync decode(RegistryFriendlyByteBuf b){return new Sync(b.readVarInt(),b.readUUID(),b.readResourceLocation());}
            public void encode(RegistryFriendlyByteBuf b,Sync value){b.writeVarInt(value.entityId());b.writeUUID(value.owner());b.writeResourceLocation(value.animation());}
        };
        public Type<Sync> type(){return TYPE;}
    }
    private static void network(RegisterPayloadHandlersEvent event){
        event.registrar("sans-native-stagger-1").optional().playToClient(Sync.TYPE,Sync.CODEC,
                (payload,context)->context.enqueueWork(()->receiver.accept(payload)));
    }
    public static void installClient(Consumer<Sync> accept,ClientRate rate){receiver=accept;clientRate=rate;}
}
