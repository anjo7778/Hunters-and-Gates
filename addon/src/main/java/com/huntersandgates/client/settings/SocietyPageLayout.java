package com.huntersandgates.client.settings;

/** Logical-pixel geometry for a record directory; no widget or network dependencies. */
final class SocietyPageLayout {
    final boolean showHeading,searchInBody,sectionsInBody;
    final int filterY,metricsY,listTop,listHeight,sectionY;

    SocietyPageLayout(int top,int bottom,int screenHeight,boolean overviewMetrics){
        this(top,bottom,screenHeight,overviewMetrics,false);
    }
    SocietyPageLayout(int top,int bottom,int screenHeight,boolean overviewMetrics,boolean allowSections){
        int available=bottom-top;
        // Reserve enough space for the record header and its action controls.
        // On compact GUI scales the footer already offers search; avoid
        // spending scarce list height on duplicate chrome.
        int metricSpace=overviewMetrics?47:0;
        sectionsInBody=allowSections&&available>=174+metricSpace;
        int sectionSpace=sectionsInBody?22:0;
        showHeading=available>=112+metricSpace+sectionSpace;
        searchInBody=available>=140+metricSpace+sectionSpace;
        int cursor=top+(showHeading?22:4);
        sectionY=sectionsInBody?cursor:screenHeight-72;
        cursor+=sectionSpace;
        filterY=searchInBody?cursor:screenHeight-72;
        if(searchInBody)cursor+=23;
        metricsY=cursor;
        cursor+=metricSpace;
        listTop=cursor;
        listHeight=Math.max(1,bottom-listTop);
    }
}
