package com.huntersandgates.client.settings;

/** The native portrait and public metrics share a row above fully paged text. */
final class DossierLayout {
    static final int PORTRAIT_X=8,PORTRAIT_Y=36,PORTRAIT_HEIGHT=80,TEXT_TOP=118;
    final int portraitWidth,metricsX,metricsWidth;
    final boolean ready;
    DossierLayout(int width,int height,int pitch){
        portraitWidth=Math.max(0,Math.min(72,(width-24)/3));
        metricsX=PORTRAIT_X+portraitWidth+8;metricsWidth=width-metricsX-8;
        ready=width>=200&&ReadingLayout.canFit(height,TEXT_TOP,pitch);
    }
}
