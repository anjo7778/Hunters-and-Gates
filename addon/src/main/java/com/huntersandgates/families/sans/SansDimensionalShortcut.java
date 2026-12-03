package com.huntersandgates.families.sans;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyModule;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.NativeCastCommits;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;

/** One paid, stationary native route channel. It cannot invent or confer a route. */
public final class SansDimensionalShortcut extends LeasedFamilyController {
    public static DeferredHolder<EntityType<?>,EntityType<SansDimensionalShortcut>> TYPE;
    private SansDimensionalRoutes.Plan plan;private Vec3 origin;private PowerEffectEntity cue;
    private NativeCastCommits.Subscription casts;
    public SansDimensionalShortcut(EntityType<? extends SansDimensionalShortcut> type,Level level){super(type,level);}
    static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("dimensional_shortcut",SansDimensionalShortcut::new,.1f,.1f);
        registrar.handler("dimensional_shortcut",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,0,61,4);}
        public boolean fundedControllerAdmission(){return true;}
        public boolean nativeMovement(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return 18;}
        public void validate(PowerCatalog.Step step){if(step.integer("duration_ticks",0)!=61)throw new IllegalArgumentException("Unreviewed native route channel duration");}
        public boolean execute(FamilyExecution e){
            return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansDimensionalShortcut(TYPE.get(),e.level()));
        }
    }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution e){
        if(!(e.actor() instanceof ServerPlayer owner))return false;
        origin=owner.position();setPos(origin);plan=SansDimensionalRoutes.plan(owner);
        if(plan==null)owner.displayClientMessage(Component.literal(SansDimensionalRoutes.unavailableReason(owner)),true);
        return plan!=null;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return e.actor() instanceof ServerPlayer owner
            &&e.planningValid()&&origin!=null&&owner.position().distanceToSqr(origin)<=.0025&&SansDimensionalRoutes.valid(owner,plan);}
    boolean ownsPlan(SansDimensionalRoutes.Plan candidate){return candidate!=null&&candidate==plan;}
    @Override protected void serverTick(FamilyExecution e,int age){
        var owner=(ServerPlayer)e.actor();
        if(!validateFundedPlan(e)){discard();return;}
        if(age==1){
            casts=NativeCastCommits.observe(owner,70,this::leaseValid,receipt->{if(!receipt.abilityId().equals(sourceAbility()))discard();}).orElse(null);
            if(casts==null){discard();return;}
            cue=e.effect(PowerEffectEntity.PORTAL,origin,origin.add(0,1.8,0),.9f,60);
            owner.displayClientMessage(Component.literal("Dimensional Shortcut — remain still for three seconds."),true);
        }
        if(age>=60){SansDimensionalRoutes.complete(owner,plan,this);discard();}
    }
    @Override protected void cleanup(FamilyExecution e){if(cue!=null)cue.discard();if(casts!=null){casts.close();casts=null;}}
}
