package com.huntersandgates.monster;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.network.IncidentOperationsView;
import com.huntersandgates.society.network.IncidentOperationsView.*;
import static com.huntersandgates.society.network.IncidentOperationsView.*;
import com.huntersandgates.society.network.SocietyNetwork.Request;
import com.huntersandgates.society.network.SocietyView.*;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.solocraft.entity.HunterEntity;

/** Owner-only live command telemetry. All coordinates and dispatches are derived on the server. */
public final class IncidentOperationsService {
    private IncidentOperationsService(){}
    public static Snapshot handle(ServerPlayer viewer,Request request,long revision,long day){
        var server=viewer.getServer();CountryServer.requireThread(server);
        if(request.page()!=Page.ASSOCIATION||!CountryServer.canEdit(viewer))
            return unavailable(request.page(),revision,day,"denied","Live response telemetry and dispatch require the integrated world owner.");
        var saved=MonsterSocietyServer.existingData(server);
        if(saved==null)return unavailable(Page.ASSOCIATION,revision,day,"unavailable","Incident ledger unavailable.");
        UUID id,selected=null;int focus;String reviewed="";
        try{
            if(!request.target().startsWith("outbreak-"))throw new IllegalArgumentException();
            id=UUID.fromString(request.target().substring(9));
            var parts=request.value().split("\\|",-1);
            boolean recall=request.verb().equals("incident_recall");
            if(parts.length<1||parts.length>2||recall&&parts.length!=2
                    ||parts.length==2&&!recall&&!request.verb().equals("incident_dispatch"))throw new IllegalArgumentException();
            focus=Integer.parseInt(parts[0]);
            if(recall){reviewed=parts[1];if(!RecallReview.valid(reviewed))throw new IllegalArgumentException();}
            else if(parts.length==2){selected=UUID.fromString(parts[1]);if(!selected.toString().equalsIgnoreCase(parts[1]))throw new IllegalArgumentException();}
        }catch(IllegalArgumentException invalid){
            return unavailable(Page.ASSOCIATION,revision,day,"invalid","Unknown incident, map focus or recall review.");
        }
        var incident=MonsterSocietyServer.knownCrises(viewer).stream().filter(i->i.id().equals(id)).findFirst().orElse(null);
        if(incident==null)return unavailable(Page.ASSOCIATION,revision,day,"unavailable","This incident is not in the current reported register.");
        var witness=MonsterSocietyServer.witnessedMap(viewer,id);
        if(focus<0||focus>witness.size())return unavailable(Page.ASSOCIATION,revision,day,"invalid","The reported map areas changed; return to the breach focus.");
        var ledger=saved.state().disasters();
        boolean active=!incident.nativeResolved()&&incident.rank()>=1&&incident.rank()<=9&&!ledger.canResolve(saved.state(),id);
        String status="loaded",message="Current loaded terrain and physical native response positions.";
        if(request.verb().equals("incident_dispatch")||request.verb().equals("incident_cancel")||request.verb().equals("incident_recall")){
            if(!viewer.isAlive()||viewer.isRemoved()){status="denied";message="Respawn before changing an emergency response.";}
            else if(request.revision()!=revision){status="conflict";message="Society policies changed; review current conditions before requesting again.";}
            else if(request.verb().equals("incident_cancel")){
                if(NativeMonsterGateBridge.cancelReinforcement(server,id)){
                    status="applied";message="Queued reinforcement request cancelled. Existing native deployments are unchanged.";
                }else{
                    status="denied";message="No unconsumed request remains. This action cannot recall Hunters already assigned.";
                }
            }else if(request.verb().equals("incident_recall")){
                if(active&&NativeMonsterGateBridge.requestWithdrawal(server,id,reviewed)){
                    status="applied";message="Withdrawal queued for the exact reviewed responders. Their participation and health remain reserved for native debrief.";
                }else{status="conflict";message="Recall review no longer current. Review the updated team; no withdrawal was queued.";}
            }else if(!active||!NativeMonsterGateBridge.requestReinforcement(server,id,selected)){
                status="denied";message=selected==null?"No current native response can accept another reinforcement request, or a request is pending or cooling down.":
                        "The selected Hunter is no longer eligible, or the response is unavailable. No substitute has been requested.";
            }else{status="applied";message=selected==null?"Reinforcement requested. The native response will check eligible Hunters, legal crossings, strength and capacity.":
                    "The selected Hunter has been requested. Eligibility will be checked again by the native response; no substitute will be assigned by this command.";}
        }else if(!request.verb().equals("incident_live"))
            return unavailable(Page.ASSOCIATION,revision,day,"invalid","Unknown operations request.");
        var response=NativeMonsterGateBridge.responseView(server,id);
        var level=server.overworld();
        int focusX=focus==0?incident.anchor().x():Math.clamp(witness.get(focus-1).x()*256+128,-30_000_000,30_000_000);
        int focusZ=focus==0?incident.anchor().z():Math.clamp(witness.get(focus-1).z()*256+128,-30_000_000,30_000_000);
        int cx=Math.floorDiv(focusX,STEP)*STEP+8,cz=Math.floorDiv(focusZ,STEP)*STEP+8;
        Set<MonsterSocietyState.Region> known=new HashSet<>(ledger.knownTerritories(id));known.add(incident.anchor().region());
        boolean mayRequest=active&&response.canRequest()&&viewer.isAlive()&&!viewer.isRemoved();
        var choices=mayRequest?NativeMonsterGateBridge.reinforcementChoices(server,incident):List.<Candidate>of();
        var data=HunterSocietySavedData.get(level);
        var observed=response.active()&&active?loadedResponders(level,data,id,response.roster()):List.<Responder>of();
        var recallable=active&&response.canRecall()&&viewer.isAlive()&&!viewer.isRemoved()?
                NativeWithdrawalService.recallable(server,id,response.roster()):List.<UUID>of();
        // Fail closed rather than truncate a review count and then withdraw a larger team.
        if(recallable.size()>observed.size())recallable=List.of();
        var live=new IncidentOperationsView(level.getGameTime(),cx,cz,focus,witness.size()+1,
                response.active()&&active?response.roster().size():-1,
                sampleTerrain(level,cx,cz,known),observed,
                active?Dispatch.valueOf(response.status().name()):Dispatch.UNAVAILABLE,
                mayRequest,active?response.added():0,choices,recallable.size(),active?response.withdrawn():0,
                RecallReview.identity(id,recallable));
        return new Snapshot(Page.ASSOCIATION,0,1,revision,day,true,true,status,message,
                List.of(new Row(request.target(),"Live incident operations",List.of(),List.of(),live)));
    }
    private static Snapshot unavailable(Page page,long revision,long day,String status,String message){
        return new Snapshot(page,0,0,revision,day,false,false,status,message,List.of());
    }
    /** At most one actual surface column per cell. getChunkNow cannot create a chunk ticket. */
    public static List<Terrain> sampleTerrain(ServerLevel level,int centerX,int centerZ,Set<MonsterSocietyState.Region> known){
        var result=new ArrayList<Terrain>();
        for(int row=0;row<GRID;row++)for(int col=0;col<GRID;col++){
            int x=centerX+(col-GRID/2)*STEP,z=centerZ+(row-GRID/2)*STEP;
            if(Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000
                    ||!known.contains(MonsterSocietyState.Region.atBlock(x,z)))continue;
            var chunk=level.getChunkSource().getChunkNow(Math.floorDiv(x,16),Math.floorDiv(z,16));
            if(chunk==null)continue;
            int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            if(y<level.getMinBuildHeight()||y>=level.getMaxBuildHeight()||y< -4096||y>4096)continue;
            var block=chunk.getBlockState(new BlockPos(x,y,z));
            if(block.isAir())continue;
            var fluid=block.getFluidState();
            Surface surface=fluid.is(FluidTags.WATER)?Surface.WATER:fluid.is(FluidTags.LAVA)?Surface.LAVA:
                    block.is(BlockTags.LEAVES)||block.is(BlockTags.DIRT)?Surface.VEGETATION:
                    block.is(BlockTags.BASE_STONE_OVERWORLD)?Surface.ROCK:block.is(BlockTags.SAND)?Surface.SAND:Surface.LAND;
            result.add(new Terrain(row*GRID+col,y,surface));
        }
        return List.copyOf(result);
    }
    /** No player names, Hunter UUIDs, hidden abilities, invented positions or historical responders. */
    public static List<Responder> loadedResponders(ServerLevel level,HunterSocietySavedData data,UUID incident,List<UUID> roster){
        var result=new ArrayList<Responder>();
        for(UUID id:roster.stream().distinct().limit(MAX_RESPONDERS).toList()){
            var profile=data.getHunterProfile(id);
            if(profile==null||profile.status==HunterLifeStatus.DEAD||profile.status==HunterLifeStatus.RETIRED
                    ||!incident.equals(profile.presenceGroupId)||profile.presenceEntityId==null)continue;
            if(!(level.getEntity(profile.presenceEntityId) instanceof HunterEntity hunter)||!hunter.isAlive()||hunter.isRemoved()
                    ||!level.hasChunkAt(hunter.blockPosition())||HunterPresenceManager.profileFor(data,hunter)!=profile)continue;
            var tag=hunter.getPersistentData();
            if(!tag.getBoolean(NativeMonsterGateBridge.RESPONDER)||!tag.hasUUID(NativeMonsterGateBridge.INCIDENT)
                    ||!incident.equals(tag.getUUID(NativeMonsterGateBridge.INCIDENT)))continue;
            int x=hunter.blockPosition().getX(),z=hunter.blockPosition().getZ();
            if(IncidentOperationsView.validCoordinate(x)&&IncidentOperationsView.validCoordinate(z))result.add(new Responder(x,z));
        }
        return List.copyOf(result);
    }
}
