package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import static com.huntersandgates.society.raid.RaidInstanceScope.*;

/** Existing SLR instance membership only; no generation, chunk loading, pathfinding or exit mutation. */
final class NativeRaidInstance {
    static final String KEY="huntersgates_raid_recon_instance_v1";
    private static final String INSTANCE_TAG="slr_dungeon_instance";
    private record NativeView(Binding binding,Collection<UUID> participants,List<Volume> volumes,RaidExitEvidence.NativeExit exit) {}
    record Access(Binding binding,List<Volume> volumes,RaidExitEvidence.NativeExit exit) {
        boolean includes(Entity entity,boolean explicitBindingRequired){
            if(entity==null||entity.isRemoved())return false;
            UUID id=binding==null?null:binding.instance();
            if(!entityMatches(id,marker(entity),explicitBindingRequired))return false;
            return binding==null||binding.dimension().equals(entity.level().dimension().location().toString())
                    &&RaidInstanceScope.contains(volumes,point(entity.blockPosition()));
        }
    }
    private NativeRaidInstance(){}
    private static Point point(BlockPos p){return new Point(p.getX(),p.getY(),p.getZ());}
    private static String marker(Entity entity){
        var tags=entity.getPersistentData();
        if(!tags.contains(INSTANCE_TAG))return "";
        return tags.contains(INSTANCE_TAG,Tag.TAG_STRING)?tags.getString(INSTANCE_TAG):null;
    }
    private static CompoundTag identity(RaidReconLedger.Session s,Binding binding){
        var tag=new CompoundTag();
        tag.putInt("schema",1);
        tag.putUUID("viewer",s.viewer());tag.putUUID("gate",s.gate());
        tag.putLong("started",s.started());tag.putLong("entered",s.entered());
        tag.putString("dimension",s.dimension());
        if(binding!=null){
            tag.putUUID("instance",binding.instance());tag.putLong("created",binding.created());
            tag.putInt("arrival_x",binding.arrival().x());tag.putInt("arrival_y",binding.arrival().y());
            tag.putInt("arrival_z",binding.arrival().z());
        }
        return tag;
    }

    private static NativeView nativeView(ServerPlayer viewer,UUID id){
        if(viewer.getServer()==null||!viewer.getServer().isSameThread()||id==null)return null;
        var instance=DungeonInstanceSavedData.get(viewer.getServer()).getInstance(id).orElse(null);
        if(instance==null||!id.equals(instance.id())||instance.dimension()==null)return null;
        var start=instance.playerStart().orElse(null);
        var participants=instance.participants();
        var volumes=instance.occupiedVolumes();
        if(start==null||participants==null||participants.isEmpty()||participants.size()>MAX_PARTICIPANTS
                ||volumes==null||volumes.isEmpty()||volumes.size()>MAX_VOLUMES)return null;
        var boxes=new ArrayList<Volume>();
        for(var box:volumes){
            if(box==null||box.min()==null||box.max()==null)return null;
            boxes.add(new Volume(point(box.min()),point(box.max())));
        }
        var binding=new Binding(id,instance.createdGameTime(),instance.dimension().location().toString(),point(start));
        return new NativeView(binding,List.copyOf(participants),List.copyOf(boxes),NativeRaidExitStatus.read(instance));
    }

    /** At native confirmation only. A datapack gate without verified expansion arrival is unsupported. */
    static CompoundTag open(ServerPlayer viewer,Entity gate,RaidReconLedger.Session session){
        try{
            if(gate==null||gate.isRemoved()||!session.gate().equals(gate.getUUID()))return null;
            if(!(gate instanceof DatapackGateEntity)){
                if(DungeonExpansionCompatibility.isDungeonExpansionGate(gate)||!entityMatches(null,marker(viewer),false))return null;
                return identity(session,null);
            }
            if(!DungeonExpansionCompatibility.isDungeonExpansionGate(gate))return null;
            var progress=DungeonExpansionCompatibility.entryProgress(viewer,gate);
            if(!progress.confirmed()||!progress.playerBoundToInstance()||progress.instanceId()==null
                    ||progress.dimension()==null||progress.playerStart()==null)return null;
            var id=progress.instanceId();
            var current=nativeView(viewer,id);
            if(current==null||!session.dimension().equals(current.binding().dimension())
                    ||!progress.dimension().location().toString().equals(current.binding().dimension())
                    ||!point(progress.playerStart()).equals(current.binding().arrival())
                    ||!entityMatches(id,marker(viewer),true)
                    ||!RaidInstanceScope.matches(current.binding(),current.binding(),viewer.getUUID(),
                            current.participants(),current.volumes(),point(viewer.blockPosition())))return null;
            return identity(session,current.binding());
        }catch(RuntimeException|LinkageError unsupported){return null;}
    }

    /** Revalidate a saved proof against the current native participant and room-volume records. */
    static Access read(ServerPlayer viewer,RaidReconLedger.Session session){
        try{
            var tags=viewer.getPersistentData();
            if(!tags.contains(KEY,Tag.TAG_COMPOUND))return null;
            var proof=tags.getCompound(KEY);
            if(!proof.contains("instance")){
                return proof.equals(identity(session,null))&&entityMatches(null,marker(viewer),false)
                        ?new Access(null,List.of(),null):null;
            }
            if(!proof.hasUUID("instance"))return null;
            var id=proof.getUUID("instance");
            if(!entityMatches(id,marker(viewer),true))return null;
            var current=nativeView(viewer,id);
            if(current==null||!session.dimension().equals(current.binding().dimension())
                    ||!proof.equals(identity(session,current.binding()))
                    ||!RaidInstanceScope.matches(current.binding(),current.binding(),viewer.getUUID(),
                            current.participants(),current.volumes(),point(viewer.blockPosition())))return null;
            return new Access(current.binding(),current.volumes(),current.exit());
        }catch(RuntimeException|LinkageError unsupported){return null;}
    }
}
