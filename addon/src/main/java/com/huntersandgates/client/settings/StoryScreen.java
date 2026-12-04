package com.huntersandgates.client.settings;

import com.huntersandgates.story.StoryNetwork;
import com.huntersandgates.story.StoryView;
import com.huntersandgates.story.voice.StoryVoiceClient;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Optional journal and readable scenes. Closing or skipping a line never completes a quest. */
public final class StoryScreen extends Screen {
    private enum Tab { LEAD, CAMPAIGN, DIALOGUE, RECORD }
    private record Choice(String label, Runnable action, boolean enabled, String hint) {}
    private static final AtomicLong REQUESTS = new AtomicLong(1);
    private final Screen parent;
    private StoryView view;
    private Tab tab = Tab.LEAD;
    private int left, panelWidth, page, lineIndex;
    private ReadingLayout reading;
    private List<FormattedCharSequence> lines = List.of();
    private long pending = -1, requestedAt;
    private boolean initialRead;
    private boolean campaignDialogue, continuingTemple;
    private StoryControlLayout controls;
    private String status = "Loading your story journal";

    public StoryScreen(Screen parent, StoryView view) {
        super(Component.literal("Story journal"));
        this.parent = parent; this.view = view; this.initialRead = view == null;
        if (view != null) status = "Private journal";
    }

    @Override protected void init() {
        font = CivicTypography.body();
        left = Math.max(8, (width - 780) / 2); panelWidth = Math.min(780, width - 16);
        reading = null;
        var choices = choices();
        controls = StoryControlLayout.forChoices(Math.max(1, panelWidth), choices.size());
        if (panelWidth < 200 || !ReadingLayout.canFit(height - controls.reservedHeight(), 76, 11)) {
            if (panelWidth >= 60 && height >= 40) button("Back", left, height - 28, panelWidth, this::onClose, true, false, "Close the journal");
            return;
        }
        int topWidth = (panelWidth - 16) / 5;
        for (int i = 0; i < Tab.values().length; i++) {
            Tab next = Tab.values()[i];
            String title = switch (next) { case LEAD -> "Your lead"; case CAMPAIGN -> "Campaign"; case DIALOGUE -> "Dialogue"; case RECORD -> "Record"; };
            button(title, left + i * (topWidth + 4), 43, topWidth, () -> changeTab(next), true, tab == next, title);
        }
        button("Refresh", left + 4 * (topWidth + 4), 43, topWidth, () -> request(StoryNetwork.Action.READ), pending < 0, false, "Read your latest encounter progress");
        rebuildText();
        reading = new ReadingLayout(height - controls.reservedHeight(), 76, 11, lines.size(), page); page = reading.page;
        for (int i = 0; i < choices.size(); i++) {
            var choice = choices.get(i);
            button(choice.label(), controls.x(left, i), controls.y(height, i), controls.buttonWidth(), choice.action(),
                    choice.enabled() && pending < 0, false, choice.hint());
        }
        int third = (panelWidth - 8) / 3;
        button("Previous page", left, height - 28, third, () -> { page--; rebuildWidgets(); }, page > 0, false, "Read the previous page");
        button("More", left + third + 4, height - 28, third, () -> { page++; rebuildWidgets(); }, page + 1 < reading.pages, false, "Read the next page");
        button("Back", left + 2 * (third + 4), height - 28, third, this::onClose, true, false, "Return without changing the temple's choice");
        if (initialRead) { initialRead = false; request(StoryNetwork.Action.READ); }
    }

    private void changeTab(Tab next) {
        cancelAudio();
        if (next == Tab.DIALOGUE) campaignDialogue = tab == Tab.CAMPAIGN;
        tab = next; page = 0; rebuildWidgets();
    }

