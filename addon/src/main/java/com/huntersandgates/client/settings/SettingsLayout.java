package com.huntersandgates.client.settings;

/** Responsive GUI-scaled coordinates; independent of Minecraft and server policy. */
final class SettingsLayout {
    final int left, width, bottom, bodyTop, navWidth, bodyX, bodyWidth, detailX, detailWidth;
    final int navRows, navColumns, filterY, bannerY, summaryY, listTop, listBottom;
    final int footerY;
    final boolean wide, dense, description, banner, summary;

    SettingsLayout(int screenWidth, int screenHeight, boolean creation, boolean warning) {
        width = Math.max(1, Math.min(screenWidth - 16, 1100));
        left = (screenWidth - width) / 2;
        footerY = screenHeight - 25;
        bottom = screenHeight - 47;
        wide = width >= 584 && screenHeight >= 274;
        int tabs = creation ? 4 : 5;
        navColumns = wide ? 1 : width >= 480 ? tabs : 3;
        navRows = (tabs + navColumns - 1) / navColumns;
        navWidth = wide ? Math.max(100, Math.min(140, width / 6)) : width;
        detailWidth = wide ? Math.max(148, Math.min(228, width / 4)) : 0;
        bodyX = wide ? left + navWidth + 6 : left;
        bodyWidth = wide ? width - navWidth - detailWidth - 12 : width;
        detailX = bodyX + bodyWidth + 6;
        dense = wide && bodyWidth >= 390;
        bodyTop = wide ? 38 : 38 + navRows * 24 + 3;
        description = screenHeight >= 290;
        filterY = bodyTop + (description ? 29 : 16);
        banner = warning && screenHeight >= 300;
        bannerY = filterY + 23;
        summary = screenHeight >= 300;
        summaryY = bannerY + (banner ? 30 : 0);
        listTop = summaryY + (summary ? 15 : 0);
        listBottom = Math.max(listTop + 25, bottom - 4);
    }

    int navX(int i) {
        if (wide) return left + 5;
        int column = i % navColumns;
        return left + column * (width + 4) / navColumns;
    }

    int navY(int i) { return wide ? bodyTop + 27 + i * 33 : 38 + (i / navColumns) * 24; }
    int navButtonWidth(int i) {
        if (wide) return navWidth - 10;
        int column = i % navColumns;
        return left + (column + 1) * (width + 4) / navColumns - 4 - navX(i);
    }
    int navButtonHeight() { return wide ? 29 : 22; }
}
