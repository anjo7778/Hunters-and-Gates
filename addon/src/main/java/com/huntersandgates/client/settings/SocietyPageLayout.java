package com.huntersandgates.client.settings;

/** Logical-pixel geometry for a record directory; no widget or network dependencies. */
final class SocietyPageLayout {
    final boolean showHeading,searchInBody;
    final int filterY,metricsY,listTop,listHeight;

    SocietyPageLayout(int top,int bottom,int screenHeight,boolean overviewMetrics){
        int available=bottom-top;
        // Keep a minimum 48px record viewport before adding optional chrome.
        int metricSpace=overviewMetrics?47:0;
        showHeading=available>=72+metricSpace;
        searchInBody=available>=98+metricSpace;
        int cursor=top+(showHeading?22:4);
        filterY=searchInBody?cursor:screenHeight-72;
        if(searchInBody)cursor+=23;
        metricsY=cursor;
        cursor+=metricSpace;
        listTop=cursor;
        listHeight=Math.max(1,bottom-listTop);
    }
}
