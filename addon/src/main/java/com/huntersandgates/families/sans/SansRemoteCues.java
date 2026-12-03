package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Short, server-authored presentation for paid sources whose geometry reaches
 * beyond ordinary entity tracking. Packets contain no damage or control authority.
 * Callers retain their original lease, payment, target and native damage checks. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansRemoteCues {
    private static final boolean AUDIT=Boolean.getBoolean("huntersgates.clientSmoke");
    public static final int MAX_NODES=64,MAX_SOURCES=64,MAX_VIEWER_NODES=1024,REFRESH=4,EXPIRES=8;
    public static final double AUDIENCE_RANGE=64;
    public record Ray(Vec3 start,Vec3 end) {
        public Ray {if(!finite(start)||!finite(end)||start.distanceToSqr(end)>1024*1024+.01)throw new IllegalArgumentException("Unbounded remote ray");}
    }
    public record Node(int slot,Vec3 origin,Vec3 direction,float length,float previewLength,int age,int charge,int profile,float width,int kind,List<Ray> continuations) {
        public Node {
            if(slot<0||slot>=MAX_NODES||!finite(origin)||!finite(direction)||Math.abs(direction.lengthSqr()-1)>.01
                    ||!Float.isFinite(length)||length<0||length>1024||!Float.isFinite(previewLength)||previewLength<0||previewLength>1024
                    ||age<0||age>120000||charge<1||charge>120000||profile<0||profile>3||!Float.isFinite(width)||width<=0||width>1.5
                    ||kind!=PowerConstructEntity.BLASTER&&kind!=PowerConstructEntity.BONE||continuations==null||continuations.size()>2)
                throw new IllegalArgumentException("Unbounded remote cue");
            direction=new Vec3((float)direction.x,(float)direction.y,(float)direction.z);
            continuations=List.copyOf(continuations);
            double total=length;
            for(var ray:continuations){total+=ray.start.distanceTo(ray.end);if(origin.distanceToSqr(ray.start)>1036*1036)throw new IllegalArgumentException("Remote ray outside source range");}
            if(total>1024.01)throw new IllegalArgumentException("Remote ray exceeds its path budget");
        }
        public Node(int slot,Vec3 origin,Vec3 direction,float length,float previewLength,int age,int charge,int profile,float width,int kind){
            this(slot,origin,direction,length,previewLength,age,charge,profile,width,kind,List.of());
        }
        public Vec3 previewEnd(){return origin.add(direction.scale(Math.max(length,previewLength)));}
    }
    public record Snapshot(int entityId,UUID source,UUID owner,ResourceLocation world,long tick,String ability,String appearance,List<Node> nodes) implements CustomPacketPayload {
        public Snapshot {
            if(entityId<0||source==null||owner==null||world==null||ability==null||ability.length()>128||appearance==null||appearance.length()>2048
                    ||nodes==null||nodes.size()>MAX_NODES)throw new IllegalArgumentException("Unbounded remote source");
            nodes=List.copyOf(nodes);if(nodes.stream().map(Node::slot).distinct().count()!=nodes.size())throw new IllegalArgumentException("Duplicate remote node identity");
        }
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_remote_cues"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Snapshot> CODEC=new StreamCodec<>() {
            public Snapshot decode(RegistryFriendlyByteBuf b){
                int id=b.readVarInt();UUID source=b.readUUID(),owner=b.readUUID();var world=b.readResourceLocation();long tick=b.readLong();
                String ability=b.readUtf(128),appearance=b.readUtf(2048);int count=b.readVarInt();
                if(count<0||count>MAX_NODES)throw new IllegalArgumentException("Too many remote nodes");
                var nodes=new ArrayList<Node>(count);
                for(int i=0;i<count;i++){
                    int slot=b.readUnsignedByte();Vec3 origin=readPoint(b),direction=new Vec3(b.readFloat(),b.readFloat(),b.readFloat());
                    float length=b.readFloat(),preview=b.readFloat();int age=b.readVarInt(),charge=b.readVarInt(),profile=b.readUnsignedByte();float width=b.readFloat();int kind=b.readUnsignedByte();
                    int extra=b.readUnsignedByte();if(extra>2)throw new IllegalArgumentException("Too many remote ray legs");
                    var rays=new ArrayList<Ray>(extra);for(int j=0;j<extra;j++)rays.add(new Ray(readPoint(b),readPoint(b)));
                    nodes.add(new Node(slot,origin,direction,length,preview,age,charge,profile,width,kind,rays));
                }
                return new Snapshot(id,source,owner,world,tick,ability,appearance,nodes);
            }
            public void encode(RegistryFriendlyByteBuf b,Snapshot value){
                b.writeVarInt(value.entityId);b.writeUUID(value.source);b.writeUUID(value.owner);b.writeResourceLocation(value.world);b.writeLong(value.tick);
                b.writeUtf(value.ability,128);b.writeUtf(value.appearance,2048);b.writeVarInt(value.nodes.size());
                for(var node:value.nodes){
                    b.writeByte(node.slot);writePoint(b,node.origin);b.writeFloat((float)node.direction.x);b.writeFloat((float)node.direction.y);b.writeFloat((float)node.direction.z);
                    b.writeFloat(node.length);b.writeFloat(node.previewLength);b.writeVarInt(node.age);b.writeVarInt(node.charge);b.writeByte(node.profile);b.writeFloat(node.width);b.writeByte(node.kind);
                    b.writeByte(node.continuations.size());for(var ray:node.continuations){writePoint(b,ray.start);writePoint(b,ray.end);}
                }
            }
        };
        public Type<Snapshot> type(){return TYPE;}
    }
    private record Key(int index,long began) {}
    private record Seen(long first,long last) {}
    private record Reservation(long last,int nodes) {}
    private static final class Source {
        long published=Long.MIN_VALUE/2;Snapshot frame;
        int auditedControllerAge=-1;
        final Map<UUID,Map<Key,Seen>> audience=new HashMap<>();
        final Deque<Snapshot> history=new ArrayDeque<>();
        final Map<UUID,Deque<Long>> deliveries=new HashMap<>();
    }
    private static final WeakHashMap<Entity,Source> SOURCES=new WeakHashMap<>();
    private static final WeakHashMap<Entity,Set<UUID>> TRACKING=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Map<UUID,Reservation>> VIEWERS=new WeakHashMap<>();
    private static Consumer<Snapshot> receiver=packet->{};
    private SansRemoteCues() {}
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.lengthSqr())&&Math.abs(p.x)<=30001024&&Math.abs(p.y)<=30001024&&Math.abs(p.z)<=30001024;}
    private static Vec3 readPoint(RegistryFriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void writePoint(RegistryFriendlyByteBuf b,Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}

    /** Clips presentation on the actual server. It neither loads chunks nor changes an attack. */
    public static Node blaster(Entity source,Vec3 origin,Vec3 direction,float length,double range,int age,int charge,int profile,double width){
        return blaster(source,0,origin,direction,length,range,age,charge,profile,width);
    }
    public static Node blaster(Entity source,int slot,Vec3 origin,Vec3 direction,float length,double range,int age,int charge,int profile,double width){
        if(!(source.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||!Double.isFinite(range)||range<=0||range>1024)
            throw new IllegalArgumentException("A remote cue must come from a bounded server ray");
        Vec3 aim=direction.normalize();
        float preview=age<charge?(float)origin.distanceTo(PowerCombat.blockedEnd(level,source,origin,origin.add(aim.scale(range)))):length;
        return new Node(slot,origin,aim,length,preview,age,charge,profile,(float)width,PowerConstructEntity.BLASTER);
    }
    /** At most one frame per four ticks, and at most 64 sources/1024 retained
     * nodes per actual viewer. The same caps are enforced by the client cache. */
    public static boolean due(Entity source){
        if(!(source.level() instanceof ServerLevel level)||source.isRemoved())return false;
        var state=SOURCES.get(source);return state==null||level.getGameTime()-state.published>=REFRESH;
    }
    public static void publish(Entity source,UUID owner,String ability,SansAppearance palette,List<Node> nodes){
        if(!(source.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||source.isRemoved()||owner==null||palette==null)return;
        var state=SOURCES.computeIfAbsent(source,k->new Source());long now=level.getGameTime();
        if(now-state.published<REFRESH)return;
        var frame=new Snapshot(source.getId(),source.getUUID(),owner,level.dimension().location(),now,ability,palette.encode(),nodes);
        state.published=now;state.frame=frame;
        if(AUDIT)state.auditedControllerAge=source instanceof LeasedFamilyController controller?controller.controllerAge():-1;
        state.history.addLast(frame);state.history.removeIf(old->now-old.tick>=EXPIRES);
        for(var player:level.players()){
            if(player.connection==null||!player.connection.hasChannel(Snapshot.TYPE.id())||!near(player.getEyePosition(),nodes))continue;
            var reserved=VIEWERS.computeIfAbsent(player,k->new HashMap<>());reserved.values().removeIf(value->now-value.last>=EXPIRES);
            var previous=reserved.get(source.getUUID());
            int used=reserved.values().stream().mapToInt(Reservation::nodes).sum()-(previous==null?0:previous.nodes);
            if(used+nodes.size()>MAX_VIEWER_NODES||previous==null&&reserved.size()>=MAX_SOURCES)continue;
            PacketDistributor.sendToPlayer(player,frame);reserved.put(source.getUUID(),new Reservation(now,nodes.size()));
            var delivered=state.deliveries.computeIfAbsent(player.getUUID(),key->new ArrayDeque<>());
            delivered.addLast(now);delivered.removeIf(tick->now-tick>=EXPIRES);
            var seen=state.audience.computeIfAbsent(player.getUUID(),k->new HashMap<>());var current=new HashSet<Key>();
            for(int i=0;i<nodes.size();i++){
                var key=new Key(nodes.get(i).slot,now-nodes.get(i).age);current.add(key);var old=seen.get(key);
                seen.put(key,new Seen(old==null||now-old.last>=EXPIRES?now:old.first,now));
            }
            seen.keySet().retainAll(current);
        }
        state.audience.values().forEach(seen->seen.values().removeIf(value->now-value.last>=EXPIRES));
        state.audience.values().removeIf(Map::isEmpty);
        state.deliveries.values().forEach(ticks->ticks.removeIf(tick->now-tick>=EXPIRES));state.deliveries.values().removeIf(Deque::isEmpty);
    }
    public static boolean near(Vec3 eye,List<Node> nodes){
        if(!finite(eye)||nodes==null||nodes.size()>MAX_NODES)return false;
        for(var node:nodes){
            if(distanceSquared(eye,node.origin,node.previewEnd())<=AUDIENCE_RANGE*AUDIENCE_RANGE)return true;
            for(var ray:node.continuations)if(distanceSquared(eye,ray.start,ray.end)<=AUDIENCE_RANGE*AUDIENCE_RANGE)return true;
        }
        return false;
    }
    /** Read-only disposable-client evidence for the exact frame already
     * published by this server source; never creates a packet or admission. */
    public record AuditFrame(Snapshot snapshot,int controllerAge) {}
    public static Optional<AuditFrame> auditFrame(Entity source){
        if(!AUDIT||source==null||!(source.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return Optional.empty();
        var state=SOURCES.get(source);
        return state==null||state.frame==null||state.auditedControllerAge<0?Optional.empty():Optional.of(new AuditFrame(state.frame,state.auditedControllerAge));
    }
    private static double distanceSquared(Vec3 p,Vec3 start,Vec3 end){
        Vec3 delta=end.subtract(start);double length=delta.lengthSqr();
        double t=length<.000001?0:Math.max(0,Math.min(1,p.subtract(start).dot(delta)/length));
        return p.distanceToSqr(start.add(delta.scale(t)));
    }
    /** A tracker alone is insufficient: funded family sources stop rendering at
     * 96 blocks even though their ordinary tracking can extend farther. */
    public static boolean ordinaryDistanceVisible(Entity source,Vec3 eye){
        if(source==null||source.isRemoved()||!finite(eye))return false;
        if(source instanceof LeasedFamilyController leased&&!leased.renderAdmitted())return false;
        if(source instanceof PowerConstructEntity construct&&!construct.renderAdmitted())return false;
        if(source instanceof com.huntersandgates.entity.PowerFormationEntity formation&&!formation.renderAdmitted())return false;
        return source.shouldRenderAtSqrDistance(source.position().distanceToSqr(eye));
    }
    /** Additional eligibility only for newly profiled/extended attacks. A remote
     * player needs this node's fresh warning for at least four server ticks.
     * No packets, tracker records or client acknowledgement create damage. */
    public static boolean canAffect(Entity source,LivingEntity target,Vec3 muzzle){
        return canAffect(source,target,-1,muzzle);
    }
    /** Stable node identity also supports original moving orbit formations;
     * network refresh must not mistake normal motion for an unwarned new node. */
    public static boolean canAffect(Entity source,LivingEntity target,int slot){return canAffect(source,target,slot,null);}
    private static boolean canAffect(Entity source,LivingEntity target,int slot,Vec3 muzzle){
        if(!(target instanceof ServerPlayer player))return true;
        if(!(source.level() instanceof ServerLevel level)||target.level()!=level||source.isRemoved()||slot<0&&!finite(muzzle)||slot>=MAX_NODES)return false;
        if(TRACKING.getOrDefault(source,Set.of()).contains(player.getUUID())&&ordinaryDistanceVisible(source,player.getEyePosition()))return true;
        if(player.connection==null||!player.connection.hasChannel(Snapshot.TYPE.id()))return false;
        var state=SOURCES.get(source);if(state==null||state.frame==null)return false;
        long now=level.getGameTime();if(now-state.published>=EXPIRES)return false;
        var seen=state.audience.get(player.getUUID());if(seen==null)return false;
        var delivered=state.deliveries.get(player.getUUID());if(delivered==null)return false;
        for(int i=0;i<state.frame.nodes.size();i++){
            var node=state.frame.nodes.get(i);if(slot>=0?node.slot!=slot:node.origin.distanceToSqr(muzzle)>.01)continue;
            var heard=seen.get(new Key(node.slot,state.frame.tick-node.age));
            if(heard==null||now-heard.last>=EXPIRES||now-heard.first<REFRESH)continue;
            for(var previous:state.history)if(now-previous.tick>=REFRESH&&now-previous.tick<EXPIRES&&delivered.contains(previous.tick))
                for(var warned:previous.nodes)if(warned.slot==node.slot&&previous.tick-warned.age==state.frame.tick-node.age&&warnedVolume(previous.ability,warned,target))return true;
        }
        return false;
    }
    private static boolean warnedVolume(String ability,Node node,LivingEntity target){
        var volume=target.getBoundingBox().inflate(.7*node.width);
        if(node.kind==PowerConstructEntity.BONE&&ability.equals("sans_final_judgment"))return SansJudgmentBones.touches(node.origin,node.direction,volume);
        if(node.kind==PowerConstructEntity.BONE)return volume.intersects(new net.minecraft.world.phys.AABB(node.origin.add(-.75,0,-.75),node.origin.add(.75,2.5,.75)));
        if(volume.contains(node.origin)||volume.clip(node.origin,node.previewEnd()).isPresent())return true;
        for(var ray:node.continuations)if(volume.contains(ray.start)||volume.clip(ray.start,ray.end).isPresent())return true;
        return false;
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event){if(event.getEntity() instanceof ServerPlayer player)TRACKING.computeIfAbsent(event.getTarget(),k->new HashSet<>()).add(player.getUUID());}
    @SubscribeEvent public static void untracking(PlayerEvent.StopTracking event){if(event.getEntity() instanceof ServerPlayer player){var viewers=TRACKING.get(event.getTarget());if(viewers!=null)viewers.remove(player.getUUID());}}
    @SubscribeEvent public static void left(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        Entity source=event.getEntity();TRACKING.remove(source);var state=SOURCES.remove(source);
        if(state==null||state.frame==null)return;
        var old=state.frame;var clear=new Snapshot(old.entityId,old.source,old.owner,old.world,level.getGameTime(),old.ability,old.appearance,List.of());
        for(var player:level.players())if(state.audience.containsKey(player.getUUID())&&player.connection!=null&&player.connection.hasChannel(Snapshot.TYPE.id())){
            PacketDistributor.sendToPlayer(player,clear);var reserved=VIEWERS.get(player);if(reserved!=null)reserved.remove(source.getUUID());
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player){VIEWERS.remove(player);TRACKING.values().forEach(viewers->viewers.remove(player.getUUID()));SOURCES.values().forEach(source->{source.audience.remove(player.getUUID());source.deliveries.remove(player.getUUID());});}
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){SOURCES.clear();TRACKING.clear();VIEWERS.clear();}
    public static void installClient(Consumer<Snapshot> consumer){receiver=Objects.requireNonNull(consumer);}
    @EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD)
    public static final class Network {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){event.registrar("sans-remote-cues-1").optional().playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,context)->context.enqueueWork(()->receiver.accept(packet)));}
    }
}
