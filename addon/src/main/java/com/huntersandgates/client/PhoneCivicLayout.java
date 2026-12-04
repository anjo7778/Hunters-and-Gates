package com.huntersandgates.client;

/** Pure logical-pixel geometry for the original eight and combined twelve phone applications. */
final class PhoneCivicLayout {
    static final int TABS=12, COLUMNS=6, BUTTON_HEIGHT=18, NAV_GAP=3;
    final int width,height,left,top,bodyX,bodyWidth,bodyTop,bodyBottom,textX,textWidth,scrollX,pitch,capacity;
    final boolean wide,ready;
    private final int tabs,columns;
    PhoneCivicLayout(int viewportWidth,int viewportHeight,int lineHeight){
        this(viewportWidth,viewportHeight,lineHeight,TABS);
    }
    PhoneCivicLayout(int viewportWidth,int viewportHeight,int lineHeight,int tabs){
        if(viewportWidth<0||viewportHeight<0||lineHeight<1||lineHeight>32||tabs<1||tabs>TABS)throw new IllegalArgumentException("Invalid phone viewport");
        this.tabs=tabs;
        wide=viewportWidth>=640&&viewportHeight>=340;
        width=Math.max(0,Math.min(wide?520:336,viewportWidth-12));
        height=Math.max(0,Math.min(wide?360:320,viewportHeight-12));
        left=(viewportWidth-width)/2;top=(viewportHeight-height)/2;
        bodyX=wide?126:8;bodyWidth=width-bodyX-8;
        // The twelve apps retain two compact rows at native auto scale.
        // Narrower windows use four columns and must still fit the reading area.
        columns=tabs>8&&width>=288?COLUMNS:4;
        bodyTop=wide?26:25+((tabs+columns-1)/columns)*(BUTTON_HEIGHT+NAV_GAP);bodyBottom=height-53;
        textX=bodyX+6;textWidth=bodyWidth-30;scrollX=width-27;
        pitch=Math.max(11,lineHeight+2);
        ready=width>=180&&height>=158&&bodyBottom-bodyTop>=Math.max(37,pitch+8)&&textWidth>=48
                &&(!wide||24+(tabs-1)*(BUTTON_HEIGHT+NAV_GAP)+BUTTON_HEIGHT<=bodyBottom);
        capacity=ready?(bodyBottom-bodyTop-8)/pitch:0;
    }
    int navWidth(){return wide?110:(width-16-(columns-1)*NAV_GAP)/columns;}
    int navX(int index){check(index);return wide?8:8+(index%columns)*(navWidth()+NAV_GAP);}
    int navY(int index){check(index);return 24+(wide?index:index/columns)*(BUTTON_HEIGHT+NAV_GAP);}
    int footerWidth(){return (width-24)/3;}
    int footerX(int index){if(index<0||index>2)throw new IllegalArgumentException("Unknown footer control");return 8+index*(footerWidth()+4);}
    int footerY(){return height-25;}
    int actionY(){return height-48;}
    int actionWidth(){return Math.min(128,bodyWidth-44);}
    int actionX(){return width-8-actionWidth();}
    int pairedActionWidth(){return (bodyWidth-4)/2;}
    int pairedActionX(int index){
        if(index<0||index>1)throw new IllegalArgumentException("Unknown paired action");
        return bodyX+index*(pairedActionWidth()+4);
    }
    private void check(int index){if(index<0||index>=tabs)throw new IllegalArgumentException("Unknown phone app");}
}
