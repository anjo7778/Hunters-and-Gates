package com.huntersandgates.families.cursed_energy.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.cursed_energy.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Preparation pays through the native registry; dependent casts and melee use actual native client input. */
public final class CursedClientProbe implements FamilyClientProbe {
    private boolean attacked;
    @Override public String familyId() { return "cursed_energy"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("cursed_energy:expression")); }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        String mode=ability.steps().getFirst().text("mode","");
        host.action("Reset real melee input observation",()->{attacked=false;Minecraft.getInstance().options.keyAttack.setDown(false);});
        host.serverAction("Place an actual melee encounter inside native reach",player->{
            for(var target:PowerTargets.hostiles(player,16,1)) target.teleportTo(player.getX(),player.getY(),player.getZ()+2.2);
        });
        if(CursedEnergyModule.flowCost(mode)>0) {
            host.serverAwait("Wait for the existing native preparation cooldown",player->
                    !net.solocraft.api.AbilityCooldowns.isOnCooldown(player,"huntersgates","cursed_energy_cursed_flow")
                            &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
            host.serverAction("Cast paid canonical Cursed Flow preparation",player->HunterAbilityRegistry.cast(player,PowerAbilities.byId("cursed_energy_cursed_flow").name()));
            host.serverAwait("Observe admitted paid flow nodes and a free native action window",player->
                    CursedExpression.flow(player,CursedEnergyModule.flowCost(mode))!=null
                            &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
        }
        if(!mode.equals("flow")&&!mode.equals("sense")) host.observeFrames(event->{
            var mc=Minecraft.getInstance(); if(mc.level==null)return;
            for(var entity:mc.level.entitiesForRendering()) if(entity instanceof CursedExpression expression&&expression.sourceAbility().equals(ability.id())) {
                if(!attacked&&expression.visibleAge()>=8&&expression.visibleAge()<=11) {
                    attacked=true; mc.options.keyAttack.setDown(true);
                    net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
                }
                if(expression.visibleAge()>14)mc.options.keyAttack.setDown(false);
            }
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        String mode=ability.steps().getFirst().text("mode","");
        if(mode.equals("sense"))host.serverAction("Witness a real hostile melee strike",player->{
            for(var target:PowerTargets.hostiles(player,4,1))if(target instanceof Mob mob)mob.doHurtTarget(player);
        });
        host.await("Observe the production cursed expression renderer",()->FamilyRenderAudit.inFrame(ability.id(),"cursed_prepared_expression"));
        host.action("Assert source-bound cursed geometry",()->host.check(FamilyRenderAudit.inFrame(ability.id(),"cursed_prepared_expression"),"The actual production renderer drew native prepared expression geometry"));
        if(CursedEnergyModule.flowCost(mode)>0) {
            host.serverAwait("Observe a real native melee reaction",player->player.serverLevel().getEntitiesOfClass(CursedExpression.class,player.getBoundingBox().inflate(24),
                    field->field.ownedBy(player)&&field.sourceAbility().equals(ability.id())&&field.confirmedReactions()>0).size()==1);
            host.action("Release ordinary melee input",()->{Minecraft.getInstance().options.keyAttack.setDown(false);host.check(attacked,"Ordinary native attack input entered the prepared timing window");});
        }
        host.capture("probe_"+ability.id()+"_expression",ability.id(),-1,0);
    }
}
