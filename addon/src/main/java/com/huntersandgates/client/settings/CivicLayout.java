package com.huntersandgates.client.settings;

/** Logical GUI coordinates. Wide layouts keep directory, records and inspector distinct. */
final class CivicLayout {
    final int left,width,bottom,bodyX,bodyWidth,railWidth,detailX,detailWidth;
    final boolean wide;
    CivicLayout(int screenWidth,int screenHeight,boolean allowWide,int footerReserve){
        this(screenWidth,screenHeight,allowWide,footerReserve,16);
    }
    CivicLayout(int screenWidth,int screenHeight,boolean allowWide,int footerReserve,int horizontalReserve){
        this(screenWidth,screenHeight,allowWide,footerReserve,horizontalReserve,true);
    }
    CivicLayout(int screenWidth,int screenHeight,boolean allowWide,int footerReserve,int horizontalReserve,boolean leftRail){
        width=Math.max(1,Math.min(1100,screenWidth-horizontalReserve));left=(screenWidth-width)/2;
        bottom=screenHeight-footerReserve;wide=allowWide&&width>=624&&screenHeight>=340;
        railWidth=wide&&leftRail?Math.min(148,Math.max(118,width/6)):0;
        detailWidth=wide?Math.min(204,Math.max(155,width/4)):0;
        bodyX=wide&&leftRail?left+railWidth+6:left;
        bodyWidth=wide?width-(leftRail?railWidth+6:0)-detailWidth-6:width;
        detailX=bodyX+bodyWidth+6;
    }
}
