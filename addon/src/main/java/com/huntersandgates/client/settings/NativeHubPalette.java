package com.huntersandgates.client.settings;

/**
 * Presentation-only mapping of the pinned native Hub's dark neutral-blue
 * surfaces and muted text. Retains original alpha and semantic colors.
 * Values outside these narrow ranges (health, rank, price, warning and
 * other bright status accents) are deliberately passed through.
 */
final class NativeHubPalette {
    private NativeHubPalette(){}

    /**
     * Client-render-owned scope. Pure Java so isolation, counters and exception
     * cleanup can be tested without loading Minecraft client classes.
     */
    static final class Scope {
        private boolean active;
        private int surfaces,labels;
        void begin(){
            if(active)throw new IllegalStateException("Native palette scope is already active");
            surfaces=labels=0;active=true;
        }
        void end(){active=false;}
        void reset(){active=false;surfaces=labels=0;}
        boolean active(){return active;}
        int surfaces(){return surfaces;}
        int labels(){return labels;}
        int surface(int color){
            if(!active)return color;
            int result=NativeHubPalette.surface(color);
            if(result!=color)surfaces++;
            return result;
        }
        int label(int color){
            if(!active)return color;
            int result=NativeHubPalette.label(color);
            if(result!=color)labels++;
            return result;
        }
    }
    private static int r(int c){return (c>>>16)&255;}
    private static int g(int c){return (c>>>8)&255;}
    private static int b(int c){return c&255;}
    private static int rgb(int c,int r,int g,int b){
        return (c&0xff000000)|(r<<16)|(g<<8)|b;
    }
    static int surface(int color){
        int r=r(color),g=g(color),b=b(color);
        // Leave fully transparent or low-opacity overlays, near-black
        // shadows, status fills and non-blue backgrounds alone.
        if((color>>>24)<0xb0||r<6||r>56||g<r||g>88||b<g+4||b>112||b-r>60)return color;
        int nr=Math.min(76,r+5);
        int ng=Math.min(130,g+12+(g-r)/3);
        int nb=Math.min(166,b+19+(b-g)/4);
        return rgb(color,nr,ng,nb);
    }
    static int label(int color){
        int r=r(color),g=g(color),b=b(color);
        // Only desaturated slate-blue labels; preserve white, cyan, green,
        // red, gold, purple, and the color of disabled dark controls.
        if(r<112||r>186||g<r||b<g||b>219||b-r<6||b-r>52||g-r>38||b-g>32)return color;
        return rgb(color,Math.min(220,r+22),Math.min(238,g+24),Math.min(248,b+20));
    }
}
