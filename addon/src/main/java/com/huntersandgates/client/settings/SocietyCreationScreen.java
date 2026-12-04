package com.huntersandgates.client.settings;

import com.huntersandgates.society.generation.SocietyGenerationDraft;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Local new-world settings; only implemented founding/progression choices are editable here. */
final class SocietyCreationScreen extends Screen {
    private final Screen parent;
    private final Consumer<SocietyGenerationDraft> commit;
    private final SocietyGenerationDraft initial;
    private Mode mode;
    private Era era;
    private Population population;
    private boolean progression, exceptional;
    private String seedText;
    private String notice = "";
    private int page;

    SocietyCreationScreen(Screen parent, SocietyGenerationDraft initial, Consumer<SocietyGenerationDraft> commit) {
        super(Component.literal("Starting society"));
        this.parent = parent; this.commit = commit; this.initial = initial;
        mode = initial.mode(); era = initial.era(); population = initial.population();
        progression = initial.dynamicProgression(); exceptional = initial.exceptionalAwakenings();
        seedText = initial.seedOverride() == null ? "" : initial.seedOverride().toString();
    }

    @Override protected void init() {
        int w = Math.min(300, width - 24), x = (width - w) / 2;
        int y = Math.max(38, (height - 124) / 2);
        if (page == 0) {
            var modeButton = Button.builder(Component.literal("Mode: " + mode), b -> {
                mode = mode == Mode.ORIGINAL ? Mode.LEGACY : Mode.ORIGINAL; rebuildWidgets();
            }).bounds(x, y, w, 20).build();
            addRenderableWidget(modeButton);
            var pop = Button.builder(Component.literal("Population: " + population.target()), b -> {
                population = switch (population) {
                    case SMALL -> Population.NORMAL; case NORMAL -> Population.LARGE;
                    case LARGE, MASSIVE -> Population.SMALL;
                };
                b.setMessage(Component.literal("Population: " + population.target()));
            }).bounds(x, y + 24, w, 20).build();
            pop.active = mode == Mode.ORIGINAL; addRenderableWidget(pop);
            var seed = new EditBox(font, x, y + 48, w, 20, Component.literal("Optional signed society seed"));
            seed.setMaxLength(20); seed.setHint(Component.literal("Blank = use world seed")); seed.setValue(seedText);
            seed.setResponder(value -> seedText = value); seed.active = mode == Mode.ORIGINAL; addRenderableWidget(seed);
        } else {
            var eraButton = Button.builder(Component.literal("Starting era: " + eraLabel()), b -> {
                era = switch (era) {
                    case FIRST_AWAKENING -> Era.DEVELOPING;
                    case DEVELOPING -> Era.ESTABLISHED;
                    case ESTABLISHED -> Era.VETERAN;
                    case VETERAN -> Era.FIRST_AWAKENING;
                };
                b.setMessage(Component.literal("Starting era: " + eraLabel()));
                b.setTooltip(Tooltip.create(Component.literal(eraDescription())));
            }).bounds(x,y,w,20).build();
            eraButton.active = mode == Mode.ORIGINAL;
            eraButton.setTooltip(Tooltip.create(Component.literal(eraDescription())));
            addRenderableWidget(eraButton);
            addRenderableWidget(Button.builder(Component.literal("Earned extension growth: " + (progression ? "On" : "Off")), b -> {
                progression = !progression; b.setMessage(Component.literal("Earned extension growth: " + (progression ? "On" : "Off")));
            }).bounds(x,y+24,w,20).build()).active = mode == Mode.ORIGINAL;
            addRenderableWidget(Button.builder(Component.literal("Rare extension reawakening: " + (exceptional ? "On" : "Off")), b -> {
                exceptional = !exceptional; b.setMessage(Component.literal("Rare extension reawakening: " + (exceptional ? "On" : "Off")));
            }).bounds(x,y+48,w,20).build()).active = mode == Mode.ORIGINAL;
        }
        addRenderableWidget(Button.builder(Component.literal(page == 0 ? "Era and progression" : "Founding settings"), b -> {
            page = 1 - page; rebuildWidgets();
        }).bounds(x,y+72,w,20).build());
        int footer = height - 29;
        addRenderableWidget(Button.builder(Component.literal("Use society settings"), b -> apply())
                .bounds(x,footer,(w-4)/2,20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(x+(w+4)/2,footer,(w-4)/2,20).build());
    }

    private void apply() {
        Long seed = null;
        if (mode == Mode.ORIGINAL && !seedText.isBlank()) {
            try { seed = Long.parseLong(seedText.strip()); }
            catch (NumberFormatException invalid) { notice = "Enter a signed 64-bit integer or leave the seed blank."; return; }
        }
        commit.accept(new SocietyGenerationDraft(mode, seed, era, population, progression,
                initial.permanentNpcDeaths(), initial.dynamicGuildFormation(), initial.eventIntensity(), exceptional));
        onClose();
    }

    private String eraLabel() {
        return switch (era) {
            case FIRST_AWAKENING -> "First Awakening";
            case DEVELOPING -> "Developing";
            case ESTABLISHED -> "Established";
            case VETERAN -> "Veteran";
        };
    }

    private String eraDescription() {
        return switch (era) {
            case FIRST_AWAKENING -> "First-generation Hunters and no founding Hunter guilds. Formal Hunter services emerge through real regional activity.";
            case DEVELOPING -> "Early Hunter guilds and academies. Advanced Hunter services develop through completed local Hunter trade or crafting.";
            case ESTABLISHED -> "Established Hunter guilds, formal academies and advanced Hunter services, with years of prior world history.";
            case VETERAN -> "Mature Hunter guilds and services, older adult founder cohorts and decades of prior world history.";
        };
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        graphics.drawCenteredString(font, "Choose this world's starting Hunter society.", width / 2, 22, 0xFFCF80);
        if (!notice.isEmpty()) graphics.drawCenteredString(font, notice, width / 2, height - 43, 0xFF7777);
        else if (height >= 210) graphics.drawCenteredString(font,
                "Era sets the world's beginning; your progress is earned.", width / 2, height - 43, 0xA0A0A0);
    }

    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }
}
