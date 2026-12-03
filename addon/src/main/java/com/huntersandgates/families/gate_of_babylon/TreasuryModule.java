package com.huntersandgates.families.gate_of_babylon;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

/** Family content enters the existing native cost, targeting, mastery and controller owners. */
public final class TreasuryModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>,EntityType<TreasuryController>> TREASURY;
    public static final Set<String> MODES=Set.of("volley","catalogue","shutter","crossfire","net","cover","return","procession","rampart","dominion");
    public String familyId(){return "gate_of_babylon";}
    public void register(Registrar registrar){
        TREASURY=registrar.controller("treasury",TreasuryController::new,.2f,.2f);
        registrar.handler("treasury",new TreasuryHandler());
        NeoForge.EVENT_BUS.addListener(TreasuryController::incoming);
    }
    public static final class TreasuryHandler implements Handler {
        public Set<String> parameters(){return Set.of("mode","node_count","formation","columns","spacing","damage","capacity","charge_ticks","duration_ticks","range","speed");}
        public Limits limits(){return new Limits(1,64,600,32);}
        public boolean nativeUpkeep(){return true;}
        public Set<String> controls(){return Set.of("root");}
        public void validate(PowerCatalog.Step step){
            if(!MODES.contains(step.text("mode",""))||!Set.of("wall","crossfire","orbit","dome","rain").contains(step.text("formation","wall"))
                    ||step.integer("columns",8)<1||step.integer("columns",8)>8||step.number("spacing",1)<.5||step.number("spacing",1)>1.5
                    ||step.integer("charge_ticks",16)<8||step.integer("charge_ticks",16)>60||step.number("damage",0)<0||step.number("damage",0)>12
                    ||step.number("capacity",6)<1||step.number("capacity",6)>12||step.number("speed",1.2)<.3||step.number("speed",1.2)>1.5
                    ||step.integer("node_count",0)<1)throw new IllegalArgumentException("Unreviewed treasury mode or finite armament budget");
        }
        public boolean execute(FamilyExecution execution){
            if(execution.step().text("mode","").equals("catalogue")){
                boolean changed=false;
                for(var treasury:execution.level().getEntitiesOfClass(TreasuryController.class,execution.actor().getBoundingBox().inflate(32),c->c.ownedBy(execution.actor())&&c.leaseValid()))changed|=treasury.retask();
                if(changed)return true;
            }
            return execution.spawn(new TreasuryController(TREASURY.get(),execution.level()));
        }
        public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step){
            if(hunter==null||hunter.getTarget()==null||!hunter.getTarget().isAlive()
                    ||hunter.distanceToSqr(hunter.getTarget())>step.number("range",24)*step.number("range",24)
                    ||!PowerCombat.hasLoadedLineOfSight(hunter,hunter.getTarget()))return false;
            if(step.text("mode","").equals("cover"))return hunter.getHealth()<hunter.getMaxHealth()*.6||PowerTargets.allies(hunter,6).stream().anyMatch(a->a!=hunter&&a.getHealth()<a.getMaxHealth());
            if(Set.of("shutter","return","rampart").contains(step.text("mode","")))return hunter.distanceToSqr(hunter.getTarget())<=12*12;
            if(step.text("mode","").equals("procession"))return hunter.getTarget().getMaxHealth()>=80||PowerTargets.hostiles(hunter,24,3).size()>=3;
            return true;
        }
    }
}
