package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Read the exact published event and move between articles in the current authorized page. */
public final class NewsArticleScreen extends Screen {
    private final SocietyScreen parent;
    private final List<Row> articles;
    private int index,page,x,y,w,h;
    private ReadingLayout layout;
    private List<FormattedCharSequence> body=List.of();
    NewsArticleScreen(SocietyScreen parent,List<Row> rows,Row selected){
        super(Component.literal("World chronicle"));this.parent=parent;
        articles=rows.stream().filter(row->row.card() instanceof NewsArticle).toList();
        index=articles.indexOf(selected);if(index<0)throw new IllegalArgumentException("Article is not in the authorized page");
    }
    public boolean displays(String id){return articles.get(index).id().equals(id);}
    private NewsArticle article(){return (NewsArticle)articles.get(index).card();}
    private static String category(NewsArticle a){
        String result=a.kind()==ArticleKind.MEMORIAL?"Recorded memorial":a.verified()?"Verified report":"Unverified report";
        if(a.kind()==ArticleKind.REPORT&&a.anonymous())result+=" · Anonymous at publication";
        return result;
    }
    private static String dateAndTopic(NewsArticle a){
        return "Society day "+a.day()+" · "+a.topic().toLowerCase(Locale.ROOT).replace('_',' ');
    }
    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(660,width-16);h=height-16;x=(width-w)/2;y=8;layout=null;
        if(w<120||h<160){button("Back to directory",x+5,y+h-26,w-10,this::onClose,true);return;}
        int half=(w-24)/2,third=(w-24)/3;
        button("Previous article",x+8,y+36,half,()->{index--;page=0;rebuildWidgets();},index>0);
        button("Next article",x+16+half,y+36,half,()->{index++;page=0;rebuildWidgets();},index+1<articles.size());
        var a=article();var lines=new ArrayList<FormattedCharSequence>();
        for(String text:List.of(articles.get(index).title(),category(a),dateAndTopic(a),"Published region: "+a.country(),
                a.body().isBlank()?"No additional published text.":a.body()))
            lines.addAll(font.split(Component.literal(text),w-20));
        body=List.copyOf(lines);layout=new ReadingLayout(h,108,11,body.size(),page);page=layout.page;
        button("Previous page",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0);
        button("More text",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<layout.pages);
        button("Back to directory",x+w-third-8,y+h-26,third,this::onClose,true);
    }
    private Button button(String label,int xx,int yy,int ww,Runnable run,boolean enabled){
        String visible=w<290?switch(label){
            case "Previous article"->"Prev story";case "Next article"->"Next story";
            case "Previous page"->"Prev";case "More text"->"More";case "Back to directory"->"Back";
            default->label;
        }:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run()).bounds(xx,yy,ww,18).build());
        if(!visible.equals(label))b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
        b.active=enabled;return b;
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        var a=article();
        CivicTheme.section(g,font,"NEWS / WORLD CHRONICLE",x,y,w);
        CivicTheme.heading(g,font,articles.get(index).title(),x+8,y+21,w-16,1f,CivicTheme.TEXT);
        if(layout==null){CivicTheme.line(g,font,"Increase the window size to read the article.",x+8,y+49,w-16,CivicTheme.MUTED);return;}
        String category=category(a);
        CivicTheme.surface(g,x+8,y+59,w-16,42,CivicStyle.HEADER,CivicStyle.EDGE);
        CivicTheme.line(g,font,category,x+14,y+64,w-28,a.verified()?CivicStyle.GOOD:CivicTheme.GOLD);
        CivicTheme.line(g,font,dateAndTopic(a),
                x+14,y+76,w-28,CivicTheme.BLUE);
        CivicTheme.line(g,font,"Article "+(index+1)+"/"+articles.size()+" on this directory page",x+14,y+88,w-28,CivicTheme.MUTED);
        for(int i=layout.first;i<layout.end;i++)g.drawString(font,body.get(i),x+10,y+layout.y(i),CivicTheme.TEXT,false);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
