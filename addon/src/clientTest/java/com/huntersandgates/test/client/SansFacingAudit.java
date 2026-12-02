package com.huntersandgates.test.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import org.joml.*;

/** Test mod only: actual typed renderer-hook observations, never a replacement aim. */
public final class SansFacingAudit {
    private static long frame;
    private static final Map<UUID,Matrix4f> BEFORE=new HashMap<>();
    private static final Map<UUID,Map<String,Object>> LAST=new LinkedHashMap<>();
    private SansFacingAudit() {}
    public static void beginFrame(){frame++;}
    public static void before(PowerConstructEntity e,PoseStack pose){
        if(e.kind()==PowerConstructEntity.BLASTER)BEFORE.put(e.getUUID(),new Matrix4f(pose.last().pose()));
    }
    public static void after(PowerConstructEntity e,PoseStack pose){
        var before=BEFORE.remove(e.getUUID());if(before==null)return;
        var ray=e.visualDirection();
        var expected=before.transformDirection(new Vector3f((float)ray.x,(float)ray.y,(float)ray.z)).normalize();
        var actual=pose.last().pose().transformDirection(new Vector3f(0,0,-1)).normalize();
        if(LAST.size()>=64&&!LAST.containsKey(e.getUUID()))LAST.remove(LAST.keySet().iterator().next());
        LAST.put(e.getUUID(),Map.of("entity_uuid",e.getUUID().toString(),"draw_frame",frame,
                "ray",List.of(ray.x,ray.y,ray.z),"muzzle_dot",expected.dot(actual),"source",e.sourceAbility(),
                "age",e.visualAge(),"before_pose",matrix(before),"after_pose",matrix(pose.last().pose())));
    }
    private static List<Float> matrix(Matrix4f value){float[] data=new float[16];value.get(data);List<Float> result=new ArrayList<>();for(float v:data)result.add(v);return List.copyOf(result);}
    public static Map<String,Object> current(UUID id){var value=LAST.get(id);return value!=null&&((Number)value.get("draw_frame")).longValue()==frame?value:Map.of();}
}
