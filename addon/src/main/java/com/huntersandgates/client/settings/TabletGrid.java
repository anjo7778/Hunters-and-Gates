package com.huntersandgates.client.settings;

/** Twelve native app tiles, reflowed for short, wide GUI viewports. */
final class TabletGrid {
    private static final int COUNT=12;
    final int left,top,width,height,tileWidth,tileHeight,gapX,gapY,originX,originY,columns,rows;
    TabletGrid(int left,int top,int width,int height,boolean desktop){
        this.left=left;this.top=top;this.width=width;this.height=height;
        gapX=desktop?10:5;gapY=desktop?9:5;
        int reserve=6;
        // Prefer readable four-column tiles; switch to two rows only when
        // the available width can still support labels and the height is tight.
        columns=!desktop&&height<100&&width>=6*55+5*gapX?6:4;
        rows=(COUNT+columns-1)/columns;
        tileWidth=Math.max(1,Math.min(desktop?116:110,(width-gapX*(columns-1))/columns));
        tileHeight=Math.max(1,Math.min(desktop?96:72,(height-gapY*(rows-1)-reserve)/rows));
        originX=left+(width-(tileWidth*columns+gapX*(columns-1)))/2;
        originY=top+reserve+(height-reserve-(tileHeight*rows+gapY*(rows-1)))/2;
    }
    static int identityHeight(boolean desktop,int screenHeight){return !desktop&&screenHeight>=260?26:0;}
    int x(int i){return originX+(i%columns)*(tileWidth+gapX);}
    int y(int i){return originY+(i/columns)*(tileHeight+gapY);}
    boolean fits(){return tileWidth>=18&&tileHeight>=18&&x(0)>=left&&y(0)>=top
            &&x(COUNT-1)+tileWidth<=left+width&&y(COUNT-1)+tileHeight<=top+height;}
}
