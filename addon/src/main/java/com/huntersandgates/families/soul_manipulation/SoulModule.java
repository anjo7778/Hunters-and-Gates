package com.huntersandgates.families.soul_manipulation;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class SoulModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<SoulLinks>> LINKS;
    @Override public String familyId() { return "soul_manipulation"; }
    @Override public void register(Registrar registrar) {
        LINKS=registrar.controller("soul_links",SoulLinks::new,.2f,.2f);
        registrar.handler("soul_links",new Links());
    }
    public static final class Links implements Handler {
        @Override public Set<String> parameters() { return Set.of("mode","node_count","range","duration_ticks"); }
        @Override public Limits limits() { return new Limits(1,6,180,16); }
        @Override public boolean fundedControllerAdmission() { return true; }
        @Override public Set<String> controls() { return Set.of("soul_lock"); }
        @Override public void validate(PowerCatalog.Step step) {
            if(!Set.of("reading","trace","pin","constellation").contains(step.text("mode",""))||step.integer("node_count",0)!=6)
                throw new IllegalArgumentException("Unsupported soul link or trace allocation");
        }
        @Override public boolean execute(FamilyExecution execution) {
            if(!execution.level().getEntitiesOfClass(SoulLinks.class,execution.actor().getBoundingBox().inflate(32),
                    link->link.ownedBy(execution.actor())&&link.sourceAbility().equals(execution.abilityId())).isEmpty())return false;
            return execution.spawnFunded(new SoulLinks(LINKS.get(),execution.level()));
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            var target=PowerTargets.aimed(hunter,16);
            return target!=null&&(Set.of("reading","trace").contains(step.text("mode",""))||SoulLinks.mayPin(target));
        }
    }
}
