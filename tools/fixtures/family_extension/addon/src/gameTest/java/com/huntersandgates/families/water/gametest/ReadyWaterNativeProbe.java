package com.huntersandgates.families.water.gametest;

import com.huntersandgates.families.water.*;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

/** Matrix supplies native player/NPC invocation, payment and progression invariants. */
public final class ReadyWaterNativeProbe implements FamilyGameTestProbe {
    public String familyId(){return "water";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals(ReadyWaterModule.ABILITY);}
    public Object capture(Context context){return context.target().getHealth();}
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability){return 14;}
    public void verify(Context context,Object before){
        var cells=context.helper().getLevel().getEntitiesOfClass(ReadyWaterCells.class,context.actor().getBoundingBox().inflate(16),e->e.ownedBy(context.actor())&&e.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(cells.size()==1,"A native paid extension creates exactly one family-scoped controller");
        var field=cells.getFirst();
        if(context.npc())context.helper().assertTrue(!new ReadyWaterModule.DefaultDenied().npcUseful((net.solocraft.entity.HunterEntity)context.actor(),context.ability().steps().getFirst()),"A live native hunter is denied by an unopted family handler");
        context.helper().assertTrue(field.nodes().size()==9&&field.sourceFamily().equals("water")&&field.leaseValid(),"Nine cells retain the canonical source/family lease");
        context.helper().assertTrue(field.attempts()>=9&&field.hits()==1&&context.target().getHealth()<(Float)before,"Nine overlapping cells share one real confirmed health-delta exposure");
    }
}
