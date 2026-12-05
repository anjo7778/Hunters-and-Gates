package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyDirectory.Section;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** A public Hunter network. Every operation returns an authoritative fresh view. */
public final class SocietyScreen extends Screen {
    private static final int MIN_ROW_HEIGHT = 54;
    private static final int DESCRIPTION_TOP = 33;
    private static final int ACTION_HEIGHT = 18;
    private final Screen parent;
    private final String facility;
    private final String facilityTitle;
    private final List<Page> availablePages;
    private Page page = Page.OVERVIEW;
    private int offset;
    private long revision;
    private long requestId;
    private long requestedAt;
    private boolean pending;
    private boolean requested;
    private Snapshot snapshot;
    private String message = "Loading Hunter society...";
    private Rows rows;
    private Component hoveredRowTitle;
    private CivicLayout layout;
    private SocietyNavigation navigation;
    private SocietyPageLayout directory;
    private String query = "";
    private String appliedQuery = "";
    private Section section=Section.ALL;
    public Section section(){return section;}
    private Row inspected;
    public boolean hasDesktopSidebar() { return layout != null && layout.wide; }
    private SocietyDashboard metrics;
    public boolean hasDashboardMetrics(){return layout!=null&&layout.wide&&metrics!=null;}

    public SocietyScreen(Screen parent) { this(parent, Page.OVERVIEW); }
    public SocietyScreen(Screen parent, Page initialPage) {
        this(parent,initialPage,"","",List.of(Page.values()));
    }
    public SocietyScreen(Screen parent,Page initialPage,Section initialSection) {
        this(parent,initialPage);
        if(!initialSection.belongsTo(initialPage))throw new IllegalArgumentException("Section does not belong to this society page");
        this.section=initialSection;
    }
    public SocietyScreen(Screen parent,Page initialPage,String facility,String title,List<Page> pages) {
        super(Component.literal(facility.isEmpty()?"Hunter society":title));this.parent=parent;this.page=initialPage;
        this.facility=facility;this.facilityTitle=title;this.availablePages=List.copyOf(pages);
    }
    public String facility(){return facility;}
    public Page page() { return page; }
    public int offset() { return offset; }
    public long revision() { return revision; }
    public boolean pending() { return pending; }
    public Snapshot snapshot() { return snapshot; }
    public int rowItemHeight() { return rows == null ? MIN_ROW_HEIGHT : rows.rowItemHeight(); }

