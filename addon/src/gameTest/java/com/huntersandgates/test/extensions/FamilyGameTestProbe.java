package com.huntersandgates.test.extensions;

import com.huntersandgates.platform.PowerCatalog;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;

/** Family-owned native evidence. Only present in the disposable GameTest mod. */
public interface FamilyGameTestProbe {
    record Context(GameTestHelper helper,LivingEntity actor,LivingEntity target,PowerCatalog.Ability ability,boolean npc) {}
    String familyId();
    boolean supports(PowerCatalog.Ability ability);
    /** Opt into the isolated opposing-survival-player batch; never changes production target policy. */
    default boolean opposingPlayers(PowerCatalog.Ability ability){return false;}
    /** Release only this case's test fixtures/state. The shared matrix calls this once. */
    default void cleanup(Context context) {}
    /** Synchronous independent fixture setup, once before prerequisite readiness/casts.
     * No tested-actor casts, synthetic allocation, resource refill or deadline changes.
     * An independent opponent scenario may use a real paid native cast through
     * FamilyPrerequisiteRunner.castPaid with that opponent's own Context. */
    default void beforePreparation(Context context) {}
    /** Controlled fixture placement after final readiness, immediately before
     * observational capture/native cast in the same server callback. No payment or manufactured state. */
    default void beforeCast(Context context) {}
    /** Native harness casts these canonical same-family skills once, in order,
     * then waits real ticks. Capture must never perform preparation casts. */
    default List<Prerequisite> prerequisites(PowerCatalog.Ability ability){return List.of();}
    record Prerequisite(String abilityId,int waitTicks) {
        public Prerequisite{
            if(abilityId==null||!abilityId.matches("[a-z][a-z0-9_]{0,79}")||waitTicks<0||waitTicks>1200)
                throw new IllegalArgumentException("Invalid bounded native prerequisite");
        }
    }
    /** Capture real state before the native cast; never pay or simulate the cast here. */
    Object capture(Context context);
    default void afterCast(Context context,Object before) {}
    default int maximumObservationTicks(PowerCatalog.Ability ability){return 30;}
    default int observationTicks(Context context){return maximumObservationTicks(context.ability());}
    /** Must assert a useful, server-observed family outcome; returning without assertions is not acceptance. */
    void verify(Context context,Object before);
}
