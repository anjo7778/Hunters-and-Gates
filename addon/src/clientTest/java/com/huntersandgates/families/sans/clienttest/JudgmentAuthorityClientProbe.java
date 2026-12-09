package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.client.SansControlScreen;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Separate positive production-rendered sources, after the unearned gallery/UI checks.
 * Historical qualification is explicitly synthetic in every capture. No trial achievement is
 * inferred from these frames; the separate native earning journey must qualify independently. */
final class JudgmentAuthorityClientProbe {
    private static final int JUDGMENT_CHARGE = 29, JUDGMENT_DURATION = 7;
    private static final int INHERITED_MANA_PAUSE_LIMIT = 12_000, NATIVE_WAIT_STEP = 200;
    private final Map<String,Source> sources = new ConcurrentHashMap<>();
    private FamilyRenderAudit.IsolatedScope renderScope;
    private JudgmentAuthorityClientFixture fixture;
    private volatile Map<String,Object> qualification = Map.of();
    private Husk target;
    private Vec3 origin, entrance, exit;
    private long preparedAt, manaPauseDeadline;
    private float healthBefore;
    private JudgmentAuthorityClientProbe() {}

    static void plan(Host host) {
        var probe = new JudgmentAuthorityClientProbe();
        host.serverAction("observe the earlier gallery's original native regeneration deadline", p -> {
            int remaining = CooldownManager.getRemainingTicks(p, "mana_refresh");
            host.check(remaining >= 0 && remaining <= INHERITED_MANA_PAUSE_LIMIT,
                    "The inherited native regeneration pause stays within the earlier fixture's original twelve-thousand-tick bound");
            probe.manaPauseDeadline = p.level().getGameTime() + remaining;
        });
        // A focused fresh world waits ordinary ticks, in bounded steps. It never changes world time
        // or records future facts just to fit the explicit synthetic historical fixture.
        for (long threshold = 200; threshold < JudgmentAuthorityClientFixture.HISTORY_TICKS; threshold += 200) {
            final long actualThreshold = threshold;
            host.serverAwait("ordinary world clock admits historical Authority fixture " + threshold,
                    p -> p.server.overworld().getGameTime() >= actualThreshold);
        }
        host.serverAwait("ordinary world clock admits all ordered Authority fixture facts",
                p -> p.server.overworld().getGameTime() >= JudgmentAuthorityClientFixture.HISTORY_TICKS);
        // The preceding gallery pauses regeneration to isolate its own debit checks. The five
        // later paid roots need ordinary native regeneration as well as the one initial pool.
        // Observe that exact deadline before the history wait so both waits share elapsed ticks.
        // Sixty bounded steps admit at most 12,000 ordinary ticks (10 minutes at 20 TPS), each
        // at most 200 ticks (10 seconds), without clearing a timer or changing the host timeout.
        for (int allowance = INHERITED_MANA_PAUSE_LIMIT - NATIVE_WAIT_STEP; allowance >= 0; allowance -= NATIVE_WAIT_STEP) {
            final int remainingAllowance = allowance;
            host.serverAwait("ordinary native regeneration pause reaches " + allowance + " remaining ticks",
                    p -> p.level().getGameTime() >= probe.manaPauseDeadline - remainingAllowance);
        }
        host.serverAction("prepare explicitly synthetic later-stage client qualification", p -> {
            host.check(CooldownManager.getRemainingTicks(p, "mana_refresh") == 0,
                    "The exact inherited native regeneration pause expires naturally before the one finite Authority resource setup");
            probe.fixture = JudgmentAuthorityClientFixture.prepare(p); probe.qualification = probe.fixture.evidence();
            probe.origin = p.position(); probe.preparedAt = p.level().getGameTime();
            host.check(SansQualification.trueAuthority(p) && !SansQualification.godQualified(p),
                    "The separate synthetic client prerequisite passes the real COMPLETE gate and leaves God unavailable");
        });
        host.action("isolate separately qualified Authority render observations", () ->
                probe.renderScope=FamilyRenderAudit.isolate(Set.of("sans_final_judgment","sans_absolute_dominion",
                        "sans_authority","gaster_blaster","sans_infinite_corridor")));
        probe.menu(host.related(ability("sans_authority")));
        probe.finalJudgment(host.related(ability("sans_final_judgment")));
        probe.dominion(host.related(ability("sans_absolute_dominion")));
        probe.stance(host.related(ability("sans_authority")), host.related(ability("gaster_blaster")));
        probe.corridor(host.related(ability("sans_infinite_corridor")));
        host.serverAction("restore the original native gallery owner after positive Authority frames", p -> {
            if (probe.target != null) probe.target.discard();
            probe.fixture.close();
            host.check(!SansQualification.trueAuthority(p) && !SansQualification.godQualified(p),
                    "The actual original native job and trial attachment are restored after the separately labeled client fixture");
        });
        host.await("original qualified Authority sources leave the actual client", () -> {
            var level=Minecraft.getInstance().level;
            return level!=null&&probe.sources.values().stream().noneMatch(source->{
                var entity=level.getEntity(source.entityId);
                return entity!=null&&entity.getUUID().equals(source.uuid);
            });
        });
        host.action("restore ordinary gallery render observations", () -> probe.renderScope.close());
    }