    private void rebuildText() {
        var out = new ArrayList<FormattedCharSequence>();
        if (view == null) append(out, status);
        else if (tab == Tab.LEAD) {
            append(out, "STARTING ERA  /  " + view.era());
            append(out, view.chapter()); append(out, "");
            append(out, view.objective()); append(out, "");
            append(out, view.route());
            if (!view.templeStatus().isBlank()) { append(out, ""); append(out, view.templeStatus()); }
            if (!view.gate().isBlank()) { append(out, ""); append(out, view.gate()); }
            if ("AVAILABLE".equals(view.offer()) || "ACCEPTED".equals(view.offer()) || "DEFERRED".equals(view.offer())) {
                append(out, "");
                append(out, "Later sets aside this journal lead. It does not reject the temple's own System offer.");
            }
        } else if (tab == Tab.CAMPAIGN) {
            var quest = view.quest();
            append(out, quest.title()); append(out, ""); append(out, quest.objective());
            for (String goal : quest.goals()) append(out, "• " + goal);
            if (!quest.detail().isBlank()) { append(out, ""); append(out, quest.detail()); }
            if (!quest.actors().isEmpty()) {
                append(out, ""); append(out, "YOUR EXPEDITION");
                for (String actor : quest.actors()) append(out, actor);
            }
        } else if (tab == Tab.RECORD) {
            if (!view.quest().history().isEmpty()) {
                append(out, "CAMPAIGN RECORD");
                for (String entry : view.quest().history()) { append(out, entry); append(out, ""); }
            }
            if (view.journal().isEmpty()) append(out, "Your choices and observed milestones will appear here.");
            else for (String entry : view.journal()) { append(out, entry); append(out, ""); }
        } else {
            var dialogue = activeDialogue();
            lineIndex = Math.clamp(lineIndex, 0, Math.max(0, dialogue.size() - 1));
            if (dialogue.isEmpty()) append(out, "There is no dialogue for this record.");
            else {
                var line = dialogue.get(lineIndex);
                append(out, line.speaker() + "  /  " + (lineIndex + 1) + " of " + dialogue.size());
                append(out, ""); append(out, line.text());
            }
        }
        lines = List.copyOf(out);
    }

    private List<Choice> choices() {
        if (view == null) return List.of();
        if (!view.healthy()) return view.quest().options().stream().filter(option -> option.id().equals("LEAVE"))
                .map(option -> new Choice(option.label(), () -> requestQuest(option.id()), option.enabled(), option.hint())).toList();
        if (tab == Tab.CAMPAIGN) return view.quest().options().stream().map(option ->
                new Choice(option.label(), () -> requestQuest(option.id()), option.enabled()
                        && (view.quest().healthy() || option.id().equals("LEAVE")), option.hint())).toList();
        if (tab == Tab.DIALOGUE) return List.of(
                new Choice("Earlier line", () -> moveLine(-1), lineIndex > 0, "Revisit an earlier line"),
                new Choice("Next line", () -> moveLine(1), lineIndex + 1 < activeDialogue().size(), "Continue the conversation"),
                new Choice("Replay line", this::playLine, !activeDialogue().isEmpty(), "Replay the spoken line; the full text is always visible"),
                new Choice("Watch scene", this::watchScene, view.stage().permitted() && !activeDialogue().isEmpty(),
                        view.stage().permitted() ? "Watch this scene. Escape returns immediately; combat interrupts it." : view.stage().reason()),
                new Choice(campaignDialogue ? "Campaign lines" : "Journal lines", () -> {
                    cancelAudio(); campaignDialogue = !campaignDialogue; lineIndex = 0; page = 0; rebuildWidgets();
                }, view.quest().started(), "Switch between campaign dialogue and your temple journal"),
                new Choice(StoryVoiceClient.isAudioEnabled() ? "Audio: on" : "Audio: off", () -> {
                    StoryVoiceClient.setAudioEnabled(!StoryVoiceClient.isAudioEnabled()); rebuildWidgets();
                }, true, "Enable optional voice clips. Text remains visible"));
        var list = new ArrayList<Choice>();
        if (!view.started()) list.add(action("Start journal", StoryNetwork.Action.TRACK, "Start tracking your own story"));
        else if (view.enabled()) list.add(action("Pause journal", StoryNetwork.Action.PAUSE, "Pause journal observations while the world and active expedition continue"));
        else list.add(action("Resume", StoryNetwork.Action.RESUME, "Resume and check your current progress"));
        if (view.enabled()) {
            switch (view.offer()) {
                case "AVAILABLE" -> {
                    list.add(action("Follow lead", StoryNetwork.Action.ACCEPT, "Follow the Cartenon lead in your journal"));
                    list.add(action("Later", StoryNetwork.Action.DEFER, "Set this lead aside without declining the temple offer"));
                }
                case "ACCEPTED" -> {
                    list.add(action("Later", StoryNetwork.Action.DEFER, "You can return to this lead"));
                    if ("UNDECIDED".equals(view.approach())) {
                        list.add(action("Cautious", StoryNetwork.Action.CAUTIOUS, "Choose a cautious outlook for this conversation"));
                        list.add(action("Bold", StoryNetwork.Action.BOLD, "Choose a bold outlook for this conversation"));
                    }
                }
                case "DEFERRED" -> list.add(action("Revisit lead", StoryNetwork.Action.REOPEN, "Bring this journal lead back"));
                default -> {}
            }
        }
        if (tab == Tab.LEAD && view.templeAction()) list.add(action("Continue temple", StoryNetwork.Action.CONTINUE_TEMPLE,
                "Continue your existing native temple offer; encounter eligibility and rewards remain native"));
        return list;
    }

