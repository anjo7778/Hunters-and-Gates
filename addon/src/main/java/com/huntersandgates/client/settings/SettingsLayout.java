package com.huntersandgates.client.settings;

/** Responsive GUI-scaled coordinates; independent of Minecraft and server policy. */
final class SettingsLayout {
    final int left, width, bottom, bodyTop, navWidth, bodyX, bodyWidth, detailX, detailWidth;
    final int navRows, navColumns, filterY, bannerY, summaryY, listTop, listBottom;
    final int footerY;
    final boolean wide, dense, description, banner, summary;
    final CivicTabs tabs;

    SettingsLayout(int screenWidth, int screenHeight, boolean creation, boolean warning) {
        width = Math.max(1, Math.min(screenWidth - 16, 1100));
        left = (screenWidth - width) / 2;
        footerY = screenHeight - 25;
        bottom = screenHeight - 47;
        tabs=new CivicTabs(left,width,creation?5:7,96);
        navColumns=tabs.columns;
        navRows=tabs.rows;
        navWidth=width;
        bodyTop=tabs.bodyTop();
        wide=width>=584&&bottom-bodyTop>=184;
        detailWidth=wide?Math.max(148,Math.min(228,width/4)):0;
        bodyX=left;
        bodyWidth=wide?width-detailWidth-6:width;
        detailX=bodyX+bodyWidth+6;
        dense=wide&&bodyWidth>=390;
        description = screenHeight >= 290;
        filterY = bodyTop + (description ? 29 : 16);
        banner = warning && screenHeight >= 300;
        bannerY = filterY + 23;
        summary = screenHeight >= 300;
        summaryY = bannerY + (banner ? 30 : 0);
        listTop = summaryY + (summary ? 15 : 0);
        listBottom = Math.max(listTop + 25, bottom - 4);
    }

    int navX(int i){return tabs.x(i);}
    int navY(int i){return tabs.y(i);}
    int navButtonWidth(int i){return tabs.width(i);}
    int navButtonHeight(){return CivicTabs.HEIGHT;}
}
