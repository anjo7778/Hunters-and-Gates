package com.huntersandgates.client.settings;

/** Separate the fixed management controls from paged, authoritative record text. */
final class GuildPanelLayout {
    final boolean compact;
    final int overviewActionY,overviewTextY,memberPitch,officeActionY,officeTextY;
    GuildPanelLayout(int width){
        if(width<120)throw new IllegalArgumentException("Invalid guild width");
        compact=width<290;
        overviewActionY=compact?58:96;overviewTextY=overviewActionY+20;
        memberPitch=compact?36:25;
        officeActionY=80;officeTextY=102;
    }
}