    private Choice action(String label, StoryNetwork.Action action, String hint) {
        return new Choice(label, () -> request(action), true, hint);
    }
    private void moveLine(int direction) {
        lineIndex += direction; page = 0; rebuildWidgets(); playLine();
    }
    private void playLine() {
        if (view == null || activeDialogue().isEmpty()) return;
        var line = activeDialogue().get(lineIndex);
        cancelAudio();
        StoryVoiceClient.playPrivate(activeSceneId(), line.id(), StoryPlayback.next(),
                line.speaker(), line.text(), line.profile(), line.sound());
    }
    private List<StoryView.Line> activeDialogue() { return campaignDialogue ? view.quest().dialogue() : view.dialogue(); }
    private String activeSceneId() { return campaignDialogue ? view.quest().sceneId() : view.sceneId(); }
    private void cancelAudio() {
        if (view == null) return;
        StoryVoiceClient.cancelScene(view.sceneId()); StoryVoiceClient.cancelScene(view.quest().sceneId());
    }
    private void watchScene() {
        if (minecraft == null || view == null || !view.stage().permitted() || activeDialogue().isEmpty()) return;
        if (!StorySceneDirector.mayBegin()) { status = "Finish your current encounter before watching a scene."; return; }
        cancelAudio();
        minecraft.setScreen(new StorySceneScreen(this, activeSceneId(), activeDialogue(), view.stage()));
    }
    private void request(StoryNetwork.Action action) {
        if (pending >= 0 || minecraft == null || minecraft.player == null) return;
        pending = REQUESTS.getAndIncrement(); requestedAt = System.nanoTime();
        continuingTemple = action == StoryNetwork.Action.CONTINUE_TEMPLE;
        status = "Updating journal";
        PacketDistributor.sendToServer(new StoryNetwork.Request(pending, view == null ? -1 : view.revision(), action));
        rebuildWidgets();
    }
    private void requestQuest(String action) {
        if (pending >= 0 || minecraft == null || minecraft.player == null || view == null) return;
        pending = REQUESTS.getAndIncrement(); requestedAt = System.nanoTime(); continuingTemple = false;
        status = "Updating expedition";
        PacketDistributor.sendToServer(new StoryNetwork.QuestRequest(pending, view.quest().revision(), action));
        rebuildWidgets();
    }
    void receive(StoryNetwork.Reply reply) {
        if (pending < 0 || reply.requestId() != pending) return;
        pending = -1;
        cancelAudio();
        if (view == null || !view.sceneId().equals(reply.view().sceneId())
                || !view.quest().sceneId().equals(reply.view().quest().sceneId())) { lineIndex = 0; page = 0; }
        view = reply.view(); status = reply.message(); rebuildWidgets();
        if (continuingTemple && reply.accepted() && minecraft != null && minecraft.screen == this) minecraft.setScreen(null);
        continuingTemple = false;
    }
    void liveUpdate(StoryView next) {
        if (pending >= 0 || view == null || next.revision() < view.revision() || next.quest().revision() < view.quest().revision()) return;
        if (!view.sceneId().equals(next.sceneId()) || !view.quest().sceneId().equals(next.quest().sceneId())) {
            cancelAudio(); lineIndex = 0; page = 0;
        }
        view = next; rebuildWidgets();
    }
    @Override public void tick() {
        super.tick();
        if (pending >= 0 && System.nanoTime() - requestedAt > 10_000_000_000L) {
            pending = -1; status = "No response. Refresh to try again."; rebuildWidgets();
        }
    }
    @Override public void removed() {
        cancelAudio();
        pending = -1; super.removed();
    }
    private void append(List<FormattedCharSequence> out, String text) {
        if (text.isEmpty()) out.add(Component.literal(" ").getVisualOrderText());
        else out.addAll(font.split(Component.literal(text), panelWidth - 20));
    }
    private Button button(String label, int x, int y, int w, Runnable action, boolean active, boolean selected, String hint) {
        var button = addRenderableWidget(CivicTheme.button(Component.literal(label), ignored -> action.run())
                .bounds(x, y, w, 20).selected(selected).build());
        button.active = active; button.setTooltip(Tooltip.create(Component.literal(hint))); return button;
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        CivicTheme.background(g, width, height);
        CivicTheme.header(g, font, left, 4, panelWidth, "STORY JOURNAL", status);
        if (reading == null) {
            CivicTheme.line(g, font, "Enlarge this window to read your journal.", left + 8, 66, panelWidth - 16, CivicTheme.MUTED);
            return;
        }
        CivicTheme.panel(g, left, 69, panelWidth, Math.max(18, height - 95 - controls.reservedHeight()), false);
        for (int i = reading.first; i < reading.end; i++)
            g.drawString(font, lines.get(i), left + 10, reading.y(i), CivicTheme.TEXT, false);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }
}
