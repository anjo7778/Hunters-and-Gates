package com.huntersandgates.client.settings;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Inspect authorized market items; no inventory reconstruction, bids, claims or other mutations. */
public final class MarketInspectionScreen extends Screen {
    private final SocietyScreen parent;
    private final MarketInspectionData data;
    private boolean comparing,wideCompare;
    private int x,y,w,h,page,alternative;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines=List.of();

    MarketInspectionScreen(SocietyScreen parent,Snapshot snapshot,Row selected){
        super(Component.literal("Market inspection"));this.parent=parent;
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.MARKET
                ||!snapshot.rows().contains(selected)||!(selected.card() instanceof ItemPreview))
            throw new IllegalArgumentException("Inspection requires an authorized market item");
        var entries=snapshot.rows().stream().filter(row->row.card() instanceof ItemPreview)
                .map(row->{
                    var item=(ItemPreview)row.card();
                    return new MarketInspectionData.Entry(row.id(),row.title(),item.itemId(),item.count(),item.damage(),item.maxDamage(),
                            row.lines(),row.actions().stream().anyMatch(a->a.verb().equals("lot_claim")),item.metadata());
                }).toList();
        data=MarketInspectionData.from(snapshot.cycle(),entries,selected.id());
    }
    public boolean displays(String id){return data.selected().id().equals(id);}
    public String itemType(){return data.selected().itemId();}
    public int damage(){return data.selected().damage();}
    public com.huntersandgates.society.network.ItemMetadata metadata(){return data.selected().metadata();}
    public long reserve(){var auction=data.selected().auction();return auction==null?-1:auction.reserve();}
    public long snapshotDay(){return data.day();}
    public boolean showingComparison(){return comparing;}
    public int comparisonCount(){return data.alternatives().size();}
    public String selectedLotId(){return data.selected().id();}
    public String comparisonLotId(){return other()==null?"":other().id();}
    public String comparisonItemType(){return other()==null?"":other().itemId();}
    public int comparisonDamage(){return other()==null?-1:other().damage();}
    public long comparisonReserve(){var candidate=other();var terms=candidate==null?null:candidate.auction();return terms==null?-1:terms.reserve();}
    public boolean showingSideBySide(){return wideCompare;}
    private MarketInspectionData.Entry other(){return data.alternatives().isEmpty()?null:data.alternatives().get(alternative);}

    @Override protected void init(){
        font=CivicTypography.body();w=Math.min(680,Math.max(0,width-16));h=Math.max(0,height-16);
        x=(width-w)/2;y=(height-h)/2;reading=null;wideCompare=false;
        if(w<120||h<160){
            if(w>=32&&h>=28)button("Back to directory","Back",x+8,y+h-26,w-16,this::onClose,true,false);
            return;
        }
        int half=(w-24)/2,third=(w-24)/3;
        button("Inspect","Inspect",x+8,y+36,half,()->{comparing=false;page=0;rebuildWidgets();},comparing,!comparing);
        button("Compare","Compare",x+16+half,y+36,half,()->{comparing=true;page=0;rebuildWidgets();},!comparing,comparing);
        if(comparing){
            button("Previous item","Prev item",x+8,y+58,half,()->{alternative--;page=0;rebuildWidgets();},alternative>0,false);
            button("Next item","Next item",x+16+half,y+58,half,()->{alternative++;page=0;rebuildWidgets();},
                    alternative+1<data.alternatives().size(),false);
        }
        wideCompare=comparing&&data.sideBySide(w,h);
        var body=new ArrayList<FormattedCharSequence>();
        append(body,"Market snapshot · Society day "+data.day()+". Refresh the directory for current bids and availability.");
        if(comparing){
            if(other()==null){
                append(body,"No other item preview is included in this authorized page. Browse a wider market section or another page for more items.");
            }else{
                append(body,"Comparison item "+(alternative+1)+" of "+data.alternatives().size()+" on this directory page.");
                append(body,data.comparisonNote(other()));
            }
        }
        appendItem(body,comparing?"A · Selected item":"Selected item",data.selected());
        if(comparing&&other()!=null)appendItem(body,"B · Comparison item",other());
        append(body,"Type icons are default local item models. Listed modifiers are item component contributions, not effective Hunter damage, attack speed or other final combat stats. Custom equipment ranks and undisclosed components are not inferred.");
        append(body,"Auction reserve and funded bid are lot totals, not a fixed purchase price or a guaranteed winning bid.");
        append(body,"Return to the directory to use its existing authenticated actions.");
        lines=List.copyOf(body);
        reading=new ReadingLayout(h,comparing?(wideCompare?132:88):64,11,lines.size(),page);
        page=reading.page;
        button("Previous","Prev",x+8,y+h-26,third,()->{page--;rebuildWidgets();},page>0,false);
        button("More","More",x+12+third,y+h-26,third,()->{page++;rebuildWidgets();},page+1<reading.pages,false);
        button("Back to directory","Back",x+w-third-8,y+h-26,third,this::onClose,true,false);
    }
    private void append(List<FormattedCharSequence> out,String s){
        out.addAll(font.split(Component.literal(s),w-20));
    }
    private void appendItem(List<FormattedCharSequence> out,String label,MarketInspectionData.Entry entry){
        append(out,"— "+label+" —");
        append(out,entry.title());
        append(out,"Registry type: "+entry.itemId());
        append(out,"Quantity: "+entry.count()+" · Condition: "+entry.condition());
        var auction=entry.auction();
        if(auction!=null){
            append(out,String.format(Locale.ROOT,CurrencyClientLabels.text("Auction reserve: %,d Credits · Funded bid: %s"),auction.reserve(),
                    auction.fundedBid()==0?"None":String.format(Locale.ROOT,CurrencyClientLabels.text("%,d Credits"),auction.fundedBid())));
            append(out,"Closes on society day "+auction.closes()+(auction.ownAuction()?" · Your auction":""));
        }else if(entry.claimable())append(out,"Your collectable warehouse item · Not an auction price.");
        for(String line:entry.lines())append(out,line);
        for(String line:entry.metadata().details())append(out,line);
    }
    private Button button(String label,String shortLabel,int xx,int yy,int ww,Runnable run,boolean active,boolean selected){
        String visible=font.width(label)>ww-8?shortLabel:label;
        var b=addRenderableWidget(CivicTheme.button(Component.literal(visible),ignored->run.run())
                .bounds(xx,yy,ww,18).selected(selected).build());
        if(font.width(label)>ww-8)b.setTooltip(Tooltip.create(Component.literal(label)));
        b.active=active;return b;
    }
    private static ItemPreview item(MarketInspectionData.Entry entry){
        return new ItemPreview(entry.itemId(),entry.count(),entry.damage(),entry.maxDamage());
    }
    private void mini(GuiGraphics g,int xx,int yy,int ww,String label,MarketInspectionData.Entry entry){
        CivicTheme.surface(g,xx,yy,ww,44,CivicStyle.HEADER,CivicStyle.EDGE);
        if(!SocietyCardPresentation.icon(g,item(entry),xx+6,yy+5))CivicTheme.icon(g,3,xx+5,yy+5,18);
        CivicTheme.line(g,font,label+" · "+entry.title(),xx+27,yy+6,ww-33,CivicTheme.TEXT);
        CivicTheme.line(g,font,"Quantity "+entry.count()+" · "+entry.condition(),xx+27,yy+17,ww-33,CivicTheme.MUTED);
        var auction=entry.auction();
        String price=auction!=null?String.format(Locale.ROOT,"Reserve %,d G · Bid %,d G",auction.reserve(),auction.fundedBid()):
                entry.claimable()?"Warehouse item":"See source record";
        CivicTheme.line(g,font,price,xx+6,yy+31,ww-12,CivicTheme.GOLD);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){
        CivicTheme.background(g,width,height);CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,comparing?"MARKET / ITEM COMPARISON":"MARKET / ITEM INSPECTION",x,y,w);
        CivicTheme.heading(g,font,data.selected().title(),x+8,y+21,w-38,1f,CivicTheme.TEXT);
        if(reading==null){CivicTheme.line(g,font,"Increase window size to inspect the item.",x+8,y+48,w-16,CivicTheme.MUTED);return;}
        SocietyCardPresentation.icon(g,item(data.selected()),x+w-25,y+19);
        if(wideCompare){
            int half=(w-24)/2;
            mini(g,x+8,y+82,half,"A",data.selected());
            mini(g,x+16+half,y+82,half,"B",other());
        }
        for(int i=reading.first;i<reading.end;i++)g.drawString(font,lines.get(i),x+10,y+reading.y(i),CivicTheme.TEXT,false);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
