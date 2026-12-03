package com.huntersandgates.equipment;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Bounded provenance on an existing paid commission, never another item or work owner. */
public record MaterialAssay(GateDepositPlan.Metal metal,long startedCycle) {
    public static final int MAX_RECIPES=GateDepositPlan.Metal.values().length;
    public MaterialAssay {
        Objects.requireNonNull(metal);
        if(startedCycle<0)throw new IllegalArgumentException("Invalid assay start cycle");
    }
    public String recipe(){return "huntersgates:"+metal.name().toLowerCase(Locale.ROOT)+"_ingot";}
    public String input(){return metal.rawId();}
    public String output(){return recipe();}
    public String fuel(){return "minecraft:coal";}
    public static Optional<MaterialAssay> forRecipe(String recipe,long cycle){
        if(recipe==null||cycle<0)return Optional.empty();
        for(var metal:GateDepositPlan.Metal.values()){
            var assay=new MaterialAssay(metal,cycle);
            if(assay.recipe().equals(recipe))return Optional.of(assay);
        }
        return Optional.empty();
    }
    /** Actual escrow shapes and completed work are required; a later clock alone is insufficient. */
    public boolean validEscrow(String status,int completed,int required,long lastWork,int inputs,int outputs){
        if(status==null||required<1||required>30||completed<0||completed>required
                ||lastWork<startedCycle||lastWork-startedCycle<completed)return false;
        return switch(status){
            case "WORKING" -> completed<required&&inputs==2&&outputs==1;
            case "CANCELLED" -> completed<required&&inputs==2&&outputs==0;
            case "READY" -> completed==required&&inputs==0&&outputs==1;
            case "CLAIMED" -> inputs==0&&outputs==0;
            default -> false;
        };
    }
    /** An immutable observation retained by the existing player's private archive. */
    public record Discovery(UUID order,UUID specialist,MaterialAssay assay,long fee,int completedWork,
                            long completedCycle,long observedAt){
        public Discovery {
            Objects.requireNonNull(order);Objects.requireNonNull(specialist);Objects.requireNonNull(assay);
            if(fee<1||fee>1_000_000_000_000L||completedWork<1||completedWork>30
                    ||completedCycle<assay.startedCycle()||completedCycle-assay.startedCycle()<completedWork
                    ||observedAt<0)throw new IllegalArgumentException("Invalid paid material discovery");
        }
        /** A retry observes the same original paid order, regardless of collection time. */
        public boolean sameWork(Discovery other){
            return other!=null&&order.equals(other.order)&&specialist.equals(other.specialist)
                &&assay.equals(other.assay)&&fee==other.fee&&completedWork==other.completedWork
                &&completedCycle==other.completedCycle;
        }
    }
}
