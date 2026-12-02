package com.huntersandgates.families.super_strength;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Physical contact/footing admission, with shared ownership of every restraint. */
public final class SuperStrengthModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<GroundGrip>> GRIP;
    public String familyId(){return "super_strength";}
    public void register(Registrar registrar){
        GRIP=registrar.controller("ground_grip",GroundGrip::new,.2f,.2f);
        registrar.handler("ground_grapple",new GripHandler());
    }
    public static final class GripHandler implements Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks","node_count");}
        public Limits limits(){return new Limits(1,1,60,3);}
        public Set<String> controls(){return Set.of("tether");}
        public void validate(PowerCatalog.Step step){
            if(step.integer("node_count",0)!=1||step.integer("duration_ticks",0)<20||step.number("range",0)<1
                    ||step.number("range",0)>2.6)throw new IllegalArgumentException("Invalid contact grapple");
        }
        public boolean execute(FamilyExecution execution){
            return execution.spawn(new GroundGrip(GRIP.get(),execution.level()));
        }
        public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){
            var target=hunter==null?null:hunter.getTarget();
            return target!=null&&GroundGrip.hasFooting(hunter)&&GroundGrip.canGrip(hunter,target,step.number("range",2.6))
                    &&PowerCombat.hasLoadedLineOfSight(hunter,target);
        }
    }
}
