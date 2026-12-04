package com.huntersandgates.client;

/** Pure logical-pixel geometry for the twelve existing phone applications. */
final class PhoneCivicLayout {
    static final int TABS=12, COLUMNS=6, BUTTON_HEIGHT=18, NAV_GAP=3;
    final int width,height,left,top,bodyX,bodyWidth,bodyTop,bodyBottom,textX,textWidth,scrollX,pitch,capacity;
    final boolean wide,ready;
    PhoneCivicLayout(int viewportWidth,int viewportHeight,int lineHeight){
        if(viewportWidth<0||viewportHeight<0||lineHeight<1||lineHeight>32)throw new IllegalArgumentException("Invalid phone viewport");
        wide=viewportWidth>=640&&viewportHeight>=340;
        width=Math.max(0,Math.min(wide?520:336,viewportWidth-12));
        height=Math.max(0,Math.min(wide?360:320,viewportHeight-12));
        left=(viewportWidth-width)/2;top=(viewportHeight-height)/2;
        bodyX=wide?126:8;bodyWidth=width-bodyX-8;
        bodyTop=wide?26:67;bodyBottom=height-53;
        textX=bodyX+6;textWidth=bodyWidth-30;scrollX=width-27;
        pitch=Math.max(11,lineHeight+2);
        ready=width>=180&&height>=158&&bodyBottom-bodyTop>=Math.max(37,pitch+8)&&textWidth>=48;
        capacity=ready?(bodyBottom-bodyTop-8)/pitch:0;
    }
    int navWidth(){return wide?110:(width-16-(COLUMNS-1)*NAV_GAP)/COLUMNS;}
    int navX(int index){check(index);return wide?8:8+(index%COLUMNS)*(navWidth()+NAV_GAP);}
    int navY(int index){check(index);return 24+(wide?index:index/COLUMNS)*(BUTTON_HEIGHT+NAV_GAP);}
    int footerWidth(){return (width-24)/3;}
    int footerX(int index){if(index<0||index>2)throw new IllegalArgumentException("Unknown footer control");return 8+index*(footerWidth()+4);}
    int footerY(){return height-25;}
    int actionY(){return height-48;}
    int actionWidth(){return Math.min(128,bodyWidth-44);}
    int actionX(){return width-8-actionWidth();}
    int pairedActionWidth(){return (bodyWidth-4)/2;}
    int pairedActionX(int index){
        if(index<0||index>1)throw new IllegalArgumentException("Unknown paired phone action");
        return bodyX+index*(pairedActionWidth()+4);
    }
    private static void check(int index){if(index<0||index>=TABS)throw new IllegalArgumentException("Unknown phone app");}
}
