package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;

/** Captures the production renderer during each paid source, including short spatial warnings. */
public final class SansPlayableClientProbe implements FamilyClientProbe {
    private static final Set<String> IDS=Set.of("sans_bone_platform","sans_shortcut_anchor","sans_bone_cage","sans_spatial_pursuit",
            "sans_spatial_exchange","sans_bone_fortress","sans_soul_drain","sans_soul_levitation","sans_soul_marionette","sans_orange_bones",
            "sans_soul_overdrive","sans_battle_trance","sans_phantom_step","sans_spatial_prison","sans_causality_lock","sans_gaster_constellation");
    private final Set<String> captured=new HashSet<>();
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return IDS.contains(ability.id());}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        if(ability.id().equals("sans_gaster_constellation")){
            // Reuse the host's actual native owner while its qualification
            // scope is live, before it is released for the remote caster.
            SansMenuClientProbe.plan(host);
        }
        if(ability.id().equals("sans_phantom_step"))host.serverAction("prepare actual native Phantom action",player->{
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch!=null){patch.toEpicFightMode(false);patch.setStamina(patch.getMaxStamina());}
        });
        host.armFrameCapture("probe_"+ability.id()+"_paid_technique",ability.id(),()->FamilyRenderAudit.saw(ability.id())
                &&(!ability.id().equals("sans_soul_levitation")||airborneFlight()),()->{
            captured.add(ability.id());var detail=new LinkedHashMap<String,Object>();detail.put("source",ability.id());
            detail.put("production_draws",FamilyRenderAudit.snapshot().getOrDefault(ability.id(),Set.of()));
            if(ability.id().equals("sans_soul_levitation"))detail.put("native_airborne_flight",airborneFlight());
            return Map.copyOf(detail);
        });
    }
    public void beforeNativeInput(Host host,PowerCatalog.Ability ability){
        if(!ability.id().equals("sans_soul_levitation"))return;
        // Complete the ordinary gallery camera settling before this real jump.
        // An earlier takeoff observation can expire while the viewport is prepared.
        host.serverAction("restore native gravity before paid levitation",player->player.setNoGravity(false));
        double[] ground={0};
        host.action("hold ordinary jump for native levitation takeoff",()->{
            var client=net.minecraft.client.Minecraft.getInstance();host.check(client.player!=null,"Native jumping caster is present");
            ground[0]=client.player.getY();client.options.keyJump.setDown(true);
        });
        host.serverAwait("actual server takeoff precedes paid levitation",player->!player.onGround()
                &&player.getY()>ground[0]+.05&&player.getDeltaMovement().y>.01);
        host.await("actual native jump precedes paid levitation",()->{
            var player=net.minecraft.client.Minecraft.getInstance().player;
            return player!=null&&!player.onGround()&&player.getY()>ground[0]+.05&&player.getDeltaMovement().y>.01;
        });
    }
    private static boolean airborneFlight(){
        var player=net.minecraft.client.Minecraft.getInstance().player;
        return player!=null&&player.getAbilities().flying&&!player.onGround();
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        host.await("actual paid Sans source drawn "+ability.id(),()->captured.contains(ability.id()));
        host.action("assert production technique presentation "+ability.id(),()->host.check(FamilyRenderAudit.saw(ability.id()),"Source-attributed native renderer drew "+ability.id()));
        if(ability.id().equals("sans_soul_levitation")){
            host.awaitCapture("family_"+ability.id());
            host.action("release ordinary levitation jump input",()->net.minecraft.client.Minecraft.getInstance().options.keyJump.setDown(false));
        }
        if(ability.id().equals("sans_gaster_constellation")){
            host.awaitCapture("family_"+ability.id());
            SansRemoteCueClientProbe.plan(host);
        }
    }
}
