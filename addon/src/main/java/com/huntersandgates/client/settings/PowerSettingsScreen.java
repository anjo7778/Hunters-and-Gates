package com.huntersandgates.client.settings;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicy.*;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.policy.network.PowerPolicyNetwork;
import com.huntersandgates.policy.network.PowerPolicyNetwork.FamilyInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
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
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

/** Native, paged editor. A local draft never changes a running world's rules. */
public final class PowerSettingsScreen extends Screen {
    public enum Page {
        AVAILABILITY("Power availability", "Saved holdings stay. Unique limits apply to new claims."),
        AWAKENING("Awakening odds", "NPC class filters base odds. Empty pools grant no power."),
        MASTERY("NPC mastery", "Ability mastery is separate from hunter rank and potential.");
        final String title, description;
        Page(String title, String description) { this.title = title; this.description = description; }
    }

    private final Screen parent;
    private final Consumer<PowerPolicy> creationCommit;
    private PowerPolicy baseline;
    private PowerPolicy draft;
    private List<FamilyInfo> catalog;
    private Map<String, Integer> holders = Map.of();
    private long revision = -1;
    private long requestId;
    private long requestStarted;
    private boolean pending;
    private boolean requested;
    private boolean canEdit;
    private boolean conflict;
    private boolean legacyUniqueBlocked;
    private String message = "Loading current world settings...";
    private String resultStatus = "loading";
    private String notice = "";
    private Page page = Page.AVAILABILITY;
    private boolean familyOdds;
    private boolean showPlanned = true;
    private String query = "";
    private RuleList list;
    private Button apply;
    private Button reload;
    private Button countries;
    private SettingsLayout layout;
    private String category = "";
    private String selectedFamily = "sans";
    private int visibleFamilies;
    private double returnScroll = -1;
    private Button categoryButton, inspectorAccess, inspectorMastery, inspectorCap, inspectorNpc;
    private PowerPolicy oddsPolicy;
    private Map<String, Double> playerOdds = Map.of(), npcOdds = Map.of();
    private static final int TEXT=CivicTheme.TEXT, MUTED=CivicTheme.MUTED, BLUE=CivicTheme.BLUE;
    private static final int GOLD=CivicTheme.GOLD, EDGE=CivicStyle.EDGE;

    private PowerSettingsScreen(Screen parent, PowerPolicy initial, Consumer<PowerPolicy> creationCommit) {
        super(Component.literal(PowerSettingsClient.ENTRY_LABEL));
        this.parent = parent;
        this.creationCommit = creationCommit;
        this.baseline = initial;
        this.draft = initial;
        this.catalog = PowerPolicyNetwork.catalog();
        this.canEdit = creationCommit != null;
        if (creationCommit != null) {
            message = "Choose settings, then use them for this new world.";
            resultStatus = "draft";
        }
    }

    public static PowerSettingsScreen forWorld(Screen parent) { return new PowerSettingsScreen(parent, null, null); }
    public static PowerSettingsScreen forCreation(Screen parent, PowerPolicy initial, Consumer<PowerPolicy> commit) {
        return new PowerSettingsScreen(parent, initial, commit);
    }

    // Read-only observations also used by the rendered native-widget fixture.
    public PowerPolicy draft() { return draft; }
    public long revision() { return revision; }
    public boolean pending() { return pending; }
    public String resultStatus() { return resultStatus; }
    public Page page() { return page; }
    public boolean isCreationDraft() { return creationCommit != null; }

    @Override
    protected void init() {
        font=CivicTypography.body();
        layout = new SettingsLayout(width, height, isCreationDraft(), legacyUniqueBlocked);
        list = null;
        apply = reload = countries = null;
        categoryButton = inspectorAccess = inspectorMastery = inspectorCap = inspectorNpc = null;
        for (Page choice : Page.values()) {
            ChromeButton button = navigation(choice.title, choice.ordinal(), () -> {
                page = choice; query = ""; category = ""; rebuildWidgets();
            });
            button.selected = choice == page;
            button.active = choice != page;
        }
        countries = navigation(CountryClient.ENTRY_LABEL, 3, () -> {
            if (isCreationDraft() && parent instanceof CreateWorldScreen world) CountryClient.openCreation(this, world);
            else CountryClient.openWorld(this);
        });
        if (!isCreationDraft()) {
            navigation("Hunter society", 4, () -> SocietyClient.open(this));
            navigation("Controls", 5, () -> minecraft.setScreen(new com.huntersandgates.client.controls.ControlReviewScreen(this)));
        }
        int x = layout.bodyX + 7, inner = layout.bodyWidth - 14;
        int filterWidth = Math.min(116, Math.max(68, inner / 3));
        String viewLabel = page == Page.AWAKENING ? (familyOdds ? "Family weights" : "Rarity pools")
                : showPlanned ? "All families" : "Implemented only";
        addRenderableWidget(new ChromeButton(viewLabel, () -> {
            if (page == Page.AWAKENING) familyOdds = !familyOdds; else showPlanned = !showPlanned;
            rebuildWidgets();
        }, x, layout.filterY, filterWidth, 20));
        categoryButton = addRenderableWidget(new ChromeButton(category.isEmpty() ? "All categories" : wordsCategory(category),
                this::pickCategory, x + inner - filterWidth, layout.filterY, filterWidth, 20));
        ((ChromeButton) categoryButton).dropdown = true;
        categoryButton.active = browsing() && !pending;
        categoryButton.setTooltip(Tooltip.create(Component.literal("Choose a category. Search also matches category names.")));
        var search = new CivicEditBox(font, x + filterWidth + 4, layout.filterY + 1,
                Math.max(1, inner - 2 * filterWidth - 8), 18, Component.literal("Find family or category"));
        search.setMaxLength(80);
        search.setHint(Component.literal("Search families"));
        search.setValue(query);
        search.active = browsing();
        search.setTooltip(Tooltip.create(Component.literal("Find family or category by name, ID or category")));
        search.setResponder(value -> { query = value; if (list != null) list.setScrollAmount(0); repopulate(); });
        addRenderableWidget(search);
        list = addRenderableWidget(new RuleList(layout.bodyWidth - 12, layout.listBottom - layout.listTop, layout.listTop));
        list.setX(layout.bodyX + 6);
        if (layout.wide) {
            int ix = layout.detailX + 8, w = layout.detailWidth - 16, y = layout.bodyTop + 92;
            inspectorAccess = addRenderableWidget(new ChromeButton("Access", this::editAccess, ix, y, w, 20));
            inspectorMastery = addRenderableWidget(new ChromeButton("Mastery", () -> editMastery(false), ix, y + 24, w, 20));
            inspectorCap = addRenderableWidget(new ChromeButton("Stage", () -> editMastery(true), ix, y + 48, w, 20));
            for (Button b : List.of(inspectorAccess, inspectorMastery, inspectorCap)) ((ChromeButton) b).dropdown = true;
            inspectorNpc = addRenderableWidget(new ChromeButton("NPC opt-in", this::editNpc, ix, y + 72, w, 20));
        }
        int footerWidth = Math.min(530, width - 24), footerLeft = (width - footerWidth) / 2;
        int buttonWidth = (footerWidth - 8) / 3;
        apply = addRenderableWidget(new ChromeButton(isCreationDraft() ? "Use for this world" : "Apply changes",
                this::applyDraft, footerLeft, layout.footerY, buttonWidth, 20));
        reload = addRenderableWidget(new ChromeButton(isCreationDraft() ? "Revert changes" : "Reload current", () -> {
            if (isCreationDraft()) { draft = baseline; message = "Unapplied changes reverted."; rebuildWidgets(); }
            else PowerSettingsClient.read(this);
        }, footerLeft + buttonWidth + 4, layout.footerY, buttonWidth, 20));
        addRenderableWidget(new ChromeButton("Done", this::onClose, footerLeft + (buttonWidth + 4) * 2, layout.footerY, buttonWidth, 20));
        repopulate();
        if (returnScroll >= 0) { list.setScrollAmount(returnScroll); returnScroll = -1; }
        updateButtons();
        if (!isCreationDraft() && !requested) { requested = true; PowerSettingsClient.read(this); }
    }

