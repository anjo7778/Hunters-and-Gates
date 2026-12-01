package com.huntersandgates.families.illusions.clienttest;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;

public final class IllusionClientProbe implements FamilyClientProbe {
    @Override public String familyId() { return "illusions"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("illusions:mirror_arrangement")); }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        if(ability.id().equals("illusions_perception_reading")) {
            host.serverAwait("Wait for the actual native marker window",player->!AbilityCooldowns.isOnCooldown(player,"huntersgates","illusions_illusory_marker")
                    &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
            host.serverAction("Pay for a real native Illusory Marker",player->HunterAbilityRegistry.cast(player,PowerAbilities.byId("illusions_illusory_marker").name()));
        }
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("Observe native images and their production arrangement geometry",()->FamilyRenderAudit.inFrame(ability.id(),"finite_mirror_images"));
        host.action("Check actual finite mirror geometry",()->host.check(FamilyRenderAudit.inFrame(ability.id(),"finite_mirror_images"),"The production arrangement renderer accompanies real native attackable images"));
        host.capture("probe_"+ability.id()+"_mirrors",ability.id(),-1,0);
    }
}
