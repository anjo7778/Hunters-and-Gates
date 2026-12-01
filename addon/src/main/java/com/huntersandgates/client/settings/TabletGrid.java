package com.huntersandgates.client.settings;

/** Twelve native app tiles, centered with an illustrated header on larger screens. */
final class TabletGrid {
    final int left,top,width,height,tileWidth,tileHeight,gapX,gapY,originX,originY;
    TabletGrid(int left,int top,int width,int height,boolean desktop){
        this.left=left;this.top=top;this.width=width;this.height=height;
        gapX=desktop?10:5;gapY=desktop?9:5;
        tileWidth=Math.min(desktop?116:110,(width-gapX*3)/4);
        int reserve=6;
        tileHeight=Math.min(desktop?96:72,(height-gapY*2-reserve)/3);
        originX=left+(width-(tileWidth*4+gapX*3))/2;
        originY=top+reserve+(height-reserve-(tileHeight*3+gapY*2))/2;
    }
    static int identityHeight(boolean desktop,int screenHeight){return !desktop&&screenHeight>=260?26:0;}
    int x(int i){return originX+(i%4)*(tileWidth+gapX);}
    int y(int i){return originY+(i/4)*(tileHeight+gapY);}
    boolean fits(){return tileWidth>=18&&tileHeight>=18&&x(0)>=left&&y(0)>=top
            &&x(11)+tileWidth<=left+width&&y(11)+tileHeight<=top+height;}
}