    private void menu(Host host) {
        host.action("open the production earned Sans controls", () -> Minecraft.getInstance().player.connection.sendCommand("huntersans menu"));
        host.await("actual owner packet opens the earned control screen", () -> screen() != null
                && screen().observedState().owner().equals(Minecraft.getInstance().player.getUUID()));
        host.action("click actual earned Blasters page", () -> click("Blasters"));
        host.await("production earned Blasters widgets become available", () -> screen() != null && screen().page() == SansControlScreen.Page.BLASTERS);
        host.action("assert production Judgment variant admission", () -> host.check(button("Judgment").active,
                "The production Judgment profile widget is enabled by the real COMPLETE validator under labeled synthetic prerequisite setup"));
        host.captureScreen("probe_sans_authority_complete_controls", "sans_authority", () -> screen() != null
                        && screen().page() == SansControlScreen.Page.BLASTERS,
                () -> Map.of("qualification_fixture", qualification, "actual_owner_packet", true,
                        "production_page", "BLASTERS", "judgment_widget_enabled", button("Judgment").active,
                        "native_owner", screen().observedState().owner().toString()));
        host.action("close the real earned Sans controls", () -> click("Close"));
        host.await("earned control screen returns to gameplay", () -> Minecraft.getInstance().screen == null);
    }

    private void finalJudgment(Host host) {
        String id = "sans_final_judgment";
        host.serverAction("prepare a real stationary hostile for the paid final sequence", p -> prepareTarget(p, true));
        ready(host, id, 30);
        reset(host, id);
        capture(host, id, "bone_charge", () -> {
            var source = client(id, SansGasterController.class);
            return source != null && source.renderAdmitted() && source.visualNodes().stream().anyMatch(n ->
                    n.kind() == PowerConstructEntity.BONE && n.age() < n.charge()) && FamilyRenderAudit.inFrame(id);
        });
        capture(host, id, "finite_blaster_firing", () -> {
            var source = client(id, SansGasterController.class);
            return source != null && source.renderAdmitted() && source.visualNodes().size() <= 12
                    && source.visualNodes().stream().anyMatch(n -> n.kind() == PowerConstructEntity.BLASTER && n.length() > 0)
                    && FamilyRenderAudit.inFrame(id);
        });
        host.serverAction("pay the actual native Final Judgment root", p -> {
            aim(p); pay(host, p, id, percent(p, 30), SansGasterController.class, s -> s.ownedBy(p) && s.mode() == SansGasterController.Mode.FINAL);
        });
        host.awaitCapture(name(id, "bone_charge")); host.awaitCapture(name(id, "finite_blaster_firing"));
        host.serverAwait("the same paid Final source ends on its original finite clock", p -> {
            var source = sources.get(id);
            if (!source.entity.isRemoved()) return false;
            host.check(p.level().getGameTime() - source.started >= 240 && target.getHealth() < healthBefore
                            && AbilityCooldowns.isOnCooldown(p, "huntersgates", id),
                    "Rendered Final nodes belong to one actual paid damaging source with finite lifetime and retained native cooldown");
            return true;
        });
    }

