package com.huntersandgates.client.settings;

/** Bounded logical-pixel roster pages, separate from the selected Hunter identity. */
final class IncidentPickerLayout {
    static final int MAX_CANDIDATES=12, TOP=84, ROW_HEIGHT=18, PITCH=22, FOOTER_RESERVE=52, MAX_ROWS=8;
    final int count,rowsPerPage,pages,page,first,end;
    IncidentPickerLayout(int height,int count,int requestedPage){
        if(height<190||count<0||count>MAX_CANDIDATES)throw new IllegalArgumentException("Invalid picker geometry");
        this.count=count;
        rowsPerPage=Math.max(1,Math.min(MAX_ROWS,(height-FOOTER_RESERVE-TOP+PITCH-ROW_HEIGHT)/PITCH));
        pages=Math.max(1,(count+rowsPerPage-1)/rowsPerPage);
        page=Math.clamp(requestedPage,0,pages-1);
        first=page*rowsPerPage;end=Math.min(count,first+rowsPerPage);
    }
    int y(int index){
        if(index<first||index>=end)throw new IllegalArgumentException("Hunter outside visible roster page");
        return TOP+(index-first)*PITCH;
    }
    int pageFor(int index){
        if(index<0||index>=count)throw new IllegalArgumentException("Unknown Hunter row");
        return index/rowsPerPage;
    }
}
