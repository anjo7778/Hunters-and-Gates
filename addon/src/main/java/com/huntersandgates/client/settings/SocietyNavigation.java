package com.huntersandgates.client.settings;

/** Desktop left rail; compact screens keep native hitboxes in a balanced tab grid. */
final class SocietyNavigation {
    final CivicLayout layout;
    final CivicTabs tabs;
    SocietyNavigation(CivicLayout layout,int count){
        this.layout=layout;
        int compactColumns=(layout.width+CivicTabs.GAP>=count*(72+CivicTabs.GAP))?count:(count+1)/2;
        int min=Math.max(32,(layout.width+CivicTabs.GAP)/compactColumns-CivicTabs.GAP);
        tabs=new CivicTabs(layout.left,layout.width,count,min);
    }
    int x(int i){return layout.wide?layout.left+4:tabs.x(i);}
    int y(int i){return layout.wide?44+i*CivicTabs.ROW_STEP:tabs.y(i);}
    int width(int i){return layout.wide?layout.railWidth-8:tabs.width(i);}
    int bodyTop(){return layout.wide?40:tabs.bodyTop();}
}