    private void dominion(Host host) {
        String id = "sans_absolute_dominion";
        host.serverAction("prepare a native susceptible hostile inside Dominion", p -> prepareTarget(p, false));
        ready(host, id, 30); reset(host, id);
        capture(host, id, "charging_boundary", () -> {
            var source = client(id, SansSpatialFieldController.class);
            return source != null && source.renderAdmitted() && source.visualAge() > 0
                    && source.visualAge() < SansSpatialFieldController.CHARGE
                    && FamilyRenderAudit.inFrame(id, "sans", "absolute_dominion");
        });
        host.serverAction("pay the original native Absolute Dominion entry", p -> {
            aim(p); pay(host, p, id, percent(p, 30), SansSpatialFieldController.class, s -> s.ownedBy(p) && s.mode() == SansSpatialFieldController.Mode.ABSOLUTE);
        });
        host.awaitCapture(name(id, "charging_boundary"));
        capture(host, id, "active_boundary", () -> {
            var source = client(id, SansSpatialFieldController.class);
            return source != null && source.renderAdmitted() && source.visualAge() >= SansSpatialFieldController.CHARGE
                    && FamilyRenderAudit.inFrame(id, "sans", "absolute_dominion");
        });
        host.awaitCapture(name(id, "active_boundary"));
        host.serverAwait("the production drawn boundary applies its actual native slow", p -> {
            var field = (SansSpatialFieldController)sources.get(id).entity;
            return field.active() && target.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(
                    ResourceLocation.fromNamespaceAndPath("huntersgates", "sans_spatial_field_slow")) != null;
        });
        host.serverAwait("the same actual paid Dominion expires and removes its native slow", p -> {
            var source = sources.get(id);
            if (!source.entity.isRemoved()) return false;
            host.check(p.level().getGameTime() - source.started >= 220
                            && target.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates", "sans_spatial_field_slow")) == null,
                    "Actual natural source expiry removes the rendered Dominion and exact native slow");
            return true;
        });
    }

