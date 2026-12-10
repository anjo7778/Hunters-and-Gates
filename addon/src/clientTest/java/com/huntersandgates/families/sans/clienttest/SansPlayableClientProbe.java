package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import net.minecraft.client.Minecraft;

/** Captures the production renderer during each paid source, including short spatial warnings. */
public final class SansPlayableClientProbe implements FamilyClientProbe {
    private static final Set<String> IDS=Set.of("sans_bone_platform","sans_shortcut_anchor","sans_bone_cage","sans_spatial_pursuit",
            "sans_spatial_exchange","sans_bone_fortress","sans_soul_drain","sans_soul_levitation","sans_soul_marionette","sans_orange_bones",
            "sans_soul_overdrive","sans_battle_trance","sans_phantom_step","sans_spatial_prison","sans_causality_lock","sans_gaster_constellation");
    private final Set<String> captured=new HashSet<>();
    private double levitationLaunchY;
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return IDS.contains(ability.id());}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        if(ability.id().equals("sans_soul_levitation")){
            host.serverAction("restore native gravity before paid levitation",player->{player.setNoGravity(false);levitationLaunchY=player.getY();});
            // Vanilla lands and disables flight when activation begins on the
            // floor. Use the player's ordinary takeoff input, not a supplied
            // position, velocity, flight flag or longer source lifetime.
            host.action("hold native jump for paid levitation takeoff",()->Minecraft.getInstance().options.keyJump.setDown(true));
            host.serverAwait("actual native takeoff leaves loaded ground",player->!player.onGround()&&player.getY()>levitationLaunchY+.05);
        }
        if(ability.id().equals("sans_phantom_step"))host.serverAction("prepare actual native Phantom action",player->{
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch!=null){patch.toEpicFightMode(false);patch.setStamina(patch.getMaxStamina());}
        });
        host.armFrameCapture("probe_"+ability.id()+"_paid_technique",ability.id(),()->FamilyRenderAudit.saw(ability.id()),()->{
            captured.add(ability.id());return Map.of("source",ability.id(),"production_draws",FamilyRenderAudit.snapshot().getOrDefault(ability.id(),Set.of()));
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.await("actual paid Sans source drawn "+ability.id(),()->captured.contains(ability.id()));
        host.action("assert production technique presentation "+ability.id(),()->host.check(FamilyRenderAudit.saw(ability.id()),"Source-attributed native renderer drew "+ability.id()));
        if(ability.id().equals("sans_soul_levitation")){
            host.awaitCapture("family_"+ability.id());
            host.action("release native jump after both levitation captures",()->{
                var player=Minecraft.getInstance().player;
                host.check(player!=null&&player.getAbilities().flying&&!player.onGround(),"Both paid levitation captures retain actual native airborne flight");
                Minecraft.getInstance().options.keyJump.setDown(false);
            });
        }
        if(ability.id().equals("sans_gaster_constellation")){
            host.awaitCapture("family_"+ability.id());
            SansRemoteCueClientProbe.plan(host);
            SansMenuClientProbe.plan(host);
            JudgmentAuthorityClientProbe.plan(host);
        }
    }
}
