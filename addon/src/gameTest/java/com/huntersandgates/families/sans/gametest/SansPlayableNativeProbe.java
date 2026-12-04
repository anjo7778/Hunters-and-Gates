package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;

/** Matrix assertions for real native paid sources; detailed control/collision cases live in SansPlayableTechniqueGameTests. */
public final class SansPlayableNativeProbe implements FamilyGameTestProbe {
    private static final Map<String,Double> PERCENT=Map.ofEntries(Map.entry("sans_bone_platform",2.0),Map.entry("sans_shortcut_anchor",5.0),
            Map.entry("sans_bone_cage",5.0),Map.entry("sans_spatial_pursuit",5.0),Map.entry("sans_spatial_exchange",10.0),Map.entry("sans_bone_fortress",18.0),
            Map.entry("sans_soul_drain",10.0),Map.entry("sans_soul_levitation",1.0),Map.entry("sans_soul_marionette",5.0),
            Map.entry("sans_causality_lock",5.0),Map.entry("sans_orange_bones",5.0),Map.entry("sans_soul_overdrive",2.0),
            Map.entry("sans_battle_trance",10.0),Map.entry("sans_phantom_step",5.0),Map.entry("sans_spatial_prison",18.0),Map.entry("sans_gaster_constellation",10.0),
            Map.entry("sans_bone_wall",0.0),Map.entry("sans_last_corridor",20.0));
    private record Before(double mana,int price,Vec3 start,Vec3 target,float health){}
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return PERCENT.containsKey(ability.id());}
    public void beforePreparation(Context c){
        if(c.ability().id().equals("sans_last_corridor")||c.ability().id().equals("sans_causality_lock")||c.ability().id().equals("sans_gaster_constellation"))SansQualificationFixture.newTranscendent((ServerPlayer)c.actor());
        else if(c.ability().id().equals("sans_soul_marionette")&&c.actor() instanceof ServerPlayer player)
            com.huntersandgates.power.PowerProfiles.ensureAwakening(player);
    }
    public void beforeCast(Context c){
        c.helper().assertTrue(c.ability().id().equals("sans_bone_wall")||!c.npc()&&c.actor() instanceof ServerPlayer,"New Sans roots require a player; the existing configurable NPC Wall keeps its native owner");
        if(c.ability().id().equals("sans_soul_levitation"))c.actor().setNoGravity(false);
        if(c.ability().id().equals("sans_phantom_step")) {
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch((ServerPlayer)c.actor());
            c.helper().assertTrue(patch!=null,"Native Phantom action patch");patch.toEpicFightMode(false);patch.setStamina(patch.getMaxStamina());
        }
        var resistance=c.target().getAttribute(Attributes.KNOCKBACK_RESISTANCE);if(resistance!=null)resistance.setBaseValue(0);
    }
    public Object capture(Context c){return new Before(HunterMana.current(c.actor()),c.ability().id().equals("sans_bone_wall")
            ?c.actor() instanceof ServerPlayer p?com.huntersandgates.power.NativeCastCommits.previewPlayerMana(p,c.ability()):0
            :(int)Math.ceil(HunterMana.maximum(c.actor())*PERCENT.get(c.ability().id())/100),c.actor().position(),c.target().position(),c.target().getHealth());}
    public void afterCast(Context c,Object snapshot){var before=(Before)snapshot;
        if(c.npc())c.helper().assertTrue(c.ability().id().equals("sans_bone_wall"),"Only the preserved native NPC Wall enters this probe");
        else c.helper().assertTrue(HunterMana.current(c.actor())==before.mana-before.price,"Exact one native payment for "+c.ability().id());}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 35;}
    public void verify(Context c,Object snapshot){
        var before=(Before)snapshot;String id=c.ability().id();
        if(id.equals("sans_last_corridor")){c.helper().assertTrue(c.target().getHealth()<before.health&&c.helper().getLevel().getEntitiesOfClass(SansSpatialFieldController.class,
                c.actor().getBoundingBox().inflate(48),s->s.ownedBy(c.actor())&&s.mode()==SansSpatialFieldController.Mode.LAST_CORRIDOR&&s.active()).size()==1,
                "A real paid territory produces measured warned collision damage while maintained");return;}
        if(id.equals("sans_gaster_constellation")){c.helper().assertTrue(c.helper().getLevel().getEntitiesOfClass(SansGasterController.class,c.actor().getBoundingBox().inflate(6),s->s.ownedBy(c.actor())&&s.fundedActive()&&s.visualNodes().size()==12).size()==1,"One actual paid12-node Constellation with native upkeep");return;}
        if(id.equals("sans_soul_overdrive")){c.helper().assertTrue(SansCombatStates.overdrive((ServerPlayer)c.actor()),"Actually funded Overdrive state");return;}
        if(id.equals("sans_battle_trance")){c.helper().assertTrue(SansCombatStates.battleTrance((ServerPlayer)c.actor()),"Actually funded native weapon Trance");return;}
        if(id.equals("sans_phantom_step")){c.helper().assertTrue(c.actor().position().distanceToSqr(before.start)>.25,"Actual native paid Phantom blink");return;}
        if(id.equals("sans_spatial_pursuit"))c.helper().assertTrue(c.actor().position().distanceToSqr(before.start)>.01,"Native pursuit performed actual safe movement");
        else if(id.equals("sans_spatial_exchange"))c.helper().assertTrue(c.actor().position().distanceToSqr(before.target)<.05&&c.target().position().distanceToSqr(before.start)<.05,"Both actual exchange positions moved");
        else if(id.equals("sans_soul_drain"))c.helper().assertTrue(c.target().getHealth()<before.health,"A real native pulse dealt damage");
        else if(id.equals("sans_orange_bones"))c.helper().assertTrue(c.target().getHealth()<before.health,"Actual stationary-target Orange exposure dealt native damage");
        else if(id.equals("sans_soul_levitation"))c.helper().assertTrue(c.actor() instanceof ServerPlayer p&&p.mayFly()&&p.getAbilities().flying,"Paid source owns actual native flight");
        else if(id.equals("sans_soul_marionette"))c.helper().assertTrue(c.helper().getLevel().getEntitiesOfClass(SansSoulController.class,c.actor().getBoundingBox().inflate(24),s->s.ownedBy(c.actor())&&s.fundedActive()).size()==1,"One live paid Marionette link");
        else if(id.equals("sans_spatial_prison"))c.helper().assertTrue(c.helper().getLevel().getEntitiesOfClass(SansSpatialFieldController.class,c.actor().getBoundingBox().inflate(48),s->s.ownedBy(c.actor())&&s.active()).size()==1,"One actually funded active teleport-suppression field after its full charge");
        else if(id.equals("sans_shortcut_anchor")||id.equals("sans_causality_lock"))c.helper().assertTrue(c.helper().getLevel().getEntitiesOfClass(SansSpatialController.class,c.actor().getBoundingBox().inflate(24),s->s.ownedBy(c.actor())&&s.fundedActive()).size()==1,"One live paid spatial anchor");
        else c.helper().assertTrue(!c.helper().getLevel().getEntitiesOfClass(SansBonePanel.class,c.actor().getBoundingBox().inflate(32),p->p.solid()&&p.sourceAbility().equals(id)
                    &&p.getPersistentData().getString("huntersgates_summoner").equals(c.actor().getUUID().toString())).isEmpty(),"Actual solid attackable bone bodies exist for "+id);
    }
}