    private void stance(Host host, Host blasterHost) {
        String id = "sans_authority", blaster = "gaster_blaster";
        host.serverAction("select the earned finite Authority stance before its native cast", p -> {
            prepareTarget(p, true);
            host.check(SansSustainedProfiles.select(p, SansSustainedProfiles.Mode.AUTHORITY, true), "The actual earned profile selector accepts COMPLETE Authority");
        });
        ready(host, id, 18); reset(host, id);
        capture(host, id, "four_presentation_nodes", () -> {
            var source = client(id, PowerFormationEntity.class);
            return source != null && source.renderAdmitted() && source.refinementMode() == SansSustainedProfiles.Mode.AUTHORITY
                    && source.nodeCount() == 4 && source.firingNodes() == 0 && FamilyRenderAudit.inFrame(id, "formation_nodes_4");
        });
        host.serverAction("pay the selected original Authority root", p -> {
            aim(p); pay(host, p, id, percent(p, 18), PowerFormationEntity.class,
                    s -> s.ownedBy(p) && s.refinementMode() == SansSustainedProfiles.Mode.AUTHORITY);
            host.check(AbilityCooldowns.remainingTicks(p, "huntersgates", id) >= 1800, "Selected Authority retains its actual ninety-second native clock");
        });
        host.awaitCapture(name(id, "four_presentation_nodes"));
        host.serverAwait("observe the paid Authority stance without autonomous free offense", p -> {
            if (p.level().getGameTime() - sources.get(id).started < 30) return false;
            host.check(SansCombatStates.authority(p) && target.getHealth() == healthBefore,
                    "The production four-node stance creates no unrequested attack");
            return true;
        });
        blasterHost.serverAction("select the independently paid Judgment blaster profile", p -> {
            blasterHost.check(SansBlasterProfiles.preferred(p, SansBlasterProfiles.Profile.JUDGMENT)
                            && SansBlasterProfiles.extended(p, true), "The actual COMPLETE gate permits the bounded Judgment profile and extended-range preference");
        });
        blasterHost.serverAwait("original native action and finite mana admit the Judgment blaster", p -> NativeActionCastGate.reason(p) == null
                && HunterMana.current(p) >= SansBlasterProfiles.weightedPrice(HunterMana.cost(p, PowerAbilities.byId(blaster).cost()), 1.60));
        reset(blasterHost, blaster);
        capture(blasterHost, blaster, "complete_judgment_charge", () -> {
            var source = client(blaster, PowerConstructEntity.class);
            return source != null && source.renderAdmitted() && source.blasterProfile() == SansBlasterProfiles.Profile.JUDGMENT
                    && source.visualAge() >= 0 && source.visualAge() < source.visualChargeTicks()
                    && source.visualChargeTicks() == JUDGMENT_CHARGE && FamilyRenderAudit.inFrame(blaster, "sans", "legacy_construct_2");
        });
        capture(blasterHost, blaster, "complete_judgment_firing", () -> {
            var source = client(blaster, PowerConstructEntity.class);
            return source != null && source.renderAdmitted() && source.blasterProfile() == SansBlasterProfiles.Profile.JUDGMENT
                    && source.visualChargeTicks() == JUDGMENT_CHARGE && source.visualAge() >= JUDGMENT_CHARGE
                    && source.visualAge() < JUDGMENT_CHARGE + JUDGMENT_DURATION
                    && source.beamLength() > 0 && FamilyRenderAudit.inFrame(blaster, "sans", "legacy_construct_2");
        });
        blasterHost.serverAction("pay the original native Gaster root with its Judgment quote", p -> {
            aim(p); int quote = SansBlasterProfiles.weightedPrice(HunterMana.cost(p, PowerAbilities.byId(blaster).cost()), 1.60);
            pay(blasterHost, p, blaster, quote, PowerConstructEntity.class, s -> s.ownedBy(p) && s.sourceAbility().equals(blaster));
        });
        blasterHost.awaitCapture(name(blaster, "complete_judgment_charge")); blasterHost.awaitCapture(name(blaster, "complete_judgment_firing"));
        host.serverAwait("the same paid stance ends after four hundred actual ticks", p -> {
            if (!sources.get(id).entity.isRemoved()) return false;
            host.check(p.level().getGameTime() - sources.get(id).started >= 400 && !SansCombatStates.authority(p)
                            && target.getHealth() < healthBefore && AbilityCooldowns.isOnCooldown(p, "huntersgates", id),
                    "One actual paid Judgment ray damages the target; the separate stance retires on its finite original clock");
            SansSustainedProfiles.select(p, SansSustainedProfiles.Mode.AUTHORITY, false);
            SansBlasterProfiles.preferred(p, SansBlasterProfiles.Profile.STANDARD); SansBlasterProfiles.extended(p, false);
            return true;
        });
    }

