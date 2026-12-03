package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Native public event snapshot; navigation never seeds, resolves or awards a bout. */
public final class TournamentBracketScreen extends Screen {
    private final SocietyScreen parent;private final Row row;private final Bracket bracket;
    private boolean showBracket;private int round,page,x,y,w,h;
    private TournamentBracketLayout layout;
    public TournamentBracketScreen(SocietyScreen parent,Row row,Bracket bracket){
        super(Component.literal("Tournament bracket"));this.parent=parent;this.row=row;this.bracket=bracket;showBracket=bracket.rounds()>0;
    }
    public boolean displays(String id){return row.id().equals(id);}
    public boolean showingBracket(){return showBracket;}
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(920,width-16);h=height-16;x=(width-w)/2;y=8;layout=null;
        if(w<120||h<160){
            addRenderableWidget(CivicTheme.button(Component.literal("Back to directory"),b->onClose()).bounds(x+5,y+h-26,w-10,20).build());
            return;
        }
        int half=(w-24)/2;
        button("Entrants",x+8,y+36,half,()->{showBracket=false;page=0;rebuildWidgets();},showBracket);
        button("Bracket",x+16+half,y+36,half,()->{showBracket=true;page=0;rebuildWidgets();},!showBracket&&bracket.rounds()>0);
        round=Math.clamp(round,0,Math.max(0,bracket.rounds()-1));
        layout=new TournamentBracketLayout(w,h,showBracket?bracket.slots(round):bracket.entrants().size(),
                showBracket&&round+1<bracket.rounds(),page);page=layout.page;
        int step=Math.min(94,(w-24)/3);
        if(showBracket){
            button("Previous round",x+8,y+56,step,()->{round--;page=0;rebuildWidgets();},round>0);
            button("Next round",x+w-step-8,y+56,step,()->{round++;page=0;rebuildWidgets();},round+1<bracket.rounds());
        }
        int third=(w-24)/3;
        button("Previous page",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0);
        button("Next page",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<layout.pages);
        button("Back to directory",x+w-third-8,y+h-26,third,this::onClose,true);
    }
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean enabled){
        var b=addRenderableWidget(CivicTheme.button(Component.literal(label),ignored->run.run()).bounds(xx,yy,ww,18).build());b.active=enabled;return b;
    }
    private static String human(Enum<?> e){return e.name().toLowerCase(Locale.ROOT).replace('_',' ');}
    private String roundName(int r){
        return r+1==bracket.rounds()?"Final":r+2==bracket.rounds()?"Semifinals":"Round "+(r+1);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,"TOURNAMENTS / EVENT BRACKET",x,y,w);
        CivicTheme.heading(g,font,row.title()+" · "+human(bracket.status())+" · cap "+bracket.cap(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(layout==null){CivicTheme.line(g,font,"Increase the window size to view this event.",x+8,y+47,w-16,CivicTheme.MUTED);return;}
        if(!showBracket){
            CivicTheme.line(g,font,bracket.entrants().size()+"/"+bracket.capacity()+" entered · "+(bracket.rounds()==0?"No bracket drawn":"Recorded entrant list"),
                    x+10,y+61,w-20,CivicTheme.BLUE);
            if(layout.slots==0)CivicTheme.line(g,font,"No entrants yet.",x+10,y+85,w-20,CivicTheme.MUTED);
            for(int i=layout.first;i<layout.end;i++){
                int yy=y+layout.leftY(i);
                CivicTheme.surface(g,x+10,yy,w-20,35,CivicStyle.HEADER,CivicStyle.EDGE);
                CivicTheme.line(g,font,bracket.entrants().get(i),x+17,yy+10,w-34,CivicTheme.TEXT);
            }
            return;
        }
        String header=roundName(round)+(layout.paired?" → "+roundName(round+1):"")+" · "+(page+1)+"/"+layout.pages;
        if(bracket.status()==BracketStatus.FINISHED&&!bracket.champion().isEmpty()&&round+1==bracket.rounds())header="Champion: "+bracket.champion();
        int side=Math.min(94,(w-24)/3);
        CivicTheme.line(g,font,header,x+side+12,y+61,w-2*side-24,CivicTheme.BLUE);
        if(layout.paired)for(int i=layout.first;i<layout.end;i+=2){
            int l=x+layout.leftX+layout.cardWidth,r=x+layout.rightX,mid=(l+r)/2;
            int a=y+layout.leftY(i)+TournamentBracketLayout.CARD_HEIGHT/2;
            int b=y+layout.leftY(i+1)+TournamentBracketLayout.CARD_HEIGHT/2;
            int m=y+layout.rightY(i)+TournamentBracketLayout.CARD_HEIGHT/2;
            g.fill(l,a,mid+1,a+1,CivicStyle.EDGE);g.fill(l,b,mid+1,b+1,CivicStyle.EDGE);
            g.fill(mid,a,mid+1,b+1,CivicStyle.EDGE);g.fill(mid,m,r,m+1,CivicStyle.EDGE);
            renderBout(g,round+1,i/2,x+layout.rightX,y+layout.rightY(i),layout.cardWidth);
        }
        for(int i=layout.first;i<layout.end;i++)renderBout(g,round,i,x+layout.leftX,y+layout.leftY(i),layout.cardWidth);
    }
    private void renderBout(GuiGraphics g,int r,int slot,int xx,int yy,int ww){
        var bout=bracket.bout(r,slot);
        CivicTheme.surface(g,xx,yy,ww,TournamentBracketLayout.CARD_HEIGHT,CivicStyle.HEADER,CivicStyle.EDGE);
        CivicTheme.line(g,font,"Bout "+(slot+1),xx+5,yy+4,ww-10,CivicTheme.BLUE);
        if(bout==null){
            CivicTheme.line(g,font,bracket.status()==BracketStatus.CANCELLED?"Not drawn · cancelled":"Awaiting prior results",xx+5,yy+18,ww-10,CivicTheme.MUTED);
            return;
        }
        CivicTheme.line(g,font,(bout.winner()==1?"✓ ":"")+(bout.first().isEmpty()?"—":bout.first()),xx+5,yy+15,ww-10,bout.winner()==1?CivicStyle.GOOD:CivicTheme.TEXT);
        CivicTheme.line(g,font,(bout.winner()==2?"✓ ":"")+(bout.second().isEmpty()?"—":bout.second()),xx+5,yy+26,ww-10,bout.winner()==2?CivicStyle.GOOD:CivicTheme.TEXT);
        String result=bout.resolved()?human(bout.result())+(bout.contested()?" · contested":" · no contest"):
                bracket.status()==BracketStatus.CANCELLED?"Unplayed · cancelled":"Awaiting physical bout";
        CivicTheme.line(g,font,result,xx+5,yy+37,ww-10,CivicTheme.MUTED);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
