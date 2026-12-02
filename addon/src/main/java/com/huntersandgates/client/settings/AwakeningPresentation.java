package com.huntersandgates.client.settings;

/** Display geometry and absolute probability bars; no changes to the draw policy. */
final class AwakeningPresentation {
    private AwakeningPresentation(){}
    static int itemHeight(boolean dense){return dense?62:80;}
    static int weightLabelY(boolean dense){return dense?26:44;}
    static int oddsY(boolean dense){return dense?39:57;}
    static int barPixels(int width,double fraction){
        if(width<=0||!Double.isFinite(fraction)||fraction<=0)return 0;
        return (int)Math.round(width*Math.min(1.0,fraction));
    }
}