    private void corridor(Host host) {
        String id = "sans_infinite_corridor";
        host.serverAction("select one pair of actually observed loaded native endpoints", p -> {
            entrance = origin.add(-3, 0, 0); exit = origin.add(3, 0, 6);
            p.setYRot(0); p.setXRot(0); p.setPos(entrance);
            host.check(SansCorridorController.select(p, 0, true), "The original entrance selector observes the loaded fixture floor");
            p.setPos(exit); host.check(SansCorridorController.select(p, 1, true) && !SansCorridorController.select(p, 2, true),
                    "The original exit selector completes one pair; the unearned second pair remains unavailable");
            p.setPos(origin);
        });
        ready(host, id, 12); reset(host, id);
        capture(host, id, "one_physical_pair", () -> {
            var source = client(id, SansCorridorController.class);
            return source != null && source.renderAdmitted() && source.visualEndpoints().size() == 2 && source.visualRemaining() <= 400
                    && FamilyRenderAudit.inFrame(id, "sans", "bounded_corridor_apertures");
        });
        host.serverAction("pay the actual native Corridor source", p -> pay(host, p, id, percent(p, 10), SansCorridorController.class, s -> s.ownedBy(p)));
        host.awaitCapture(name(id, "one_physical_pair"));
        host.serverAction("place the test traveller at the original entrance", p -> p.connection.teleport(entrance.x, entrance.y, entrance.z, 0, 0));
        host.await("actual connected client acknowledges the entrance position", () -> Minecraft.getInstance().player.position().distanceToSqr(entrance) < .1);
        host.serverAction("use the real owned passage through its native transfer", p -> host.check(SansCorridorController.useClosest(p)
                && p.position().distanceToSqr(exit) < 4, "The actual owned rendered route transports its native player body to the paired exit"));
        host.await("actual connected client receives the original Corridor destination", () -> Minecraft.getInstance().player.position().distanceToSqr(exit) < 4);
        host.serverAction("close the actual owned Corridor through the original source owner", p -> host.check(SansCorridorController.close(p) == 1
                        && sources.get(id).entity.isRemoved() && !SansCorridorController.useClosest(p),
                "One owner close retires the original paid route, leaving no stale native passage"));
        host.serverAction("restore the gallery camera origin through native connection movement", p -> p.connection.teleport(origin.x, origin.y, origin.z, 0, 0));
    }

