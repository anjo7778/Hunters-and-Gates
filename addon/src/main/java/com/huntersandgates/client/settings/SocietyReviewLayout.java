package com.huntersandgates.client.settings;

/** Review controls must not overlap the exact terms. A tiny viewport is cancel-only. */
final class SocietyReviewLayout {
    static final int BODY_TOP=57, LINE_PITCH=11;
    final int x,y,w,h,footer,pagerY,inputY,promptY,visibleLines,cancelX,cancelY,cancelWidth;
    final boolean ready;
    SocietyReviewLayout(int width,int height,boolean input){
        w=Math.min(430,Math.max(0,width-24));h=Math.min(232,Math.max(0,height-18));
        x=(width-w)/2;y=(height-h)/2;
        footer=h-29;inputY=footer-28;promptY=h-69;pagerY=input?inputY-35:footer-23;
        ready=w>=176&&pagerY-BODY_TOP>=LINE_PITCH;
        visibleLines=ready?(pagerY-BODY_TOP)/LINE_PITCH:0;
        cancelWidth=h>=28&&w>=32?Math.min(124,w-16):0;
        cancelX=(w-cancelWidth)/2;cancelY=h-24;
    }
}
