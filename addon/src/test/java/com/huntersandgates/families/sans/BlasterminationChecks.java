package com.huntersandgates.families.sans;

public final class BlasterminationChecks {
    private static int checks;
    private static void require(boolean value){if(!value)throw new AssertionError("Check "+checks);checks++;}
    public static void main(String[] args){
        require(BlasterminationRules.validTiming(12,36,56,2));
        require(!BlasterminationRules.validTiming(12,36,26,2));
        require(!BlasterminationRules.validTiming(17,36,120,2));
        require(!BlasterminationRules.validTiming(12,23,56,2));
        require(!BlasterminationRules.validTiming(12,36,56,0));
        for(int n=-1;n<=18;n++)for(int gap=-1;gap<=9;gap++)for(int duration=0;duration<=130;duration++){
            boolean expected=n>=2&&n<=16&&gap>=1&&gap<=8&&duration>(n-1)*gap+4;
            require(BlasterminationRules.validTiming(n,36,duration,gap)==expected);
        }
        for(int i=0;i<64;i++){
            require(BlasterminationRules.angle(i,0)==0);
            require(BlasterminationRules.angle(i,-1)==0);
            for(int age=0;age<1200;age++){
                double angle=BlasterminationRules.angle(i,age);
                require(Double.isFinite(angle)&&Math.abs(angle)<=.42);
                require(Math.abs(BlasterminationRules.angle(i,age+1)-angle)<=.02731);
                require(Math.abs(angle+BlasterminationRules.angle(i^1,age))<1e-12);
            }
        }
        for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY}){
            try{BlasterminationRules.angle(0,bad);throw new AssertionError("Accepted nonfinite time");}catch(IllegalArgumentException good){require(true);}
        }
        int first=36,last=36+22;
        for(int tick=0;tick<first;tick++)require(firing(tick)==0);
        require(firing(first)==1);require(firing(first+2)==2);
        for(int tick=last;tick<first+56;tick++)require(firing(tick)==12);
        require(firing(first+56)==11);require(firing(last+56)==0);
        System.out.println("Blastermination rule checks passed: "+checks);
    }
    private static int firing(int tick){int active=0;for(int i=0;i<12;i++){int local=tick-i*2;if(local>=36&&local<36+56)active++;}return active;}
}
