package com.huntersandgates.families.illusions;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class IllusionModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<MirrorArrangement>> MIRRORS;
    @Override public String familyId() { return "illusions"; }
    @Override public void register(Registrar registrar) {
        MIRRORS=registrar.controller("mirror_arrangement",MirrorArrangement::new,.2f,.2f);
        registrar.handler("mirror_arrangement",new Arrangement());
    }
    public static final class Arrangement implements Handler {
        @Override public Set<String> parameters() { return Set.of("mode","node_count","range","duration_ticks"); }
        @Override public Limits limits() { return new Limits(1,3,180,16); }
        @Override public void validate(PowerCatalog.Step step) {
            if(!Set.of("reading","cover","corridor","displace","theatre","manifested").contains(step.text("mode",""))
                    ||step.integer("node_count",0)!=3)throw new IllegalArgumentException("Unsupported finite mirror arrangement");
        }
        @Override public boolean execute(FamilyExecution execution) {
            if(!execution.level().getEntitiesOfClass(MirrorArrangement.class,execution.actor().getBoundingBox().inflate(32),
                    mirror->mirror.ownedBy(execution.actor())&&mirror.sourceAbility().equals(execution.abilityId())).isEmpty())return false;
            return execution.spawn(new MirrorArrangement(MIRRORS.get(),execution.level()));
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            if(PowerTargets.aimed(hunter,16)==null)return false;
            if(!step.text("mode","").equals("reading"))return true;
            return !hunter.level().getEntitiesOfClass(PowerDecoyEntity.class,hunter.getBoundingBox().inflate(16),
                    image->image.ownerId().equals(hunter.getUUID())&&image.sourceAbility().equals("illusions_illusory_marker")).isEmpty();
        }
    }
}
