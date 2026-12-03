package com.huntersandgates.client.settings;

/** Logical-pixel pages with a reserved native control footer. */
final class ReadingLayout {
    final int top,footer,pitch,count,perPage,pages,page,first,end;
    static boolean canFit(int height,int top,int pitch){return top>=0&&pitch>=1&&height-top-32>=pitch;}
    ReadingLayout(int height,int top,int pitch,int count,int requestedPage){
        if(count<0||!canFit(height,top,pitch))throw new IllegalArgumentException("Invalid reading geometry");
        this.top=top;this.pitch=pitch;this.count=count;footer=height-32;
        perPage=(footer-top)/pitch;pages=Math.max(1,(int)((count+(long)perPage-1)/perPage));
        page=Math.clamp(requestedPage,0,pages-1);first=page*perPage;end=Math.min(count,first+perPage);
    }
    int y(int index){if(index<first||index>=end)throw new IllegalArgumentException("Index outside current page");return top+(index-first)*pitch;}
}
