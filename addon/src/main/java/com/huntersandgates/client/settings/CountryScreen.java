package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.BorderPolicy;
import com.huntersandgates.country.CountryModel.Relation;
import com.huntersandgates.country.CountryModel.RoadPolicy;
import com.huntersandgates.country.CountryModel.SupplyRegion;
import com.huntersandgates.country.CountryModel.TrafficSide;
import com.huntersandgates.country.CountryServer.*;
import com.huntersandgates.country.network.CountryNetwork;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Native controls for immutable creation geometry, public country views, and authorized administration. */
public final class CountryScreen extends Screen {
    public enum Page {
        OVERVIEW("Overview"), CITIES("City sites"), RANKINGS("Rankings"), RELATIONS("Relations"), POLICY("Names & laws");
        final String label;
        Page(String label) { this.label = label; }
    }
    private static final int PAGE_SIZE = 6;
    private final Screen parent;
    private final Consumer<CountryConfig> creationCommit;
    private final Consumer<Boolean> creationCitiesCommit;
    private CountryConfig baselineConfig;
    private CountryConfig draftConfig;
    private boolean baselinePhysicalCities;
    private boolean draftPhysicalCities;
    private final Map<String, String> creationInputs = new HashMap<>();
    private final Map<Integer, EditDraft> drafts = new HashMap<>();
    private final Map<Integer, RoadDraft> roadDrafts = new HashMap<>();
    private Snapshot snapshot;
    private Page page = Page.OVERVIEW;
    private int selected = -1;
    private int pageIndex;
    private boolean pending;
    private boolean requested;
    private boolean conflict;
    private boolean creationValid = true;
    private long requestId;
    private long requestStarted;
    private String pendingAction = "read";
    private int pendingCountry = -1;
    private String resultStatus = "loading";
    private String message = "Loading countries...";
    private CountryList list;
    private CivicLayout layout;
    private CivicTabs tabs;
    private int selectorY,bodyTop;
    private String directoryQuery = "";
    private int directoryOffset;
    private final List<CivicTheme.CivicButton> directoryButtons = new ArrayList<>();
    private CivicTheme.CivicButton directoryPrev, directoryNext;
    public boolean hasDesktopDirectory() { return layout != null && layout.wide; }
    public boolean hasNationalDashboard() {
        return layout!=null&&layout.wide&&height>=420&&page==Page.OVERVIEW
                &&snapshot!=null&&snapshot.healthy()&&selectedCountry()!=null;
    }
    private Button apply;
    private Button reload;

    private record EditDraft(String name, String capital, BorderPolicy border, boolean migration,
                             boolean aid, long revision) {
        Edit value(int country) { return new Edit(country, name, capital, border, migration, aid); }
    }
    private record RoadDraft(RoadPolicy road, long revision) {}

    private CountryScreen(Screen parent, CountryConfig config, Consumer<CountryConfig> commit) {
        this(parent, config, commit, false, null);
    }

    private CountryScreen(Screen parent, CountryConfig config, Consumer<CountryConfig> commit,
                          boolean physicalCities, Consumer<Boolean> citiesCommit) {
        super(Component.literal("Countries"));
        this.parent = parent;
        this.creationCommit = commit;
        this.creationCitiesCommit = commit != null && citiesCommit != null && LostCitiesIntegration.available() ? citiesCommit : null;
        this.baselineConfig = this.draftConfig = config;
        this.baselinePhysicalCities = this.draftPhysicalCities = creationCitiesCommit != null && physicalCities;
        if (commit != null) {
            resetCreationInputs();
            resultStatus = "draft";
            message = "Choose country boundaries and planned city sites before creating this world.";
        }
    }

    public static CountryScreen forWorld(Screen parent) { return new CountryScreen(parent, null, null); }
    public static CountryScreen forCreation(Screen parent, CountryConfig config, Consumer<CountryConfig> commit) {
        return new CountryScreen(parent, config, commit);
    }
    public static CountryScreen forCreation(Screen parent, CountryConfig config, Consumer<CountryConfig> commit,
                                            boolean physicalCities, Consumer<Boolean> citiesCommit) {
        return new CountryScreen(parent, config, commit, physicalCities, citiesCommit);
    }

    // Read-only observations for the rendered native-widget fixture.
    public boolean isCreationDraft() { return creationCommit != null; }
    public CountryConfig configDraft() { return draftConfig; }
    public boolean physicalCitiesDraft() { return draftPhysicalCities; }
    public boolean physicalCitiesAvailable() { return creationCitiesCommit != null; }
    public Snapshot snapshot() { return snapshot; }
    public boolean pending() { return pending; }
    public String resultStatus() { return resultStatus; }
    public Page page() { return page; }
    public int pageIndex() { return pageIndex; }
    public int selectedCountryId() { return selected; }

    @Override protected void init() {
        font=CivicTypography.body();
        layout = new CivicLayout(width, height, !isCreationDraft(), 61);
        int content = layout.width, left = layout.left;
        int top;
        if(hasNationalDashboard())pageIndex=0;
        directoryButtons.clear(); directoryPrev = directoryNext = null;
        if (isCreationDraft()) {
            bodyTop=48;
            top=bodyTop+4;
        } else {
            tabs=new CivicTabs(left,content,Page.values().length,80);
            selectorY=tabs.bottom()+8;
            bodyTop=selectorY+24;
            for (Page value : Page.values()) {
                var button = CivicTheme.button(Component.literal(value.label), ignored -> {
                    page = value; pageIndex = 0; rebuildWidgets();
                }).bounds(tabs.x(value.ordinal()),tabs.y(value.ordinal()),tabs.width(value.ordinal()),CivicTabs.HEIGHT)
                        .selected(value == page).tab().build();
                button.active = value != page;
                addRenderableWidget(button);
            }
            addCountrySelector(left, content);
            top=bodyTop+4;
        }
        list = null;
        if(hasNationalDashboard()) {
            int x=layout.bodyX+7,w=layout.bodyWidth-14;
            int cell=(w-8)/3, y=layout.bottom-24;
            addDashboardLink("View city sites",Page.CITIES,x,y,cell);
            addDashboardLink("Full rankings",Page.RANKINGS,x+cell+4,y,cell);
            addDashboardLink("View laws",Page.POLICY,x+2*(cell+4),y,w-2*(cell+4));
        }else{
            list=addRenderableWidget(new CountryList(layout.bodyWidth-6,Math.max(32,layout.bottom-top),top));
            list.setX(layout.bodyX+3);populate();
        }
        if (layout.wide) addDirectory();
        int footer = Math.min(510, width - 24), footerLeft = (width - footer) / 2, buttonWidth = (footer - 8) / 3;
        apply = addRenderableWidget(CivicTheme.button(Component.literal(isCreationDraft() ? "Use for this world" : "Apply country changes"),
                ignored -> applyDraft()).bounds(footerLeft, height - 25, buttonWidth, 20).build());
        reload = addRenderableWidget(CivicTheme.button(Component.literal(isCreationDraft() ? "Revert changes" : "Reload current"), ignored -> {
            if (isCreationDraft()) {
                draftConfig = baselineConfig; draftPhysicalCities = baselinePhysicalCities;
                resetCreationInputs(); creationValid = true; resultStatus = "draft";
                message = "Unapplied creation changes reverted."; rebuildWidgets();
            } else CountryClient.read(this);
        }).bounds(footerLeft + buttonWidth + 4, height - 25, buttonWidth, 20).build());
        addRenderableWidget(CivicTheme.button(Component.literal("Done"), ignored -> onClose())
                .bounds(footerLeft + (buttonWidth + 4) * 2, height - 25, buttonWidth, 20).build());
        updateButtons();
        if (!isCreationDraft() && !requested) { requested = true; CountryClient.read(this); }
    }

