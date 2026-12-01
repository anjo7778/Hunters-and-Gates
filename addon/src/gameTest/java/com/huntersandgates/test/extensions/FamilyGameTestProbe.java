package com.huntersandgates.test.extensions;

import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;

/** Family-owned native evidence. Only present in the disposable GameTest mod. */
public interface FamilyGameTestProbe {
    record Context(GameTestHelper helper,LivingEntity actor,LivingEntity target,PowerCatalog.Ability ability,boolean npc) {}
    String familyId();
    boolean supports(PowerCatalog.Ability ability);
    /** Capture real state before the native cast; never pay or simulate the cast here. */
    Object capture(Context context);
    default void afterCast(Context context,Object before) {}
    default int maximumObservationTicks(PowerCatalog.Ability ability){return 30;}
    default int observationTicks(Context context){return maximumObservationTicks(context.ability());}
    /** Must assert a useful, server-observed family outcome; returning without assertions is not acceptance. */
    void verify(Context context,Object before);
}
