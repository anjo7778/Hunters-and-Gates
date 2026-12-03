package com.huntersandgates.families.sans;

/** Fixed three-wave eruption schedule; cells are telegraphed before activation. */
public final class SkeletalCataclysmRules {
    public static final String ID="sans_skeletal_cataclysm";
    public static final int LEVEL=87, WAVES=3, CELLS_PER_WAVE=8, NODES=WAVES*CELLS_PER_WAVE;
    public static final int CHARGE=20, GAP=16, WINDOW=8, DURATION=(WAVES-1)*GAP+WINDOW;
    private SkeletalCataclysmRules(){}
    public static int wave(int index){
        if(index<0||index>=NODES)throw new IllegalArgumentException("Invalid Cataclysm cell");
        return index/CELLS_PER_WAVE;
    }
    public static int start(int index){return CHARGE+wave(index)*GAP;}
    public static int end(int index){return start(index)+WINDOW;}
    public static boolean active(int index,int age){return age>=start(index)&&age<end(index);}
    public static boolean marker(int index,int age){return age>=0&&age<start(index);}
    public static int localAge(int index,int age){return Math.max(0,age-wave(index)*GAP);}
    public static double radius(int index){return 1.4+wave(index)*1.8;}
    public static double angle(int index){return ((index%CELLS_PER_WAVE)+wave(index)*.5)*2*Math.PI/CELLS_PER_WAVE;}
    public static boolean valid(int nodes,int charge,int duration){return nodes==NODES&&charge==CHARGE&&duration==DURATION;}
}
