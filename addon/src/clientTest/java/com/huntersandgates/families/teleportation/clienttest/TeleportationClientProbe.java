package com.huntersandgates.families.teleportation.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.teleportation.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

public final class TeleportationClientProbe implements FamilyClientProbe {
    private boolean rendered;
    private UUID prepared;
    private double remainingMana;
    private net.minecraft.world.phys.Vec3 departure;
    @Override public String familyId() { return "teleportation"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.family().equals("teleportation")&&ability.steps().stream().anyMatch(s->s.text("handler","").startsWith("teleportation:")); }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        host.action("reset real arrival-volume observation",()->rendered=false);
        boolean action=ability.steps().getFirst().text("handler","").equals("teleportation:arrive");
        if(action) {
            boolean returning=ability.id().equals("teleportation_return_step");
            String preparation=returning?"teleportation_safe_anchor":"teleportation_instant_circuit";
            host.serverAction("prepare actual paid native arrival frames",player->{
                AbilityCooldowns.clear(player,"huntersgates",preparation);
                HunterAbilityRegistry.cast(player,PowerAbilities.byId(preparation).name());
                var books=TeleportationModule.books(player); host.check(books.size()==1&&AbilityCooldowns.isOnCooldown(player,"huntersgates",preparation),"Canonical preparation is an actual paid native cast");
                prepared=books.getFirst().getUUID(); remainingMana=HunterMana.current(player);
            });
            host.serverAwait("retain stored frames and ordinary native action readiness",player->player.serverLevel().getEntity(prepared) instanceof ArrivalFrames book&&book.leaseValid()
                    &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
            if(returning) host.serverAction("place the controlled gallery fixture away from its saved return pose",player->{
                // Fixture placement supplies geometry only. This raw placement is
                // never evidence of an ability, payment or mastery outcome.
                player.connection.teleport(player.getX()+6,player.getY(),player.getZ(),player.getYRot(),player.getXRot());
            });
            host.serverAction("observe the actual dependent arrival departure",player->departure=player.position());
        }
        host.observeFrames(event->{
            var level=Minecraft.getInstance().level; if(level==null) return;
            for(var entity:level.entitiesForRendering()) if(entity instanceof ArrivalFrames book) {
                String tag=action?"teleportation_confirmed_arrival":"teleportation_arrival_frames_"+book.frames().size();
                if(FamilyRenderAudit.inFrame(ability.id(),tag)) rendered=true;
            }
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        host.await("observe actual stored arrival geometry",()->rendered);
        host.serverAction("verify server geometry or actual canonical arrival",player->{
            var books=TeleportationModule.books(player); host.check(books.size()==1,"The actual rendered poses belong to one live finite canonical source"); var book=books.getFirst();
            if(ability.steps().getFirst().text("handler","").equals("teleportation:arrive")) host.check(book.getUUID().equals(prepared)&&book.arrivals()==1
                    &&book.arrivalSource().equals(ability.id())&&player.position().distanceToSqr(departure)>=4&&HunterMana.current(player)<remainingMana,
                    "A separate real native input pays and reaches one original supported arrival pose once");
            else host.check(book.frames().size()==ability.steps().getFirst().integer("node_count",1)&&book.frames().stream().allMatch(f->f.state()==0),"The native preparation stores only its declared finite supported arrival volumes");
        });
        host.capture("probe_"+ability.id()+"_arrival_volumes",ability.id(),-1,0);
    }
}