    @Override protected void init() {
        font=CivicTypography.body();
        layout = new CivicLayout(width,height,true,79,16,true);
        int contentWidth=layout.width,left=layout.left;
        // Facility counters retain their authenticated subset in the same desktop/compact navigation.
        navigation=new SocietyNavigation(layout,availablePages.size());
        for (int index=0;index<availablePages.size();index++) {
            Page choice=availablePages.get(index);
            int navX=navigation.x(index),navY=navigation.y(index),navW=navigation.width(index);
            var button=addRenderableWidget(CivicTheme.button(Component.literal(choice.label()), ignored -> {
                page=choice;offset=0;snapshot=null;query="";appliedQuery="";section=Section.ALL;inspected=null;rebuildWidgets();browse();
            }).bounds(navX,navY,navW,CivicTabs.HEIGHT).icon(layout.wide?SocietyPageProfile.of(choice).icon():-1).selected(choice==page).tab().build());
            button.setTooltip(Tooltip.create(Component.literal(SocietyPageProfile.of(choice).description())));
            button.active=choice!=page&&!pending;
        }
        metrics=layout.wide&&page==Page.OVERVIEW&&(section==Section.ALL||section==Section.SUMMARY)?SocietyDashboard.from(snapshot):null;
        directory=new SocietyPageLayout(navigation.bodyTop(),layout.bottom,height,metrics!=null,layout.wide);
        int filterY=directory.filterY;
        int listTop=directory.listTop;
        int bodyWidth=layout.bodyWidth-6,bodyX=layout.bodyX+3;
        var choices=Section.forPage(page);
        if(directory.sectionsInBody){
            for(int i=0;i<choices.size();i++){
                Section choice=choices.get(i);
                int xx=bodyX+4+i*(bodyWidth-5)/choices.size();
                int ww=bodyX+4+(i+1)*(bodyWidth-5)/choices.size()-3-xx;
                var button=addRenderableWidget(CivicTheme.button(Component.literal(choice.label()),b->chooseSection(choice))
                        .bounds(xx,directory.sectionY,ww,18).selected(section==choice).tab().build());
                button.active=!pending&&snapshot!=null&&snapshot.healthy()&&choice!=section;
                button.setTooltip(Tooltip.create(Component.literal("Show "+choice.label().toLowerCase(java.util.Locale.ROOT)+" in this directory")));
            }
        }
        int textWidth=Math.max(1,bodyWidth-18-14);
        int actionColumns=Math.max(1,Math.min(4,textWidth/88));
        var entries=new ArrayList<SocietyEntry>();
        if(snapshot!=null)for(Row row:snapshot.rows())entries.add(new SocietyEntry(row,textWidth,actionColumns));
        int itemHeight=Math.max(MIN_ROW_HEIGHT,entries.stream().mapToInt(SocietyEntry::requiredHeight).max().orElse(MIN_ROW_HEIGHT));
        rows=addRenderableWidget(new Rows(bodyWidth,directory.listHeight,listTop,itemHeight));
        rows.setX(bodyX);entries.forEach(rows::add);
        int utilityWidth=Math.min(148,Math.max(94,contentWidth/4));
        int filterWidth=directory.searchInBody?Math.max(44,Math.min(62,bodyWidth/4)):44;
        int sectionWidth=directory.sectionsInBody?0:Math.min(116,Math.max(76,contentWidth/4));
        if(!directory.sectionsInBody){
            var select=addRenderableWidget(CivicTheme.button(Component.literal("Section: "+section.label()),b->{
                if(minecraft!=null)minecraft.setScreen(new SocietySectionScreen(this,page,section));
            }).bounds(left,height-72,sectionWidth,20).build());
            select.active=!pending&&snapshot!=null&&snapshot.healthy();
            select.setTooltip(Tooltip.create(Component.literal("Current section: "+section.label()+". Open the section directory.")));
        }
        int searchX=directory.searchInBody?bodyX+5:left+sectionWidth+(sectionWidth>0?4:0);
        int searchW=directory.searchInBody?bodyWidth-filterWidth-14:Math.max(20,left+contentWidth-utilityWidth-filterWidth-12-searchX);
        var search=new CivicEditBox(font,searchX,filterY,searchW,18,Component.literal("Search society records"));
        search.setMaxLength(128);
        String searchHint=SocietyPageProfile.of(page).search();
        search.setHint(Component.literal(CivicTheme.clip(font,directory.searchInBody?searchHint:"Search records",searchW-12)));
        search.setTooltip(Tooltip.create(Component.literal(searchHint)));
        search.setValue(query);search.setResponder(text->query=text);addRenderableWidget(search);
        var filter=addRenderableWidget(CivicTheme.button(Component.literal("Filter"),ignored->{
            offset=0;appliedQuery=query.strip();browse();
        }).bounds(searchX+searchW+4,filterY,filterWidth,18).build());
        filter.setTooltip(Tooltip.create(Component.literal("Search this page by name or public record. Clear the search field to show all records.")));
        filter.active=!pending&&snapshot!=null&&snapshot.healthy();
        if(page==Page.MARKET){
            var auction=addRenderableWidget(CivicTheme.button(Component.literal("Auction held item"),ignored->openAction(new Action("auction_open","Auction held item","The item in your main hand goes into escrow when the server accepts this auction."),"","Your held item",List.of(),new Plain()))
                    .bounds(left+contentWidth-utilityWidth,height-72,utilityWidth,20).icon(3).build());
            auction.setTooltip(Tooltip.create(Component.literal("Open the auction form and enter a starting price.")));
            auction.active=!pending&&snapshot!=null&&snapshot.healthy();
        } else if(!facility.isEmpty()) {
            addRenderableWidget(CivicTheme.button(Component.literal("Back to terminal"),ignored->onClose())
                    .bounds(left+contentWidth-utilityWidth,height-72,utilityWidth,20).icon(0).build());
        } else {
            var help=addRenderableWidget(CivicTheme.button(Component.literal(directory.searchInBody?"Native Society Hub":"Native Hub"),ignored->{
                if(minecraft!=null&&minecraft.player!=null&&net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
                    com.nexshey.huntersociety.client.HunterSocietyClient.openHub();
            }).bounds(left+contentWidth-utilityWidth,height-72,utilityWidth,20).icon(0).build());
            help.setTooltip(Tooltip.create(Component.literal("Open the installed Hunter Society's guild, raid and native market controls.")));
            help.active=net.neoforged.fml.ModList.get().isLoaded("hunter_society")&&!pending;
        }
        int w=(contentWidth-12)/4;
        var previous=addRenderableWidget(CivicTheme.button(Component.literal("Previous"),ignored->changeOffset(-SocietyView.PAGE_SIZE))
                .bounds(left,height-25,w,20).build());previous.active=!pending&&offset>0;
        var next=addRenderableWidget(CivicTheme.button(Component.literal("Next"),ignored->changeOffset(SocietyView.PAGE_SIZE))
                .bounds(left+w+4,height-25,w,20).build());next.active=!pending&&snapshot!=null&&offset+SocietyView.PAGE_SIZE<snapshot.total();
        var refresh=addRenderableWidget(CivicTheme.button(Component.literal("Refresh"),ignored->browse())
                .bounds(left+2*(w+4),height-25,w,20).build());refresh.active=!pending;
        addRenderableWidget(CivicTheme.button(Component.literal("Done"),ignored->onClose()).bounds(left+3*(w+4),height-25,w,20).build());
        if (!requested) { requested = true; browse(); }
    }

    private void openOverview(Row row){
        if(pending||snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.OVERVIEW
                ||minecraft==null||!snapshot.rows().contains(row)||!row.id().equals("society")
                ||!(row.card() instanceof Plain)||!row.actions().isEmpty())return;
        minecraft.setScreen(new SocietyOverviewScreen(this,snapshot));
    }
    private void openCommandCenter(Row row){
        if(pending||snapshot==null||!snapshot.healthy()||snapshot.page()!=Page.ASSOCIATION
                ||minecraft==null||!snapshot.rows().contains(row))return;
        if(row.card() instanceof Crisis||row.id().equals("license"))
            minecraft.setScreen(new IncidentCommandScreen(this,snapshot,row));
    }
    private void openDetails(Row row){
        if(pending||snapshot==null||!snapshot.healthy()||minecraft==null||!snapshot.rows().contains(row))return;
        if(row.card() instanceof ItemPreview&&page==Page.MARKET){
            if(snapshot.rows().stream().filter(r->r.id().equals(row.id())).count()==1)
                minecraft.setScreen(new MarketInspectionScreen(this,snapshot,row));
        }else if(row.card() instanceof Bracket bracket)minecraft.setScreen(new TournamentBracketScreen(this,row,bracket));
        else if(row.card() instanceof GuildPanel guild)minecraft.setScreen(new GuildManagementScreen(this,row,guild));
        else if(row.card() instanceof AcademyPanel academy)minecraft.setScreen(new AcademyScreen(this,row,academy));
        else if(row.card() instanceof PlayerAcademy&&page==Page.ACADEMY
                &&snapshot.rows().stream().filter(r->r.id().equals(row.id())).count()==1)
            minecraft.setScreen(new PlayerAcademyScreen(this,snapshot,row));
        else if(row.card() instanceof NewsArticle)minecraft.setScreen(new NewsArticleScreen(this,snapshot.rows(),row));
        else if(ServiceRecordData.supports(snapshot,row))minecraft.setScreen(new ServiceRecordScreen(this,snapshot,row));
        else if(row.card() instanceof Dossier||row.card() instanceof Crisis)minecraft.setScreen(new SocietyDetailScreen(this,row));
    }
    void openAction(Action action,String target,String title,List<String> details,Card card) {
        if(pending||snapshot==null||!snapshot.healthy()||minecraft==null)return;
        var form=SocietyActionForm.of(action.verb());
        if(form.kind()==SocietyActionForm.Kind.DIRECT) SocietyClient.request(this,action.verb(),target,"");
        else minecraft.setScreen(new SocietyActionScreen(this,action,target,title,details,form,card));
    }
    void submitAction(Action action,String target,String value) {
        if(!pending&&snapshot!=null&&snapshot.healthy()) SocietyClient.request(this,action.verb(),target,value);
    }
    private void browse(){SocietyClient.request(this,"browse",section.key(),appliedQuery);}
    void chooseSection(Section choice){
        if(pending||snapshot==null||!snapshot.healthy()||!choice.belongsTo(page)||choice==section)return;
        section=choice;offset=0;inspected=null;browse();
    }
    private void changeOffset(int delta) {
        offset = Math.max(0, offset + delta);browse();
    }
    void waiting(long id) {
        requestId = id; requestedAt = System.nanoTime(); pending = true; message = "Waiting for society records...";
        if (minecraft != null) rebuildWidgets();
    }
    void receive(SocietyNetwork.Reply reply) {
        if (!pending || reply.requestId() != requestId) return;
        pending = false; snapshot = reply.snapshot(); page = snapshot.page(); offset = snapshot.offset();
        if(inspected!=null) {
            String id=inspected.id();inspected=snapshot.rows().stream().filter(r->r.id().equals(id)).findFirst().orElse(null);
        }
        revision = snapshot.revision(); message = snapshot.message(); rebuildWidgets();
    }
    @Override public void tick() {
        super.tick();
        if (pending && System.nanoTime() - requestedAt > 10_000_000_000L) {
            pending = false; message = "No response yet. Refresh to reload the current records."; rebuildWidgets();
        }
    }
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
        CivicTheme.background(graphics,width,height);
        String subtitle=snapshot==null?"Loading authenticated records":page.label()+"  •  "+section.label()+"  •  Society day "+snapshot.cycle()
                +"  •  "+(snapshot.healthy()?"Connected":"Unavailable");
        CivicTheme.header(graphics,font,layout.left,4,layout.width,facility.isEmpty()?"HUNTER SOCIETY • HUNTERS & GATES":facilityTitle,subtitle);
        if(layout.wide) CivicTheme.panel(graphics,layout.left,40,layout.railWidth,layout.bottom-40,false);
        else CivicTheme.tabBar(graphics,navigation.tabs);
        int top=navigation.bodyTop();
        CivicTheme.panel(graphics,layout.bodyX,top,layout.bodyWidth,layout.bottom-top,false);
        if(directory.showHeading){
            CivicTheme.section(graphics,font,SocietyPageProfile.of(page).heading(),
                    layout.bodyX,top,layout.bodyWidth);
            if(snapshot!=null&&layout.bodyWidth>=230){
                String count=snapshot.total()+" records";
                CivicTheme.line(graphics,font,count,layout.bodyX+layout.bodyWidth-font.width(count)-8,top+6,
                        font.width(count),CivicTheme.MUTED);
            }
        }
        if(layout.wide){
            if(metrics!=null)renderDashboardMetrics(graphics);
            renderInspector(graphics);
        }
    }
    private void renderDashboardMetrics(GuiGraphics g){
        int x=layout.bodyX+7,span=layout.bodyWidth-10;
        String[] labels={"Hunters","Guilds","Academies","Cases"};
        int[] values={metrics.hunters(),metrics.guilds(),metrics.academies(),metrics.cases()};
        int[] types={1,0,2,5};
        for(int i=0;i<4;i++){
            int xx=x+i*span/4,ww=x+(i+1)*span/4-4-xx;
            CivicTheme.metric(g,font,xx,directory.metricsY,ww,40,labels[i],String.format(java.util.Locale.ROOT,"%,d",values[i]),types[i],CivicTheme.TEXT);
        }
    }
    private void renderInspector(GuiGraphics g){
        int x=layout.detailX,y=navigation.bodyTop(),w=layout.detailWidth,h=layout.bottom-y;
        CivicTheme.panel(g,x,y,w,h,false);
        CivicTheme.section(g,font,SocietyPageProfile.of(page).inspector(),x,y,w);
        if(snapshot==null){CivicTheme.line(g,font,"Requesting records...",x+7,y+25,w-14,CivicTheme.MUTED);return;}
        CivicTheme.line(g,font,page.label()+"  •  "+snapshot.total()+" records",x+7,y+25,w-14,CivicTheme.TEXT);
        CivicTheme.line(g,font,snapshot.canEdit()?"World-owner access":"Public access",x+7,y+38,w-14,CivicTheme.GOLD);
        CivicTheme.line(g,font,SocietyPageProfile.of(page).summary(),x+7,y+51,w-14,CivicTheme.MUTED);
        int yy=y+68;
        if(metrics!=null&&yy+46<layout.bottom){
            CivicTheme.line(g,font,"Registered: "+String.format(java.util.Locale.ROOT,"%,d",metrics.registrations()),x+7,yy,w-14,CivicTheme.TEXT);
            CivicTheme.line(g,font,"Biographies: "+String.format(java.util.Locale.ROOT,"%,d",metrics.biographies()),x+7,yy+13,w-14,CivicTheme.MUTED);
            yy+=31;
        }
        Row row=inspected!=null?inspected:snapshot.rows().stream().findFirst().orElse(null);
        if(row==null)return;
        if(yy+22>=layout.bottom)return;
        var card=SocietyCardStyle.from(page,row);
        CivicTheme.line(g,font,card.category(),x+7,yy,w-14,card.accent());yy+=13;
        if(!card.rank().isEmpty()&&yy+23<layout.bottom){
            CivicTheme.line(g,font,"Public rank: "+card.rank(),x+7,yy,w-14,CivicTheme.BLUE);yy+=13;
        }
        var titleLines=font.split(Component.literal(card.title()),w-14);
        for(var line:titleLines){if(yy+12>=layout.bottom)return;g.drawString(font,line,x+7,yy,CivicTheme.TEXT,false);yy+=11;}
        yy+=4;
        var inspectorLines=new ArrayList<>(row.lines());
        inspectorLines.addAll(SocietyCardPresentation.lines(row.card()));
        for(String value:inspectorLines){
            for(var line:font.split(Component.literal(value),w-14)){
                if(yy+12>=layout.bottom)return;g.drawString(font,line,x+7,yy,CivicTheme.MUTED,false);yy+=11;
            }
            yy+=3;
        }
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hoveredRowTitle = null;
        super.render(graphics, mouseX, mouseY, partialTick);
        if(rows!=null&&(snapshot==null||snapshot.rows().isEmpty())){
            int x=layout.bodyX+12,y=directory.listTop+8,w=layout.bodyWidth-24;
            String title=pending?"Synchronizing records":snapshot==null?"Records unavailable":
                    !snapshot.healthy()?"Records unavailable":"No matching records";
            CivicTheme.line(graphics,font,title,x,y,w,CivicTheme.TEXT);
            int lines=Math.max(0,Math.min(3,(directory.listHeight-22)/(font.lineHeight+1)));
            CivicTheme.wrap(graphics,font,pending?"Waiting for the server.":snapshot!=null&&snapshot.healthy()
                    ?(section==Section.ALL?SocietyPageProfile.of(page).emptyHint():"No matching "+section.label().toLowerCase(java.util.Locale.ROOT)+". Choose another section or clear the search."):"Use Refresh to request the current records.",
                    x,y+14,w,lines,CivicTheme.MUTED);
        }
        graphics.drawString(font, font.plainSubstrByWidth(message, width - 24), 12, height - 45,
                snapshot != null && !snapshot.healthy() ? CivicStyle.DANGER : CivicTheme.TEXT, false);
        if (snapshot != null) graphics.drawString(font, "Items " + (snapshot.total() == 0 ? 0 : offset + 1) + "–"
                + Math.min(snapshot.total(), offset + SocietyView.PAGE_SIZE) + " of " + snapshot.total()
                + " · society day " + snapshot.cycle(), 12, height - 35, CivicTheme.MUTED, false);
        if (mouseY >= height - 46 && mouseY <= height - 35 && font.width(message) > width - 24)
            graphics.renderTooltip(font, font.split(Component.literal(message), Math.max(120, width - 40)), mouseX, mouseY);
        if (hoveredRowTitle != null)
            graphics.renderTooltip(font, font.split(hoveredRowTitle, Math.max(120, width - 40)), mouseX, mouseY);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }

