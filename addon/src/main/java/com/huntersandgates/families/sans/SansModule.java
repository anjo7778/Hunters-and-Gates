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
        MonarchJudgmentRegistration.register(registrar);
        SansNativeCombatRegistration.register(registrar);
        COLOSSUS_ANCHOR=registrar.<ColossusLeaseAnchor>controller("colossus_anchor",
                (type,level)->new ColossusLeaseAnchor(type,level,ColossusRegistration.BODY::get),.1f,.1f);
        registrar.handler("gaster_colossus",new ColossusHandler());
        OSTEOFORGE_ANCHOR=registrar.<OsteoforgeManifestation>controller("osteoforge_anchor",OsteoforgeManifestation::new,.1f,.1f);
        registrar.handler("osteoforge",new OsteoforgeHandler());
        SansTechniqueRegistration.register(registrar);
        SansStanceRegistration.register(registrar);
        SansGasterRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedGasterRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedBoneRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedGravityRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedShortcutRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedManifestationRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedAuthorityRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedVerdictRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedFlightRegistration.register(registrar);
        com.huntersandgates.families.sans.ranged.RangedUtilityRegistration.register(registrar);
        SansDimensionalShortcut.register(registrar);
        SansCorridorController.register(registrar);
    }
    @Override public void bootstrap(net.neoforged.bus.api.IEventBus bus){
        com.huntersandgates.families.sans.ranged.RangedActorJournal.register(bus);
        com.huntersandgates.families.sans.ranged.RangedBoneRegistration.bootstrap(bus);
        com.huntersandgates.monarch.input.MonarchInputHost.bootstrap(bus);
        SansNativeEvade.register(bus);
        SansNativeReactions.register(bus);
        SansSpatialReversal.register();
        SansNativeStagger.register(bus);
        SansCastMotions.register(bus);ColossusRegistration.register(bus);ColossusRecoveryStore.register(bus);
        JudgmentTrialStore.register(bus);JudgmentReturnStore.register(bus);JudgmentRegistration.register(bus);JudgmentNativeAccess.register();
        OsteoforgeEquipmentEscrow.register(bus);
        SansBoneRegistration.register(bus);
        OsteoforgeNativeEvidence.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(OsteoforgeEquipmentEscrow.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(OsteoforgeRecoveryCommands.class);
        bus.addListener(ColossusMenuNetwork::register);
        com.huntersandgates.appearance.SansEyeStateNetwork.bootstrap(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ColossusRenewalCommands.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(SansReconstruction.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(JudgmentProgressCommands.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(JudgmentHall.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(SansTechniqueCommands.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(SansDimensionalRoutes.class);
    }
    private static final class OsteoforgeHandler implements Handler {
        public Set<String> parameters(){return Set.of();}
        public Limits limits(){return new Limits(1,0,1200,4);}
        public boolean fundedControllerAdmission(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return 5;}
        public boolean sustainedController(){return true;}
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
        public double nativeManaPercent(PowerCatalog.Step step){return ColossusSkillRules.SUMMON_PERCENT;}
        public boolean sustainedController(){return true;}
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
    @Override public void afterExecution(LivingEntity actor,PowerCatalog.Ability ability){SansReconstruction.otherCast(actor,ability);SansCastMotions.start(actor,ability);}
    @Override public void clearFeedback(LivingEntity actor){SansReconstruction.clear(actor);SansCastMotions.clear(actor);
        if(actor instanceof ServerPlayer p)SansNativeReactions.clear(p);}
}
