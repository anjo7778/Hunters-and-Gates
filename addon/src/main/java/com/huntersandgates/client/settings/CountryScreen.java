package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.BorderPolicy;
import com.huntersandgates.country.CountryModel.Relation;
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
    private Button apply;
    private Button reload;

    private record EditDraft(String name, String capital, BorderPolicy border, boolean migration,
                             boolean aid, long revision) {
        Edit value(int country) { return new Edit(country, name, capital, border, migration, aid); }
    }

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
        int content = Math.min(680, width - 24), left = (width - content) / 2;
        int top;
        if (isCreationDraft()) {
            top = 52;
        } else {
            int tabWidth = (content - 16) / 5;
            for (Page value : Page.values()) {
                var button = Button.builder(Component.literal(value.label), ignored -> {
                    page = value; pageIndex = 0; rebuildWidgets();
                }).bounds(left + value.ordinal() * (tabWidth + 4), 40, tabWidth, 20).build();
                button.active = value != page;
                addRenderableWidget(button);
            }
            addCountrySelector(left, content);
            top = 96;
        }
        list = addRenderableWidget(new CountryList(content, Math.max(32, height - top - 61), top));
        list.setX(left);
        populate();
        int footer = Math.min(510, width - 24), footerLeft = (width - footer) / 2, buttonWidth = (footer - 8) / 3;
        apply = addRenderableWidget(Button.builder(Component.literal(isCreationDraft() ? "Use for this world" : "Apply country changes"),
                ignored -> applyDraft()).bounds(footerLeft, height - 25, buttonWidth, 20).build());
        reload = addRenderableWidget(Button.builder(Component.literal(isCreationDraft() ? "Revert changes" : "Reload current"), ignored -> {
            if (isCreationDraft()) {
                draftConfig = baselineConfig; draftPhysicalCities = baselinePhysicalCities;
                resetCreationInputs(); creationValid = true; resultStatus = "draft";
                message = "Unapplied creation changes reverted."; rebuildWidgets();
            } else CountryClient.read(this);
        }).bounds(footerLeft + buttonWidth + 4, height - 25, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), ignored -> onClose())
                .bounds(footerLeft + (buttonWidth + 4) * 2, height - 25, buttonWidth, 20).build());
        updateButtons();
        if (!isCreationDraft() && !requested) { requested = true; CountryClient.read(this); }
    }

    private void addCountrySelector(int left, int content) {
        int pagerWidth = 104;
        int selectorWidth = Math.max(80, content - pagerWidth - 8);
        var previous = addRenderableWidget(Button.builder(Component.literal("<"), ignored -> selectRelative(-1))
                .bounds(left, 68, 20, 20).build());
        previous.setTooltip(Tooltip.create(Component.literal("Previous country")));
        var country = selectedCountry();
        String name = country == null ? "Countries" : country.name();
        var label = addRenderableWidget(Button.builder(Component.literal(name), ignored -> {
            page = Page.OVERVIEW; pageIndex = 0; rebuildWidgets();
        }).bounds(left + 24, 68, selectorWidth - 48, 20).build());
        label.setTooltip(Tooltip.create(Component.literal("Selected country: " + name + ". Open the country overview.")));
        var next = addRenderableWidget(Button.builder(Component.literal(">"), ignored -> selectRelative(1))
                .bounds(left + selectorWidth - 20, 68, 20, 20).build());
        next.setTooltip(Tooltip.create(Component.literal("Next country")));
        previous.active = next.active = snapshot != null && snapshot.countries().size() > 1 && !pending;
        label.active = !pending;
        int pagerX = left + content - pagerWidth;
        var back = addRenderableWidget(Button.builder(Component.literal("<"), ignored -> { pageIndex--; rebuildWidgets(); })
                .bounds(pagerX, 68, 20, 20).build());
        back.setTooltip(Tooltip.create(Component.literal("Previous page")));
        var forward = addRenderableWidget(Button.builder(Component.literal(">"), ignored -> { pageIndex++; rebuildWidgets(); })
                .bounds(pagerX + pagerWidth - 20, 68, 20, 20).build());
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
            snapshot = reply.snapshot();
            if (reply.status().equals("loaded")) { drafts.clear(); conflict = false; }
            else if (reply.status().equals("applied")) {
                if (pendingAction.equals("edit")) drafts.remove(pendingCountry);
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

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        String subtitle;
        if (isCreationDraft()) subtitle = "New world setup • boundaries are fixed after generation";
        else if (snapshot == null) subtitle = "Requesting public country records";
        else if (!snapshot.healthy() || snapshot.player() == null) subtitle = "Country records are unavailable";
        else subtitle = "Nationality: " + countryName(snapshot.player().nationality()) + " • Residence: " + countryName(snapshot.player().residence());
        graphics.drawCenteredString(font, font.plainSubstrByWidth(subtitle, width - 20), width / 2, 25, 0xB7C5D6);
        if (!isCreationDraft()) {
            int content = Math.min(680, width - 24), left = (width - content) / 2;
            graphics.drawCenteredString(font, (pageIndex + 1) + "/" + pageCount(), left + content - 52, 74, 0xB7C5D6);
        }
        String status = message;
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
                    list.row(new InfoRow("#" + (pageIndex * PAGE_SIZE + i + 1) + "  " + row.name(),
                            "Registered " + row.rank() + " • Level " + row.level() + " • " + (row.guild().isBlank() ? "Independent" : row.guild())));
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
                ? "Modern buildings appear as new areas generate when Physical cities is on. Turning it off keeps country and city-site records."
                : "Country boundaries and city sites remain available. This setup does not include physical city generation."));
        list.row(new InfoRow("Borders and migration", "Laws govern registration and travel permissions, not invisible walls. Countries do not make NPCs hostile to every foreigner."));
    }

    private void populatePolicy(CountryView country) {
        list.row(new InfoRow(snapshot.canEdit() ? "World-owner country settings" : "Public country laws",
                snapshot.canEdit() ? "Rename the country or capital and edit its laws. Geometry is fixed; changes apply only after Apply country changes."
                        : "Only the singleplayer world owner can edit these laws. Your own residence requests are available under City sites."));
        list.row(new NamesRow(country));
        list.row(new LawsRow(country));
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
        if (snapshot == null) return 1;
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
            var button = Button.builder(Component.literal(label), ignored -> action.run()).bounds(0, 0, 100, 20).build();
            button.active = active; button.setTooltip(Tooltip.create(Component.literal(hint))); widgets.add(button); return button;
        }
        EditBox text(String label, String value, Consumer<String> change, boolean active) {
            var box = new EditBox(font, 0, 0, 100, 20, Component.literal(label));
            box.setMaxLength(48); box.setValue(value); box.setHint(Component.literal(label));
            box.setFilter(input -> input.codePoints().noneMatch(Character::isISOControl));
            box.setResponder(change); box.active = active;
            box.setTooltip(Tooltip.create(Component.literal(label + ": 1–48 visible characters")));
            widgets.add(box); return box;
        }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            graphics.drawString(font, font.plainSubstrByWidth(name, rowWidth), left, top + 2, 0xFFFFFF, false);
            int column = (rowWidth - Math.max(0, widgets.size() - 1) * 6) / Math.max(1, widgets.size());
            for (int i = 0; i < widgets.size(); i++) {
                var widget = widgets.get(i); widget.setX(left + i * (column + 6)); widget.setY(top + 17); widget.setWidth(column);
                widget.render(graphics, mouseX, mouseY, partialTick);
            }
            graphics.drawString(font, font.plainSubstrByWidth(detail(), rowWidth), left, top + 43, 0xA8B6C5, false);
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
            graphics.drawString(font, font.plainSubstrByWidth(name, rowWidth), left, top + 2, 0xC5E3FF, false);
            var lines = font.split(Component.literal(information), rowWidth);
            for (int i = 0; i < Math.min(4, lines.size()); i++) graphics.drawString(font, lines.get(i), left, top + 17 + i * 10, 0xA8B6C5, false);
        }
    }

    private final class NumberRow extends Row {
        final String information;
        NumberRow(String name, String key, int min, int max, String information) {
            super(name); this.information = information;
            var field = new EditBox(font, 0, 0, 100, 20, Component.literal(name));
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
        RelationRow(CountryView country, CountryView other) {
            super(other.name()); this.other = other;
            var current = relation(country.id(), other.id());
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
}
