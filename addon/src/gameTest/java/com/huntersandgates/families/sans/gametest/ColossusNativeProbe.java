package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;

/** Native matrix must observe the actual paid body and upkeep, not a placeholder effect. */
public final class ColossusNativeProbe implements FamilyGameTestProbe {
    private record Before(double mana,int price,int upkeep){}
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return ColossusSkillRules.ID.equals(ability.id());}
    public void beforeCast(Context c){
        c.helper().assertTrue(!c.npc()&&c.actor() instanceof ServerPlayer,"Colossus requires player fixture");
        c.target().setPos(c.actor().position().add(7,0,-2));
    }
    public Object capture(Context c){
        double max=HunterMana.maximum(c.actor());
        return new Before(HunterMana.current(c.actor()),ColossusSkillRules.summonCost(max),ColossusCombatController.cost(max,1));
    }
    public void afterCast(Context c,Object snapshot){
        Before b=(Before)snapshot;
        c.helper().assertTrue(HunterMana.current(c.actor())==b.mana-b.price,"Exactly 18% actual native initial payment");
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 45;}
    public void verify(Context c,Object snapshot){
        Before b=(Before)snapshot;
        var bodies=c.helper().getLevel().getEntitiesOfClass(ColossusBody.class,c.actor().getBoundingBox().inflate(40),
                e->e.isAlive()&&e.getPersistentData().getString("huntersgates_summoner").equals(c.actor().getUUID().toString()));
        c.helper().assertTrue(bodies.size()==1,"One live owned dragon, not an anchor-only effect");
        c.helper().assertTrue(HunterMana.current(c.actor())<=b.mana-b.price-b.upkeep,"Sustained body consumes native upkeep");
    }
}
