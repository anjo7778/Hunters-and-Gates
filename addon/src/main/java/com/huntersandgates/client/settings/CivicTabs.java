package com.huntersandgates.client.settings;

/** Shared top navigation geometry in native GUI coordinates; no transform of input. */
final class CivicTabs {
    static final int TOP=40, HEIGHT=20, GAP=4, ROW_STEP=23;
    final int left,width,count,columns,rows;
    CivicTabs(int left,int width,int count,int minWidth){
        this.left=left;this.width=width;this.count=count;
        if(width<32||count<1||minWidth<1)throw new IllegalArgumentException("Invalid tab layout");
        columns=Math.max(1,Math.min(count,(width+GAP)/(minWidth+GAP)));
        rows=(count+columns-1)/columns;
    }
    int x(int index){return left+(index%columns)*(width+GAP)/columns;}
    int y(int index){return TOP+(index/columns)*ROW_STEP;}
    int width(int index){return left+(index%columns+1)*(width+GAP)/columns-GAP-x(index);}
    int bottom(){return TOP+(rows-1)*ROW_STEP+HEIGHT;}
    int bodyTop(){return bottom()+5;}
}
