package com.huntersandgates.client.settings;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicy.*;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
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
        int contentWidth = Math.min(680, width - 24), left = (width - contentWidth) / 2;
        int tabCount = isCreationDraft() ? 4 : 5;
        int tabWidth = (contentWidth - 4 * (tabCount - 1)) / tabCount;
        for (Page choice : Page.values()) {
            var button = Button.builder(Component.literal(choice.title), ignored -> {
                page = choice;
                query = "";
                rebuildWidgets();
            }).bounds(left + choice.ordinal() * (tabWidth + 4), 40, tabWidth, 20).build();
            button.active = choice != page;
            addRenderableWidget(button);
        }
        countries = addRenderableWidget(Button.builder(Component.literal(CountryClient.ENTRY_LABEL), ignored -> {
            if (isCreationDraft() && parent instanceof CreateWorldScreen world) CountryClient.openCreation(this, world);
            else CountryClient.openWorld(this);
        }).bounds(left + 3 * (tabWidth + 4), 40, tabWidth, 20).build());
        if (!isCreationDraft()) {
            addRenderableWidget(Button.builder(Component.literal("Hunter society"), ignored -> SocietyClient.open(this))
                    .bounds(left + 4 * (tabWidth + 4), 40, tabWidth, 20).build());
        }
        String viewLabel = page == Page.AWAKENING ? (familyOdds ? "Family weights" : "Rarity pools")
                : showPlanned ? "All families" : "Implemented only";
        addRenderableWidget(Button.builder(Component.literal(viewLabel), ignored -> {
            if (page == Page.AWAKENING) familyOdds = !familyOdds;
            else showPlanned = !showPlanned;
            rebuildWidgets();
        }).bounds(left, 84, 132, 20).build());
        var search = new EditBox(font, left + 138, 84, contentWidth - 138, 20, Component.literal("Find family or category"));
        search.setMaxLength(80);
        search.setHint(Component.literal("Find family or category"));
        search.setValue(query);
        search.active = page != Page.AWAKENING || familyOdds;
        search.setResponder(value -> { query = value; repopulate(); });
        addRenderableWidget(search);

        list = addRenderableWidget(new RuleList(contentWidth, Math.max(36, height - 170), 110));
        list.setX(left);
        repopulate();

        int footerWidth = Math.min(510, width - 24), footerLeft = (width - footerWidth) / 2;
        int buttonWidth = (footerWidth - 8) / 3;
        apply = addRenderableWidget(Button.builder(Component.literal(isCreationDraft() ? "Use for this world" : "Apply changes"),
                ignored -> applyDraft()).bounds(footerLeft, height - 25, buttonWidth, 20).build());
        reload = addRenderableWidget(Button.builder(Component.literal(isCreationDraft() ? "Revert changes" : "Reload current"), ignored -> {
            if (isCreationDraft()) { draft = baseline; message = "Unapplied changes reverted."; rebuildWidgets(); }
            else PowerSettingsClient.read(this);
        }).bounds(footerLeft + buttonWidth + 4, height - 25, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), ignored -> onClose())
                .bounds(footerLeft + (buttonWidth + 4) * 2, height - 25, buttonWidth, 20).build());
        updateButtons();
        if (!isCreationDraft() && !requested) {
            requested = true;
            PowerSettingsClient.read(this);
        }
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        String state = isCreationDraft() ? "New world setup" : revision < 0 ? "Requesting server settings"
                : (canEdit ? "World owner" : "Read-only: world-owner editing") + "  |  Revision " + revision;
        if (draft != null && !draft.equals(baseline)) state += "  |  Unapplied changes";
        graphics.drawCenteredString(font, state, width / 2, 25, 0xB7C5D6);
        graphics.drawCenteredString(font, font.plainSubstrByWidth(page.description, width - 20), width / 2, 67, 0xC9D0D8);
        var lines = font.split(Component.literal(message == null ? "" : message), width - 24);
        for (int i = 0; i < Math.min(2, lines.size()); i++) graphics.drawString(font, lines.get(i), 12, height - 52 + i * 10,
                conflict || resultStatus.equals("invalid") ? 0xFFC477 : 0xB7C5D6, false);
    }

    private void repopulate() {
        if (list == null) return;
        double scroll = list.getScrollAmount();
        list.clearRows();
        if (draft == null) { list.row(new InfoRow("Waiting for this world's settings", "The server supplies permissions and current values.")); return; }
        if (legacyUniqueBlocked) list.row(new InfoRow("Unique claims are paused in this upgraded world",
                "Older saved hunters have not all been indexed. Existing holders keep their powers."));
        if (!canEdit && !notice.isBlank()) list.row(new InfoRow("World status", notice));
        if (page == Page.AWAKENING && !familyOdds) {
            list.row(new StartRow());
            list.row(new InfoRow("Random rarity pools", "Player and NPC pools are separate. Empty groups are skipped; rarity changes frequency, never strength."));
            for (Rarity rarity : Rarity.values()) list.row(new PoolRow(rarity));
        } else {
            if (page == Page.MASTERY) {
                list.row(new MasteryRow(null));
                list.row(new InfoRow("Keep earned mastery", "Restricted sets a cap; Balanced uses native aptitude; Unrestricted permits all earned stages. No mode grants XP."));
                if (!ModList.get().isLoaded("hunter_society")) list.row(new InfoRow("Hunter Society is not installed",
                        "These world rules are saved for its NPC integration. The optional mod is needed for managed hunters."));
            }
            String filter = query.trim().toLowerCase(Locale.ROOT);
            for (FamilyInfo family : catalog) {
                if (!showPlanned && !family.implemented()) continue;
                if (!filter.isEmpty() && !(family.name() + " " + family.id() + " " + family.category()).toLowerCase(Locale.ROOT).contains(filter)) continue;
                if (draft.family(family.id()) == null) continue;
                list.row(page == Page.MASTERY ? new MasteryRow(family) : new FamilyRow(family));
            }
        }
        list.setScrollAmount(scroll);
    }

    private void family(String id, FamilyRule rule) {
        var rules = new LinkedHashMap<>(draft.families());
        rules.put(id, rule);
        draft = new PowerPolicy(rules, draft.playerPools(), draft.npcPools(), draft.npcMastery(), draft.playerStart());
        updateButtons();
    }

    private void pool(Rarity rarity, boolean npc, int value) {
        var pools = new EnumMap<Rarity, Integer>(Rarity.class);
        pools.putAll(npc ? draft.npcPools() : draft.playerPools());
        pools.put(rarity, value);
        draft = new PowerPolicy(draft.families(), npc ? draft.playerPools() : pools, npc ? pools : draft.npcPools(), draft.npcMastery(), draft.playerStart());
        updateButtons();
    }

    private void start(PlayerStart choice) {
        draft = new PowerPolicy(draft.families(), draft.playerPools(), draft.npcPools(), draft.npcMastery(), choice);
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
        return PowerSelection.probabilities(draft, PowerCatalog.get(), npc, id -> availableForDraw(id, npc));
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

    private final class RuleList extends ContainerObjectSelectionList<RuleRow> {
        RuleList(int width, int height, int top) { super(Minecraft.getInstance(), width, height, top, 58); }
        @Override public int getRowWidth() { return getWidth() - 12; }
        @Override protected int getScrollbarPosition() { return getX() + getWidth() - 6; }
        void row(RuleRow row) { addEntry(row); }
        void clearRows() { clearEntries(); }
    }

    private abstract class RuleRow extends ContainerObjectSelectionList.Entry<RuleRow> {
        final List<AbstractWidget> widgets = new ArrayList<>();
        final String name;
        RuleRow(String name) { this.name = name; }
        abstract String detail();
        boolean enabled() { return editable(); }
        void place(int x, int y, int width) {
            int column = (width - (widgets.size() - 1) * 6) / Math.max(1, widgets.size());
            for (int i = 0; i < widgets.size(); i++) {
                var widget = widgets.get(i);
                widget.setX(x + i * (column + 6)); widget.setY(y + 15); widget.setWidth(column);
            }
        }
        Button button(String text, String hint, Runnable action, boolean active) {
            var button = Button.builder(Component.literal(text), ignored -> action.run()).bounds(0, 0, 100, 20).build();
            button.active = active;
            button.setTooltip(Tooltip.create(Component.literal(name + ": " + hint)));
            widgets.add(button);
            return button;
        }
        EditBox number(String label, int value, IntConsumer change, boolean active) {
            var field = new EditBox(font, 0, 0, 100, 20, Component.literal(name + " " + label));
            field.setMaxLength(6);
            field.setFilter(text -> text.matches("[0-9]{0,6}") && (text.isEmpty() || Integer.parseInt(text) <= PowerPolicy.MAX_WEIGHT));
            field.setValue(Integer.toString(value));
            field.setTooltip(Tooltip.create(Component.literal(name + " " + label + " (0–100000)")));
            field.setHint(Component.literal("0"));
            field.setResponder(text -> change.accept(text.isEmpty() ? 0 : Integer.parseInt(text)));
            field.active = active;
            widgets.add(field);
            return field;
        }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            graphics.drawString(font, font.plainSubstrByWidth(name, rowWidth), left, top + 2, 0xFFFFFF, false);
            place(left, top, rowWidth);
            for (AbstractWidget widget : widgets) widget.render(graphics, mouseX, mouseY, partialTick);
            graphics.drawString(font, font.plainSubstrByWidth(detail(), rowWidth), left, top + 40, 0xA8B6C5, false);
        }
        @Override public List<? extends GuiEventListener> children() { return widgets; }
        @Override public List<? extends NarratableEntry> narratables() { return widgets; }
    }

    private final class InfoRow extends RuleRow {
        final String information;
        InfoRow(String name, String information) { super(name); this.information = information; }
        @Override String detail() { return information; }
        @Override public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            graphics.drawString(font, font.plainSubstrByWidth(name, rowWidth), left, top + 2, 0xC5E3FF, false);
            var lines = font.split(Component.literal(information), rowWidth);
            for (int i = 0; i < Math.min(3, lines.size()); i++) graphics.drawString(font, lines.get(i), left, top + 17 + i * 10, 0xA8B6C5, false);
        }
    }

    private final class FamilyRow extends RuleRow {
        final FamilyInfo info;
        FamilyRow(FamilyInfo info) {
            super(info.name() + (info.implemented() ? "" : " — Planned")); this.info = info;
            FamilyRule rule = draft.family(info.id());
            boolean edit = editable() && info.implemented();
            if (page == Page.AVAILABILITY) {
                button(availability(rule.availability()), "Who may acquire this family", () -> {
                    FamilyRule old = draft.family(info.id());
                    Availability value = next(old.availability(), Availability.values());
                    family(info.id(), new FamilyRule(value, old.rarity(), old.playerWeight(), old.npcWeight(), old.npcOptIn(),
                            value == Availability.UNIQUE && old.reservePlayer(), old.npcMastery()));
                    repopulate();
                }, edit);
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
                button(words(rule.rarity()), "Rarity pool; this never caps strength", () -> {
                    FamilyRule old = draft.family(info.id());
                    family(info.id(), new FamilyRule(old.availability(), next(old.rarity(), Rarity.values()), old.playerWeight(), old.npcWeight(),
                            old.npcOptIn(), old.reservePlayer(), old.npcMastery())); repopulate();
                }, edit);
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
            super(words(rarity) + " pool  —  Player / NPC weights"); this.rarity = rarity;
            number("player pool weight", draft.playerPools().get(rarity), value -> pool(rarity, false, value), editable());
            number("NPC pool weight", draft.npcPools().get(rarity), value -> pool(rarity, true, value), editable());
        }
        @Override String detail() {
            double player = probabilities(false).entrySet().stream().filter(entry -> draft.family(entry.getKey()).rarity() == rarity).mapToDouble(Map.Entry::getValue).sum();
            double npc = probabilities(true).entrySet().stream().filter(entry -> draft.family(entry.getKey()).rarity() == rarity).mapToDouble(Map.Entry::getValue).sum();
            return "Base eligible pool: player " + percentage(player) + "  |  NPC " + percentage(npc);
        }
    }

    private final class StartRow extends RuleRow {
        StartRow() {
            super("World owner's first awakening");
            var choice = draft.playerStart();
            button(switch (choice.mode()) { case RANDOM -> "Random family"; case RARITY -> "Choose rarity"; case FAMILY -> "Choose family"; },
                    "Only the owner's first assignment; existing family is preserved", () -> {
                StartMode next = next(draft.playerStart().mode(), StartMode.values());
                String family = next == StartMode.FAMILY ? startFamilies().stream().findFirst().map(FamilyInfo::id).orElse("") : "";
                if (next == StartMode.FAMILY && family.isEmpty()) return;
                start(new PlayerStart(next, draft.playerStart().rarity(), family));
            }, editable());
            String value = choice.mode() == StartMode.FAMILY ? catalog.stream().filter(info -> info.id().equals(choice.familyId())).findFirst().map(FamilyInfo::name).orElse(choice.familyId())
                    : choice.mode() == StartMode.RARITY ? words(choice.rarity()) : "Uses player odds";
            button(value, "Availability and unique ownership still apply", () -> {
                var current = draft.playerStart();
                if (current.mode() == StartMode.RARITY) start(new PlayerStart(current.mode(), next(current.rarity(), Rarity.values()), ""));
                else if (current.mode() == StartMode.FAMILY) {
                    var ids = startFamilies().stream().map(FamilyInfo::id).toArray(String[]::new);
                    if (ids.length > 0) start(new PlayerStart(current.mode(), current.rarity(), next(current.familyId(), ids)));
                }
            }, editable() && choice.mode() != StartMode.RANDOM);
        }
        private List<FamilyInfo> startFamilies() { return catalog.stream().filter(info -> info.implemented() && info.playerUse()).toList(); }
        @Override String detail() {
            var odds = PowerSelection.probabilities(draft, PowerCatalog.get(), false, draft.playerStart(), id -> availableForDraw(id, false));
            return odds.isEmpty() ? "No eligible family for this choice; the owner will remain unassigned."
                    : "First assignment only. Existing families, ranks and XP stay saved.";
        }
    }

    private final class MasteryRow extends RuleRow {
        final FamilyInfo info;
        MasteryRow(FamilyInfo info) {
            super(info == null ? "World NPC mastery rule" : info.name() + (info.implemented() ? "" : " — Planned")); this.info = info;
            MasteryRule rule = current();
            boolean edit = editable() && (info == null || info.implemented() && info.npcUse());
            button(rule == null ? "World default" : words(rule.mode()), "Controls effective ability stage, not hunter rank", () -> {
                MasteryRule old = current();
                MasteryRule value;
                if (old == null) value = new MasteryRule(MasteryMode.RESTRICTED, PowerMastery.MASTER);
                else if (old.mode() == MasteryMode.UNRESTRICTED && info != null) value = null;
                else value = new MasteryRule(next(old.mode(), MasteryMode.values()), PowerMastery.MASTER);
                change(value); repopulate();
            }, edit);
            button(rule == null ? "Inherits world rule" : rule.mode() == MasteryMode.RESTRICTED ? "Cap: " + rule.cap().displayName()
                    : rule.mode() == MasteryMode.BALANCED ? "Native aptitude" : "All earned stages", "Restricted mode may cap Beginner through Master", () -> {
                MasteryRule old = current();
                var caps = Arrays.stream(PowerMastery.values()).filter(stage -> stage != PowerMastery.TRANSCENDENT).toArray(PowerMastery[]::new);
                change(new MasteryRule(old.mode(), next(old.cap(), caps))); repopulate();
            }, edit && rule != null && rule.mode() == MasteryMode.RESTRICTED);
        }
        private MasteryRule current() { return info == null ? draft.npcMastery() : draft.family(info.id()).npcMastery(); }
        private void change(MasteryRule mastery) {
            if (info == null) draft = new PowerPolicy(draft.families(), draft.playerPools(), draft.npcPools(), mastery, draft.playerStart());
            else {
                FamilyRule old = draft.family(info.id());
                family(info.id(), new FamilyRule(old.availability(), old.rarity(), old.playerWeight(), old.npcWeight(), old.npcOptIn(), old.reservePlayer(), mastery));
            }
            updateButtons();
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