    private void addDashboardLink(String label,Page target,int x,int y,int w){
        var button=addRenderableWidget(CivicTheme.button(Component.literal(label),ignored->{
            page=target;pageIndex=0;rebuildWidgets();
        }).bounds(x,y,w,18).build());
        button.active=!pending;
    }

    private List<CountryView> directoryMatches() {
        if (snapshot == null || !snapshot.healthy()) return List.of();
        String query = directoryQuery.strip().toLowerCase(Locale.ROOT);
        return snapshot.countries().stream().filter(c -> query.isEmpty()
                || c.name().toLowerCase(Locale.ROOT).contains(query)
                || c.cities().stream().anyMatch(city -> city.name().toLowerCase(Locale.ROOT).contains(query))).toList();
    }

    private void addDirectory() {
        int x = layout.left + 5, w = layout.railWidth - 10;
        var search = new CivicEditBox(font, x, 111, w, 18, Component.literal("Search countries"));
        search.setMaxLength(48); search.setHint(Component.literal("Search countries"));
        search.setValue(directoryQuery); addRenderableWidget(search);
        int count = Math.max(1, (layout.bottom - 157) / 22);
        for (int i = 0; i < count; i++) {
            final int slot = i;
            var button = addRenderableWidget(CivicTheme.button(Component.empty(), ignored -> {
                var matches = directoryMatches();
                int index = directoryOffset + slot;
                if (pending || index < 0 || index >= matches.size()) return;
                selected = matches.get(index).id(); pageIndex = 0; rebuildWidgets();
            }).bounds(x, 133 + i * 22, w, 20).icon(8).build());
            directoryButtons.add(button);
        }
        directoryPrev = addRenderableWidget(CivicTheme.button(Component.literal("Prev"), ignored -> {
            directoryOffset = Math.max(0, directoryOffset - directoryButtons.size()); refreshDirectory();
        }).bounds(x, layout.bottom - 23, (w - 4) / 2, 18).build());
        directoryNext = addRenderableWidget(CivicTheme.button(Component.literal("Next"), ignored -> {
            directoryOffset += directoryButtons.size(); refreshDirectory();
        }).bounds(x + (w - 4) / 2 + 4, layout.bottom - 23, w - (w - 4) / 2 - 4, 18).build());
        search.setResponder(value -> {
            if (value.equals(directoryQuery)) return;
            directoryQuery = value; directoryOffset = 0; refreshDirectory();
        });
        refreshDirectory();
    }
    private void refreshDirectory() {
        var matches = directoryMatches();
        int count = directoryButtons.size();
        if (count == 0) return;
        directoryOffset = Math.min(Math.max(0, directoryOffset), matches.isEmpty() ? 0 : (matches.size()-1)/count*count);
        for (int i = 0; i < count; i++) {
            var button = directoryButtons.get(i); int index = directoryOffset + i;
            button.visible = index < matches.size();
            button.active = button.visible && !pending;
            if (button.visible) {
                var country = matches.get(index);
                button.setMessage(Component.literal(country.name()));
                button.selected = country.id() == selected;
                button.setTooltip(Tooltip.create(Component.literal(country.name()+" • "+country.citizens()+" citizens • "+country.guilds()+" guilds")));
            }
        }
        directoryPrev.active = directoryOffset > 0 && !pending;
        directoryNext.active = directoryOffset + count < matches.size() && !pending;
    }

    private void addCountrySelector(int left, int content) {
        int pagerWidth = 104;
        int selectorWidth = Math.max(80, content - pagerWidth - 8);
        var previous = addRenderableWidget(CivicTheme.button(Component.literal("<"), ignored -> selectRelative(-1))
                .bounds(left, selectorY, 20, 20).build());
        previous.setTooltip(Tooltip.create(Component.literal("Previous country")));
        var country = selectedCountry();
        String name = country == null ? "Countries" : country.name();
        var label = addRenderableWidget(CivicTheme.button(Component.literal(name), ignored -> {
            page = Page.OVERVIEW; pageIndex = 0; rebuildWidgets();
        }).bounds(left + 24, selectorY, selectorWidth - 48, 20).build());
        label.setTooltip(Tooltip.create(Component.literal("Selected country: " + name + ". Open the country overview.")));
        var next = addRenderableWidget(CivicTheme.button(Component.literal(">"), ignored -> selectRelative(1))
                .bounds(left + selectorWidth - 20, selectorY, 20, 20).build());
        next.setTooltip(Tooltip.create(Component.literal("Next country")));
        previous.active = next.active = snapshot != null && snapshot.countries().size() > 1 && !pending;
        label.active = !pending;
        int pagerX = left + content - pagerWidth;
        var back = addRenderableWidget(CivicTheme.button(Component.literal("<"), ignored -> { pageIndex--; rebuildWidgets(); })
                .bounds(pagerX, selectorY, 20, 20).build());
        back.setTooltip(Tooltip.create(Component.literal("Previous page")));
        var forward = addRenderableWidget(CivicTheme.button(Component.literal(">"), ignored -> { pageIndex++; rebuildWidgets(); })
                .bounds(pagerX + pagerWidth - 20, selectorY, 20, 20).build());
        forward.setTooltip(Tooltip.create(Component.literal("Next page")));
        back.active = pageIndex > 0 && !pending;
        forward.active = pageIndex + 1 < pageCount() && !pending;
    }

