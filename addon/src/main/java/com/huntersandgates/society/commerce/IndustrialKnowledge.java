package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.EquipmentPriceRules.Grade;

/** Pure industrial quotation policy. Historical context is not proof of a recipe or an item. */
public final class IndustrialKnowledge {
    public enum Era { UNKNOWN,FIRST_AWAKENING,DEVELOPING,ESTABLISHED,VETERAN }
    public enum Status { UNOBSERVED,HISTORICAL_CONTEXT,EXPERIMENTAL,MANUFACTURED,REPEATED }
    public record Key(long countrySeed,int country,String recipe,String item){
        public Key{
            if(country<0||country>=32||!identifier(recipe)||!identifier(item))
                throw new IllegalArgumentException("Invalid regional production identity");
        }
        private static boolean identifier(String id){
            return id!=null&&id.length()<=192&&id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
        }
    }
    public record Evidence(long completedOrders,long firstCycle,long lastCycle){
        public Evidence{
            if(completedOrders<1||firstCycle<0||lastCycle<firstCycle)
                throw new IllegalArgumentException("Invalid completed production evidence");
        }
        public Evidence observe(long cycle){
            if(cycle<lastCycle)throw new IllegalArgumentException("Production clock regressed");
            return new Evidence(completedOrders==Long.MAX_VALUE?completedOrders:completedOrders+1,firstCycle,cycle);
        }
    }
    public record Terms(Status status,int extraDays){}
    public static Terms terms(Era era,Grade grade,Evidence evidence){
        if(era==null||grade==null)throw new IllegalArgumentException("Unknown production context");
        if(evidence!=null)return new Terms(evidence.completedOrders()>=3?Status.REPEATED:Status.MANUFACTURED,0);
        if(era==Era.UNKNOWN)return new Terms(Status.UNOBSERVED,0);
        // Provisional regional context, never a universal recipe unlock or a
        // proof of pre-start production. Qualified real work remains possible.
        Grade familiar=switch(era){
            case FIRST_AWAKENING -> Grade.E;
            case DEVELOPING -> Grade.C;
            case ESTABLISHED -> Grade.A;
            case VETERAN -> Grade.S;
            case UNKNOWN -> throw new AssertionError();
        };
        return grade.ordinal()<=familiar.ordinal()?new Terms(Status.HISTORICAL_CONTEXT,0)
            :new Terms(Status.EXPERIMENTAL,grade.ordinal()>=Grade.SS.ordinal()?2:1);
    }
    private IndustrialKnowledge(){}
}
