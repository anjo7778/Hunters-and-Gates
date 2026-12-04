package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** Cached native render observations only; never requests terrain or changes the camera.
 * These bounded anchors improve capture readiness, but do not certify all facility pixels.
 */
final class NativeFacilityCaptureReadiness {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int MAX_FACILITIES=8,MAX_SAMPLES=4,MAX_SECTIONS=4096,MAX_LOGS=32;
    private volatile Map<String,Expected> expected=Map.of();
    private Map<String,Object> diagnostic=Map.of();
    private String lastReason="";
    private int logs;

    static Set<BlockPos> samplePositions(Facility facility){
        return Set.of(facility.terminal(),facility.entrance(),facility.entrance().above(),facility.entrance().below());
    }

    /** Publishes states taken from the fixture's existing complete server scan, with no new world reads. */
    void bind(Facility facility,String dimension,Map<BlockPos,BlockState> samples){
        if(samples.size()!=MAX_SAMPLES||!samples.keySet().equals(samplePositions(facility)))
            throw new IllegalStateException("Facility capture sample inventory is incomplete: "+facility.id());
        var copy=new LinkedHashMap<>(expected);
        if(!copy.containsKey(facility.id())&&copy.size()>=MAX_FACILITIES)
            throw new IllegalStateException("Facility capture binding bound exceeded");
        copy.put(facility.id(),new Expected(facility,dimension,Map.copyOf(samples)));
        expected=Map.copyOf(copy);
    }

    Map<String,Object> snapshot(){return diagnostic;}

    boolean ready(Minecraft mc,Facility facility,Vec3 viewpoint){
        return ready(mc,facility,viewpoint,false);
    }

    static Vec3 airportExteriorViewpoint(Facility facility){
        var b=facility.footprint();
        return new Vec3((b.minX()+b.maxX())/2.0-8,facility.maximumY()-4,b.minZ()+4);
    }
    static Vec3 airportExteriorTarget(Facility facility){
        var b=facility.footprint();
        return new Vec3((b.minX()+b.maxX())/2.0-28,facility.groundY()+6,b.minZ()+24);
    }
    static float airportExteriorPitch(Facility facility,double eyeHeight){
        Vec3 eye=airportExteriorViewpoint(facility).add(0,eyeHeight,0),target=airportExteriorTarget(facility);
        return (float)Math.toDegrees(Math.atan2(eye.y-target.y,Math.hypot(target.x-eye.x,target.z-eye.z)));
    }
    boolean readyAirportExterior(Minecraft mc,Facility facility,Vec3 viewpoint){
        return ready(mc,facility,viewpoint,true);
    }

