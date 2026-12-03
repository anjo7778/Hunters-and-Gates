package com.huntersandgates.client.settings;

/** Logical-pixel bracket slice. A paired slice never cuts a pair of feeder bouts. */
final class TournamentBracketLayout {
    static final int TOP=78, PITCH=54, CARD_HEIGHT=49;
    final boolean paired;
    final int slots,perPage,pages,page,first,end,leftX,rightX,cardWidth;
    TournamentBracketLayout(int width,int height,int slots,boolean hasNext,int requestedPage){
        if(width<120||height<160||slots<0||slots>32||hasNext&&(slots<2||slots%2!=0))throw new IllegalArgumentException("Invalid bracket geometry");
        this.slots=slots;
        int available=Math.max(1,height-TOP-32);
        paired=hasNext&&width>=420&&available>=2*PITCH;
        perPage=paired?Math.max(2,available/(2*PITCH)*2):Math.max(1,available/PITCH);
        pages=Math.max(1,(slots+perPage-1)/perPage);page=Math.clamp(requestedPage,0,pages-1);
        first=page*perPage;end=Math.min(slots,first+perPage);
        leftX=10;cardWidth=paired?(width-52)/2:width-20;rightX=width-cardWidth-10;
    }
    int leftY(int slot){return TOP+(slot-first)*PITCH;}
    int rightY(int feeder){return leftY(feeder)+PITCH/2;}
}