    private void selectRelative(int delta) {
        if (snapshot == null || snapshot.countries().isEmpty() || pending) return;
        int index = 0;
        for (int i = 0; i < snapshot.countries().size(); i++) if (snapshot.countries().get(i).id() == selected) index = i;
        selected = snapshot.countries().get(Math.floorMod(index + delta, snapshot.countries().size())).id();
        pageIndex = 0;
        rebuildWidgets();
    }

    void waiting(long id, String text, String action, int country) {
        requestId = id; requestStarted = System.nanoTime(); pending = true;
        pendingAction = action; pendingCountry = country; message = text;
        rebuildPreservingScroll();
    }

    void receive(CountryNetwork.Reply reply) {
        if (isCreationDraft() || !pending || reply.requestId() != requestId) return;
        pending = false;
        resultStatus = reply.status(); message = reply.message();
        if (reply.status().equals("conflict")) {
            conflict = true;
            message = "Country rules changed. Your draft is kept; reload current records before applying.";
        } else {
            // A page visit creates a baseline row draft. Do not make an
            // unchanged row stale when another successful operation refreshes
            // the snapshot; actual unsaved edits keep their original revision.
            if (snapshot != null) drafts.entrySet().removeIf(entry -> snapshot.countries().stream()
                    .filter(country -> country.id() == entry.getKey()).findFirst()
                    .map(country -> entry.getValue().value(country.id()).equals(baseline(country))).orElse(false));
            if (snapshot != null) roadDrafts.entrySet().removeIf(entry -> snapshot.countries().stream()
                    .filter(country -> country.id() == entry.getKey()).findFirst()
                    .map(country -> entry.getValue().road().equals(country.road())).orElse(false));
            snapshot = reply.snapshot();
            if (reply.status().equals("loaded")) { drafts.clear(); roadDrafts.clear(); conflict = false; }
            else if (reply.status().equals("applied")) {
                if (pendingAction.equals("edit")) drafts.remove(pendingCountry);
                if (pendingAction.equals("road")) roadDrafts.remove(pendingCountry);
                conflict = false;
            }
            if (selectedCountry() == null && snapshot != null && !snapshot.countries().isEmpty()) {
                int residence = snapshot.player() == null ? -1 : snapshot.player().residence();
                selected = snapshot.countries().stream().anyMatch(country -> country.id() == residence)
                        ? residence : snapshot.countries().getFirst().id();
            }
        }
        pageIndex = Math.min(pageIndex, pageCount() - 1);
        rebuildPreservingScroll();
    }

    private void rebuildPreservingScroll() {
        double scroll = list == null ? 0 : list.getScrollAmount();
        rebuildWidgets();
        if (list != null) list.setScrollAmount(scroll);
    }

    private boolean canAct() { return snapshot != null && snapshot.healthy() && !pending && !conflict; }
    private boolean canEdit() { return canAct() && snapshot.canEdit(); }

    private void applyDraft() {
        if (isCreationDraft()) {
            if (!creationValid || !creationChanged()) return;
            creationCommit.accept(draftConfig);
            if (creationCitiesCommit != null) creationCitiesCommit.accept(draftPhysicalCities);
            baselineConfig = draftConfig; baselinePhysicalCities = draftPhysicalCities; resultStatus = "draft_applied";
            message = creationCitiesCommit == null
                    ? "These country boundaries and city sites will be used for the new world."
                    : "Country settings saved for this new world. Physical cities: " + (draftPhysicalCities ? "On." : "Off.");
            updateButtons();
            return;
        }
        var country = selectedCountry();
        if (country == null || !canEdit()) return;
        var draft = drafts.get(country.id());
        if (draft == null || draft.revision() != snapshot.revision() || !validNames(draft)) return;
        CountryClient.apply(this, draft.revision(), draft.value(country.id()));
    }

    private void updateButtons() {
        if (apply != null) {
            if (isCreationDraft()) apply.active = creationValid && creationChanged();
            else {
                var country = selectedCountry();
                var draft = country == null ? null : drafts.get(country.id());
                apply.active = page == Page.POLICY && canEdit() && draft != null && validNames(draft)
                        && draft.revision() == snapshot.revision() && !draft.value(country.id()).equals(baseline(country));
            }
        }
        if (reload != null) reload.active = !pending && (!isCreationDraft() || !creationValid || creationChanged());
    }

    private boolean creationChanged() {
        return !draftConfig.equals(baselineConfig) || draftPhysicalCities != baselinePhysicalCities;
    }

    @Override public void tick() {
        super.tick();
        if (pending && System.nanoTime() - requestStarted > 15_000_000_000L) {
            pending = false; conflict = true; resultStatus = "timeout";
            message = "No response yet. Reload current country records before retrying.";
            rebuildWidgets();
        }
        updateButtons();
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CivicTheme.background(graphics,width,height);
        String subtitle;
        if (isCreationDraft()) subtitle = "New world setup • boundaries are fixed after generation";
        else if (snapshot == null) subtitle = "Requesting public country records";
        else if (!snapshot.healthy() || snapshot.player() == null) subtitle = "Country records are unavailable";
        else subtitle = "Nationality: " + countryName(snapshot.player().nationality()) + " • Residence: " + countryName(snapshot.player().residence());
        CivicTheme.header(graphics, font, layout.left, 4, layout.width, "COUNTRIES • HUNTERS & GATES", subtitle);
        if(!isCreationDraft())CivicTheme.tabBar(graphics,tabs);
        int top=bodyTop;
        CivicTheme.panel(graphics, layout.bodyX, top, layout.bodyWidth, layout.bottom - top, false);
        if (layout.wide) {
            CivicTheme.panel(graphics, layout.left, top, layout.railWidth, layout.bottom-top, false);
            CivicTheme.line(graphics, font, "COUNTRY DIRECTORY", layout.left+6, top+7, layout.railWidth-12, CivicTheme.BLUE);
            renderCountryInspector(graphics, top);
            if(hasNationalDashboard())renderNationalDashboard(graphics,top);
        }
    }

