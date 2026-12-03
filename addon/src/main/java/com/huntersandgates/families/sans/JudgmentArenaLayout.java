package com.huntersandgates.families.sans;

import java.util.List;

/** Original, bounded rooms in the dedicated Judgment dimension. No overworld coordinates. */
public final class JudgmentArenaLayout {
    public static final int FLOOR=79, FEET=80, ROOF=88, RADIUS=12, SPACING=40, ROOMS=13;
    public static final int ENDURANCE_TICKS=1800, HAZARD_WARNING=24;
    private JudgmentArenaLayout(){}
    public record Cell(int x,int y,int z){}
    public static int center(int room){
        if(room<0||room>=ROOMS)throw new IllegalArgumentException("Unknown Judgment chamber");
        return room*SPACING;
    }
    public static Cell entry(int room){return new Cell(center(room),FEET,-9);}
    public static List<Cell> guardians(int room){
        int x=center(room);return List.of(new Cell(x-7,FEET,-6),new Cell(x+7,FEET,-6),
                new Cell(x-3,FEET,-7),new Cell(x+3,FEET,-7),
                new Cell(x-7,FEET,6),new Cell(x+7,FEET,6),
                new Cell(x-3,FEET,7),new Cell(x+3,FEET,7));
    }
    public static List<Cell> seals(int room){
        int x=center(room);return List.of(new Cell(x-8,FLOOR,0),new Cell(x+8,FLOOR,0),
                new Cell(x,FLOOR,-7),new Cell(x,FLOOR,7));
    }
    public static boolean inside(int room,double x,double y,double z){
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
                &&Math.abs(x-(center(room)+.5))<RADIUS-.5&&Math.abs(z-.5)<RADIUS-.5
                &&y>=FEET-.1&&y<ROOF-1;
    }
    public static int waveStart(int wave){
        if(wave<1||wave>3)throw new IllegalArgumentException("Unknown endurance wave");
        return (wave-1)*600;
    }
    public static double bossFloor(int phase,boolean attacked,boolean addsClear,double maximum){
        if(phase<1||phase>3||!Double.isFinite(maximum)||maximum<=0)throw new IllegalArgumentException("Invalid boss state");
        // Each phase must execute its real attack before the next phase can open.
        // Phase two also requires its actual reinforcements to be defeated.
        if(phase==1)return maximum*.70;
        if(phase==2)return maximum*.35;
        return attacked&&addsClear?0:1;
    }
    public static boolean nextBossPhase(int phase,double health,double maximum,boolean attacked,boolean addsClear){
        if(!attacked||!addsClear||!Double.isFinite(health)||!Double.isFinite(maximum)||maximum<=0)return false;
        return phase==1&&health<=maximum*.70+.01||phase==2&&health<=maximum*.35+.01;
    }
}
