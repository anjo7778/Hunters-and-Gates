package com.huntersandgates.families.nen.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.UUID;
import net.minecraft.client.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.api.client.input.action.EpicFightInputAction;

/** Real attack input after native aura preparation; no forced attack animation. */
public final class NenClientProbe implements FamilyClientProbe {
    private UUID victim;
    private float health;
    private boolean wasVanilla,captured;
    public String familyId(){return "nen";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("nen_gyo_strike");}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        host.action("reset Gyo weapon-frame receipt",()->captured=false);
        host.serverAction("prepare native melee contact and combat mode",player->{
            var targets=PowerTargets.hostiles(player,8,1);
            host.check(!targets.isEmpty(),"Gyo has a real hostile contact fixture");
            if(targets.isEmpty())return;
            var target=targets.getFirst();victim=target.getUUID();health=target.getHealth();
            target.setPos(player.position().add(PowerTargets.aim(player).multiply(1,0,1).normalize().scale(2)));
            target.setDeltaMovement(Vec3.ZERO);
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);wasVanilla=patch.isVanillaMode();patch.toEpicFightMode(true);
        });
        host.await("native Epic Fight mode synchronizes for Gyo",()->{
            var player=Minecraft.getInstance().player;if(player==null)return false;
            var patch=EpicFightCapabilities.getEntityPatch(player,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            return patch!=null&&!patch.isVanillaMode();
        });
        host.armCasterFrameCapture("probe_nen_gyo_strike_weapon",ability.id(),
                ()->FamilyRenderAudit.inFrame(ability.id(),"effect_"+PowerEffectEntity.SLASH),()->{
                    captured=true;
                    return java.util.Map.of("actor","player","source",ability.id(),"combat_mode","epicfight_native","input","native attack key click");
                });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.action("press actual native melee attack after Gyo preparation",()->{
            var binding=EpicFightInputAction.ATTACK.keyMapping();
            binding.setDown(true);KeyMapping.click(binding.getKey());
        });
        host.serverAwait("real weapon hit consumes one native aura charge",player->{
            var target=victim==null?null:player.serverLevel().getEntity(victim);
            return target instanceof LivingEntity living&&living.getHealth()<health&&!PowerOperations.has(player,PowerCatalog.Operator.COUNTER);
        });
        host.action("release native melee input after confirmed contact",()->EpicFightInputAction.ATTACK.keyMapping().setDown(false));
        host.serverAction("assert actual native contact and one-shot consumption",player->{
            var target=victim==null?null:player.serverLevel().getEntity(victim);
            host.check(target instanceof LivingEntity living&&living.getHealth()<health,"The actual native weapon input damages its hostile contact");
            host.check(!PowerOperations.has(player,PowerCatalog.Operator.COUNTER),"The one-hit aura is consumed by the real native melee event");
        });
        host.await("actual native melee framebuffer saved",()->captured);
        host.serverAction("restore prior native combat mode",player->{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(wasVanilla)patch.toVanillaMode(true);else patch.toEpicFightMode(true);
        });
    }
}
