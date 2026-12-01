package com.huntersandgates.platform.extensions;

import com.huntersandgates.platform.PowerCatalog;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.solocraft.entity.HunterEntity;
import net.neoforged.neoforge.registries.DeferredHolder;

/** A family-owned reviewed implementation. Registration adds no powers, progression or AI scheduler. */
public interface FamilyModule {
    String familyId();
    void register(Registrar registrar);
    /** Family-local native/network listener registration during the common mod bootstrap. */
    default void bootstrap(net.neoforged.bus.api.IEventBus modBus) {}
    /** Optional cosmetics after a useful canonical execution, before native resource commit.
     * Never change damage, progression, native resources or action commitments here. */
    default void afterExecution(net.minecraft.world.entity.LivingEntity actor,PowerCatalog.Ability ability) {}
    /** Revoke only this module's temporary cosmetic cues. */
    default void clearFeedback(net.minecraft.world.entity.LivingEntity actor) {}

    interface Registrar {
        void handler(String localId,Handler handler);
        <T extends LeasedFamilyController> DeferredHolder<EntityType<?>,EntityType<T>> controller(
                String localId,EntityType.EntityFactory<T> factory,float width,float height);
    }
    record Limits(int controllers,int nodes,int durationTicks,double range){
        public static final Limits EFFECT=new Limits(0,0,200,32);
        public Limits{
            if(controllers<0||controllers>4||nodes<0||nodes>64||controllers==0&&nodes!=0
                    ||durationTicks<1||durationTicks>1200||!Double.isFinite(range)||range<1||range>48)
                throw new IllegalArgumentException("Family extension exceeds shared controller, duration or loaded-range bounds");
        }
    }
    interface Handler {
        /** Exact reviewed parameters, in addition to the mandatory family-qualified handler key. */
        Set<String> parameters();
        default Limits limits(){return Limits.EFFECT;}
        void validate(PowerCatalog.Step step);
        boolean execute(FamilyExecution execution);
        /** Default denial: native utility/cadence remains the only NPC decision owner. */
        default boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){return false;}
        /** Delayed movement needs a separate current native intent check. */
        default boolean npcMayMove(HunterEntity hunter,PowerCatalog.Step step){return false;}
        /** Describes native movement fixture needs; grants no runtime movement permission. */
        default boolean nativeMovement(){return false;}
        default boolean nativeUpkeep(){return false;}
        /** Explicit opt-in: one canonical EXTENSION/controller, dormant until its real native payment. */
        default boolean fundedControllerAdmission(){return false;}
        /** Classification of confirmed damage, never a second outcome award. */
        default com.huntersandgates.progression.MasteryEvidence.Kind damageKind(){return com.huntersandgates.progression.MasteryEvidence.Kind.HIT;}
        /** Existing reviewed control modes only; the shared control owner retains cleanup and limits. */
        default Set<String> controls(){return Set.of();}
        /** Exact finite owned effects; declarations are snapshotted during registration. */
        default Set<StatusRule> statusRules(){return Set.of();}
    }
}