    private void prepareTarget(ServerPlayer p, boolean nativeResistance) {
        if (target != null) target.discard();
        target = EntityType.HUSK.create(p.serverLevel()); if (target == null) throw new AssertionError("No native hostile type");
        target.setPos(origin.add(3, 0, 6)); target.setNoAi(true); target.setNoGravity(true); target.setPersistenceRequired();
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); target.setHealth(target.getMaxHealth());
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(nativeResistance ? 1 : 0);
        if (!p.serverLevel().addFreshEntity(target)) throw new AssertionError("Original native hostile fixture rejected");
        healthBefore = target.getHealth(); aim(p);
    }
    private void aim(ServerPlayer p) { p.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition()); p.setYHeadRot(p.getYRot()); }
    private void ready(Host host, String id, int percent) {
        host.serverAwait("original native action and finite mana admit " + id, p -> p.level().getGameTime() > preparedAt + 5
                && NativeActionCastGate.reason(p) == null && HunterMana.current(p) >= percent(p, percent)
                && !AbilityCooldowns.isOnCooldown(p, "huntersgates", id));
    }
    private static int percent(ServerPlayer p, int percent) { return (int)Math.ceil(HunterMana.maximum(p) * percent / 100.0); }
    private static PowerCatalog.Ability ability(String id) { return Objects.requireNonNull(PowerCatalog.get().abilities().get(id)); }
    private static String name(String id, String phase) { return "probe_" + id + "_" + phase; }
    private static void reset(Host host, String id) { host.action("clear only the next actual source render receipt " + id, () -> FamilyRenderAudit.reset(id)); }
    private void capture(Host host, String id, String phase, java.util.function.BooleanSupplier ready) {
        host.armCasterFrameCapture(name(id, phase), id, ready, () -> details(id, phase));
    }
    private <T extends Entity> void pay(Host host, ServerPlayer p, String id, int expected, Class<T> type, Predicate<T> predicate) {
        double before = HunterMana.current(p); var receipts = new ArrayList<NativeCastCommits.Receipt>();
        try (var observer = NativeCastCommits.observe(p, 2, receipts::add).orElseThrow()) { HunterAbilityRegistry.cast(p, ability(id).name()); }
        var actual = p.serverLevel().getEntitiesOfClass(type, p.getBoundingBox().inflate(48), predicate);
        host.check(actual.size() == 1 && receipts.size() == 1 && !receipts.getFirst().borrowed()
                        && receipts.getFirst().paidAmount() == expected && before - HunterMana.current(p) == expected
                        && AbilityCooldowns.isOnCooldown(p, "huntersgates", id),
                "Exactly one actual paid native commit owns the independently rendered " + id + " source");
        sources.put(id, new Source(actual.getFirst(), p.level().getGameTime(), expected, receipts.getFirst().eventId(),
                HunterMana.maximum(p), before, HunterMana.current(p), p.getUUID()));
    }
    private <T extends Entity> T client(String id, Class<T> type) {
        var source = sources.get(id); var level = Minecraft.getInstance().level;
        if (source == null || level == null) return null;
        var entity = level.getEntity(source.entityId);
        return entity != null && type.isInstance(entity) && entity.getUUID().equals(source.uuid) ? type.cast(entity) : null;
    }
    private Map<String,Object> details(String id, String phase) {
        var source = Objects.requireNonNull(sources.get(id));
        var result = new LinkedHashMap<String,Object>();
        result.put("ability", id); result.put("phase", phase); result.put("qualification_fixture", qualification);
        result.put("native_source_uuid", source.uuid.toString()); result.put("native_cast_event", source.event.toString());
        result.put("native_entry_paid", source.paid); result.put("native_cooldown_started", true);
        result.put("native_mana_maximum", source.maximum); result.put("native_mana_before", source.before);
        result.put("native_mana_after", source.after);
        result.put("native_owner", source.owner.toString());
        // Retain only this photographed frame's components, not an earlier phase's cumulative draws.
        result.put("production_draws", FamilyRenderAudit.snapshot().getOrDefault(id, Set.of()).stream()
                .filter(component -> component.startsWith("sans:")
                        && FamilyRenderAudit.inFrame(id, "sans", component.substring("sans:".length()))).toList());
        var entity = Minecraft.getInstance().level.getEntity(source.entityId);
        if (entity instanceof SansGasterController gaster) {
            result.put("rendered_nodes", gaster.visualNodes().size()); result.put("original_node_reservation", 12);
            result.put("firing_nodes", gaster.visualNodes().stream().filter(n -> n.length() > 0).count());
            result.put("bone_charging_nodes", gaster.visualNodes().stream().filter(n ->
                    n.kind() == PowerConstructEntity.BONE && n.age() < n.charge()).count());
        } else if (entity instanceof SansSpatialFieldController field) result.put("source_age_ticks", field.visualAge());
        else if (entity instanceof PowerFormationEntity formation) { result.put("rendered_nodes", formation.nodeCount()); result.put("firing_nodes", formation.firingNodes()); }
        else if (entity instanceof SansCorridorController corridor) { result.put("physical_endpoints", corridor.visualEndpoints().size()); result.put("remaining_ticks", corridor.visualRemaining()); }
        else if (entity instanceof PowerConstructEntity blaster) {
            result.put("profile", blaster.blasterProfile().name()); result.put("charge_ticks", blaster.visualChargeTicks());
            result.put("beam_length", blaster.beamLength()); result.put("source_age_ticks", blaster.visualAge());
        }
        return result;
    }
    private record Source(Entity entity, int entityId, UUID uuid, long started, double paid, UUID event,
                          double maximum, double before, double after, UUID owner) {
        Source(Entity entity, long started, double paid, UUID event, double maximum, double before, double after, UUID owner) {
            this(entity, entity.getId(), entity.getUUID(), started, paid, event, maximum, before, after, owner);
        }
    }
    private static SansControlScreen screen() { return Minecraft.getInstance().screen instanceof SansControlScreen screen ? screen : null; }
    private static Button button(String prefix) {
        return Objects.requireNonNull(screen()).children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.visible && b.getMessage().getString().startsWith(prefix)).findFirst().orElseThrow();
    }
    private static void click(String label) {
        var screen = Objects.requireNonNull(screen()); var button = button(label);
        if (!button.active || !screen.mouseClicked(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, 0))
            throw new AssertionError("Actual production widget rejected " + label);
        screen.mouseReleased(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, 0);
    }
}
