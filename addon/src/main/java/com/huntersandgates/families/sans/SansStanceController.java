package com.huntersandgates.families.sans;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The admitted native payment funds one exclusive, owner-attached combat state. */
public final class SansStanceController extends LeasedFamilyController implements SansCombatStates.Source {
    private SansCombatStates.Mode mode;
    private PowerEffectEntity aura;
    public SansStanceController(EntityType<? extends SansStanceController> type, Level level) { super(type,level); }
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder) {}
    @Override protected boolean followsOwner() { return true; }
    @Override protected boolean sustainedLifetime() { return mode == SansCombatStates.Mode.OVERDRIVE; }
    @Override protected boolean initialize(FamilyExecution e) {
        mode = e.abilityId().equals("sans_soul_overdrive") ? SansCombatStates.Mode.OVERDRIVE
                : e.abilityId().equals("sans_battle_trance") ? SansCombatStates.Mode.BATTLE_TRANCE : null;
        setPos(e.actor().position());
        return mode != null && e.actor() instanceof ServerPlayer player && SansCombatStates.safeExit(player);
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e) {
        return mode != null && e.planningValid() && e.actor() instanceof ServerPlayer p && SansCombatStates.safeExit(p);
    }
    @Override protected void serverTick(FamilyExecution e, int age) {
        var owner = (ServerPlayer)e.actor();
        if (age == 1 && !SansCombatStates.activate(owner,this,mode)) { discard(); return; }
        if (SansCombatStates.exitRequested(owner,this) && SansCombatStates.safeExit(owner)) { discard(); return; }
        if (mode == SansCombatStates.Mode.OVERDRIVE && age > 1 && age % 20 == 1 && !e.spend("upkeep",SansAutomaticControls.reserve(owner))) {
            discard(); return;
        }
        if (age == 1 || age % 20 == 1) {
            if (aura != null) aura.discard();
            aura = e.effect(PowerEffectEntity.AURA,owner.position(),owner.getEyePosition(),1.05f,20);
            if (aura != null) aura.follow().mode(mode == SansCombatStates.Mode.OVERDRIVE ? "soul_overdrive" : "battle_trance");
        }
    }
    @Override protected void cleanup(FamilyExecution e) {
        if (aura != null) aura.discard();
        if (e.actor() instanceof ServerPlayer owner) SansCombatStates.remove(owner,this);
    }
}
