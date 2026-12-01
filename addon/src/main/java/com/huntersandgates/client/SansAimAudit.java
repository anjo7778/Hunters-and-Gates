package com.huntersandgates.client;

import com.huntersandgates.entity.PowerConstructEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import org.joml.*;

/** Actual production pose observations only, disabled outside the disposable client test profile. */
public final class SansAimAudit {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.clientSmoke");
    private static final Map<UUID,Map<String,Object>> LAST=new LinkedHashMap<>();
    private SansAimAudit() {}
    public static Matrix4f before(PoseStack pose){return ENABLED?new Matrix4f(pose.last().pose()):null;}
    public static void drawn(PowerConstructEntity entity,PoseStack pose,Matrix4f before){
        if(before==null)return;
        var ray=entity.visualDirection();
        var expected=before.transformDirection(new Vector3f((float)ray.x,(float)ray.y,(float)ray.z)).normalize();
        var actual=pose.last().pose().transformDirection(new Vector3f(0,0,-1)).normalize();
        float dot=expected.dot(actual);
        if(LAST.size()>=128&&!LAST.containsKey(entity.getUUID()))LAST.remove(LAST.keySet().iterator().next());
        LAST.put(entity.getUUID(),Map.of("ray",List.of(ray.x,ray.y,ray.z),"muzzle_dot",dot,
                "source",entity.sourceAbility(),"age",entity.visualAge()));
        FamilyRenderAudit.drawn(entity.sourceAbility(),entity.family(),dot>.9999f?"sans_muzzle_aligned":"sans_muzzle_misaligned");
    }
    public static Map<String,Object> last(UUID entity){return LAST.getOrDefault(entity,Map.of());}
}