    private ChromeButton navigation(String label, int index, Runnable action) {
        ChromeButton button = new ChromeButton(label, action, layout.navX(index), layout.navY(index),
                layout.navButtonWidth(index), layout.navButtonHeight());
        button.navigation = true;
        button.navIcon = index;
        return addRenderableWidget(button);
    }

    private boolean browsing() { return page != Page.AWAKENING || familyOdds; }
    public String selectedFamily() { return selectedFamily; }
    public int visibleFamilyCount() { return visibleFamilies; }
    public boolean hasDesktopInspector() { return layout != null && layout.wide; }
    public boolean usesDenseRows() { return layout != null && layout.dense; }
    private FamilyInfo selectedInfo() {
        return catalog.stream().filter(info -> info.id().equals(selectedFamily)).findFirst().orElse(null);
    }
    private void pickCategory() {
        if (!browsing() || pending) return;
        var choices = new ArrayList<Choice>();
        choices.add(new Choice("All categories", "", category.isEmpty(), () -> category = ""));
        catalog.stream().map(FamilyInfo::category).distinct().sorted().forEach(value ->
                choices.add(new Choice(wordsCategory(value), value, category.equals(value), () -> category = value)));
        openChoices("Power category", categoryButton, choices, true);
    }

    private record Choice(String label, String keywords, boolean selected, Runnable action) {}

    /**
     * Choice menus own only the client-side draft. No packet is sent until the
     * existing Apply action. A modal cannot open during an in-flight request.
     */
    private void openChoices(String heading, AbstractWidget anchor, List<Choice> choices, boolean resetScroll) {
        if (pending || anchor == null || !anchor.active || choices.isEmpty()) return;
        returnScroll = list == null || resetScroll ? 0 : list.getScrollAmount();
        minecraft.setScreen(new ChoiceScreen(heading, anchor, choices));
    }

    private final class ChoiceScreen extends Screen {
        private final String heading;
        private final List<Choice> choices;
        private final int anchorX, anchorY, anchorWidth, anchorHeight, originWidth, originHeight;
        private String filter = "";
        private int offset, x, y, panelWidth, panelHeight, perPage, count;
        private ChoiceLayout geometry;
        private final boolean searchable;
        private final List<ChromeButton> optionButtons = new ArrayList<>();
        private List<Choice> matches = List.of();
        private ChromeButton previousPage, nextPage;

        ChoiceScreen(String heading, AbstractWidget anchor, List<Choice> choices) {
            super(Component.literal(heading));
            this.heading = heading; this.choices = List.copyOf(choices);
            anchorX = anchor.getX(); anchorY = anchor.getY();
            anchorWidth = anchor.getWidth(); anchorHeight = anchor.getHeight();
            originWidth = PowerSettingsScreen.this.width; originHeight = PowerSettingsScreen.this.height;
            searchable = choices.size() > 12;
        }

        @Override protected void init() {
            font=CivicTypography.body();
            geometry=new ChoiceLayout(width,height,anchorX,anchorY,anchorWidth,anchorHeight,choices.size(),searchable,
                    width!=originWidth||height!=originHeight);
            x=geometry.x; y=geometry.y; panelWidth=geometry.width; panelHeight=geometry.height;
            perPage=geometry.rows;
            int rows=geometry.rows;

            optionButtons.clear();
            EditBox search = null;
            if (searchable) {
                search = new CivicEditBox(font, x + 8, geometry.searchY, panelWidth - 16, 18, Component.literal("Search choices"));
                search.setMaxLength(80);
                search.setHint(Component.literal("Search choices"));
                // Vanilla EditBox can notify its responder during cursor/focus
                // changes as well as text changes. Initialize before binding it.
                search.setValue(filter);
                search.moveCursorToEnd(false);
                addRenderableWidget(search);
            }
            for(int i=0;i<rows;i++){
                final int slot=i;
                ChromeButton option=new ChromeButton("",()->chooseSlot(slot),
                        x+8,geometry.optionY(slot),panelWidth-16,geometry.optionHeight);
                option.choiceOption=true;
                optionButtons.add(addRenderableWidget(option));
            }
            int footer=geometry.footerY;
            int small=geometry.pagerWidth;
            previousPage=addRenderableWidget(new ChromeButton("<",()->turnPage(-1),
                    x+8,footer,small,19));
            nextPage=addRenderableWidget(new ChromeButton(">",()->turnPage(1),
                    x+8+small+4,footer,small,19));
            addRenderableWidget(new ChromeButton("Cancel",this::onClose,
                    x+panelWidth-geometry.cancelWidth-8,footer,geometry.cancelWidth,19));
            refreshChoices();
            if (search != null) {
                setInitialFocus(search);
                search.setResponder(value -> {
                    if (filter.equals(value)) return;
                    filter = value;
                    offset = 0;
                    refreshChoices();
                });
            }
        }

        // Keep the same native input and option widgets while searching.
        // Reinitializing from an EditBox responder can recurse and loses the
        // caret/selection, IME state, focus and normal keyboard interaction.
        private void refreshChoices() {
            String query = filter.trim().toLowerCase(Locale.ROOT);
            matches = choices.stream().filter(choice -> query.isEmpty()
                    || (choice.label() + " " + choice.keywords()).toLowerCase(Locale.ROOT).contains(query)).toList();
            count = matches.size();
            offset = Math.max(0, Math.min(offset, Math.max(0, (count - 1) / perPage) * perPage));
            for (int i = 0; i < optionButtons.size(); i++) {
                ChromeButton option = optionButtons.get(i);
                int index = offset + i;
                boolean show = index < count;
                option.active = option.visible = show;
                option.selected = show && matches.get(index).selected();
                option.setMessage(Component.literal(show ? matches.get(index).label() : ""));
                option.setTooltip(show ? Tooltip.create(Component.literal(matches.get(index).label())) : null);
            }
            previousPage.active = offset > 0;
            nextPage.active = offset + perPage < count;
        }

        private void turnPage(int direction) {
            offset += direction * perPage;
            refreshChoices();
        }

        private void chooseSlot(int slot) {
            int index = offset + slot;
            if (index < 0 || index >= matches.size()) return;
            // The active modal owns only a local draft selection.
            matches.get(index).action().run();
            onClose();
        }

        @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if(width==originWidth&&height==originHeight)
                PowerSettingsScreen.this.render(g,-10000,-10000,partialTick);
            else CivicTheme.background(g,width,height);
            g.fill(0,0,width,height,0x99000000);
            CivicTheme.surface(g,x,y,panelWidth,panelHeight,CivicStyle.PANEL,BLUE);
            g.fill(x+1,y+1,x+panelWidth-1,y+21,CivicStyle.HEADER);
            line(g,heading,x+9,y+7,panelWidth-18,TEXT);
            if(count==0)line(g,"No matching choices",x+9,geometry.optionY(0)+5,panelWidth-18,MUTED);
            g.fill(x+8,geometry.footerY-4,x+panelWidth-8,geometry.footerY-3,EDGE);
            int countX=x+8+geometry.pagerWidth*2+8;
            int countW=x+panelWidth-geometry.cancelWidth-12-countX;
            line(g,count==0?"0":(offset+1)+"–"+Math.min(offset+perPage,count)+"/"+count,
                    countX,geometry.footerY+5,countW,MUTED);
        }

