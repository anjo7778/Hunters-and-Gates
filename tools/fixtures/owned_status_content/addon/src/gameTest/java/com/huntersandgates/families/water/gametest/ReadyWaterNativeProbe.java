package com.huntersandgates.families.water.gametest;

import com.huntersandgates.families.water.*;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.List;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.entity.HunterEntity;

/** Matrix supplies native player/NPC invocation, payment and progression invariants. */
public final class ReadyWaterNativeProbe implements FamilyGameTestProbe {
    private final ReadyWaterStatusProbe statuses=new ReadyWaterStatusProbe();
    public String familyId(){return "water";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals(ReadyWaterModule.ABILITY)||statuses.supports(ability);}
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability){return statuses.supports(ability)?List.of():List.of(new Prerequisite("water_1",30));}
    @Override public void beforePreparation(Context context){if(statuses.supports(context.ability()))statuses.beforePreparation(context);}
    public void cleanup(Context context){if(statuses.supports(context.ability()))statuses.cleanup(context);}
    @Override public void afterCast(Context context,Object before){if(statuses.supports(context.ability()))statuses.afterCast(context,before);}
    public Object capture(Context context){
        if(statuses.supports(context.ability()))return statuses.capture(context);
        context.helper().assertTrue(context.target().isAlive()&&context.target().getHealth()>0,"The real prerequisite target survives the thirty-tick preparation window");
        boolean cooldown;
        if(context.npc()){
            // Native cadence may outlast this skill's deadline. Preserve the canonical receipt, not a fabricated reset.
            long now=context.actor().getServer().overworld().getGameTime();
            int duration=Math.max(50,PowerCatalog.get().abilities().get("water_1").cooldown());
            cooldown=NativePowerStorage.state((HunterEntity)context.actor()).map(state->{
                var until=state.readyAt().get("water_1");if(until==null)return false;
                long elapsed=now-(until-duration);return elapsed>=30&&elapsed<=150;
            }).orElse(false);
        }else cooldown=AbilityCooldowns.isOnCooldown(context.actor(),"huntersgates","water_1");
        context.helper().assertTrue(cooldown,"The existing Undertow prerequisite retains its canonical native cooldown receipt before the dependent cast");
        return context.target().getHealth();
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability){return statuses.supports(ability)?statuses.maximumObservationTicks(ability):14;}
    public void verify(Context context,Object before){
        if(statuses.supports(context.ability())){statuses.verify(context,before);return;}
        var cells=context.helper().getLevel().getEntitiesOfClass(ReadyWaterCells.class,context.actor().getBoundingBox().inflate(16),e->e.ownedBy(context.actor())&&e.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(cells.size()==1,"A native paid extension creates exactly one family-scoped controller");
        var field=cells.getFirst();
        if(context.npc())context.helper().assertTrue(!new ReadyWaterModule.DefaultDenied().npcUseful((net.solocraft.entity.HunterEntity)context.actor(),context.ability().steps().getFirst()),"A live native hunter is denied by an unopted family handler");
        context.helper().assertTrue(field.nodes().size()==9&&field.sourceFamily().equals("water")&&field.leaseValid(),"Nine cells retain the canonical source/family lease");
        context.helper().assertTrue(field.attempts()>=9&&field.hits()==1&&context.target().getHealth()<(Float)before,"Nine overlapping cells share one real confirmed health-delta exposure");
    }
}
