package com.huntersandgates.client.settings;

/** Independent, opaque dashboard palette. One source of truth for civic screens. */
final class CivicStyle {
    static final int BACKGROUND=0xff101e2e;
    static final int PANEL=0xff142638;
    static final int HEADER=0xff192d40;
    static final int BUTTON=0xff1a4054;
    static final int HOVER=0xff225269;
    static final int SELECTED=0xff20495e;
    static final int DISABLED=0xff182838;
    static final int EDGE=0xff304b60;
    static final int TEXT=0xffe7f1fa, MUTED=0xffb0c0d0, ACCENT=0xff55cfff;
    static final int GOOD=0xff83d9ad, WARNING=0xffffca75, DANGER=0xffff8694;

    record Paint(int surface,int edge,int indicator,int text){}
    private CivicStyle(){}
    static Paint action(boolean active,boolean selected,boolean hovered,boolean tab){
        int fill=selected?SELECTED:!active?DISABLED:hovered?HOVER:tab?HEADER:BUTTON;
        int edge=selected||active&&hovered?ACCENT:EDGE;
        return new Paint(fill,edge,selected?ACCENT:0,active||selected?TEXT:MUTED);
    }
    static int inputEdge(boolean active,boolean focused,boolean hovered){
        if(!active)return EDGE;
        if(focused)return ACCENT;
        return hovered?0xff557b91:EDGE;
    }
    static int inputText(boolean active){return active?TEXT:MUTED;}
    /** Native bitmap glyphs remain on integer logical-pixel boundaries. */
    static int fontScale(float requested){return requested>=2f?2:1;}
}
