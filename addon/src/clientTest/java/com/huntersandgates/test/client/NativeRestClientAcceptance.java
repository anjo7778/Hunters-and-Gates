package com.huntersandgates.test.client;

import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.ManualWaitActivity;
import com.huntersandgates.evolution.time.ManualWaitServer;
import com.huntersandgates.evolution.time.ManualWaitState;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/** Additional genuine connected-client activities, isolated from the original four WAIT receipts. */
public final class NativeRestClientAcceptance {
    private final RenderedCalendarClient client;
    private final NativeWaitClientProbe probe;
    private final Path output;
    private final Minecraft mc = Minecraft.getInstance();
    private final Map<String, Object> values = new LinkedHashMap<>();
    private final List<Map<String, Object>> sprintReports = new ArrayList<>();
    private String feedbackWindow = "automatic";
    private BlockPos bed;
    private UUID shutdownId;
    private ManualWaitState rejoined;
    private Map<String, Object> damageControl;
    private long rejoinedAt, observedAfter;

    NativeRestClientAcceptance(RenderedCalendarClient client, NativeWaitClientProbe probe, Path output) {
        this.client = client; this.probe = probe; this.output = output;
    }
    void plan() {
        sleep("sleep_morning", 23_000);
        client.serverAwait("original native morning wake closes sleep", p -> probe.ended(p, "sleep_morning"));
        retain("sleep_morning", ManualWaitState.Status.COMPLETED, ManualWaitState.Reason.NATIVE_MORNING_WAKE);
        client.command("display native morning receipt", "hunterclock waitstatus");
        client.capture("sleep_native_morning"); closeChat();

        sleep("sleep_manual", 18_000);
        client.serverAwait("manual bed exit has real native sleep progress", p -> probe.running(p, "sleep_manual"));
        client.waitFor("original bed leave button is rendered", () -> mc.screen instanceof InBedChatScreen);
        client.action("leave bed through original native UI", () -> client.click(Component.translatable("multiplayer.stopSleeping").getString()));
        client.serverAwait("manual bed exit interrupts rather than succeeds", p -> probe.ended(p, "sleep_manual"));
        retain("sleep_manual", ManualWaitState.Status.INTERRUPTED, ManualWaitState.Reason.UNSAFE_WORLD); closeChat();

        sleep("sleep_bed_loss", 18_000);
        client.serverAwait("bed loss control has real native sleep progress", p -> probe.running(p, "sleep_bed_loss"));
        client.serverAction("remove the actual admitted bed through native block removal", p -> p.serverLevel().destroyBlock(bed, false));
        client.serverAwait("original missing-bed handling interrupts sleep", p -> probe.ended(p, "sleep_bed_loss"));
        retain("sleep_bed_loss", ManualWaitState.Status.INTERRUPTED, ManualWaitState.Reason.UNSAFE_WORLD); closeChat();

        rest("rest_completed", 1, true);
        client.serverAwait("original food regeneration reaches real full health", p -> probe.ended(p, "rest_completed"));
        retain("rest_completed", ManualWaitState.Status.COMPLETED, ManualWaitState.Reason.NATIVE_FOOD_RECOVERED);
        client.command("display actual native food recovery receipt", "hunterclock waitstatus");
        client.capture("rest_native_food"); closeChat();

        rest("rest_damage", 105, false);
        client.serverAwait("damage-sensitive native rest is progressing", p -> probe.running(p, "rest_damage"));
        client.serverAction("actual native damage and ordinary healing cancel their net HP change", p -> {
            var receipt = ManualWaitServer.status(p.server).state(); float before = p.getHealth();
            check(receipt.running() && p.hurt(p.damageSources().generic(), Math.min(2, before / 2)), "Original rest damage did not execute");
            float wounded = p.getHealth(); check(Float.isFinite(wounded) && wounded < before && wounded > 0, "No actual native HP loss occurred");
            p.heal(before - wounded);
            check(Float.compare(p.getHealth(), before) == 0, "Original ordinary healing did not restore the controlled net-zero HP change");
            damageControl = Map.of("id", receipt.id().toString(), "game_time", p.serverLevel().getGameTime(),
                    "observed_reached_ticks", receipt.reachedTicks(), "before_health", before,
                    "after_damage", wounded, "after_heal", p.getHealth());
        });
        client.serverAwait("actual damage interrupts despite identical final health", p -> probe.ended(p, "rest_damage"));
        retain("rest_damage", ManualWaitState.Status.INTERRUPTED, ManualWaitState.Reason.UNSAFE_WORLD);

        rest("rest_resources", 105, false);
        client.serverAwait("resource-sensitive native rest is progressing", p -> probe.running(p, "rest_resources"));
        client.serverAction("controlled loss of original food admission resource", p -> p.getFoodData().setFoodLevel(17));
        client.serverAwait("original food resource loss interrupts rest", p -> probe.ended(p, "rest_resources"));
        retain("rest_resources", ManualWaitState.Status.INTERRUPTED, ManualWaitState.Reason.RECOVERY_RESOURCES_CHANGED);

        rest("rest_replaced", 105, false);
        client.serverAwait("replacement-sensitive native rest is progressing", p -> probe.running(p, "rest_replaced"));
        client.action("observe separate ordinary administrative replacement feedback", () -> feedbackWindow = "replacement");
        client.command("ordinary administrator replaces current native sprint", "tick sprint 20");
        client.serverAwait("replacement keeps its control and interrupts activity", p -> probe.ended(p, "rest_replaced"));
        retain("rest_replaced", ManualWaitState.Status.INTERRUPTED, ManualWaitState.Reason.SPRINT_OWNERSHIP_CHANGED);
        client.waitFor("native replacement sprint report is actually received", () -> reports("replacement") == 1);
        client.waitTicks("drain original replacement feedback", 4);
        client.action("resume automatic activity feedback observation", () -> feedbackWindow = "automatic");

        rest("rest_shutdown", 105, false);
        client.serverAwait("running recovery receipt observed before real disconnect", p -> {
            if (!probe.running(p, "rest_shutdown")) return false;
            shutdownId = ManualWaitServer.status(p.server).state().id(); return true;
        });
        client.action("save and disconnect actual recovery rest", client::disconnect);
        client.waitFor("native recovery world fully stopped", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        client.action("reopen original recovery world", client::reopen);
        client.waitFor("actual recovery owner rejoins", client::joined);
        client.serverAction("native recovery returns interrupted with its observed prefix", p -> {
            rejoined = ManualWaitServer.status(p.server).state(); rejoinedAt = p.serverLevel().getGameTime();
            check(rejoined != null && rejoined.id().equals(shutdownId) && rejoined.activity().kind() == ManualWaitActivity.Kind.REST
                    && rejoined.status() == ManualWaitState.Status.INTERRUPTED
                    && List.of(ManualWaitState.Reason.SERVER_STOPPED, ManualWaitState.Reason.SERVER_RESTART,
                        ManualWaitState.Reason.OWNER_UNAVAILABLE).contains(rejoined.reason()), "Recovery rest replayed or ended for an unrelated reason");
            values.put("rest_shutdown", probe.collect(p, "rest_shutdown", ManualWaitState.Status.INTERRUPTED, output));
        });
        client.waitTicks("ordinary play cannot replay saved native recovery", 60);
        client.serverAction("saved recovery receipt stays exact during original gameplay", p -> {
            check(rejoined.equals(ManualWaitServer.status(p.server).state()), "Native recovery receipt resumed after rejoin");
            observedAfter = p.serverLevel().getGameTime();
            check(observedAfter > rejoinedAt && !p.server.tickRateManager().isSprinting() && p.server.tickRateManager().tickrate() == 20,
                    "Recovery rejoin did not release native control");
            values.put("rest_rejoined_files", NativeWaitClientProbe.saveAndCopy(p, output.resolve("rest_rejoined")));
        });
        client.command("display persisted native recovery interruption", "hunterclock waitstatus");
        client.capture("rest_rejoined"); closeChat();
        client.waitTicks("drain automatic native activity feedback", 4);
        client.action("ordinary administrator feedback observation begins", () -> feedbackWindow = "ordinary");
        client.command("ordinary administrator runs original sprint", "tick sprint 20");
        client.waitFor("ordinary administrative sprint report is received", () -> reports("ordinary") == 1);
        client.serverAwait("ordinary administrative sprint releases naturally", p -> !p.server.tickRateManager().isSprinting());
        client.action("automatic feedback is quiet while both administrative reports remain visible", () -> {
            check(reports("automatic") == 0 && reports("replacement") == 1 && reports("ordinary") == 1,
                    "Native sprint feedback escaped or an ordinary administrator report was suppressed");
            check(values.keySet().equals(java.util.Set.of("sleep_morning", "sleep_manual", "sleep_bed_loss", "rest_completed",
                    "rest_damage", "rest_resources", "rest_replaced", "rest_shutdown", "rest_rejoined_files")), "Native activity evidence is incomplete");
        });
    }

    private void sleep(String label, int nativeNightTime) {
        client.command(label + " release selected solar provider before controlled fixture time", "hunterclock disable");
        client.serverAwait(label + " original provider released", p -> !LivingTimeServer.status(p.server).enabled());
        client.command(label + " prepare ordinary native nighttime", "time set " + nativeNightTime);
        client.serverAction(label + " create genuine eligible native bed", p -> {
            check(!p.isSleeping(), "A prior native activity still owns bed posture");
            BlockPos foot = p.blockPosition().east(); bed = foot.south();
            var state = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
            p.serverLevel().setBlock(foot.below(), Blocks.STONE.defaultBlockState(), 3);
            p.serverLevel().setBlock(bed.below(), Blocks.STONE.defaultBlockState(), 3);
            p.serverLevel().setBlock(foot, state.setValue(BedBlock.PART, BedPart.FOOT), 3);
            p.serverLevel().setBlock(bed, state.setValue(BedBlock.PART, BedPart.HEAD), 3);
            p.serverLevel().updateSkyBrightness();
            check(p.level().getBlockState(bed).isBed(p.level(), bed, p), "Actual native bed placement failed");
        });
        client.command(label + " adopt a fresh explicit clock epoch", "hunterclock enable");
        client.serverAwait(label + " all original native owner gates clear", p -> LivingTimeServer.status(p.server).enabled() && probe.safe(p));
        client.serverAction(label + " observe original bed admission", p -> probe.armActivity(p, label, output));
        client.waitTicks(label + " deliver original bed blocks to connected client", 4);
        client.action(label + " actual client uses original bed", () -> {
            check(mc.screen == null && mc.gameMode != null && mc.player != null && mc.level != null
                    && mc.level.getBlockState(bed).getBlock() instanceof BedBlock, "Native client bed interaction unavailable");
            check(mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(bed), Direction.UP, bed, false)).consumesAction(), "Original client bed use was rejected");
        });
    }
    private void rest(String label, int minutes, boolean saturated) {
        client.serverAction(label + " controlled genuine injury and original food inventory", p -> {
            check(!p.isSleeping() && p.isAlive() && p.getMaxHealth() >= 10, "Native rest fixture is unavailable");
            // This isolated adverse fixture uses original damage and food APIs. It never grants healing or an activity outcome.
            p.getFoodData().setFoodLevel(20); p.getFoodData().setSaturation(saturated ? 20 : 0);
            if (p.getHealth() > 2) check(p.hurt(p.damageSources().generic(), Math.min(8, p.getHealth() - 1)), "Original native damage did not occur");
            check(p.isHurt(), "Original native rest injury is absent");
        });
        client.serverAwait(label + " real injury and all original native gates clear", p -> p.isHurt() && p.onGround() && probe.safe(p));
        client.serverAction(label + " observe next original recovery request", p -> probe.armActivity(p, label, output));
        client.command(label + " actual connected bounded recovery command", "hunterclock rest " + minutes);
    }
    private void retain(String label, ManualWaitState.Status status, ManualWaitState.Reason reason) {
        client.serverAction(label + " retain original native activity and player files", p -> {
            var receipt = ManualWaitServer.status(p.server).state();
            if(receipt==null||receipt.status()!=status||receipt.reason()!=reason){
                try{probe.retainUnexpectedTerminal(p,label,status,reason,output);}
                catch(Exception diagnostic){
                    var failure=new IllegalStateException("Native activity has an unexpected terminal: "+receipt);
                    failure.addSuppressed(diagnostic);throw failure;
                }
            }
            check(receipt.reason() == reason, "Native activity has an unrelated terminal cause: " + receipt);
            var collected = new LinkedHashMap<String, Object>(probe.collect(p, label, status, output));
            if (label.equals("rest_damage")) { check(damageControl != null, "Original damage control absent"); collected.put("damage_control", damageControl); }
            values.put(label, Map.copyOf(collected));
        });
    }
    private void closeChat() { client.action("close native activity chat", () -> mc.setScreen(null)); }
    @SubscribeEvent public void received(ClientChatReceivedEvent.System event) {
        if (!event.isOverlay() && containsReport(event.getMessage())) {
            check(sprintReports.size() < 128, "Unexpected unbounded native sprint feedback");
            sprintReports.add(Map.of("window", feedbackWindow, "key", "commands.tick.sprint.report", "text", event.getMessage().getString()));
        }
    }
    private static boolean containsReport(Component component) {
        if (component.getContents() instanceof TranslatableContents text) {
            if (text.getKey().equals("commands.tick.sprint.report")) return true;
            for (Object argument : text.getArgs()) if (argument instanceof Component child && containsReport(child)) return true;
        }
        return component.getSiblings().stream().anyMatch(NativeRestClientAcceptance::containsReport);
    }
    private long reports(String window) { return sprintReports.stream().filter(report -> report.get("window").equals(window)).count(); }
    Map<String, Object> evidence() { return Map.copyOf(values); }
    Map<String, Object> observation() {
        return Map.of("before_game_time", rejoinedAt, "after_game_time", observedAfter, "native_sprint_reports", List.copyOf(sprintReports),
                "fixture", "Original client bed interaction and leave-bed widget; native block removal; original generic injury and food setup; FoodData ticks; original commands and save/reopen. No hospital course or synthetic healing.");
    }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