    private void renderNationalDashboard(GuiGraphics g,int top){
        var c=selectedCountry();if(c==null)return;
        int x=layout.bodyX+6,w=layout.bodyWidth-12,y=top+6;
        CivicTheme.panel(g,x,y,w,65,false);
        CivicTheme.section(g,font,"NATIONAL PROFILE",x,y,w);
        CivicTheme.heading(g,font,c.name(),x+9,y+23,w-18,2f,CivicTheme.TEXT);
        CivicTheme.line(g,font,c.government(),x+9,y+45,w-18,CivicTheme.MUTED);
        CivicTheme.line(g,font,c.association(),x+9,y+55,w-18,CivicTheme.MUTED);
        int statsY=y+70,span=w+4;
        String[] labels={"Citizens","Residents","Guilds","Emergencies"};
        int[] values={c.citizens(),c.residents(),c.guilds(),c.emergencies()};
        int[] types={1,1,0,9};
        for(int i=0;i<4;i++){
            int sx=x+i*span/4,sw=x+(i+1)*span/4-4-sx;
            CivicTheme.metric(g,font,sx,statsY,sw,39,labels[i],String.format(Locale.ROOT,"%,d",values[i]),types[i],
                    i==3&&values[i]>0?0xffffaa75:CivicTheme.TEXT);
        }
        int midY=statsY+45, midH=layout.bottom-midY-30;
        int leftW=(w-5)/2,rightX=x+leftW+5,rightW=w-leftW-5;
        CivicTheme.panel(g,x,midY,leftW,midH,false);
        CivicTheme.panel(g,rightX,midY,rightW,midH,false);
        CivicTheme.section(g,font,"CAPITAL & SETTLEMENTS",x,midY,leftW);
        CivicTheme.section(g,font,"NATIONAL RANKINGS",rightX,midY,rightW);
        int yy=midY+21,end=midY+midH-7;
        for(var city:c.cities().stream().sorted(java.util.Comparator.comparing(CityView::capital).reversed()).toList()){
            if(yy+22>end)break;
            CivicTheme.icon(g,2,x+7,yy,12);
            CivicTheme.line(g,font,city.name(),x+23,yy+1,leftW-30,city.capital()?CivicTheme.GOLD:CivicTheme.TEXT);
            CivicTheme.line(g,font,(city.capital()?"Capital • ":"Site • ")+"X "+city.x()+" / Z "+city.z(),x+23,yy+12,leftW-30,CivicTheme.MUTED);
            g.fill(x+7,yy+23,x+leftW-7,yy+24,0xff29465b);yy+=27;
        }
        if(c.cities().isEmpty()&&yy+9<=end)CivicTheme.line(g,font,"No recorded city sites",x+7,yy,leftW-14,CivicTheme.MUTED);
        yy=midY+21;int i=0;
        for(var row:c.rankings()){
            if(yy+22>end||i>=5)break;i++;
            CivicTheme.line(g,font,"#"+i,rightX+7,yy+1,22,CountryPresentation.positionColor(i));
            CivicTheme.line(g,font,row.name(),rightX+30,yy+1,rightW-37,CivicTheme.TEXT);
            CivicTheme.line(g,font,row.rank()+" • Lv "+row.level()+" • "+(row.guild().isBlank()?"Independent":row.guild()),rightX+30,yy+12,rightW-37,CivicTheme.MUTED);
            g.fill(rightX+7,yy+23,rightX+rightW-7,yy+24,0xff29465b);yy+=27;
        }
        if(c.rankings().isEmpty()&&yy+12<=end)CivicTheme.wrap(g,font,"No publicly registered hunters yet.",rightX+7,yy,rightW-14,Math.max(1,(end-yy)/11),CivicTheme.MUTED);
    }

