package com.huntersandgates.client.settings;

import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalNetwork.*;
import com.huntersandgates.society.network.SocietyView.Page;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Native widgets, keyboard navigation and the established civic palette. */
public final class CityTerminalScreen extends Screen {
    private static final AtomicLong REQUESTS=new AtomicLong();
    private Snapshot snapshot;
    private final CityTerminalRequestState requests=new CityTerminalRequestState();
    private int left,top,panelWidth,panelHeight,rowHeight,rowsTop,visibleRows;
    public CityTerminalScreen(Snapshot snapshot){super(Component.literal(snapshot.title()));this.snapshot=snapshot;}
    public Snapshot snapshot(){return snapshot;}
    public void receive(Reply reply){
        if(!reply.snapshot().facility().equals(snapshot.facility()))return;
        var previous=requests.phase();boolean accepted=requests.acceptReply(reply.request(),System.nanoTime());
        if(accepted)snapshot=reply.snapshot();
        if(accepted||previous!=requests.phase())rebuildWidgets();
    }
    @Override public void tick(){
        super.tick();if(requests.expire(System.nanoTime()))rebuildWidgets();
    }
    @Override protected void init(){
        panelWidth=Math.min(900,width-24);panelHeight=Math.min(600,height-20);left=(width-panelWidth)/2;top=(height-panelHeight)/2;
        int tabWidth=(panelWidth-24)/Section.values().length;
        for(Section section:Section.values()){
            var button=addRenderableWidget(Button.builder(Component.literal(label(section.name())),b->request(section,0,"read","",""))
                    .bounds(left+12+section.ordinal()*tabWidth,top+52,tabWidth-3,20).build());
            button.active=requests.canRead()&&section!=snapshot.section();
        }
        rowsTop=top+94;visibleRows=Math.min(snapshot.rows().size(),Math.max(1,(panelHeight-144)/76));rowHeight=Math.max(72,(panelHeight-144)/Math.max(1,visibleRows));
        for(int i=0;i<visibleRows;i++){
            Row row=snapshot.rows().get(i);int y=rowsTop+i*rowHeight;
            int buttonWidth=Math.min(178,(panelWidth-48)/Math.max(1,row.actions().size()));
            for(int j=0;j<row.actions().size();j++){
                Action action=row.actions().get(j);var button=addRenderableWidget(Button.builder(Component.literal(action.label()),b->request(snapshot.section(),snapshot.offset(),action.verb(),action.target(),action.value()))
                        .bounds(left+panelWidth-20-(row.actions().size()-j)*(buttonWidth+4),y+rowHeight-24,buttonWidth,18).build());button.active=action.verb().equals("read")?requests.canRead():requests.canAct();
            }
        }
        int footer=top+panelHeight-32;
        var previous=addRenderableWidget(Button.builder(Component.literal("Previous"),b->request(snapshot.section(),Math.max(0,snapshot.offset()-Math.max(1,visibleRows)),"read","",""))
                .bounds(left+14,footer,88,20).build());previous.active=requests.canRead()&&snapshot.offset()>0;
        var next=addRenderableWidget(Button.builder(Component.literal("Next"),b->request(snapshot.section(),snapshot.offset()+Math.max(1,visibleRows),"read","",""))
                .bounds(left+108,footer,88,20).build());next.active=requests.canRead()&&snapshot.offset()+visibleRows<snapshot.total();
        addRenderableWidget(Button.builder(Component.literal("Refresh"),b->request(snapshot.section(),snapshot.offset(),"read","",""))
                .bounds(left+panelWidth-192,footer,82,20).build()).active=requests.canRead();
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(left+panelWidth-102,footer,88,20).build());
    }
    private void request(Section section,int offset,String verb,String target,String value){
        boolean read=verb.equals("read");if(!(read?requests.canRead():requests.canAct()))return;
        if(verb.equals("institution_open")){
            SocietyClient.openAtFacility(this,snapshot.facility(),snapshot.title(),Page.valueOf(target),
                    Arrays.stream(value.split(",")).map(Page::valueOf).toList());return;
        }
        if(verb.equals("market_open")){
            SocietyClient.open(this,Page.MARKET,com.huntersandgates.society.network.SocietyDirectory.Section.WAREHOUSE);return;
        }
        long id=REQUESTS.incrementAndGet();
        if(!requests.begin(id,read?CityTerminalRequestState.Kind.READ:CityTerminalRequestState.Kind.MUTATION,System.nanoTime()))return;
        PacketDistributor.sendToServer(new Request(id,snapshot.facility(),section,offset,verb,target,value,snapshot.revision()));rebuildWidgets();
    }
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        // Screen.render invokes this before its widgets. Paint the terminal
        // after the native blur pass so fares, routes and service text stay
        // as sharp as the buttons drawn by the same native screen.
        super.renderBackground(graphics,mouseX,mouseY,partialTick);CivicTheme.bezel(graphics,left,top,panelWidth,panelHeight);
        CivicTheme.line(graphics,font,snapshot.title(),left+16,top+14,panelWidth-190,CivicTheme.TEXT);
        CivicTheme.line(graphics,font,snapshot.gold()+" gold",left+panelWidth-175,top+14,155,CivicTheme.GOLD);
        CivicTheme.line(graphics,font,snapshot.address(),left+16,top+31,panelWidth-32,CivicTheme.MUTED);
        String message=requests.phase()==CityTerminalRequestState.Phase.PENDING?"Updating services...":requests.refreshRequired()
                ?"No response yet. Refresh to check the result before another action.":snapshot.message().isBlank()?label(snapshot.section().name())+" · "+snapshot.total()+" entries":snapshot.message();
        CivicTheme.line(graphics,font,message,left+16,top+79,panelWidth-32,requests.refreshRequired()?CivicTheme.GOLD:snapshot.message().isBlank()?CivicTheme.MUTED:CivicTheme.GREEN);
        for(int i=0;i<visibleRows;i++){
            Row row=snapshot.rows().get(i);int y=rowsTop+i*rowHeight;CivicTheme.panel(graphics,left+12,y,panelWidth-24,rowHeight-4,false);
            CivicTheme.line(graphics,font,row.title(),left+22,y+8,panelWidth-44,CivicTheme.BLUE);
            int maxLines=row.actions().isEmpty()?3:Math.min(3,(rowHeight-40)/11);
            for(int j=0;j<Math.min(maxLines,row.lines().size());j++)CivicTheme.line(graphics,font,row.lines().get(j),left+22,y+21+j*11,panelWidth-44,CivicTheme.TEXT);
        }
        int count=visibleRows;String page=count==0?"No entries":(snapshot.offset()+1)+"–"+(snapshot.offset()+count)+" of "+snapshot.total();
        CivicTheme.line(graphics,font,page,left+220,top+panelHeight-26,panelWidth-430,CivicTheme.MUTED);
    }
    @Override public boolean isPauseScreen(){return false;}
    private static String label(String name){String s=name.toLowerCase(Locale.ROOT);return Character.toUpperCase(s.charAt(0))+s.substring(1);}
}
