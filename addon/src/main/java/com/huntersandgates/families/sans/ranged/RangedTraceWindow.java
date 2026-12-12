package com.huntersandgates.families.sans.ranged;

/** Lexicographic difference between two consecutive expanded DDA cells.
 * A step moves by one cell on each crossing axis, including simultaneous
 * crossings. The overlap has already been visited by this exact trace. */
final class RangedTraceWindow {
    private int margin,dx,dy,dz,x,y,z,lastZ;
    private boolean first;

    void start(int radius,int stepX,int stepY,int stepZ,boolean initial){
        if(radius<1||radius>3||stepX < -1||stepX>1||stepY < -1||stepY>1||stepZ < -1||stepZ>1)
            throw new IllegalArgumentException("Expected bounded native trace step");
        margin=radius;dx=stepX;dy=stepY;dz=stepZ;first=initial;
        x=-margin;y=-margin-1;z=lastZ=margin;
    }
    boolean next(){
        if(z<lastZ){z++;return true;}
        while(x<=margin){
            if(++y>margin){y=-margin;if(++x>margin)return false;}
            // Outside the previous X or Y span, the entire column is new.
            if(first||Math.abs(x+dx)>margin||Math.abs(y+dy)>margin){
                z=-margin;lastZ=margin;return true;
            }
            // Inside both spans, only the entering Z face can be new.
            if(dz!=0){z=lastZ=dz*margin;return true;}
        }
        return false;
    }
    int x(){return x;}
    int y(){return y;}
    int z(){return z;}
}