    private void renderCountryInspector(GuiGraphics g, int top) {
        int x = layout.detailX, w = layout.detailWidth, h = layout.bottom-top;
        CivicTheme.panel(g,x,top,w,h,false);
        var country=selectedCountry();
        CivicTheme.section(g,font,"NATIONAL RECORD",x,top,w);
        if(country==null){CivicTheme.wrap(g,font,"Select a country to inspect its public record.",x+7,top+24,w-14,4,CivicTheme.MUTED);return;}
        CivicTheme.heading(g,font,country.name(),x+7,top+22,w-14,1f,CivicTheme.TEXT);
        CivicTheme.line(g,font,country.cities().stream().filter(CityView::capital).map(CityView::name).findFirst().orElse("Capital not recorded"),x+7,top+34,w-14,CivicTheme.GOLD);
        CivicTheme.line(g,font,country.government(),x+7,top+46,w-14,CivicTheme.MUTED);
        CivicTheme.line(g,font,country.citizens()+" citizens  •  "+country.residents()+" residents",x+7,top+61,w-14,CivicTheme.TEXT);
        CivicTheme.line(g,font,country.guilds()+" guilds  •  "+country.emergencies()+" emergencies",x+7,top+73,w-14,CivicTheme.MUTED);
        CivicTheme.line(g,font,"REGIONAL MAP",x+7,top+91,w-14,CivicTheme.BLUE);
        int mapY=top+104,mapH=Math.min(118,layout.bottom-mapY-35);
        if(mapH>=28) {
            renderRegionMap(g,x+7,mapY,w-14,mapH,country);
            CivicTheme.line(g,font,"Recorded boundaries • planned sites",x+7,mapY+mapH+4,w-14,CivicTheme.MUTED);
        }
        int relationY=mapY+Math.max(0,mapH)+22;
        if(relationY+34<layout.bottom-16){
            CivicTheme.line(g,font,"DIPLOMATIC RELATIONS",x+7,relationY,w-14,CivicTheme.BLUE);
            relationY+=15;
            for(var other:otherCountries()){
                if(relationY+12>=layout.bottom-18)break;
                String state=words(relation(country.id(),other.id()));
                int stateW=Math.min(w/2,font.width(state)+8);
                CivicTheme.line(g,font,other.name(),x+7,relationY,w-stateW-17,CivicTheme.TEXT);
                CivicTheme.line(g,font,state,x+w-stateW-6,relationY,stateW,CountryPresentation.relationColor(relation(country.id(),other.id())));
                relationY+=15;
            }
        }
        CivicTheme.line(g,font,"Borders: "+words(country.border())+" • "+(country.migrationAllowed()?"Migration on":"Migration off"),
                x+7,layout.bottom-15,w-14,CivicTheme.TEXT);
    }
    private void renderRegionMap(GuiGraphics g,int x,int y,int w,int h,CountryView selectedCountry) {
        if(snapshot==null||snapshot.countries().isEmpty()||w<10||h<10)return;
        g.fill(x,y,x+w,y+h,0xff071321);
        var countries=snapshot.countries();
        long minX=countries.stream().mapToLong(CountryView::minX).min().orElse(0);
        long minZ=countries.stream().mapToLong(CountryView::minZ).min().orElse(0);
        long maxX=countries.stream().mapToLong(CountryView::maxX).max().orElse(minX+1);
        long maxZ=countries.stream().mapToLong(CountryView::maxZ).max().orElse(minZ+1);
        double scale=Math.min((w-8d)/Math.max(1,maxX-minX),(h-8d)/Math.max(1,maxZ-minZ));
        int ox=x+(int)((w-(maxX-minX)*scale)/2), oy=y+(int)((h-(maxZ-minZ)*scale)/2);
        for(var c:countries) {
            int a=ox+(int)((c.minX()-minX)*scale), b=oy+(int)((c.minZ()-minZ)*scale);
            int r=Math.max(a+1,ox+(int)((c.maxX()-minX)*scale)), d=Math.max(b+1,oy+(int)((c.maxZ()-minZ)*scale));
            boolean chosen=c.id()==selectedCountry.id();
            g.fill(a,b,r,d,chosen?0xff87d8ff:0xff456682);
            if(r-a>2&&d-b>2)g.fill(a+1,b+1,r-1,d-1,chosen?0xff195a87:0xff1a3046);
            if(chosen) for(var city:c.cities()) {
                int cx=Math.max(a,Math.min(r-1,ox+(int)((city.x()-minX)*scale)));
                int cz=Math.max(b,Math.min(d-1,oy+(int)((city.z()-minZ)*scale)));
                g.fill(Math.max(a,cx-1),Math.max(b,cz-1),Math.min(r,cx+2),Math.min(d,cz+2),city.capital()?CivicTheme.GOLD:CivicTheme.TEXT);
            }
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!isCreationDraft()) {
            graphics.drawCenteredString(font, (pageIndex + 1) + "/" + pageCount(), layout.left + layout.width - 52, selectorY+6, CivicTheme.MUTED);
        }
        String status = message;
        // The wide dashboard has no overview list to carry its World status row.
        // Keep the saved physical-city notice visible in the existing status area.
        if (!pending && !conflict && hasNationalDashboard() && resultStatus.equals("loaded") && !snapshot.notice().isBlank())
            status = snapshot.notice();
        var country = selectedCountry();
        var draft = country == null ? null : drafts.get(country.id());
        if (!pending && draft != null && snapshot != null && draft.revision() != snapshot.revision())
            status = "Your saved draft uses an earlier revision. Reload current records before applying.";
        else if (!pending && page == Page.POLICY && draft != null && !validNames(draft))
            status = "Country and capital names need 1–48 visible characters.";
        var lines = font.split(Component.literal(status == null ? "" : status), width - 24);
        for (int i = 0; i < Math.min(2, lines.size()); i++) graphics.drawString(font, lines.get(i), 12,
                height - 52 + i * 10, conflict || resultStatus.equals("invalid") || resultStatus.equals("denied") ? 0xFFC477 : 0xB7C5D6, false);
    }

    private void populate() {
        if (list == null) return;
        list.clearRows();
        if (isCreationDraft()) { populateCreation(); return; }
        if (snapshot == null) {
            list.row(new InfoRow("Loading the world", "The server supplies countries, public rankings and your permissions.")); return;
        }
        if (!snapshot.healthy()) { list.row(new InfoRow("Country records unavailable", snapshot.notice())); return; }
        var country = selectedCountry();
        if (page == Page.OVERVIEW) {
            if (pageIndex == 0) list.row(new InfoRow("Countries and city sites",
                    "Country records show boundaries and registered city sites. Physical buildings depend on the options chosen when this world was created."));
            for (var row : pageSlice(snapshot.countries())) list.row(new CountryRow(row));
            if (pageIndex == 0 && !snapshot.notice().isBlank()) list.row(new InfoRow("World status", snapshot.notice()));
            return;
        }
        if (country == null) { list.row(new InfoRow("No country selected", "Choose a country from Overview.")); return; }
        switch (page) {
            case CITIES -> {
                if (pageIndex == 0) list.row(new InfoRow("Planned sites and residence",
                        "A residence request changes your administrative address. It does not teleport you or change your nationality. No guild is required."));
                for (var city : pageSlice(country.cities())) list.row(new CityRow(country, city));
            }
            case RANKINGS -> {
                if (pageIndex == 0) list.row(new InfoRow("National hunter ranking", "Public registered ranks are shown. Private potential and unregistered strength are not published."));
                var rows = pageSlice(country.rankings());
                for (int i = 0; i < rows.size(); i++) {
                    var row = rows.get(i);
                    list.row(new RankingRow(pageIndex*PAGE_SIZE+i+1,row));
                }
                if (country.rankings().isEmpty()) list.row(new InfoRow("No ranked hunters yet", "Registered native hunters appear as the society records them."));
            }
            case RELATIONS -> {
                if (pageIndex == 0) list.row(new InfoRow("International relations", "The world owner may change relations. Borders and migration laws still apply to each residence request."));
                for (var other : pageSlice(otherCountries())) list.row(new RelationRow(country, other));
                if (snapshot.countries().size() == 1) list.row(new InfoRow("One country", "There are no international relations to configure."));
            }
            case POLICY -> populatePolicy(country);
            default -> {}
        }
    }

    private void populateCreation() {
        list.row(new NumberRow("Countries", "count", 1, 32,
                "Number of persistent countries in this world (1–32)."));
        list.row(new NumberRow("Country size in blocks", "size", 1024, 65536,
                "Country side length: 1,024–65,536 blocks. Boundaries remain fixed after generation."));
        list.row(new NumberRow("Regional city sites per country", "cities", 0, 8,
                "Each country also has one capital. Choose 0–8 additional planned sites."));
        list.row(new PhysicalCitiesRow());
        list.row(new InfoRow("City sites and buildings", physicalCitiesAvailable()
                ? "New cities use nearby suitable land. Sites without a suitable location keep their country records but remain unbuilt."
                : "Country boundaries and city sites remain available. This setup does not include physical city generation."));
        list.row(new InfoRow("Borders and migration", "Laws govern registration and travel permissions, not invisible walls. Countries do not make NPCs hostile to every foreigner."));
    }