    private boolean ready(Minecraft mc,Facility facility,Vec3 viewpoint,boolean airportExterior){
        var out=new LinkedHashMap<String,Object>();
        out.put("policy","native_facility_capture_readiness_v1");
        out.put("facility",facility==null?"unavailable":facility.id());
        out.put("scope","Four original server-scan samples and their native visible compiled sections; human visual review remains required");
        try{
            if(mc.level==null||mc.player==null||facility==null||viewpoint==null)
                return finish(out,"client_or_viewpoint_unavailable",false);
            if(airportExterior&&(facility.kind()!=FacilityKind.AIRPORT||!airportExteriorViewpoint(facility).equals(viewpoint)))
                return finish(out,"airport_exterior_preset_mismatch",false);
            var bound=expected.get(facility.id());
            if(bound==null||!bound.facility.equals(facility)||!bound.dimension.equals(mc.level.dimension().location().toString()))
                return finish(out,"server_sample_binding_unavailable",false);
            out.put("dimension",bound.dimension);
            out.put("player_eye_height",number(mc.player.getEyeHeight()));
            out.put("camera_type",mc.options.getCameraType().name());
            out.put("player_position",xyz(mc.player.position()));
            var camera=mc.gameRenderer.getMainCamera();
            Vec3 eye=viewpoint.add(0,mc.player.getEyeHeight(),0);
            float yaw=airportExterior?45:0;
            float pitch=airportExterior?airportExteriorPitch(facility,mc.player.getEyeHeight()):28;
            if(airportExterior){
                out.put("camera_preset","airport_exterior_supplement_v1");
                out.put("camera_target",xyz(airportExteriorTarget(facility)));
            }
            boolean pose=camera.isInitialized()&&camera.getEntity()==mc.player&&!camera.isDetached()
                    &&mc.options.getCameraType()==CameraType.FIRST_PERSON
                    &&mc.player.position().distanceToSqr(viewpoint)<4&&camera.getPosition().distanceToSqr(eye)<4
                    &&Float.isFinite(camera.getYRot())&&Math.abs(Mth.wrapDegrees(camera.getYRot()-yaw))<=0.5F
                    &&Float.isFinite(camera.getXRot())&&Math.abs(camera.getXRot()-pitch)<=0.5F
                    &&Float.isFinite(camera.getRoll())&&Math.abs(Mth.wrapDegrees(camera.getRoll()))<=0.5F;
            out.put("camera",Map.of("initialized",camera.isInitialized(),"same_player",camera.getEntity()==mc.player,
                    "detached",camera.isDetached(),"requested_feet",xyz(viewpoint),"requested_eye",xyz(eye),
                    "actual_eye",xyz(camera.getPosition()),"yaw",number(camera.getYRot()),"pitch",number(camera.getXRot()),
                    "roll",number(camera.getRoll()),"matches",pose));
            if(!pose)return finish(out,"camera_pose_pending",false);
            if(airportExterior&&!clearAirportCamera(mc,out))return finish(out,"airport_camera_clearance_pending",false);

            var samples=new ArrayList<Map<String,Object>>();
            out.put("samples",samples);
            var origins=new LinkedHashSet<BlockPos>();
            boolean blocksReady=true;
            for(var sample:bound.samples.entrySet()){
                BlockPos pos=sample.getKey();
                // false is essential: a miss must remain null, never the empty-chunk fallback.
                var chunk=mc.level.getChunkSource().getChunk(Math.floorDiv(pos.getX(),16),Math.floorDiv(pos.getZ(),16),ChunkStatus.FULL,false);
                BlockState actual=chunk==null?null:chunk.getBlockState(pos);
                boolean matches=sample.getValue().equals(actual)
                        &&(!pos.equals(facility.terminal())||actual!=null&&actual.is(Blocks.LECTERN));
                String role=pos.equals(facility.terminal())?"terminal":pos.equals(facility.entrance())?"entrance":pos.equals(facility.entrance().above())?"headroom":"foundation";
                samples.add(Map.of("role",role,"position",xyz(pos),"cached_full",chunk!=null,"expected",sample.getValue().toString(),
                        "actual",actual==null?"unavailable":actual.toString(),"matches",matches));
                blocksReady&=matches;
                origins.add(new BlockPos(Math.floorDiv(pos.getX(),16)*16,Math.floorDiv(pos.getY(),16)*16,Math.floorDiv(pos.getZ(),16)*16));
            }
            if(!blocksReady)return finish(out,"cached_server_samples_pending",false);

            var area=(ViewArea)Fields.VIEW_AREA.get(mc.levelRenderer);
            var visible=(List<?>)Fields.VISIBLE_SECTIONS.get(mc.levelRenderer);
            if(area==null||area.sections==null||visible==null)return finish(out,"renderer_view_unavailable",false);
            out.put("view_section_count",area.sections.length);out.put("visible_section_count",visible.size());
            if(area.sections.length>MAX_SECTIONS||visible.size()>MAX_SECTIONS)
                return finish(out,"renderer_observation_bound_exceeded",false);
            var found=new LinkedHashMap<BlockPos,RenderSection>();
            for(var section:area.sections){
                if(section!=null&&origins.contains(section.getOrigin()))found.put(section.getOrigin().immutable(),section);
            }
            Set<RenderSection> visibleIdentity=Collections.newSetFromMap(new IdentityHashMap<>());
            for(var value:visible)if(value instanceof RenderSection section)visibleIdentity.add(section);
            var sections=new ArrayList<Map<String,Object>>();
            out.put("sections",sections);
            boolean meshesReady=true;
            for(var origin:origins){
                var section=found.get(origin);
                var compiled=section==null?null:section.getCompiled();
                boolean exact=section!=null&&origin.equals(section.getOrigin());
                boolean nonempty=compiled!=null&&compiled!=CompiledSection.UNCOMPILED&&compiled!=CompiledSection.EMPTY&&!compiled.hasNoRenderableLayers();
                boolean dirty=section!=null&&section.isDirty(),shown=section!=null&&visibleIdentity.contains(section);
                // Native scheduling clears dirty before asynchronous uploads complete.
                // Observe the original latest task's result; never await, chain, schedule or complete it.
                Object task=section==null?null:Fields.LAST_REBUILD_TASK.get(section);
                var completion=task instanceof NativeFacilityRebuildCompletion tracked?tracked.hg$facilityNativeCompletion():null;
                boolean completed=completion!=null&&completion.isDone()&&!completion.isCancelled()&&!completion.isCompletedExceptionally();
                Object result=completed?completion.getNow(null):null;
                String outcome=result instanceof Enum<?> value?value.name():"unavailable";
                boolean sameTask=section!=null&&task!=null&&Fields.LAST_REBUILD_TASK.get(section)==task;
                boolean sameMesh=section!=null&&section.getCompiled()==compiled&&origin.equals(section.getOrigin())&&!section.isDirty();
                var mesh=new LinkedHashMap<String,Object>();
                mesh.put("requested_origin",xyz(origin));mesh.put("actual_origin",section==null?List.of():xyz(section.getOrigin()));
                mesh.put("exact_origin",exact);mesh.put("nonempty_compiled",nonempty);mesh.put("dirty",dirty);mesh.put("visible",shown);
                mesh.put("original_completion_observed",completion!=null);mesh.put("native_task_completed",completed);
                mesh.put("native_task_result",outcome);mesh.put("same_latest_task",sameTask);mesh.put("same_compiled_mesh",sameMesh);
                sections.add(mesh);
                meshesReady&=exact&&nonempty&&!dirty&&shown&&sameTask&&sameMesh&&completed&&outcome.equals("SUCCESSFUL");
            }
            return finish(out,meshesReady?"ready":"exact_visible_mesh_pending",meshesReady);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){
            out.put("observation_error",error.getClass().getName());
            return finish(out,"native_observation_unavailable",false);
        }
    }

