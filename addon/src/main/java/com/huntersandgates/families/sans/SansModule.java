package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyModule;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;

/** Family-local cosmetics; native skill/resource/progression owners are unchanged. */
public final class SansModule implements FamilyModule {
    public String familyId(){return "sans";}
    public static DeferredHolder<EntityType<?>,EntityType<ColossusLeaseAnchor>> COLOSSUS_ANCHOR;
    public static DeferredHolder<EntityType<?>,EntityType<OsteoforgeManifestation>> OSTEOFORGE_ANCHOR;
    public void register(Registrar registrar){
        COLOSSUS_ANCHOR=registrar.<ColossusLeaseAnchor>controller("colossus_anchor",
                (type,level)->new ColossusLeaseAnchor(type,level,ColossusRegistration.BODY::get),.1f,.1f);
        registrar.handler("gaster_colossus",new ColossusHandler());
        OSTEOFORGE_ANCHOR=registrar.<OsteoforgeManifestation>controller("osteoforge_anchor",OsteoforgeManifestation::new,.1f,.1f);
        registrar.handler("osteoforge",new OsteoforgeHandler());
    }
    @Override public void bootstrap(net.neoforged.bus.api.IEventBus bus){
        SansCastMotions.register(bus);ColossusRegistration.register(bus);ColossusRecoveryStore.register(bus);
        OsteoforgeEquipmentEscrow.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(OsteoforgeEquipmentEscrow.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(OsteoforgeRecoveryCommands.class);
        bus.addListener(ColossusMenuNetwork::register);
        com.huntersandgates.appearance.SansEyeStateNetwork.bootstrap(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ColossusRenewalCommands.class);
    }
    private static final class OsteoforgeHandler implements Handler {
        public Set<String> parameters(){return Set.of();}
        public Limits limits(){return new Limits(1,0,1200,4);}
        public boolean fundedControllerAdmission(){return true;}
        public void validate(PowerCatalog.Step step){}
        public boolean execute(FamilyExecution e){
            return e.actor() instanceof ServerPlayer player&&OsteoforgeManifestation.canAdmit(player)
                    &&e.spawnFunded(new OsteoforgeManifestation(OSTEOFORGE_ANCHOR.get(),e.level()));
        }
    }
    /** Native funded entry for the level-50 development candidate. */
    private static final class ColossusHandler implements Handler {
        public Set<String> parameters(){return Set.of("damage","range");}
        public Limits limits(){return new Limits(1,0,1200,48);}
        public boolean nativeUpkeep(){return true;}
        public boolean fundedControllerAdmission(){return true;}
        public MasteryEvidence.Kind damageKind(){return MasteryEvidence.Kind.SUMMON_ASSIST;}
        public void validate(PowerCatalog.Step step){
            double damage=step.number("damage",0),range=step.number("range",0);
            if(!Double.isFinite(damage)||damage<=0||damage>32||range!=48)
                throw new IllegalArgumentException("Unreviewed Colossus damage or range");
        }
        public boolean execute(FamilyExecution e){
            return e.actor() instanceof ServerPlayer player&&ColossusSessions.canAdmit(player)
                    &&e.spawnFunded(new ColossusLeaseAnchor(COLOSSUS_ANCHOR.get(),e.level(),ColossusRegistration.BODY::get));
        }
    }
    @Override public void afterExecution(LivingEntity actor,PowerCatalog.Ability ability){SansCastMotions.start(actor,ability);}
    @Override public void clearFeedback(LivingEntity actor){SansCastMotions.clear(actor);}
}