    private void populatePolicy(CountryView country) {
        list.row(new InfoRow(snapshot.canEdit() ? "World-owner country settings" : "Public country laws",
                snapshot.canEdit() ? "Rename the country or capital and edit its laws. Geometry is fixed; changes apply only after Apply country changes."
                        : "Only the singleplayer world owner can edit these laws. Your own residence requests are available under City sites."));
        list.row(new NamesRow(country));
        list.row(new LawsRow(country));
        list.row(new RoadSideRow(country));
        list.row(new RoadRegionRow(country));
        list.row(new RoadImportsRow(country));
        list.row(new RoadApplyRow(country));
        list.row(new InfoRow(country.government(), country.association()));
        list.row(new InfoRow("Fixed boundaries", "X " + country.minX() + " to " + country.maxX()
                + " • Z " + country.minZ() + " to " + country.maxZ() + " • " + country.cities().size() + " planned city sites"));
    }

    private CountryView selectedCountry() {
        if (snapshot == null) return null;
        return snapshot.countries().stream().filter(country -> country.id() == selected).findFirst().orElse(null);
    }
    private String countryName(int id) {
        return snapshot.countries().stream().filter(country -> country.id() == id).map(CountryView::name).findFirst().orElse("Unknown");
    }
    private List<CountryView> otherCountries() {
        return snapshot == null ? List.of() : snapshot.countries().stream().filter(country -> country.id() != selected).toList();
    }
    private int pageCount() {
        if (snapshot == null || hasNationalDashboard()) return 1;
        var country = selectedCountry();
        int size = switch (page) {
            case OVERVIEW -> snapshot.countries().size();
            case CITIES -> country == null ? 0 : country.cities().size();
            case RANKINGS -> country == null ? 0 : country.rankings().size();
            case RELATIONS -> Math.max(0, snapshot.countries().size() - 1);
            case POLICY -> 0;
        };
        return Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE);
    }
    private <T> List<T> pageSlice(List<T> values) {
        int from = Math.min(values.size(), pageIndex * PAGE_SIZE);
        return values.subList(from, Math.min(values.size(), from + PAGE_SIZE));
    }
    private Relation relation(int first, int second) {
        return snapshot.relations().stream().filter(value -> value.first() == first && value.second() == second
                || value.first() == second && value.second() == first).map(RelationView::relation).findFirst().orElse(Relation.NEUTRAL);
    }
    private Edit baseline(CountryView country) {
        String capital = country.cities().stream().filter(CityView::capital).map(CityView::name).findFirst().orElse("");
        return new Edit(country.id(), country.name(), capital, country.border(), country.migrationAllowed(), country.internationalAid());
    }
    private EditDraft editDraft(CountryView country) {
        return drafts.computeIfAbsent(country.id(), ignored -> {
            var value = baseline(country);
            return new EditDraft(value.name(), value.capitalName(), value.border(), value.migrationAllowed(), value.internationalAid(), snapshot.revision());
        });
    }
    private void changeDraft(CountryView country, EditDraft value) { drafts.put(country.id(), value); updateButtons(); }
    private RoadDraft roadDraft(CountryView country) {
        return roadDrafts.computeIfAbsent(country.id(), ignored -> new RoadDraft(country.road(), snapshot.revision()));
    }
    private void changeRoadDraft(CountryView country, RoadPolicy road) {
        var old = roadDraft(country);
        roadDrafts.put(country.id(), new RoadDraft(road, old.revision()));
        rebuildPreservingScroll();
    }
    private void applyRoadDraft(CountryView country) {
        var draft = roadDraft(country);
        if (!canEdit() || draft.revision() != snapshot.revision() || draft.road().equals(country.road())) return;
        CountryClient.applyRoad(this, draft.revision(), new RoadEdit(country.id(), draft.road()));
    }
    private static boolean validNames(EditDraft draft) { return validName(draft.name()) && validName(draft.capital()); }
    private static boolean validName(String value) {
        return value != null && !value.isBlank() && value.length() <= 48 && value.codePoints().noneMatch(Character::isISOControl);
    }
    private static String words(Enum<?> value) {
        String text = value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
    private static <T extends Enum<T>> T next(T current, T[] values) { return values[(current.ordinal() + 1) % values.length]; }

    private void resetCreationInputs() {
        creationInputs.put("count", Integer.toString(draftConfig.countryCount()));
        creationInputs.put("size", Integer.toString(draftConfig.countrySize()));
        creationInputs.put("cities", Integer.toString(draftConfig.regionalCities()));
    }
    private void creationInput(String key, String value) {
        creationInputs.put(key, value);
        try {
            draftConfig = new CountryConfig(Integer.parseInt(creationInputs.get("count")),
                    Integer.parseInt(creationInputs.get("size")), Integer.parseInt(creationInputs.get("cities")));
            creationValid = true;
        } catch (IllegalArgumentException invalid) { creationValid = false; }
        updateButtons();
    }

    private final class CountryList extends ContainerObjectSelectionList<Row> {
        CountryList(int width, int height, int top) { super(Minecraft.getInstance(), width, height, top, 60); }
        @Override public int getRowWidth() { return getWidth() - 12; }
        @Override protected int getScrollbarPosition() { return getX() + getWidth() - 6; }
        void row(Row row) { addEntry(row); }
        void clearRows() { clearEntries(); }
    }

    private abstract class Row extends ContainerObjectSelectionList.Entry<Row> {
        final String name;
        final List<AbstractWidget> widgets = new ArrayList<>();
        Row(String name) { this.name = name; }
        abstract String detail();
        Button button(String label, String hint, Runnable action, boolean active) {
            var button = CivicTheme.button(Component.literal(label), ignored -> action.run()).bounds(0, 0, 100, 20).build();
            button.active = active; button.setTooltip(Tooltip.create(Component.literal(hint))); widgets.add(button); return button;
        }
        EditBox text(String label, String value, Consumer<String> change, boolean active) {
            var box = new CivicEditBox(font, 0, 0, 100, 20, Component.literal(label));
            box.setMaxLength(48); box.setValue(value); box.setHint(Component.literal(label));
            box.setFilter(input -> input.codePoints().noneMatch(Character::isISOControl));
            box.setResponder(change); box.active = active;
            box.setTooltip(Tooltip.create(Component.literal(label + ": 1–48 visible characters")));
            widgets.add(box); return box;
        }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            boolean chosen = this instanceof CountryRow row && row.country.id() == selected;
            CivicTheme.panel(graphics,left,top,rowWidth,rowHeight,chosen || hovered);
            int inner=left+7, usable=rowWidth-14;
            boolean side=widgets.size()==1 && widgets.getFirst() instanceof Button && usable>=245;
            int titleWidth=side?usable-132:usable;
            int icon=this instanceof CountryRow?8:this instanceof CityRow?2:this instanceof RelationRow?5:-1;
            int accent=this instanceof RelationRow relationRow?CountryPresentation.relationColor(relationRow.current)
                    :this instanceof CityRow cityRow&&cityRow.city.capital()?CivicTheme.GOLD:CivicTheme.BLUE;
            if(icon>=0){
                graphics.fill(left+1,top+1,left+3,top+rowHeight-1,accent);
                if(titleWidth>=70){CivicTheme.icon(graphics,icon,inner,top+4,12);inner+=16;titleWidth-=16;}
            }
            CivicTheme.line(graphics,font,name,inner,top+6,titleWidth,CivicTheme.TEXT);
            if(side){
                var widget=widgets.getFirst();widget.setX(left+rowWidth-131);widget.setY(top+5);widget.setWidth(124);
                widget.render(graphics,mouseX,mouseY,partialTick);
                CivicTheme.wrap(graphics,font,detail(),left+7,top+30,usable,2,CivicTheme.MUTED);
            } else {
                int column = (usable - Math.max(0, widgets.size() - 1) * 6) / Math.max(1, widgets.size());
                for (int i = 0; i < widgets.size(); i++) {
                    var widget = widgets.get(i); widget.setX(left+7 + i * (column + 6)); widget.setY(top + 17); widget.setWidth(column);
                    widget.render(graphics, mouseX, mouseY, partialTick);
                }
                CivicTheme.line(graphics,font,detail(),left+7,top+43,usable,CivicTheme.MUTED);
            }
        }
        @Override public List<? extends GuiEventListener> children() { return widgets; }
        @Override public List<? extends NarratableEntry> narratables() { return widgets; }
    }

    private final class InfoRow extends Row {
        final String information;
        InfoRow(String title, String information) { super(title); this.information = information; }
        @Override String detail() { return information; }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            CivicTheme.panel(graphics,left,top,rowWidth,rowHeight,hovered);
            boolean rank=name.startsWith("#");
            int accent=rank && (name.startsWith("#1 ")||name.startsWith("#2 ")||name.startsWith("#3 ")) ? CivicTheme.GOLD : CivicTheme.BLUE;
            if(rank)CivicTheme.icon(graphics,1,left+7,top+6,12);
            CivicTheme.line(graphics,font,name,left+(rank?23:7),top+6,rowWidth-(rank?30:14),accent);
            CivicTheme.wrap(graphics,font,information,left+7,top+19,rowWidth-14,3,CivicTheme.MUTED);
        }
    }

    /** Ranked position, registered rank, guild and existing public level remain distinct fields. */
    private final class RankingRow extends Row {
        private final int position;
        private final RankView hunter;
        RankingRow(int position,RankView hunter){super(hunter.name());this.position=position;this.hunter=hunter;}
        @Override String detail(){return "Registered "+hunter.rank()+" • Level "+hunter.level()+" • "+CountryPresentation.guild(hunter.guild());}
        @Override public void render(GuiGraphics g,int index,int top,int left,int rowWidth,int rowHeight,
                                     int mouseX,int mouseY,boolean hovered,float partialTick){
            CivicTheme.panel(g,left,top,rowWidth,rowHeight,hovered);
            int color=CountryPresentation.positionColor(position);
            int positionWidth=Math.max(28,font.width("#"+position)+10);
            CivicTheme.surface(g,left+6,top+6,positionWidth,22,CivicStyle.HEADER,color);
            CivicTheme.line(g,font,"#"+position,left+10,top+13,positionWidth-8,color);
            int textX=left+positionWidth+12;
            int textW=rowWidth-positionWidth-19;
            CivicTheme.heading(g,font,hunter.name(),textX,top+7,textW,1f,CivicTheme.TEXT);
            CivicTheme.line(g,font,"REGISTERED RANK: "+hunter.rank(),textX,top+19,textW,CivicTheme.BLUE);
            g.fill(left+6,top+32,left+rowWidth-6,top+33,CivicStyle.EDGE);
            CivicTheme.wrap(g,font,"Level "+hunter.level()+" • "+CountryPresentation.guild(hunter.guild()),left+7,top+37,rowWidth-14,2,CivicTheme.MUTED);
            if(hovered&&(font.width(hunter.name())>textW||font.width(detail())>rowWidth-14))
                g.renderTooltip(font,font.split(Component.literal(hunter.name()+" — "+detail()),Math.max(120,width-40)),mouseX,mouseY);
        }
    }

    private final class NumberRow extends Row {
        final String information;
        NumberRow(String name, String key, int min, int max, String information) {
            super(name); this.information = information;
            var field = new CivicEditBox(font, 0, 0, 100, 20, Component.literal(name));
            field.setMaxLength(5);
            field.setFilter(text -> text.matches("[0-9]{0,5}") && (text.isEmpty() || Integer.parseInt(text) <= max));
            field.setValue(creationInputs.get(key)); field.setHint(Component.literal(Integer.toString(min)));
            field.setTooltip(Tooltip.create(Component.literal(information)));
            field.setResponder(value -> creationInput(key, value)); widgets.add(field);
        }
        @Override String detail() { return information; }
    }

    private final class PhysicalCitiesRow extends Row {
        PhysicalCitiesRow() {
            super("Physical cities");
            button("Physical cities: " + (draftPhysicalCities ? "On" : "Off"), physicalCitiesAvailable()
                    ? "Build modern cities at the planned sites in this new world. Apply your choices with Use for this world."
                    : "Physical city generation is unavailable in this setup.", () -> {
                draftPhysicalCities = !draftPhysicalCities;
                resultStatus = "draft";
                message = "Use for this world applies your country and city choices.";
                rebuildPreservingScroll();
            }, physicalCitiesAvailable());
        }
        @Override String detail() {
            return physicalCitiesAvailable() ? "Build modern cities at the planned sites. New worlds only."
                    : "Physical city generation is unavailable in this setup.";
        }
    }

    private final class CountryRow extends Row {
        final CountryView country;
        CountryRow(CountryView country) {
            super(country.name()); this.country = country;
            button("View " + country.name(), country.government() + " • " + country.association(), () -> {
                selected = country.id(); page = Page.CITIES; pageIndex = 0; rebuildWidgets();
            }, !pending);
        }
        @Override String detail() {
            return country.citizens() + " citizens • " + country.residents() + " residents • " + country.guilds()
                    + " guilds • " + country.emergencies() + " emergencies";
        }
    }

    private final class CityRow extends Row {
        final CountryView country;
        final CityView city;
        CityRow(CountryView country, CityView city) {
            super(city.name() + (city.capital() ? " • Capital" : "")); this.country = country; this.city = city;
            boolean current = snapshot.player() != null && snapshot.player().residence() == country.id() && snapshot.player().city() == city.id();
            button(current ? "Current residence" : "Request residence", "Administrative migration only: no teleport, nationality change or guild requirement.",
                    () -> CountryClient.migrate(CountryScreen.this, snapshot.revision(), country.id(), city.id()), canAct() && snapshot.player() != null && !current);
        }
        @Override String detail() { return "Planned site: X " + city.x() + " • Z " + city.z() + " • Radius " + city.radius() + " blocks"; }
    }

    private final class RelationRow extends Row {
        final CountryView other;
        final Relation current;
        RelationRow(CountryView country, CountryView other) {
            super(other.name()); this.other = other;
            current = relation(country.id(), other.id());
            button(words(current), "Change relation with " + other.name() + "; requires the world owner.",
                    () -> CountryClient.diplomacy(CountryScreen.this, snapshot.revision(), country.id(), other.id(), next(current, Relation.values())), canEdit());
        }
        @Override String detail() { return "Borders: " + words(other.border()) + " • Migration: " + (other.migrationAllowed() ? "Allowed" : "Closed")
                + " • International aid: " + (other.internationalAid() ? "On" : "Off"); }
    }

    private final class NamesRow extends Row {
        NamesRow(CountryView country) {
            super("Country and capital names");
            var initial = editDraft(country);
            text("Country name", initial.name(), value -> {
                var old = editDraft(country); changeDraft(country, new EditDraft(value, old.capital(), old.border(), old.migration(), old.aid(), old.revision()));
            }, canEdit());
            text("Capital name", initial.capital(), value -> {
                var old = editDraft(country); changeDraft(country, new EditDraft(old.name(), value, old.border(), old.migration(), old.aid(), old.revision()));
            }, canEdit());
        }
        @Override String detail() { return "Names are public; changing them keeps country and city identity."; }
    }

    private final class LawsRow extends Row {
        LawsRow(CountryView country) {
            super("Borders, migration and international aid");
            var initial = editDraft(country);
            button("Borders: " + words(initial.border()), "Registration/travel permissions; this does not create an invisible wall.", () -> {
                var old = editDraft(country); changeDraft(country, new EditDraft(old.name(), old.capital(), next(old.border(), BorderPolicy.values()), old.migration(), old.aid(), old.revision()));
                rebuildPreservingScroll();
            }, canEdit());
            button("Migration: " + (initial.migration() ? "On" : "Off"), "Controls new administrative residence requests.", () -> {
                var old = editDraft(country); changeDraft(country, new EditDraft(old.name(), old.capital(), old.border(), !old.migration(), old.aid(), old.revision()));
                rebuildPreservingScroll();
            }, canEdit());
            button("Aid: " + (initial.aid() ? "On" : "Off"), "Participation in international emergency assistance.", () -> {
                var old = editDraft(country); changeDraft(country, new EditDraft(old.name(), old.capital(), old.border(), old.migration(), !old.aid(), old.revision()));
                rebuildPreservingScroll();
            }, canEdit());
        }
        @Override String detail() { return "All law changes are checked by the server when applied."; }
    }

    private final class RoadSideRow extends Row {
        RoadSideRow(CountryView country) {
            super("Traffic side");
            button(CountryPresentation.trafficSide(roadDraft(country).road().trafficSide()),
                    "Choose the side explicitly; it is never inferred from the country's name.", () -> {
                        var road = roadDraft(country).road();
                        changeRoadDraft(country, new RoadPolicy(next(road.trafficSide(), TrafficSide.values()), road.supplyRegion(), road.importsAllowed()));
                    }, canEdit());
        }
        @Override String detail() { return "Regional vehicle selection requires an explicit Left or Right policy."; }
    }
    private final class RoadRegionRow extends Row {
        RoadRegionRow(CountryView country) {
            super("Vehicle supply region");
            button(CountryPresentation.supplyRegion(roadDraft(country).road().supplyRegion()),
                    "Choose the preferred supplier region for new vehicles.", () -> {
                        var road = roadDraft(country).road();
                        changeRoadDraft(country, new RoadPolicy(road.trafficSide(), next(road.supplyRegion(), SupplyRegion.values()), road.importsAllowed()));
                    }, canEdit());
        }
        @Override String detail() { return "A supplier preference for new acquisitions. Existing registered vehicles retain their original models."; }
    }
    private final class RoadImportsRow extends Row {
        RoadImportsRow(CountryView country) {
            super("Vehicle imports");
            button(roadDraft(country).road().importsAllowed() ? "Imports allowed" : "Regional supply",
                    "Allow qualified stock from outside the selected supplier region; border rules still apply.", () -> {
                        var road = roadDraft(country).road();
                        changeRoadDraft(country, new RoadPolicy(road.trafficSide(), road.supplyRegion(), !road.importsAllowed()));
                    }, canEdit());
        }
        @Override String detail() { return "Qualified vehicles from other supplier regions may be acquired through available paid stock."; }
    }
    private final class RoadApplyRow extends Row {
        private final CountryView country;
        RoadApplyRow(CountryView country) {
            super("Save road policy"); this.country = country;
            var draft = roadDraft(country);
            button("Apply road policy", "Apply these road settings for the selected country.", () -> applyRoadDraft(country),
                    canEdit() && draft.revision() == snapshot.revision() && !draft.road().equals(country.road()));
        }
        @Override String detail() {
            return roadDraft(country).revision() != snapshot.revision()
                    ? "This road draft is out of date. Reload current records before applying."
                    : "Active road trips must finish before a change is accepted. Names and other laws are saved separately.";
        }
    }
}
