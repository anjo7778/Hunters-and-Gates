package com.huntersandgates.families.shrine.gametest;

import com.huntersandgates.families.shrine.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;

public final class ShrineNativeProbe implements FamilyGameTestProbe {
    private record Before(float health,net.minecraft.core.BlockPos feet,net.minecraft.world.level.block.state.BlockState block) {}
    private final java.util.Map<net.minecraft.world.entity.LivingEntity,Before> placement=new java.util.IdentityHashMap<>();
    @Override public String familyId() { return "shrine"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step -> step.text("handler", "").equals("shrine:surface_cuts")); }
    @Override public void beforeCast(Context context) {
        placement.entrySet().removeIf(entry->entry.getKey().isRemoved());
        var feet=context.actor().blockPosition();var block=context.helper().getLevel().getBlockState(feet);
        if(context.npc())context.helper().getLevel().setBlockAndUpdate(feet,net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
        if (context.ability().id().equals("shrine_cleave"))
            context.target().teleportTo(context.actor().getX(), context.actor().getY(), context.actor().getZ()+(context.npc()?2.9:2.2));
        placement.put(context.actor(),new Before(context.target().getHealth(),feet,block));
    }
    @Override public Object capture(Context context) {
        var setup=java.util.Objects.requireNonNull(placement.get(context.actor()),"Actual pre-cast placement is required");
        return new Before(context.target().getHealth(),setup.feet(),setup.block());
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 14; }
    @Override public void verify(Context context, Object before) {
        var captured=(Before)before;
        try {
        var fields = context.helper().getLevel().getEntitiesOfClass(ShrineCuts.class,
                context.actor().getBoundingBox().inflate(32), field -> field.ownedBy(context.actor()) && field.sourceAbility().equals(context.ability().id()));
        context.helper().assertTrue(fields.size() == 1, "A paid native Shrine cast owns exactly one surface controller");
        var field = fields.getFirst();
        context.helper().assertTrue(field.leaseValid() && field.worldCuts().size() <= 5, "Every cut is bounded by its canonical family lease");
        if (field.pattern() == CutLattice.Pattern.READING)
            context.helper().assertTrue(field.observedId().equals(context.target().getUUID()) && field.confirmedHits() == 0, "Reading retains a real hostile surface without manufacturing damage or mastery");
        else context.helper().assertTrue(field.confirmedHits() > 0 && context.target().getHealth() < captured.health(),
                "Actual native health changed only on an exposed cut surface: "+context.ability().id()+" hits="+field.confirmedHits());
        } finally {
            placement.remove(context.actor());
            if(context.npc())context.helper().getLevel().setBlockAndUpdate(captured.feet(),captured.block());
        }
    }
}
