package com.huntersandgates.client.settings;

/** Anchored modal layout in logical GUI coordinates. */
final class ChoiceLayout {
    final int x,y,width,height,rows,optionHeight,step,searchY,firstOptionY,footerY,pagerWidth,cancelWidth;
    ChoiceLayout(int screenW,int screenH,int anchorX,int anchorY,int anchorW,int anchorH,
                 int options,boolean searchable,boolean resized){
        width=Math.max(1,Math.min(screenW-16,Math.max(232,anchorW)));
        optionHeight=20;step=22;
        int reserved=searchable?83:59;
        rows=Math.max(1,Math.min(Math.min(12,options),(screenH-reserved-16)/step));
        height=reserved+rows*step;
        int below=anchorY+anchorH+3;
        x=resized?(screenW-width)/2:Math.max(8,Math.min(screenW-width-8,anchorX));
        int candidate=below+height<=screenH-8?below:anchorY-height-3;
        y=resized?Math.max(0,(screenH-height)/2):Math.max(8,Math.min(screenH-height-8,candidate));
        searchY=y+25;
        firstOptionY=y+(searchable?48:24);
        footerY=y+height-26;
        pagerWidth=width>=208?29:20;
        cancelWidth=width>=208?57:46;
    }
    int optionY(int slot){return firstOptionY+step*slot;}
}