    private final class Rows extends ContainerObjectSelectionList<SocietyEntry> {
        private final int contentWidth;
        Rows(int contentWidth, int height, int top, int itemHeight) {
            super(SocietyScreen.this.minecraft, contentWidth, height, top, itemHeight);
            this.contentWidth = contentWidth;
        }
        void add(SocietyEntry entry) { addEntry(entry); }
        int rowItemHeight() { return itemHeight; }
        @Override public int getRowWidth() { return contentWidth - 18; }
        @Override protected int getScrollbarPosition() { return getX() + contentWidth - 6; }
    }
    private final class SocietyEntry extends ContainerObjectSelectionList.Entry<SocietyEntry> {
        private final Row row;
        private final List<FormattedCharSequence> description;
        private final SocietyCardStyle card;
        private final int emphasizedLines;
        private final List<Button> actions = new ArrayList<>();
        private final int actionColumns;
        SocietyEntry(Row row, int textWidth,int actionColumns) {
            this.row = row;this.actionColumns=actionColumns;
            card=SocietyCardStyle.from(page,row);
            var wrapped = new ArrayList<FormattedCharSequence>();
            int emphasized=0;
            for (int i=0;i<row.lines().size();i++){
                var lines=font.split(Component.literal(row.lines().get(i)),textWidth);
                wrapped.addAll(lines);
                if(i==0&&card.emphasizeFirstLine())emphasized=lines.size();
            }
            emphasizedLines=emphasized;
            for(String detail:SocietyCardPresentation.lines(row.card()))
                wrapped.addAll(font.split(Component.literal(detail),textWidth));
            description = List.copyOf(wrapped);
            for (Action action : row.actions()) {
                Button button = CivicTheme.button(Component.literal(action.label()), ignored -> openAction(action,row.id(),row.title(),row.lines(),row.card()))
                        .bounds(0, 0, 104, ACTION_HEIGHT).build();
                if (!action.valueHint().isBlank()) button.setTooltip(Tooltip.create(Component.literal(action.valueHint())));
                button.active = !pending && snapshot!=null && snapshot.healthy(); actions.add(button);
            }
            if(page==Page.OVERVIEW&&row.id().equals("society")&&row.card() instanceof Plain&&row.actions().isEmpty()){
                var overview=CivicTheme.button(Component.literal("Open dashboard"),ignored->openOverview(row)).bounds(0,0,104,ACTION_HEIGHT).build();
                overview.setTooltip(Tooltip.create(Component.literal("Read the public overview and processing notices included in this response.")));
                overview.active=!pending&&snapshot!=null&&snapshot.healthy();actions.add(overview);
            }
            if(page==Page.ASSOCIATION&&(row.card() instanceof Crisis||row.id().equals("license"))){
                var command=CivicTheme.button(Component.literal("Command center"),ignored->openCommandCenter(row)).bounds(0,0,104,ACTION_HEIGHT).build();
                command.setTooltip(Tooltip.create(Component.literal("Browse received public incident origins, witnessed regions and incident reports.")));
                command.active=!pending&&snapshot!=null&&snapshot.healthy();actions.add(command);
            }
            if(page==Page.MARKET&&row.card() instanceof ItemPreview){
                var inspect=CivicTheme.button(Component.literal("Inspect item"),ignored->openDetails(row)).bounds(0,0,104,ACTION_HEIGHT).build();
                inspect.setTooltip(Tooltip.create(Component.literal("Inspect actual item type, condition and recorded terms; compare other visible previews.")));
                inspect.active=!pending&&snapshot!=null&&snapshot.healthy()&&snapshot.rows().stream().filter(r->r.id().equals(row.id())).count()==1;
                actions.add(inspect);
            }
            if(page==Page.ACADEMY&&row.card() instanceof PlayerAcademy){
                var detail=CivicTheme.button(Component.literal("Open courses"),ignored->openDetails(row)).bounds(0,0,104,ACTION_HEIGHT).build();
                detail.active=!pending&&snapshot!=null&&snapshot.healthy();actions.add(detail);
            }
            if(ServiceRecordData.supports(snapshot,row)){
                var detail=CivicTheme.button(Component.literal("Service details"),ignored->openDetails(row)).bounds(0,0,104,ACTION_HEIGHT).build();
                detail.setTooltip(Tooltip.create(Component.literal("Read this exact service record and review its offered native actions.")));
                detail.active=!pending;actions.add(detail);
            }
            if(row.card() instanceof Dossier||row.card() instanceof Crisis||row.card() instanceof Bracket||row.card() instanceof GuildPanel
                    ||row.card() instanceof AcademyPanel||row.card() instanceof NewsArticle){
                String label=row.card() instanceof Bracket?"Open bracket":row.card() instanceof GuildPanel?"Open guild":
                        row.card() instanceof AcademyPanel?"Open academy":row.card() instanceof NewsArticle?"Read article":
                        row.card() instanceof Dossier?"Open dossier":"Incident details";
                var detail=CivicTheme.button(Component.literal(label),ignored->openDetails(row)).bounds(0,0,104,ACTION_HEIGHT).build();
                detail.active=!pending&&snapshot!=null&&snapshot.healthy();actions.add(detail);
            }
        }
        int requiredHeight(){
            int buttonRows=(actions.size()+actionColumns-1)/actionColumns;
            return DESCRIPTION_TOP+Math.max(1,description.size())*(font.lineHeight+1)+buttonRows*(ACTION_HEIGHT+4)+12+(row.card() instanceof WorkProgress?10:0);
        }
        @Override public void render(GuiGraphics graphics, int index, int y, int x, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            CivicTheme.panel(graphics,x,y,rowWidth,rowHeight,hovered);
            if(hovered)inspected=row;
            graphics.fill(x+1,y+1,x+3,y+rowHeight-1,card.accent());
            if(!SocietyCardPresentation.icon(graphics,row.card(),x+8,y+6))
                CivicTheme.icon(graphics,card.icon(),x+7,y+5,18);
            CivicTheme.line(graphics,font,card.category(),x+30,y+4,rowWidth-38,card.accent());
            var rankFont=CivicTypography.rank();
            int rankWidth=card.rank().isEmpty()?0:Math.min(rowWidth/3,rankFont.width(card.rank())+12);
            if(rankWidth>0){
                int rankX=x+rowWidth-rankWidth-6;
                CivicTheme.surface(graphics,rankX,y+15,rankWidth,14,CivicStyle.HEADER,CivicStyle.EDGE);
                CivicTheme.line(graphics,rankFont,card.rank(),rankX+4,y+18,rankWidth-8,CivicTheme.TEXT);
            }
            int titleWidth=rowWidth-37-(rankWidth>0?rankWidth+4:0);
            CivicTheme.heading(graphics,font,card.title(),x+30,y+17,titleWidth,1f,CivicTheme.TEXT);
            if(hovered&&mouseY>=y+4&&mouseY<y+30
                    &&(font.width(card.title())>titleWidth||rankWidth>0&&rankFont.width(card.rank())>rankWidth-8))
                hoveredRowTitle=Component.literal(row.title());
            graphics.fill(x+7,y+30,x+rowWidth-7,y+31,CivicStyle.EDGE);
            int cols=Math.min(actionColumns,Math.max(1,actions.size()));
            int buttonWidth=Math.min(142,(rowWidth-14-4*(cols-1))/cols);
            int buttonRows=(actions.size()+cols-1)/cols;
            // Actions must not depend on the longest description elsewhere
            // in the page. Place them immediately under the record heading.
            for(int i=0;i<actions.size();i++){
                var action=actions.get(i);
                action.setX(x+7+(i%cols)*(buttonWidth+4));
                action.setY(y+DESCRIPTION_TOP+(i/cols)*(ACTION_HEIGHT+4));
                action.setWidth(buttonWidth);action.render(graphics,mouseX,mouseY,partialTick);
            }
            int lineY=y+DESCRIPTION_TOP+buttonRows*(ACTION_HEIGHT+4)+(buttonRows>0?4:0);
            if(buttonRows>0)graphics.fill(x+7,lineY-3,x+rowWidth-7,lineY-2,CivicStyle.EDGE);
            for(int i=0;i<description.size();i++){
                graphics.drawString(font,description.get(i),x+7,lineY,i<emphasizedLines?CivicTheme.TEXT:CivicTheme.MUTED,false);
                lineY+=font.lineHeight+1;
            }
            if(row.card() instanceof WorkProgress work)
                SocietyCardPresentation.progress(graphics,work,x+7,lineY+2,rowWidth-14);
        }
        @Override public List<? extends GuiEventListener> children() { return actions; }
        @Override public List<? extends NarratableEntry> narratables() { return actions; }
    }
}
