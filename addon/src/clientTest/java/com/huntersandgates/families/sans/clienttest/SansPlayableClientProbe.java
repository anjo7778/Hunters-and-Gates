package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.SansSoulController;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;

/** Captures the production renderer during each paid source, including short spatial warnings. */
public final class SansPlayableClientProbe implements FamilyClientProbe {
    private static final Set<String> IDS=Set.of("sans_bone_platform","sans_shortcut_anchor","sans_bone_cage","sans_spatial_pursuit",
            "sans_spatial_exchange","sans_bone_fortress","sans_soul_drain","sans_soul_levitation","sans_soul_marionette","sans_orange_bones",
            "sans_soul_overdrive","sans_battle_trance","sans_phantom_step","sans_spatial_prison","sans_causality_lock","sans_gaster_constellation");
    private final Set<String> captured=new HashSet<>();
    private Vec3 levitationStaging;
    private double levitationMana,levitationMaximum;
    private volatile Map<String,Object> levitationEvidence=Map.of();
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return IDS.contains(ability.id());}
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        if(ability.id().equals("sans_soul_levitation")){
            host.serverAction("stage supported airborne fixture with native gravity before paid levitation",player->{
                player.setNoGravity(false);
                host.check(!player.mayFly()&&!player.getAbilities().flying&&!HunterMana.isFree(player),"Levitation fixture does not pre-grant native flight or free admission");
                levitationEvidence=Map.of();levitationMana=HunterMana.current(player);levitationMaximum=HunterMana.maximum(player);
                // A grounded survival client ordinarily cancels flying in LocalPlayer.aiStep.
                // Stay inside the native 16-block support bound while the real paid cast starts.
                levitationStaging=player.position().add(0,6,0);
                player.connection.teleport(levitationStaging.x,levitationStaging.y,levitationStaging.z,player.getYRot(),player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
            });
            host.await("native levitation fixture position synchronizes before input",()->{
                var player=Minecraft.getInstance().player;return player!=null&&!player.onGround()&&!player.isNoGravity()&&!player.getAbilities().flying
                        &&Math.abs(player.getX()-levitationStaging.x)<.05&&Math.abs(player.getZ()-levitationStaging.z)<.05
                        &&player.getY()>levitationStaging.y-2&&player.getY()<=levitationStaging.y+.05;
            });
        }
        if(ability.id().equals("sans_phantom_step"))host.serverAction("prepare actual native Phantom action",player->{
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch!=null){patch.toEpicFightMode(false);patch.setStamina(patch.getMaxStamina());}
        });
        host.armFrameCapture("probe_"+ability.id()+"_paid_technique",ability.id(),()->ability.id().equals("sans_soul_levitation")
                ?!levitationEvidence.isEmpty()&&FamilyRenderAudit.inFrame(ability.id()):FamilyRenderAudit.saw(ability.id()),()->{
            captured.add(ability.id());var details=new LinkedHashMap<String,Object>();details.put("source",ability.id());
            details.put("production_draws",FamilyRenderAudit.snapshot().getOrDefault(ability.id(),Set.of()));
            if(ability.id().equals("sans_soul_levitation"))details.put("paid_native_flight",levitationEvidence);return Map.copyOf(details);
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        if(ability.id().equals("sans_soul_levitation"))host.serverAwait("paid native levitation survives its first real upkeep boundary",player->{
            var owned=player.serverLevel().getEntitiesOfClass(SansSoulController.class,player.getBoundingBox().inflate(24),
                    source->source.ownedBy(player)&&source.sourceAbility().equals(ability.id())&&!source.isRemoved());
            host.check(owned.size()==1,"Exactly one actual paid Levitation controller stays owned by the native caster");
            var source=owned.getFirst();int age=source.controllerAge();if(age<21)return false;
            int upkeep=(age-1)/20;double unit=Math.ceil(levitationMaximum*.01),spent=levitationMana-HunterMana.current(player);
            host.check(source.mode()==SansSoulController.Mode.LEVITATION&&source.fundedActive()&&source.leaseValid()&&source.renderAdmitted()
                    &&player.mayFly()&&player.getAbilities().flying&&!player.onGround()&&!player.isNoGravity()&&!HunterMana.isFree(player),
                    "Paid owned Levitation retains ordinary airborne native flight through actual upkeep");
            host.check(HunterMana.maximum(player)==levitationMaximum&&upkeep>=1&&spent==unit*(upkeep+1),
                    "Actual Levitation pays its original one-percent opening and each observed native upkeep bill");
            levitationEvidence=Map.of("source_uuid",source.getUUID().toString(),"owner_uuid",player.getUUID().toString(),"source_age",age,
                    "opening_paid",unit,"upkeep_bills",upkeep,"upkeep_paid",unit*upkeep,"mana_spent",spent,"native_flying",true,"normal_gravity",true);
            return true;
        });
        host.await("actual paid Sans source drawn "+ability.id(),()->captured.contains(ability.id()));
        if(ability.id().equals("sans_soul_levitation"))host.serverAction("native levitation remains funded through its actual frame capture",player->{
            var source=player.serverLevel().getEntitiesOfClass(SansSoulController.class,player.getBoundingBox().inflate(24),
                    s->s.ownedBy(player)&&s.getUUID().toString().equals(levitationEvidence.get("source_uuid"))).stream().findFirst().orElseThrow();
            host.check(source.fundedActive()&&source.leaseValid()&&player.getAbilities().flying&&!player.onGround()&&!player.isNoGravity(),
                    "The exact paid Levitation owner and source remain active after the actual in-frame capture");
        });
        host.action("assert production technique presentation "+ability.id(),()->host.check(FamilyRenderAudit.saw(ability.id()),"Source-attributed native renderer drew "+ability.id()));
        if(ability.id().equals("sans_gaster_constellation")){
            host.awaitCapture("family_"+ability.id());
            SansRemoteCueClientProbe.plan(host);
            SansMenuClientProbe.plan(host);
        }
    }
}
