package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;

/** Native matrix must observe the actual paid body and upkeep, not a placeholder effect. */
public final class ColossusNativeProbe implements FamilyGameTestProbe {
    private final SansPlayableNativeProbe techniques=new SansPlayableNativeProbe();
    private final MonarchJudgmentNativeProbe monarch=new MonarchJudgmentNativeProbe();
    private record Before(double mana,int price,int upkeep){}
    public String familyId(){return "sans";}
    private record ArsenalBefore(double mana,int price,net.minecraft.world.item.ItemStack original){}
    public boolean supports(PowerCatalog.Ability ability){return monarch.supports(ability)||ColossusSkillRules.ID.equals(ability.id())||OsteoforgeSkillRules.ID.equals(ability.id())||techniques.supports(ability);}
    public void beforePreparation(Context c){if(techniques.supports(c.ability()))techniques.beforePreparation(c);}
    public void beforeCast(Context c){
        if(monarch.supports(c.ability())){monarch.beforeCast(c);return;}
        if(techniques.supports(c.ability())){techniques.beforeCast(c);return;}
        c.helper().assertTrue(!c.npc()&&c.actor() instanceof ServerPlayer,"Colossus requires player fixture");
        if(OsteoforgeSkillRules.ID.equals(c.ability().id())){
            var p=(ServerPlayer)c.actor();
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
            c.helper().assertTrue(patch!=null,"Native Osteoforge equipment patch required");
            patch.toEpicFightMode(false);
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return;
        }
        c.target().setPos(c.actor().position().add(7,0,-2));
    }
    public Object capture(Context c){
        if(monarch.supports(c.ability()))return monarch.capture(c);
        if(techniques.supports(c.ability()))return techniques.capture(c);
        double max=HunterMana.maximum(c.actor());
        if(OsteoforgeSkillRules.ID.equals(c.ability().id()))
            return new ArsenalBefore(HunterMana.current(c.actor()),OsteoforgeSkillRules.price(max),c.actor().getMainHandItem().copy());
        return new Before(HunterMana.current(c.actor()),ColossusSkillRules.summonCost(max),ColossusCombatController.cost(max,1));
    }
    public void afterCast(Context c,Object snapshot){
        if(monarch.supports(c.ability())){monarch.afterCast(c,snapshot);return;}
        if(techniques.supports(c.ability())){techniques.afterCast(c,snapshot);return;}
        if(snapshot instanceof ArsenalBefore b){
            c.helper().assertTrue(HunterMana.current(c.actor())==b.mana-b.price
                    &&net.minecraft.world.item.ItemStack.matches(b.original,c.actor().getMainHandItem()),
                    "Osteoforge pays exactly 5% but does not equip before catch");return;
        }
        Before b=(Before)snapshot;
        c.helper().assertTrue(HunterMana.current(c.actor())==b.mana-b.price,"Exactly 18% actual native initial payment");
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability){return monarch.supports(ability)?monarch.maximumObservationTicks(ability):techniques.supports(ability)?techniques.maximumObservationTicks(ability):45;}
    public void verify(Context c,Object snapshot){
        if(monarch.supports(c.ability())){monarch.verify(c,snapshot);return;}
        if(techniques.supports(c.ability())){techniques.verify(c,snapshot);return;}
        if(snapshot instanceof ArsenalBefore b){
            var p=(ServerPlayer)c.actor();
            var source=OsteoforgeManifestation.current(p);
            c.helper().assertTrue(source.isPresent()&&source.get().manifested()
                    &&OsteoforgeNativeSnapshot.capture(p,OsteoforgeNativeForms.Form.SPEAR).isPresent(),
                    "The paid original Agony is actually equipped after the summoning window");
            c.helper().assertTrue(HunterMana.current(p)==b.mana-b.price,
                    "Manifested equipment does not continuously debit native mana");return;
        }
        Before b=(Before)snapshot;
        var bodies=c.helper().getLevel().getEntitiesOfClass(ColossusBody.class,c.actor().getBoundingBox().inflate(40),
                e->e.isAlive()&&e.getPersistentData().getString("huntersgates_summoner").equals(c.actor().getUUID().toString()));
        c.helper().assertTrue(bodies.size()==1,"One live owned dragon, not an anchor-only effect");
        c.helper().assertTrue(HunterMana.current(c.actor())<=b.mana-b.price-b.upkeep,"Sustained body consumes native upkeep");
    }
}