        @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (mouseX < x || mouseX >= x + panelWidth || mouseY < y || mouseY >= y + panelHeight) {
                onClose(); return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        @Override public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
            if (deltaY != 0) { turnPage(deltaY > 0 ? -1 : 1); return true; }
            return false;
        }
        @Override public void onClose() { minecraft.setScreen(PowerSettingsScreen.this); }
    }

    void waiting(long id, String text) {
        requestId = id;
        requestStarted = System.nanoTime();
        pending = true;
        message = text;
        repopulate();
        updateButtons();
    }

    void receive(PowerPolicyNetwork.Reply reply) {
        if (isCreationDraft() || !pending || requestId != reply.requestId()) return;
        pending = false;
        canEdit = reply.canEdit();
        legacyUniqueBlocked = reply.legacyUniqueBlocked();
        holders = reply.holders();
        oddsPolicy = null;
        catalog = reply.catalog();
        notice = reply.notice();
        resultStatus = reply.status();
        message = reply.message();
        if (reply.status().equals("loaded") || reply.status().equals("applied")) {
            revision = reply.revision();
            baseline = reply.policy();
            draft = reply.policy();
            conflict = false;
        } else if (reply.status().equals("conflict")) {
            // Preserve every unsaved field. Only the explicit Reload button adopts the latest revision.
            conflict = true;
            message = "World settings changed. Your draft is kept; reload current settings before applying.";
        }
        rebuildWidgets();
    }

    private void applyDraft() {
        if (!editable() || conflict || draft == null) return;
        try {
            PowerPolicy validated = PowerPolicyServer.validate(draft);
            if (isCreationDraft()) {
                creationCommit.accept(validated);
                baseline = draft = validated;
                message = "These settings will be used when you create this world.";
                resultStatus = "draft_applied";
                updateButtons();
            } else PowerSettingsClient.apply(this, revision, validated);
        } catch (IllegalArgumentException failure) {
            message = failure.getMessage();
            resultStatus = "invalid";
        }
    }

    private boolean editable() { return canEdit && !pending && draft != null; }

    private void updateButtons() {
        if (apply != null) apply.active = editable() && !conflict && !draft.equals(baseline);
        if (reload != null) reload.active = !pending && (isCreationDraft() ? draft != null && !draft.equals(baseline) : true);
        if (countries != null) countries.active = !pending;
        if (categoryButton != null) categoryButton.active = browsing() && !pending;
        updateInspector();
    }

    @Override
    public void tick() {
        super.tick();
        if (pending && System.nanoTime() - requestStarted > 15_000_000_000L) {
            pending = false;
            conflict = true;
            resultStatus = "timeout";
            message = "No response yet. Reload current settings before retrying.";
            rebuildWidgets();
        }
        updateButtons();
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Opaque dashboard surface: no world blur or fractional GUI transform.
        CivicTheme.background(g,width,height);
        String state = isCreationDraft() ? "New world setup" : revision < 0 ? "Requesting server settings"
                : (canEdit ? "World owner" : "Read-only: world-owner editing") + "  |  Revision " + revision;
        if (draft != null && !draft.equals(baseline)) state += "  |  Unapplied changes";
        CivicTheme.header(g,font,layout.left,3,layout.width,"HUNTERS & GATES SETTINGS",state);
        CivicTheme.tabBar(g,layout.tabs);
        frame(g, layout.bodyX, layout.bodyTop, layout.bodyWidth, layout.bottom - layout.bodyTop, 0xFC243346, 0xFC111C2A, EDGE, true);
        line(g, page.title, layout.bodyX + 9, layout.bodyTop + 6, layout.bodyWidth - 18, TEXT);
        if (layout.description) line(g, page.description, layout.bodyX + 9, layout.bodyTop + 17, layout.bodyWidth - 18, MUTED);
        if (layout.banner) {
            frame(g, layout.bodyX + 7, layout.bannerY, layout.bodyWidth - 14, 27, 0xFF28455E, 0xFF172C40, 0xFF517FA5, false);
            line(g, "Unique claims paused in this upgraded world", layout.bodyX + 12, layout.bannerY + 4, layout.bodyWidth - 24, BLUE);
            line(g, "Old holders not fully indexed; existing powers kept.", layout.bodyX + 12, layout.bannerY + 15, layout.bodyWidth - 24, TEXT);
        }
        if (layout.summary && draft != null) renderSummary(g);
        if (layout.wide) renderInspector(g);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var lines = font.split(Component.literal(message == null ? "" : message), width - 24);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), 12, height - 45 + i * 10,
                conflict || resultStatus.equals("invalid") ? GOLD : MUTED, false);
    }

    private void renderSummary(GuiGraphics g) {
        int enabled = 0, exclusive = 0, unique = 0, restricted = 0;
        for (FamilyInfo info : catalog) {
            FamilyRule rule = draft.family(info.id());
            if (!info.implemented() || rule == null) continue;
            if (rule.availability() != Availability.DISABLED) enabled++;
            if (rule.availability() == Availability.PLAYER_EXCLUSIVE) exclusive++;
            if (rule.availability() == Availability.UNIQUE) unique++;
            if (draft.npcMasteryFor(info.id()).mode() == MasteryMode.RESTRICTED) restricted++;
        }
        String[] labels = { enabled + " enabled", exclusive + " player-only", unique + " unique", restricted + " capped" };
        int[] colors = { 0xFF9BD9B5, GOLD, BLUE, 0xFFD5AEF5 };
        int x = layout.bodyX + 7, span = layout.bodyWidth - 14;
        for (int i = 0; i < labels.length; i++) {
            int start = x + i * span / 4, end = x + (i + 1) * span / 4 - 3;
            g.fill(start, layout.summaryY + 1, end, layout.summaryY + 12, CivicStyle.HEADER);
            line(g, labels[i], start + 3, layout.summaryY + 2, end - start - 6, colors[i]);
        }
    }

    private void renderInspector(GuiGraphics g) {
        int x = layout.detailX, y = layout.bodyTop, w = layout.detailWidth;
        frame(g, x, y, w, layout.bottom - y, 0xFC2B394B, 0xFC131D2B, EDGE, true);
        FamilyInfo info = selectedInfo();
        FamilyRule rule = draft == null || info == null ? null : draft.family(info.id());
        if (!browsing() || rule == null) {
            CivicTheme.section(g,font,browsing()?"FAMILY DETAILS":"AWAKENING POLICY",x,y,w);
            if(!browsing()&&draft!=null){
                line(g,"PLAYER BASE DRAW",x+9,y+27,w-18,BLUE);
                line(g,probabilities(false).isEmpty()?"No eligible family":probabilities(false).size()+" eligible families",x+9,y+40,w-18,TEXT);
                line(g,"NPC BASE DRAW",x+9,y+60,w-18,CivicStyle.GOOD);
                line(g,probabilities(true).isEmpty()?"No eligible family":probabilities(true).size()+" eligible families",x+9,y+73,w-18,TEXT);
                wrapped(g,"Bars show base random odds, not rank or strength. NPC class filters still apply. Empty pools grant no power.",
                        x+9,y+93,w-18,Math.max(1,Math.min(8,(layout.bottom-y-99)/10)),MUTED);
            }else wrapped(g,"Select a family to inspect its settings.",x+9,y+29,w-18,6,MUTED);
            return;
        }
        icon(g, info, x + 9, y + 9, 24);
        line(g, info.name(), x + 40, y + 10, w - 49, TEXT);
        line(g, wordsCategory(info.category()), x + 40, y + 23, w - 49, MUTED);
        g.fill(x + 9, y + 39, x + w - 9, y + 40, EDGE);
        MasteryRule mastery = draft.npcMasteryFor(info.id());
        if(page==Page.MASTERY){
            line(g,"EFFECTIVE NPC POLICY",x+9,y+45,w-18,BLUE);
            line(g,info.implemented()&&info.npcUse()?words(mastery.mode()):"NPC kit unavailable",x+9,y+56,w-18,TEXT);
            if(info.implemented()&&info.npcUse()){
                line(g,MasteryPresentation.limit(mastery),x+9,y+67,w-18,MasteryPresentation.color(mastery));
                line(g,rule.npcMastery()==null?"Inherited from world":"Family override",x+9,y+78,w-18,MUTED);
            }
        }else if(page==Page.AVAILABILITY){
            int count=holders.getOrDefault(info.id(),0);
            var player=AvailabilityPresentation.claim(info,rule,false,count,legacyUniqueBlocked);
            var npc=AvailabilityPresentation.claim(info,rule,true,count,legacyUniqueBlocked);
            line(g,availability(rule.availability()),x+9,y+45,w-18,AvailabilityPresentation.color(rule.availability()));
            line(g,"Known holders: "+count,x+9,y+56,w-18,MUTED);
            line(g,"Player: "+player.label(),x+9,y+67,w-18,player.color());
            line(g,"NPC: "+npc.label(),x+9,y+78,w-18,npc.color());
        }else{
            line(g, availability(rule.availability()), x + 9, y + 45, w - 18, BLUE);
            line(g, words(mastery.mode()) + (rule.npcMastery() == null ? " (world)" : " (override)"), x + 9, y + 56, w - 18, TEXT);
            line(g, "Known holders: " + holders.getOrDefault(info.id(), 0), x + 9, y + 67, w - 18, MUTED);
            line(g, "Player " + percentage(probabilities(false).getOrDefault(info.id(), 0.0))
                    + " / NPC " + percentage(probabilities(true).getOrDefault(info.id(), 0.0)), x + 9, y + 78, w - 18, MUTED);
        }
        if (layout.bottom - y >= 214) wrapped(g, !info.implemented() ? "Planned: not editable."
                : rule.availability() == Availability.PLAYER_EXCLUSIVE ? "NPC acquisition blocked."
                : rule.availability() == Availability.DISABLED ? "New acquisition disabled."
                : rule.reservePlayer() ? "Reserved for the owner."
                : page==Page.AVAILABILITY ? "Claim policy only. Random weights, individual eligibility and server validation still apply. Existing holdings are preserved."
                : mastery.mode() == MasteryMode.RESTRICTED ? "Earned stages above the cap are suspended."
                : "Rank and mastery remain separate.", x + 9, y + 188, w - 18, Math.max(1, (layout.bottom - y - 193) / 10), MUTED);
    }

    private void updateInspector() {
        if (inspectorAccess == null) return;
        FamilyInfo info = selectedInfo();
        FamilyRule rule = draft == null || info == null ? null : draft.family(info.id());
        boolean show = browsing() && rule != null;
        for (Button b : List.of(inspectorAccess, inspectorMastery, inspectorCap, inspectorNpc)) { b.visible = show; b.active = false; }
        if (!show) return;
        boolean edit = editable() && info.implemented(), npc = edit && info.npcUse();
        MasteryRule override = rule.npcMastery(), effective = draft.npcMasteryFor(info.id());
        inspectorAccess.setMessage(Component.literal("Access: " + availability(rule.availability())));
        inspectorAccess.active = edit;
        inspectorAccess.setTooltip(Tooltip.create(Component.literal("Choose access. Existing holders keep their powers.")));
        inspectorMastery.setMessage(Component.literal("Mastery: " + (override == null ? "World default" : words(override.mode()))));
        inspectorMastery.active = npc;
        inspectorMastery.setTooltip(Tooltip.create(Component.literal("Choose this family's NPC mastery override.")));
        inspectorCap.setMessage(Component.literal(effective.mode() == MasteryMode.RESTRICTED ? "Stage: " + effective.cap().displayName()
                : effective.mode() == MasteryMode.BALANCED ? "Native aptitude" : "All earned stages"));
        inspectorCap.active = npc && override != null && override.mode() == MasteryMode.RESTRICTED;
        inspectorCap.setTooltip(Tooltip.create(Component.literal("Set a stage cap for an explicit Restricted override.")));
        boolean blocked = rule.availability() == Availability.DISABLED || rule.availability() == Availability.PLAYER_EXCLUSIVE || rule.reservePlayer() || !info.npcUse();
        boolean restricted = info.restricted() || rule.rarity() == Rarity.RESTRICTED;
        inspectorNpc.setMessage(Component.literal(blocked ? "NPC acquisition: Blocked" : !restricted ? "NPC eligibility: Standard"
                : rule.npcOptIn() ? "NPC access: Opted in" : "NPC access: Opt-in off"));
        inspectorNpc.active = npc && restricted && !blocked;
        inspectorNpc.setTooltip(Tooltip.create(Component.literal("Restricted families require explicit opt-in and positive NPC weight. Other rules still apply.")));
    }

    private FamilyInfo editableSelected() {
        FamilyInfo info = selectedInfo();
        return editable() && browsing() && info != null && info.implemented() && draft.family(info.id()) != null ? info : null;
    }

    private void editAccess() {
        FamilyInfo info = editableSelected();
        if (info != null) pickAvailability(info, inspectorAccess);
    }

    private void pickAvailability(FamilyInfo info, AbstractWidget anchor) {
        FamilyRule old = draft.family(info.id());
        var choices = new ArrayList<Choice>();
        for (Availability value : Availability.values()) choices.add(new Choice(availability(value), "", old.availability() == value, () -> {
            FamilyRule current = draft.family(info.id());
            family(info.id(), new FamilyRule(value, current.rarity(), current.playerWeight(), current.npcWeight(), current.npcOptIn(),
                    value == Availability.UNIQUE && current.reservePlayer(), current.npcMastery()));
        }));
        openChoices(info.name() + " • Availability", anchor, choices, false);
    }

    private void editMastery(boolean cap) {
        FamilyInfo info = editableSelected();
        if (info != null && info.npcUse()) pickMastery(info, cap ? inspectorCap : inspectorMastery, cap);
    }

    private void setMastery(FamilyInfo info, MasteryRule value) {
        if (info == null) draft = new PowerPolicy(draft.families(), draft.playerPools(), draft.npcPools(), value, draft.playerStart(), draft.monarchs());
        else {
            FamilyRule old = draft.family(info.id());
            family(info.id(), new FamilyRule(old.availability(), old.rarity(), old.playerWeight(), old.npcWeight(),
                    old.npcOptIn(), old.reservePlayer(), value));
        }
    }

    private void pickMastery(FamilyInfo info, AbstractWidget anchor, boolean cap) {
        MasteryRule current = info == null ? draft.npcMastery() : draft.family(info.id()).npcMastery();
        var choices = new ArrayList<Choice>();
        if (cap) {
            if (current == null || current.mode() != MasteryMode.RESTRICTED) return;
            for (PowerMastery stage : PowerMastery.values()) if (stage != PowerMastery.TRANSCENDENT)
                choices.add(new Choice(stage.displayName(), "", stage == current.cap(), () -> setMastery(info, new MasteryRule(MasteryMode.RESTRICTED, stage))));
        } else {
            if (info != null) choices.add(new Choice("World default", "", current == null, () -> setMastery(info, null)));
            for (MasteryMode mode : MasteryMode.values()) choices.add(new Choice(words(mode), "", current != null && current.mode() == mode,
                    () -> setMastery(info, new MasteryRule(mode, current == null || current.cap() == PowerMastery.TRANSCENDENT
                            ? PowerMastery.MASTER : current.cap()))));
        }
        openChoices((info == null ? "World" : info.name()) + (cap ? " • Stage limit" : " • NPC mastery"), anchor, choices, false);
    }

    private void pickRarity(FamilyInfo info, AbstractWidget anchor) {
        FamilyRule old = draft.family(info.id());
        var choices = new ArrayList<Choice>();
        for (Rarity rarity : Rarity.values()) choices.add(new Choice(words(rarity), "", old.rarity() == rarity, () -> {
            FamilyRule current = draft.family(info.id());
            family(info.id(), new FamilyRule(current.availability(), rarity, current.playerWeight(), current.npcWeight(),
                    current.npcOptIn(), current.reservePlayer(), current.npcMastery()));
        }));
        openChoices(info.name() + " • Rarity", anchor, choices, false);
    }

    private void editNpc() {
        FamilyInfo info = editableSelected(); if (info == null || !info.npcUse()) return;
        FamilyRule old = draft.family(info.id());
        if (old.availability() == Availability.DISABLED || old.availability() == Availability.PLAYER_EXCLUSIVE || old.reservePlayer()
                || !(info.restricted() || old.rarity() == Rarity.RESTRICTED)) return;
        family(info.id(), new FamilyRule(old.availability(), old.rarity(), old.playerWeight(), old.npcWeight(),
                !old.npcOptIn(), old.reservePlayer(), old.npcMastery())); repopulate();
    }

    private void repopulate() {
        if (list == null) return;
        double scroll = list.getScrollAmount();
        list.clearRows(); visibleFamilies = 0;
        if (draft == null) {
            list.row(new InfoRow("Waiting for this world's settings", "The server supplies permissions and current values."));
            updateButtons(); return;
        }
        if (legacyUniqueBlocked && !layout.banner) list.row(new InfoRow("Unique claims paused in this upgraded world",
                "Older saved hunters have not all been indexed. Existing holders keep their powers."));
        if (!canEdit && !notice.isBlank()) list.row(new InfoRow("World status", notice));
        for(var info:catalog)for(String warning:info.progressionWarnings())
            list.row(new InfoRow(info.name()+" progression",warning));
        if (!browsing()) {
            list.row(new StartRow());
            list.row(new InfoRow("Random rarity pools", "Player and NPC pools are separate. Empty groups are skipped; rarity changes frequency, never strength."));
            for (Rarity rarity : Rarity.values()) list.row(new PoolRow(rarity));
        } else {
            if (page == Page.MASTERY) {
                list.row(new MonarchIdentityRow());
                list.row(new MonarchRulesRow());
                if (draft.monarchs().active()) {
                    list.row(new InfoRow("Ordinary Hunter growth", "Training develops mastery and teamwork. Awakened power stays within its earned band; existing strength is preserved."));
                    list.row(new InfoRow("Monarch development", "Monarch identity must be earned. A listed power or candidate title does not unlock unfinished abilities or Authority."));
                }
                list.row(new MasteryRow(null));
                if (!ModList.get().isLoaded("hunter_society")) list.row(new InfoRow("Hunter Society is not installed",
                        "These rules are saved for its NPC integration. The optional mod is needed for managed hunters."));
            }
            String filter = query.trim().toLowerCase(Locale.ROOT);
            var matches = new ArrayList<FamilyInfo>();
            for (FamilyInfo family : catalog) {
                if (!showPlanned && !family.implemented()) continue;
                if (!category.isEmpty() && !category.equals(family.category())) continue;
                if (!filter.isEmpty() && !(family.name() + " " + family.id() + " " + family.category()).toLowerCase(Locale.ROOT).contains(filter)) continue;
                if (draft.family(family.id()) != null) matches.add(family);
            }
            visibleFamilies = matches.size();
            if (matches.stream().noneMatch(info -> info.id().equals(selectedFamily))) selectedFamily = matches.isEmpty() ? "" : matches.getFirst().id();
            for (FamilyInfo family : matches) list.row(page == Page.MASTERY ? new MasteryRow(family) : new FamilyRow(family));
            if (matches.isEmpty()) list.row(new InfoRow("No matching families", "Try another search or category."));
        }
        list.setScrollAmount(scroll); updateButtons();
    }

    private void family(String id, FamilyRule rule) {
        var rules = new LinkedHashMap<>(draft.families());
        rules.put(id, rule);
        draft = new PowerPolicy(rules, draft.playerPools(), draft.npcPools(), draft.npcMastery(), draft.playerStart(), draft.monarchs());
        updateButtons();
    }

    private void pool(Rarity rarity, boolean npc, int value) {
        var pools = new EnumMap<Rarity, Integer>(Rarity.class);
        pools.putAll(npc ? draft.npcPools() : draft.playerPools());
        pools.put(rarity, value);
        draft = new PowerPolicy(draft.families(), npc ? draft.playerPools() : pools, npc ? pools : draft.npcPools(), draft.npcMastery(), draft.playerStart(), draft.monarchs());
        updateButtons();
    }

    private void start(PlayerStart choice) {
        draft = new PowerPolicy(draft.families(), draft.playerPools(), draft.npcPools(), draft.npcMastery(), choice, draft.monarchs());
        repopulate(); updateButtons();
    }

    private boolean availableForDraw(String id, boolean npc) {
        FamilyRule rule = draft.family(id);
        if (rule == null) return false;
        if (rule.availability() == Availability.UNIQUE) {
            if (legacyUniqueBlocked || holders.getOrDefault(id, 0) > 0 || npc && rule.reservePlayer()) return false;
        }
        return true;
    }

    private Map<String, Double> probabilities(boolean npc) {
        if (oddsPolicy != draft) {
            playerOdds = PowerSelection.probabilities(draft, PowerCatalog.get(), false, id -> availableForDraw(id, false));
            npcOdds = PowerSelection.probabilities(draft, PowerCatalog.get(), true, id -> availableForDraw(id, true));
            oddsPolicy = draft;
        }
        return npc ? npcOdds : playerOdds;
    }

    private static String percentage(double value) { return String.format(Locale.ROOT, "%.2f%%", value * 100); }
    private static String words(Enum<?> value) {
        String text = value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
    private static String availability(Availability value) {
        return switch (value) {
            case SHARED -> "Shared";
            case UNIQUE -> "Worldwide unique";
            case PLAYER_EXCLUSIVE -> "Player exclusive";
            case DISABLED -> "Disabled";
        };
    }
    private static <T> T next(T current, T[] values) { return values[(Arrays.asList(values).indexOf(current) + 1) % values.length]; }

    /** Native input, focus and narration retained; only paint changes. */
    private final class ChromeButton extends Button {
        boolean selected, navigation, titleButton, dropdown, choiceOption;
        int navIcon = -1;
        ChromeButton(String label, Runnable action, int x, int y, int w, int h) {
            super(x, y, w, h, Component.literal(label), button -> action.run(), DEFAULT_NARRATION);
        }
        @Override public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean lit = selected || active && (isHoveredOrFocused() || this == apply);
            int color = active || selected ? TEXT : MUTED;
            if (!titleButton || lit) CivicTheme.action(g,x,y,w,h,active,selected,isHoveredOrFocused()||this==apply,navigation);
            if (titleButton) line(g, getMessage().getString(), x + 3, y + (h - 9) / 2, w - 6, color);
            else if(choiceOption){
                int markX=x+7,markY=y+(h-9)/2;
                CivicTheme.surface(g,markX,markY,9,9,CivicStyle.PANEL,selected?BLUE:EDGE);
                if(selected)g.fill(markX+2,markY+2,markX+7,markY+7,BLUE);
                line(g,getMessage().getString(),x+22,y+(h-9)/2,w-28,color);
            }else if (navigation) {
                int inset = 0;
                if (inset > 0) navigationIcon(g, navIcon, x + 5, y + (h - 16) / 2, selected ? 0xFFBCE6FF : 0xFFBAC9DA);
                var lines = font.split(getMessage(), Math.max(1, w - 10 - inset));
                int n = Math.min(h>=20?2:1, lines.size());
                int y0 = y + (h - n * 10) / 2 + 1;
                for (int i = 0; i < n; i++) g.drawString(font, lines.get(i),
                        x + inset + (w - inset - font.width(lines.get(i))) / 2, y0 + 10 * i, color, false);
            } else {
                String label = clipped(getMessage().getString(), Math.max(1, w - (dropdown ? 19 : 8)));
                int textX = dropdown ? x + 5 : x + (w - font.width(label)) / 2;
                g.drawString(font, label, textX, y + (h - 8) / 2, color, false);
                if (dropdown && w >= 25) for (int i = 0; i < 4; i++)
                    g.fill(x + w - 12 + i, y + h / 2 - 1 + i, x + w - 5 - i, y + h / 2 + i, color);
            }
        }
    }

    private String clipped(String value, int available) {
        if (available < 5) return "";
        return font.width(value) <= available ? value : font.plainSubstrByWidth(value, Math.max(0, available - font.width("…"))) + "…";
    }
    private void line(GuiGraphics g, String value, int x, int y, int available, int color) {
        g.drawString(font, clipped(value, available), x, y, color, false);
    }
    private void wrapped(GuiGraphics g, String value, int x, int y, int available, int maxLines, int color) {
        var lines = font.split(Component.literal(value), Math.max(1, available));
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) g.drawString(font, lines.get(i), x, y + i * 10, color, false);
    }
    private static void frame(GuiGraphics g,int x,int y,int w,int h,int top,int bottom,int edge,boolean corners){
        // Legacy caller geometry remains stable; all surfaces use the shared dashboard tokens.
        CivicTheme.surface(g,x,y,w,h,edge==BLUE?CivicStyle.SELECTED:CivicStyle.PANEL,edge==BLUE?BLUE:CivicStyle.EDGE);
    }

    private static void navigationIcon(GuiGraphics g, int index, int x, int y, int color) {
        String symbol = switch (index) {
            case 0 -> "00011000/00111000/01110000/11111100/00111000/01110000/01100000/01000000";
            case 1 -> "01111110/10000001/10100101/10000001/10011001/10100101/10000001/01111110";
            case 2 -> "01100110/10011001/10100101/10100101/10100101/10100101/10011001/01100110";
            case 3 -> "00111100/01011010/10011001/11111111/10011001/10011001/01011010/00111100";
            default -> "01100110/01100110/00000000/00111100/10111101/10111101/10111101/10111101";
        };
        String[] rows = symbol.split("/");
        for (int r = 0; r < rows.length; r++) for (int col = 0; col < 8; col++)
            if (rows[r].charAt(col) == '1') g.fill(x + 2 * col, y + 2 * r, x + 2 * col + 2, y + 2 * r + 2, color);
    }

    /** Cached, original shaded pixel glyphs; future IDs use a stable fallback. */
    private void icon(GuiGraphics g, FamilyInfo info, int x, int y, int size) {
        frame(g, x, y, size, size, 0xFF162134, 0xFF0A101B, EDGE, false);
        SettingsGlyphs.Glyph glyph = SettingsGlyphs.get(info.id());
        int inner = size - 4, ox = x + 2, oy = y + 2, grid = SettingsGlyphs.SIZE;
        if (inner <= 0) return;
        // Horizontal color runs minimize draw calls, preserving crisp pixel art
        // at native list size and in the larger detail panel.
        for (int r = 0; r < grid; r++) {
            int from = 0;
            while (from < grid) {
                int color = glyph.colorAt(from, r);
                int end = from + 1;
                while (end < grid && glyph.colorAt(end, r) == color) end++;
                if (color != 0) {
                    int x0 = ox + from * inner / grid, x1 = ox + end * inner / grid;
                    int y0 = oy + r * inner / grid, y1 = oy + (r + 1) * inner / grid;
                    if (x0 < x1 && y0 < y1) g.fill(x0, y0, x1, y1, color);
                }
                from = end;
            }
        }
    }

    private final class RuleList extends ContainerObjectSelectionList<RuleRow> {
        RuleList(int width, int height, int top) {
            super(Minecraft.getInstance(), width, height, top,
                    page==Page.AWAKENING?AwakeningPresentation.itemHeight(layout.dense)
                            :page==Page.MASTERY?MasteryPresentation.itemHeight(layout.dense):AvailabilityPresentation.itemHeight(layout.dense));
            centerListVertically = false;
        }
        @Override protected void renderListBackground(GuiGraphics g) {
            g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), CivicStyle.BACKGROUND);
        }
        @Override protected void renderListSeparators(GuiGraphics g) {
            g.fill(getX(), getY(), getX() + getWidth(), getY() + 1, EDGE);
            g.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(), EDGE);
        }
        @Override public int getRowWidth() { return getWidth() - 12; }
        @Override protected int getScrollbarPosition() { return getX() + getWidth() - 6; }
        void row(RuleRow row) { addEntry(row); }
        void clearRows() { clearEntries(); }
    }

    private abstract class RuleRow extends ContainerObjectSelectionList.Entry<RuleRow> {
        final List<AbstractWidget> widgets = new ArrayList<>();
        final String name;
        final FamilyInfo familyInfo;
        final ChromeButton select;
        RuleRow(String name) { this(name, null); }
        RuleRow(String name, FamilyInfo info) {
            this.name = name; this.familyInfo = info;
            select = info == null ? null : new ChromeButton(name, () -> { selectedFamily = info.id(); updateButtons(); }, 0, 0, 100, 16);
            if (select != null) {
                select.active = info.implemented(); select.titleButton = true;
                select.setTooltip(Tooltip.create(Component.literal(info.name() + " — " + wordsCategory(info.category()))));
            }
        }
        void choose() { if (familyInfo != null) selectedFamily = familyInfo.id(); }
        abstract String detail();
        boolean enabled() { return editable(); }
        void place(int x, int y, int width) {
            boolean inline = layout.dense;
            int labelWidth = inline ? Math.min(128, Math.max(100, width / 3)) : 0;
            x += labelWidth; width -= labelWidth;
            int column = (width - (widgets.size() - 1) * 6) / Math.max(1, widgets.size());
            for (int i = 0; i < widgets.size(); i++) {
                var widget = widgets.get(i);
                widget.setX(x + i * (column + 6)); widget.setY(y + (inline ? 4 : 22)); widget.setWidth(column);
            }
        }
        Button button(String text, String hint, Runnable action, boolean active) {
            var button = new ChromeButton(text, () -> { choose(); action.run(); updateButtons(); }, 0, 0, 100, 20);
            button.active = active;
            button.setTooltip(Tooltip.create(Component.literal(name + ": " + hint)));
            widgets.add(button);
            return button;
        }
        Button dropdown(String text, String hint, Consumer<AbstractWidget> action, boolean active) {
            ChromeButton[] self = new ChromeButton[1];
            self[0] = new ChromeButton(text, () -> { choose(); action.accept(self[0]); }, 0, 0, 100, 20);
            self[0].dropdown = true; self[0].active = active;
            self[0].setTooltip(Tooltip.create(Component.literal(name + ": " + hint)));
            widgets.add(self[0]);
            return self[0];
        }
        EditBox number(String label, int value, IntConsumer change, boolean active) {
            var field = new CivicEditBox(font, 0, 0, 100, 20, Component.literal(name + " " + label));
            field.setMaxLength(6);
            field.setFilter(text -> text.matches("[0-9]{0,6}") && (text.isEmpty() || Integer.parseInt(text) <= PowerPolicy.MAX_WEIGHT));
            field.setValue(Integer.toString(value));
            field.setTooltip(Tooltip.create(Component.literal(name + " " + label + " (0–100000)")));
            field.setHint(Component.literal("0"));
            field.setResponder(text -> { choose(); change.accept(text.isEmpty() ? 0 : Integer.parseInt(text)); });
            field.active = active;
            widgets.add(field);
            return field;
        }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            boolean chosen = familyInfo != null && familyInfo.id().equals(selectedFamily);
            frame(graphics, left, top, rowWidth, rowHeight, chosen ? 0xFF2D4D6B : 0xFF29394B,
                    0xFF1A2635, chosen ? BLUE : hovered ? 0xFF7790A8 : EDGE, false);
            if (select != null) {
                icon(graphics, familyInfo, left + 4, top + 3, 16);
                select.selected = chosen;
                select.setX(left + 24); select.setY(top + (layout.dense ? 6 : 3));
                int labelWidth = layout.dense ? Math.min(128, Math.max(100, (rowWidth - 10) / 3)) : rowWidth - 10;
                select.setWidth(Math.max(20, labelWidth - 19));
                select.render(graphics, mouseX, mouseY, partialTick);
            } else line(graphics, name, left + 5, top + (layout.dense ? 9 : 6),
                    layout.dense ? Math.min(128, Math.max(100, (rowWidth - 10) / 3)) - 4 : rowWidth - 10, TEXT);
            place(left + 5, top, rowWidth - 10);
            for (AbstractWidget widget : widgets) widget.render(graphics, mouseX, mouseY, partialTick);
            renderDetails(graphics,left,top,rowWidth);
        }
        void renderDetails(GuiGraphics g,int left,int top,int rowWidth){
            line(g,detail(),left+5,top+(layout.dense?27:44),rowWidth-10,MUTED);
        }
        void renderOdds(GuiGraphics g,int left,int top,int rowWidth,double player,double npc){
            int labelY=top+AwakeningPresentation.weightLabelY(layout.dense);
            // Both odds rows end in the same two editable weight fields.
            for(int i=0;i<2;i++){
                var field=widgets.get(widgets.size()-2+i);
                line(g,i==0?"PLAYER WEIGHT":"NPC WEIGHT",field.getX(),labelY,field.getWidth(),MUTED);
            }
            int x=left+5,w=rowWidth-10,y=top+AwakeningPresentation.oddsY(layout.dense);
            int first=(w-8)/2;
            drawOdds(g,x,y,first,"Player",player,BLUE);
            drawOdds(g,x+first+8,y,w-first-8,"NPC",npc,CivicStyle.GOOD);
        }
        void drawOdds(GuiGraphics g,int x,int y,int w,String who,double chance,int accent){
            line(g,who+" "+percentage(chance),x,y,w,accent);
            if(w<=0)return;
            g.fill(x,y+11,x+w,y+14,CivicStyle.EDGE);
            int filled=AwakeningPresentation.barPixels(w,chance);
            if(filled>0)g.fill(x,y+11,x+filled,y+14,accent);
        }
        private List<AbstractWidget> controls() {
            if (select == null) return widgets;
            var controls = new ArrayList<AbstractWidget>();
            controls.add(select); controls.addAll(widgets);
            return controls;
        }
        @Override public List<? extends GuiEventListener> children() { return controls(); }
        @Override public List<? extends NarratableEntry> narratables() { return controls(); }
    }

    private final class InfoRow extends RuleRow {
        final String information;
        InfoRow(String name, String information) { super(name); this.information = information; }
        @Override String detail() { return information; }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            frame(graphics, left, top, rowWidth, rowHeight, 0xFF253B51, 0xFF192B3D, EDGE, false);
            line(graphics, name, left + 5, top + 5, rowWidth - 10, BLUE);
            wrapped(graphics, information, left + 5, top + 17, rowWidth - 10, layout.dense ? 2 : 3, MUTED);
            if(hovered)setTooltipForNextRenderPass(Component.literal(information));
        }
    }

    private final class FamilyRow extends RuleRow {
        final FamilyInfo info;
        FamilyRow(FamilyInfo info) {
            super(info.name() + (info.implemented() ? "" : " — Planned"), info); this.info = info;
            FamilyRule rule = draft.family(info.id());
            boolean edit = editable() && info.implemented();
            if (page == Page.AVAILABILITY) {
                dropdown(availability(rule.availability()), "Who may acquire this family", anchor -> pickAvailability(info, anchor), edit);
                button(rule.reservePlayer() ? "Reserved for owner" : "Reserve for owner", "Reserve an unclaimed unique family for the world owner", () -> {
                    FamilyRule old = draft.family(info.id());
                    family(info.id(), new FamilyRule(old.availability(), old.rarity(), old.playerWeight(), old.npcWeight(),
                            old.npcOptIn(), !old.reservePlayer(), old.npcMastery())); repopulate();
                }, edit && rule.availability() == Availability.UNIQUE);
                boolean restricted = info.restricted() || rule.rarity() == Rarity.RESTRICTED;
                button(rule.npcOptIn() ? "NPC opt-in: On" : "NPC opt-in: Off", "Restricted families also require positive NPC weight", () -> {
                    FamilyRule old = draft.family(info.id());
                    family(info.id(), new FamilyRule(old.availability(), old.rarity(), old.playerWeight(), old.npcWeight(),
                            !old.npcOptIn(), old.reservePlayer(), old.npcMastery())); repopulate();
                }, edit && restricted && info.npcUse() && rule.availability() != Availability.DISABLED && rule.availability() != Availability.PLAYER_EXCLUSIVE);
            } else {
                dropdown(words(rule.rarity()), "Rarity pool; this never caps strength", anchor -> pickRarity(info, anchor), edit);
                number("player weight", rule.playerWeight(), value -> {
                    FamilyRule old = draft.family(info.id()); family(info.id(), new FamilyRule(old.availability(), old.rarity(), value,
                            old.npcWeight(), old.npcOptIn(), old.reservePlayer(), old.npcMastery()));
                }, edit && info.playerUse());
                number("NPC weight", rule.npcWeight(), value -> {
                    FamilyRule old = draft.family(info.id()); family(info.id(), new FamilyRule(old.availability(), old.rarity(), old.playerWeight(),
                            value, old.npcOptIn(), old.reservePlayer(), old.npcMastery()));
                }, edit && info.npcUse());
            }
        }
        @Override void renderDetails(GuiGraphics g,int left,int top,int rowWidth){
            if(page==Page.AVAILABILITY&&info.implemented()){
                var rule=draft.family(info.id());
                int count=holders.getOrDefault(info.id(),0);
                int x=left+5,w=rowWidth-10,y=top+AvailabilityPresentation.captionY(layout.dense);
                line(g,availability(rule.availability())+" • "+count+" known holders",x,y,w,
                        AvailabilityPresentation.color(rule.availability()));
                int statusY=top+AvailabilityPresentation.statusY(layout.dense),first=(w-6)/2;
                for(int i=0;i<2;i++){
                    int sx=i==0?x:x+first+6,sw=i==0?first:w-first-6;
                    var state=AvailabilityPresentation.claim(info,rule,i==1,count,legacyUniqueBlocked);
                    CivicTheme.surface(g,sx,statusY,sw,15,CivicStyle.HEADER,CivicStyle.EDGE);
                    line(g,(i==0?"Player: ":"NPC: ")+state.label(),sx+4,statusY+4,sw-8,state.color());
                }
                return;
            }
            if(page!=Page.AWAKENING||!info.implemented()){
                super.renderDetails(g,left,top,rowWidth);
                return;
            }
            renderOdds(g,left,top,rowWidth,probabilities(false).getOrDefault(info.id(),0.0),
                    probabilities(true).getOrDefault(info.id(),0.0));
        }
        @Override String detail() {
            if (!info.implemented()) return "Planned catalog entry — its gameplay kit is not available.";
            if (page == Page.AVAILABILITY) return wordsCategory(info.category()) + "  |  Known holders: " + holders.getOrDefault(info.id(), 0)
                    + (info.npcUse() ? "" : "  |  NPC use unavailable");
            return "Base random odds: player " + percentage(probabilities(false).getOrDefault(info.id(), 0.0))
                    + "  |  NPC " + percentage(probabilities(true).getOrDefault(info.id(), 0.0));
        }
    }

    private final class PoolRow extends RuleRow {
        final Rarity rarity;
        PoolRow(Rarity rarity) {
            super(words(rarity) + " rarity pool"); this.rarity = rarity;
            number("player pool weight", draft.playerPools().get(rarity), value -> pool(rarity, false, value), editable());
            number("NPC pool weight", draft.npcPools().get(rarity), value -> pool(rarity, true, value), editable());
        }
        private double poolOdds(boolean npc){
            return probabilities(npc).entrySet().stream().filter(entry->draft.family(entry.getKey()).rarity()==rarity)
                    .mapToDouble(Map.Entry::getValue).sum();
        }
        @Override void renderDetails(GuiGraphics g,int left,int top,int rowWidth){
            renderOdds(g,left,top,rowWidth,poolOdds(false),poolOdds(true));
        }
        @Override String detail(){
            return "Base eligible pool: player "+percentage(poolOdds(false))+" | NPC "+percentage(poolOdds(true));
        }
    }

    private final class StartRow extends RuleRow {
        StartRow() {
            super("World owner's first awakening");
            var choice = draft.playerStart();
            dropdown(startLabel(choice.mode()), "Only the owner's first assignment; existing family is preserved", anchor -> {
                var options = new ArrayList<Choice>();
                for (StartMode mode : StartMode.values()) {
                    String family = mode == StartMode.FAMILY ? startFamilies().stream().findFirst().map(FamilyInfo::id).orElse("") : "";
                    if (mode == StartMode.FAMILY && family.isEmpty()) continue;
                    options.add(new Choice(startLabel(mode), "", choice.mode() == mode, () -> {
                        if (mode == choice.mode()) return;
                        draft = new PowerPolicy(draft.families(), draft.playerPools(), draft.npcPools(), draft.npcMastery(),
                                new PlayerStart(mode, choice.rarity(), family), draft.monarchs());
                    }));
                }
                openChoices("First awakening", anchor, options, false);
            }, editable());
            String value = choice.mode() == StartMode.FAMILY ? catalog.stream().filter(info -> info.id().equals(choice.familyId())).findFirst().map(FamilyInfo::name).orElse(choice.familyId())
                    : choice.mode() == StartMode.RARITY ? words(choice.rarity()) : "Uses player odds";
            dropdown(value, "Availability and unique ownership still apply", anchor -> {
                var current = draft.playerStart();
                var options = new ArrayList<Choice>();
                if (current.mode() == StartMode.RARITY) {
                    for (Rarity rarity : Rarity.values()) options.add(new Choice(words(rarity), "", current.rarity() == rarity,
                            () -> setStartChoice(new PlayerStart(current.mode(), rarity, ""))));
                } else if (current.mode() == StartMode.FAMILY) {
                    startFamilies().stream().sorted(java.util.Comparator.comparing(FamilyInfo::name)).forEach(info ->
                            options.add(new Choice(info.name(), info.id() + " " + info.category(), current.familyId().equals(info.id()),
                                    () -> setStartChoice(new PlayerStart(current.mode(), current.rarity(), info.id())))));
                }
                openChoices(current.mode() == StartMode.FAMILY ? "Choose starting power" : "Choose starting rarity", anchor, options, false);
            }, editable() && choice.mode() != StartMode.RANDOM);
        }
        private String startLabel(StartMode mode) {
            return switch (mode) { case RANDOM -> "Random family"; case RARITY -> "Choose rarity"; case FAMILY -> "Choose family"; };
        }
        private void setStartChoice(PlayerStart value) {
            draft = new PowerPolicy(draft.families(), draft.playerPools(), draft.npcPools(), draft.npcMastery(), value, draft.monarchs());
        }
        private List<FamilyInfo> startFamilies() { return catalog.stream().filter(info -> info.implemented() && info.playerUse()
                && draft.monarchs().permitsNewFamily(info.id())).toList(); }
        @Override String detail() {
            var odds = PowerSelection.probabilities(draft, PowerCatalog.get(), false, draft.playerStart(), id -> availableForDraw(id, false));
            return odds.isEmpty() ? "No eligible family for this choice; the owner will remain unassigned."
                    : "First assignment only. Existing families, ranks and XP stay saved.";
        }
    }

    private final class MonarchIdentityRow extends RuleRow {
        MonarchIdentityRow(){
            super("Your Monarch identity");
            boolean connected=minecraft!=null&&minecraft.getConnection()!=null;
            button("Conceal identity","Suppress public identity disclosure; previous witnesses remember",()->request("conceal"),connected);
            button("Reveal identity","Declare your earned identity to nearby visible witnesses",()->request("reveal"),connected);
            button("Check status","Read your private disclosure status from the server",()->request("status"),connected);
        }
        private void request(String choice){
            if(minecraft!=null&&minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("huntermonarch identity "+choice);
        }
        @Override String detail(){return "New awakenings are concealed. Changes are confirmed in server chat; your earned powers stay unchanged.";}
    }

    private final class MonarchRulesRow extends RuleRow {
        MonarchRulesRow() {
            super("Monarchs and ordinary Hunters");
            dropdown(draft.monarchs().mode().label(), "World progression and Monarch population rules", anchor -> {
                var choices = new ArrayList<Choice>();
                for (var mode : MonarchRules.Mode.values()) choices.add(new Choice(mode.label(), "",
                        draft.monarchs().mode() == mode, () -> {
                            draft = com.huntersandgates.monarch.MonarchPolicyPresets.adopt(draft,
                                    draft.monarchs().withMode(mode), com.huntersandgates.platform.PowerCatalog.get());
                        }));
                openChoices("Monarch population", anchor, choices, false);
            }, editable());
            button(draft.monarchs().exceptionalAwakenings() ? "Rare reawakening: on" : "Rare reawakening: off",
                    "Permit exceptional ordinary Hunter breakthroughs from qualifying successful raids", () -> {
                        draft = draft.withMonarchs(draft.monarchs().withExceptionalAwakenings(!draft.monarchs().exceptionalAwakenings()));
                        repopulate();
                    }, editable() && draft.monarchs().active());
        }
        @Override String detail() {
            return switch (draft.monarchs().mode()) {
                case LEGACY -> "Preserves this world's existing progression and family acquisition rules.";
                case PLAYER_EXCLUSIVE -> "Player Monarchs; ordinary NPC mastery. Earned powers and raw strength remain saved.";
                case UNIQUE -> "One holder per Monarch; NPC candidacy requires an explicit authored introduction.";
                case LIVING_WORLD -> "Rare NPC candidates earn progress independently; one holder per Monarch. Custom power odds still apply.";
                case UNRESTRICTED -> "Independent NPC candidates; native acquisition and resource requirements still apply.";
            };
        }
    }

    private final class MasteryRow extends RuleRow {
        final FamilyInfo info;
        MasteryRow(FamilyInfo info) {
            super(info == null ? "World NPC mastery rule" : info.name() + (info.implemented() ? "" : " — Planned"), info); this.info = info;
            MasteryRule rule = current();
            boolean edit = editable() && (info == null || info.implemented() && info.npcUse());
            dropdown(rule == null ? "World default" : words(rule.mode()), "Controls effective ability stage, not hunter rank",
                    anchor -> pickMastery(info, anchor, false), edit);
            dropdown(rule == null ? "Inherits world rule" : rule.mode() == MasteryMode.RESTRICTED ? "Cap: " + rule.cap().displayName()
                    : rule.mode() == MasteryMode.BALANCED ? "Native aptitude" : "All earned stages", "Restricted mode may cap Beginner through Master",
                    anchor -> pickMastery(info, anchor, true), edit && rule != null && rule.mode() == MasteryMode.RESTRICTED);
        }
        private MasteryRule current() { return info == null ? draft.npcMastery() : draft.family(info.id()).npcMastery(); }
        @Override void renderDetails(GuiGraphics g,int left,int top,int rowWidth){
            if(info!=null&&(!info.implemented()||!info.npcUse())){
                super.renderDetails(g,left,top,rowWidth);
                return;
            }
            MasteryRule effective=info==null?draft.npcMastery():draft.npcMasteryFor(info.id());
            int x=left+5,w=rowWidth-10,y=top+MasteryPresentation.captionY(layout.dense);
            String source=info==null?"WORLD POLICY":current()==null?"INHERITED":"FAMILY OVERRIDE";
            int color=MasteryPresentation.color(effective);
            line(g,source+" • "+MasteryPresentation.limit(effective),x,y,w,color);
            int stripY=top+MasteryPresentation.stripY(layout.dense);
            PowerMastery[] stages=PowerMastery.values();
            int gap=3,span=w+gap;
            for(int i=0;i<stages.length;i++){
                int sx=x+i*span/stages.length,sw=x+(i+1)*span/stages.length-gap-sx;
                int state=MasteryPresentation.stageState(effective,stages[i]);
                int edge=state==1?color:CivicStyle.EDGE;
                int fill=state==1?CivicStyle.SELECTED:state<0?CivicStyle.DISABLED:CivicStyle.HEADER;
                CivicTheme.surface(g,sx,stripY,sw,15,fill,edge);
                String label=stages[i].displayName();
                if(font.width(label)>sw-6)label=MasteryPresentation.shortName(stages[i]);
                CivicTheme.line(g,font,label,sx+3,stripY+4,sw-6,state==1?TEXT:MUTED);
            }
        }
        @Override String detail() {
            if (info != null && !info.implemented()) return "Planned family — no NPC ability kit to configure yet.";
            if (info != null && !info.npcUse()) return "NPC use is not implemented for this family.";
            return current() == null ? "Per-family override is off; the world rule applies." : "Earned native mastery is preserved when the effective cap changes.";
        }
    }

    private static String wordsCategory(String value) {
        String text = value.replace('_', ' ');
        return text.isEmpty() ? "" : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