    /** Read-only clearance at the actual camera/body; every collision-neighbor chunk must already be cached. */
    private boolean clearAirportCamera(Minecraft mc,Map<String,Object> out){
        var box=mc.player.getBoundingBox();
        var clearance=new LinkedHashMap<String,Object>();out.put("camera_clearance",clearance);
        clearance.put("policy","cached_camera_air_and_body_collision_v1");
        clearance.put("body_bounds",List.of(number(box.minX),number(box.minY),number(box.minZ),number(box.maxX),number(box.maxY),number(box.maxZ)));
        if(!(box.getXsize()>0&&box.getXsize()<=2&&box.getYsize()>0&&box.getYsize()<=3&&box.getZsize()>0&&box.getZsize()<=2))return false;
        int minX=Math.floorDiv(Mth.floor(box.minX)-1,16),maxX=Math.floorDiv(Mth.floor(box.maxX)+1,16);
        int minZ=Math.floorDiv(Mth.floor(box.minZ)-1,16),maxZ=Math.floorDiv(Mth.floor(box.maxZ)+1,16);
        if((maxX-minX+1)*(maxZ-minZ+1)>4)return false;
        var chunks=new ArrayList<Map<String,Object>>();clearance.put("cached_chunks",chunks);
        boolean cached=true;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            boolean present=mc.level.getChunkSource().getChunk(x,z,ChunkStatus.FULL,false)!=null;
            chunks.add(Map.of("position",List.of(x,z),"cached_full",present));cached&=present;
        }
        BlockPos eye=BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition());
        var chunk=mc.level.getChunkSource().getChunk(Math.floorDiv(eye.getX(),16),Math.floorDiv(eye.getZ(),16),ChunkStatus.FULL,false);
        BlockState state=chunk==null?null:chunk.getBlockState(eye);
        boolean air=state!=null&&state.isAir();
        clearance.put("eye_block",xyz(eye));clearance.put("eye_cached_full",chunk!=null);
        clearance.put("eye_state",state==null?"unavailable":state.toString());clearance.put("eye_air",air);
        boolean collisionFree=cached&&air&&mc.level.noCollision(mc.player,box);
        clearance.put("no_collision",collisionFree);
        return collisionFree;
    }

    private boolean finish(Map<String,Object> out,String reason,boolean ready){
        out.put("ready",ready);out.put("reason",reason);out.put("log_limit",MAX_LOGS);
        String key=out.get("facility")+":"+reason;
        if(!key.equals(lastReason)&&logs<MAX_LOGS){logs++;LOG.info("HG_FACILITY_CAPTURE_READINESS {}",out);}
        lastReason=key;out.put("logged_transitions",logs);diagnostic=Map.copyOf(out);return ready;
    }
    private static List<Integer> xyz(BlockPos pos){return List.of(pos.getX(),pos.getY(),pos.getZ());}
    private static List<Object> xyz(Vec3 pos){return List.of(number(pos.x),number(pos.y),number(pos.z));}
    private static Object number(double value){return Double.isFinite(value)?value:Double.toString(value);}
    private record Expected(Facility facility,String dimension,Map<BlockPos,BlockState> samples){}
    private static final class Fields {
        static final Field VIEW_AREA=field(LevelRenderer.class,"viewArea"),VISIBLE_SECTIONS=field(LevelRenderer.class,"visibleSections"),
                LAST_REBUILD_TASK=field(RenderSection.class,"lastRebuildTask");
        private static Field field(Class<?> type,String name){
            try{Field field=type.getDeclaredField(name);field.setAccessible(true);return field;}
            catch(ReflectiveOperationException error){throw new ExceptionInInitializerError(error);}
        }
    }
}
