package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.tournament.TournamentArena;
import com.huntersandgates.tournament.TournamentCodec;
import com.huntersandgates.tournament.TournamentSavedData;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.huntersandgates.tournament.TournamentState.*;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterCombatMovementManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.solocraft.entity.HunterEntity;

/** Real arena actors, native target/damage dispatch, and the authoritative tournament lifecycle. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyTournamentGameTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    // GameTestServer can advance hundreds of ticks before asynchronous chunk IO
    // completes on hosted runners. Only preparation gets this larger budget;
    // the real countdown and native combat observation windows stay unchanged.
    private static final int PREPARATION_TIMEOUT_TICKS = 9_000;

    private NativeSocietyTournamentGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_tournament_ui_entry", timeoutTicks = 12_000)
    public static void ownerNpcSelectionRechecksNativeIdentityDisclosureAndEligibilityWithoutPreviewMutation(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.prepareThen(() -> {
            var owner = fixture.player.player;
            var priorOwner = fixture.server.getSingleplayerProfile();
            // GameTestServer is non-dedicated. Use its actual owner-profile setter
            // only within each synchronous phase, restoring it before yielding.
            fixture.server.setSingleplayerProfile(owner.getGameProfile());
            try {
                helper.assertTrue(CountryServer.canEdit(owner), "The real owner guard recognizes this temporary test owner");
                fixture.eventId = UUID.randomUUID();
                helper.assertTrue(fixture.state.create(fixture.eventId, "Reviewed native NPC entry", new Rules(Kind.TRAINING,
                                Division.OPEN_SUPPRESSED, Format.INDIVIDUAL, Rank.E, 0, 2, 2400, 200), fixture.arena,
                                Math.max(0, fixture.nativeData.getSimulationCycle()), 93, 0) != null,
                        "An actual open event is available without pre-enrolling either native Hunter");
                var selected = fixture.profile(0); var concealed = fixture.profile(1); var body = fixture.hunter(0);
                fixture.services.civic().observe(selected.hunterId, false, selected.name, 0, "B", CivicState.LicenseStatus.ACTIVE,
                        Math.max(0, fixture.nativeData.getSimulationCycle()));
                fixture.services.civic().conceal(concealed.hunterId, true);
                String target = fixture.eventId + "/" + selected.hunterId;
                String hiddenTarget = fixture.eventId + "/" + concealed.hunterId;
                long gold = selected.marketGold, xp = selected.xp, wallet = PlayerGuildFunds.balance(owner);
                String nativeRank = selected.rank; int nativeLevel = selected.level;
                var nativeGrade = selected.guildGrade; var nativeGuild = selected.slrGuildId;
                UUID actualBody = body.getUUID(); float health = body.getHealth();
                var preview = fixture.uiRead();
                var row = preview.rows().stream().filter(r -> r.id().equals(target)).findFirst().orElseThrow();
                helper.assertTrue(preview.healthy() && preview.canEdit() && row.actions().size() == 1
                                && row.actions().getFirst().verb().equals("tournament_enroll_selected")
                                && row.actions().getFirst().label().equals("Review NPC entry")
                                && row.lines().contains("Registered rank: B · Event ceiling: E")
                                && preview.rows().stream().noneMatch(r -> r.id().equals(hiddenTarget))
                                && preview.rows().stream().map(SocietyView.Row::id).distinct().count() == preview.rows().size(),
                        "Only the exact disclosed candidate is offered, with its public registered rank and unique event/Hunter target");
                String previewBefore = TournamentCodec.write(fixture.state), civicBefore = fixture.services.civic().toJson();
                fixture.uiRead(); fixture.uiRead();
                helper.assertTrue(previewBefore.equals(TournamentCodec.write(fixture.state)) && civicBefore.equals(fixture.services.civic().toJson())
                                && fixture.state.event(fixture.eventId).entrants().isEmpty() && selected.isAvailable()
                                && selected.marketGold == gold && selected.xp == xp && PlayerGuildFunds.balance(owner) == wallet,
                        "Repeated native candidate reads neither enroll nor reserve, charge, award or change public records");
                try (var visitor = TestHunters.awakened(helper)) {
                    var publicView = SocietyPortal.handle(visitor.player, new SocietyNetwork.Request(1, 0,
                            SocietyView.Page.TOURNAMENTS, 0, "browse", "organizer", ""));
                    var denied = SocietyPortal.handle(visitor.player, new SocietyNetwork.Request(2, publicView.revision(),
                            SocietyView.Page.TOURNAMENTS, 0, "tournament_enroll_selected", target, ""));
                    helper.assertTrue(!publicView.canEdit() && publicView.rows().stream().noneMatch(r -> r.id().equals(target))
                                    && denied.status().equals("denied") && previewBefore.equals(TournamentCodec.write(fixture.state)),
                            "An ordinary authenticated connection receives no owner candidate controls and cannot forge enrollment");
                }
                fixture.assertUiDenied(concealed.hunterId, "Concealed identities are never offered or accepted by the UI route");
                fixture.services.civic().conceal(selected.hunterId, true);
                fixture.assertUiDenied(selected.hunterId, "A previously visible review cannot enroll a newly concealed identity");
                fixture.services.civic().conceal(selected.hunterId, false);
                int ambition = selected.ambition; selected.ambition = 49;
                fixture.assertUiDenied(selected.hunterId, "A Hunter's current native willingness is rechecked"); selected.ambition = ambition;
                int discipline = selected.discipline; selected.discipline = 39;
                fixture.assertUiDenied(selected.hunterId, "Current native discipline is required"); selected.discipline = discipline;
                selected.injuryDaysRemaining = 1;
                fixture.assertUiDenied(selected.hunterId, "A newly injured Hunter cannot enter from a previous review"); selected.injuryDaysRemaining = 0;
                selected.retirementRequested = true;
                fixture.assertUiDenied(selected.hunterId, "A pending native retirement is respected"); selected.retirementRequested = false;
                UUID presence = selected.presenceEntityId; selected.presenceEntityId = concealed.presenceEntityId;
                fixture.assertUiDenied(selected.hunterId, "Another native actor cannot substitute for the selected identity"); selected.presenceEntityId = presence;
                body.setInvisible(true);
                fixture.assertUiDenied(selected.hunterId, "An invisible selected actor is not exposed by the entry picker"); body.setInvisible(false);
                var position = body.position(); body.setPos(fixture.arena.x() + 80.5, fixture.arena.y(), fixture.arena.z() + .5);
                fixture.assertUiDenied(selected.hunterId, "The exact Hunter must still be physically local to the venue"); body.setPos(position.x, position.y, position.z);
                if (EntityDepartureCleanup.pending(body))
                    fixture.assertUiDenied(selected.hunterId, "A re-tracked native body cannot enroll before its departed authority retires");
                // The real out-of-venue excursion can synchronously untrack this body.
                // Let normal ServerTick.Post retire its old authority before checking
                // the remaining independent eligibility conditions and admission.
                fixture.afterDeparture(body, 20, () -> {
                    var resumedOwner = fixture.server.getSingleplayerProfile();
                    fixture.server.setSingleplayerProfile(owner.getGameProfile());
                    try {
                        body.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
                        helper.assertTrue(!TournamentSuppression.equipmentIssue(body, Rank.E).isEmpty(), "The changed equipment actually exceeds this event's rules");
                        fixture.assertUiDenied(selected.hunterId, "Equipment is rechecked at confirmation"); body.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                        fixture.services.civic().observe(selected.hunterId, false, selected.name, 0, "B", CivicState.LicenseStatus.SUSPENDED,
                                Math.max(0, fixture.nativeData.getSimulationCycle()));
                        fixture.assertUiDenied(selected.hunterId, "An active Association license is required at confirmation");
                        fixture.services.civic().observe(selected.hunterId, false, selected.name, 0, "B", CivicState.LicenseStatus.ACTIVE,
                                Math.max(0, fixture.nativeData.getSimulationCycle()));
                        var oldView = fixture.uiRead(); fixture.state.configure(true, 364);
                        String before = TournamentCodec.write(fixture.state);
                        var stale = fixture.uiAction(oldView.revision(), "tournament_enroll_selected", target, "");
                        helper.assertTrue(stale.status().equals("conflict") && before.equals(TournamentCodec.write(fixture.state)),
                                "The ordinary portal revision rejects a changed-event review before admission");
                        fixture.state.configure(false, 364);
                        fixture.assertUiDenied(selected.hunterId, "Paused events offer no enrollment"); fixture.state.configure(true, 364);
                        var view = fixture.uiRead(); before = TournamentCodec.write(fixture.state);
                        helper.assertTrue(fixture.uiAction(view.revision(), "tournament_enroll_selected", target, concealed.hunterId.toString()).status().equals("denied")
                                        && fixture.uiAction(view.revision(), "tournament_enroll_selected", fixture.eventId + "/" + selected.hunterId + "/extra", "").status().equals("denied")
                                        && before.equals(TournamentCodec.write(fixture.state)),
                                "The UI target cannot be replaced through a value field or ambiguous composite identifier");
                        long revision = fixture.state.revision();
                        var accepted = fixture.uiAction(view.revision(), "tournament_enroll_selected", target, "");
                        var event = fixture.state.event(fixture.eventId); var entrant = event.entrant(selected.hunterId);
                        helper.assertTrue(accepted.status().equals("applied") && accepted.message().contains(selected.name)
                                        && entrant != null && !entrant.player() && entrant.registeredRank() == Rank.B
                                        && event.entrants().size() == 1 && event.entrant(concealed.hunterId) == null
                                        && event.status() == Status.ENROLLMENT && event.matches().isEmpty()
                                        && fixture.state.revision() == revision + 1 && fixture.state.standings().isEmpty(),
                                "A confirmed native portal action enrolls only the exact selected identity once, without drawing or resolving a bout: "
                                + accepted.status() + "/" + accepted.message() + "; pending=" + EntityDepartureCleanup.pending(body));
                        helper.assertTrue(selected.marketGold == gold && selected.xp == xp && PlayerGuildFunds.balance(owner) == wallet
                                        && selected.rank.equals(nativeRank) && selected.level == nativeLevel && selected.guildGrade == nativeGrade
                                        && java.util.Objects.equals(selected.slrGuildId, nativeGuild)
                                        && selected.presenceEntityId.equals(actualBody) && body.getUUID().equals(actualBody) && body.getHealth() == health,
                                "Enrollment preserves native economy, progression, membership, physical identity and health");
                        before = TournamentCodec.write(fixture.state);
                        helper.assertTrue(fixture.uiAction(view.revision(), "tournament_enroll_selected", target, "").status().equals("conflict")
                                        && before.equals(TournamentCodec.write(fixture.state)), "An old confirmation cannot replay");
                        fixture.assertUiDenied(selected.hunterId, "A fresh request cannot enroll the same committed identity twice");
                        fixture.services.civic().conceal(concealed.hunterId, false);
                        var command = TournamentService.action(owner, "tournament_enroll", fixture.eventId.toString(), concealed.hunterId.toString());
                        helper.assertTrue(command.ok() && fixture.state.event(fixture.eventId).entrants().size() == 2,
                                "The existing explicit-identity organizer command remains compatible: " + command.message());
                        helper.assertTrue(fixture.uiRead().rows().stream().anyMatch(r -> r.id().equals("enroll_" + fixture.eventId)
                                        && r.lines().contains("NPC enrollment is full for this event.")), "A full event presents an honest closed entry state");
                        var restored = TournamentCodec.read(TournamentCodec.write(fixture.state));
                        helper.assertTrue(restored.event(fixture.eventId).entrants().equals(fixture.state.event(fixture.eventId).entrants())
                                        && restored.event(fixture.eventId).matches().isEmpty(), "The exact admitted native identities survive the existing tournament serialization");
                        helper.assertTrue(fixture.state.cancel(fixture.eventId, fixture.level.getGameTime()), "The event closes before the final stale review check");
                        fixture.assertUiDenied(selected.hunterId, "A cancelled event cannot accept an old selection");
                    } finally { fixture.server.setSingleplayerProfile(resumedOwner); }
                });
            } finally { fixture.server.setSingleplayerProfile(priorOwner); }
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_rank", timeoutTicks = 12_000)
    public static void godAssessmentAndOpenEntryPreserveRankWhileUnassessedRequestsLeaveRecordsUntouched(GameTestHelper helper) {
        var fixture = new Fixture(helper, 0);
        fixture.afterPrepared(() -> {
            var player = fixture.player.player;
            // GOD is a supported extended player rank in the native capability;
            // the pinned base evaluator itself only awards E through S.
            fixture.player.state().ranking = "God";
            var assessed = TournamentService.action(player, "tournament_assess", "", "");
            var registration = fixture.services.civic().registration(player.getUUID());
            helper.assertTrue(assessed.ok() && registration.rank().equals("GOD")
                            && CivicService.canonicalRank(" God-Rank ").equals("GOD")
                            && NativeHunterAccess.rank(player).equals("God"),
                    "Real assessment records the supported GOD rank without rewriting native progression: " + assessed.message());
            helper.assertTrue(CivicState.fromJson(fixture.services.civic().toJson())
                            .registration(player.getUUID()).rank().equals("GOD"),
                    "The actual civic save codec preserves a GOD player's assessed rank");
            // Assessment enrolls the player's actual residence. Local training
            // obeys that country rule too, so this venue uses the assessed country.
            fixture.eventId = UUID.randomUUID();
            helper.assertTrue(fixture.state.create(fixture.eventId, "Assessed open E admission",
                            new Rules(Kind.TRAINING, Division.OPEN_SUPPRESSED, Format.INDIVIDUAL,
                                    Rank.E, registration.country(), 2, 2400, 200), fixture.arena,
                            Math.max(0, fixture.nativeData.getSimulationCycle()), 41, 0) != null,
                    "The local open E event belongs to the entrant's genuinely registered country");
            var entered = TournamentService.action(player, "tournament_enter", fixture.eventId.toString(), "");
            helper.assertTrue(entered.ok() && fixture.event().rules().cap() == Rank.E
                            && fixture.event().rules().division() == Division.OPEN_SUPPRESSED
                            && fixture.event().rules().country() == registration.country()
                            && fixture.event().entrants().getFirst().trueRank() == Rank.GOD
                            && fixture.event().entrants().getFirst().registeredRank() == Rank.GOD
                            && NativeHunterAccess.rank(player).equals("God"),
                    "A licensed GOD player enters an open E event with both real ranks preserved: " + entered.message());
            helper.assertTrue(TournamentService.action(player, "tournament_withdraw", fixture.eventId.toString(), "").ok(),
                    "The real withdrawal frees the slot for invalid-entry checks");
            String before = fixture.services.civic().toJson();
            var countries = CountryServer.data(fixture.server).state();
            long countriesBefore = countries.changes(), tournamentBefore = fixture.state.revision();
            for (String invalid : List.of("", " ", "Unranked", "unknown", "GOD-RANK-RANK")) {
                fixture.player.state().ranking = invalid;
                CivicService.registerPlayer(player);
                var deniedAssessment = TournamentService.action(player, "tournament_assess", "", "");
                var deniedEntry = TournamentService.action(player, "tournament_enter", fixture.eventId.toString(), "");
                helper.assertTrue(!deniedAssessment.ok() && !deniedEntry.ok()
                                && before.equals(fixture.services.civic().toJson())
                                && countries.changes() == countriesBefore && fixture.state.revision() == tournamentBefore
                                && fixture.event().entrants().isEmpty() && fixture.player.state().ranking.equals(invalid),
                        "Blank, unassessed and malformed labels cannot replace an old license or create an entry");
            }
            try (var unassessed = TestHunters.awakened(helper)) {
                for (String invalid : List.of("", "Unranked", "unknown")) {
                    unassessed.state().ranking = invalid;
                    CivicService.registerPlayer(unassessed.player);
                    helper.assertTrue(!TournamentService.action(unassessed.player, "tournament_assess", "", "").ok()
                                    && fixture.services.civic().registration(unassessed.player.getUUID()) == null
                                    && countries.citizen(unassessed.player.getUUID()) == null
                                    && before.equals(fixture.services.civic().toJson()) && countries.changes() == countriesBefore,
                            "An awakened but unassessed newcomer receives no invented E license or country enrollment");
                }
            }
        });
    }

    // Each lifecycle owns a separate batch because restart tests intentionally exercise the
    // server-wide stop/load boundary. Other native Society fixtures must not be active then.
    @GameTest(template = "empty", batch = "huntersgates_tournament_native_pair", timeoutTicks = 12_000)
    public static void nativePairKnockoutKeepsLoserAliveAndProtectsBystanders(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.open(Kind.NATIONAL, false);
        fixture.afterStart(() -> {
            HunterEntity first = fixture.hunter(0), second = fixture.hunter(1);
            first.setNoAi(false); second.setNoAi(false);
            helper.assertTrue(HunterThreatRules.isHostile(first, second),
                    "The native hostility rule admits the exact drawn pair" + fixture.diagnostics());
            helper.assertTrue(HunterThreatRules.mayTargetSocietyHunter(first, second),
                    "The native managed-Hunter target rule admits the exact drawn pair" + fixture.diagnostics());
            helper.assertTrue(first.getTarget() == second && second.getTarget() == first,
                    "Normal native decisions retain each drawn opponent as the actual target" + fixture.diagnostics());
            helper.assertTrue(NativeSocietyPowerBridge.eligible(first),
                    "The active native contestant remains eligible for its existing family" + fixture.diagnostics());
            helper.assertTrue(NativeSocietyPowerBridge.validTarget(first, second),
                    "The contributed power target seam admits the visible drawn opponent; visible="
                            + first.hasLineOfSight(second) + fixture.diagnostics());
            first.setNoAi(true); second.setNoAi(true);
            var spectator = fixture.player.player;
            var spectate = TournamentService.action(spectator, "tournament_spectate", fixture.eventId.toString(), "");
            helper.assertTrue(spectate.ok() && TournamentService.protectedEntity(spectator),
                    "The real spectator action enters a protected gallery: " + spectate.message());
            float firstHealth = first.getHealth(), spectatorHealth = spectator.getHealth();
            first.hurt(first.damageSources().playerAttack(spectator), 100);
            spectator.hurt(spectator.damageSources().mobAttack(first), 100);
            first.hurt(first.damageSources().generic(), 100);
            helper.assertTrue(first.getHealth() == firstHealth && spectator.getHealth() == spectatorHealth
                            && !TournamentService.opponents(first, spectator),
                    "Spectator attacks, contestant attacks on a spectator and world damage cannot alter the bout");
            var bystander = EntityType.SHEEP.create(fixture.level);
            helper.assertTrue(bystander != null, "A physical bystander fixture exists");
            bystander.setPos(fixture.arena.x() + .5, fixture.arena.y(), fixture.arena.z() + 6.5);
            bystander.setNoAi(true); bystander.setNoGravity(true);
            fixture.level.addFreshEntity(bystander);
            try {
                float health = bystander.getHealth();
                bystander.hurt(bystander.damageSources().mobAttack(first), 100);
                helper.assertTrue(bystander.getHealth() == health && TournamentService.protectedEntity(bystander),
                        "Unregistered people and animals inside the arena are protected too");
            } finally { bystander.discard(); }
            long firstXp = fixture.profile(0).xp, secondXp = fixture.profile(1).xp;
            long gold = fixture.profile(0).marketGold + fixture.profile(1).marketGold;
            int orbs = fixture.orbs();
            fixture.knockout(first, second);
            Match match = fixture.match();
            helper.assertTrue(match.outcome() == Outcome.KNOCKOUT && match.contested()
                            && match.winner().equals(fixture.profile(0).hunterId)
                            && fixture.event().status() == Status.FINISHED,
                    "Observed native damage, rather than an injected result, resolves the actual bracket");
            var publicRow=TournamentService.rows(spectator).stream().filter(row->row.id().equals(fixture.eventId.toString())).findFirst().orElseThrow();
            helper.assertTrue(publicRow.card() instanceof com.huntersandgates.society.network.SocietyView.Bracket view
                    &&view.status()==com.huntersandgates.society.network.SocietyView.BracketStatus.FINISHED
                    &&view.bouts().size()==1&&view.bouts().getFirst().winner()==(match.winner().equals(match.first())?1:2)
                    &&view.bouts().getFirst().contested()&&view.champion().equals(view.bouts().getFirst().winnerName()),
                    "The public bracket shows the actual physically resolved winning side and result");
            // Both native combat fixtures deliberately have the same display name.
            // Redaction is per identity/slot, not removal of every matching string.
            var originalView=(com.huntersandgates.society.network.SocietyView.Bracket)publicRow.card();
            int winningSide=match.winner().equals(match.first())?1:2;
            helper.assertTrue(fixture.services.civic().conceal(fixture.profile(0).hunterId,true),"Champion disclosure actually changes");
            var concealed=TournamentService.rows(spectator).stream().filter(row->row.id().equals(fixture.eventId.toString())).findFirst().orElseThrow();
            helper.assertTrue(concealed.card() instanceof com.huntersandgates.society.network.SocietyView.Bracket view
                    &&view.champion().equals("Anonymous Hunter")&&view.bouts().getFirst().winner()==winningSide
                    &&view.bouts().getFirst().winnerName().equals("Anonymous Hunter")
                    &&(winningSide==1?view.bouts().getFirst().second().equals(originalView.bouts().getFirst().second())
                            :view.bouts().getFirst().first().equals(originalView.bouts().getFirst().first()))
                    &&view.entrants().stream().filter("Anonymous Hunter"::equals).count()==1
                    &&!view.toString().contains(fixture.profile(0).hunterId.toString()),
                    "Concealment redacts the winning identity while preserving the disclosed opponent and actual result");
            fixture.services.civic().conceal(fixture.profile(0).hunterId,false);
            helper.assertTrue(second.isAlive() && second.getHealth() >= 1 && !second.isRemoved()
                            && fixture.profile(1).status == HunterLifeStatus.ACTIVE
                            && fixture.profile(1).injuryDaysRemaining == 0
                            && fixture.profile(0).xp == firstXp && fixture.profile(1).xp == secondXp
                            && fixture.profile(0).marketGold + fixture.profile(1).marketGold == gold
                            && fixture.orbs() == orbs,
                    "A knockout creates no native death, injury, XP drop, progression or unfunded gold");
            helper.assertTrue(!TournamentSuppression.limited(first) && !TournamentSuppression.limited(second)
                            && first.getTarget() == null && second.getTarget() == null
                            && !HunterThreatRules.isHostile(first, second)
                            && TournamentService.protectedEntity(second)
                            && TournamentService.reserved(fixture.profile(1).hunterId)
                            && !fixture.profile(1).isAvailable(),
                    "The pair's combat authority ends immediately and the living loser enters protected medical recovery");
            helper.assertTrue(fixture.state.standing(fixture.profile(0).hunterId).wins() == 1,
                    "One real official knockout enters the standings once");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_native_ai", timeoutTicks = 12_000)
    public static void normalNativeAiDealsRealDamageToItsDrawnOpponent(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.open(Kind.TRAINING, false);
        fixture.whenStarted(() -> {
            // Separate a missed attack from defense/cancellation or a zero
            // post-mitigation result. Only the original positive Post event
            // below can qualify this encounter.
            fixture.aiIncoming = event -> {
                if (event.getEntity()!=fixture.first && event.getEntity()!=fixture.second) return;
                var attacker = TournamentService.damageOwner(event.getSource().getEntity());
                if (attacker==null) attacker=TournamentService.damageOwner(event.getSource().getDirectEntity());
                if (attacker!=(event.getEntity()==fixture.first ? fixture.second : fixture.first)) return;
                fixture.aiContacts++;
                if(event.isCanceled()) fixture.aiCanceled++;
                fixture.lastAiContact=fixture.server.getTickCount();
                fixture.lastAiAmount=event.getAmount();
            };
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true,
                    LivingIncomingDamageEvent.class, fixture.aiIncoming);
            fixture.aiDamage = event -> {
                var source = TournamentService.damageOwner(event.getSource().getEntity());
                if (source == null) source = TournamentService.damageOwner(event.getSource().getDirectEntity());
                if (event.getNewDamage() > 0 && (event.getEntity() == fixture.first && source == fixture.second
                        || event.getEntity() == fixture.second && source == fixture.first)) fixture.observedAiDamage = true;
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, fixture.aiDamage);
            for (int i = 0; i < 2; i++) {
                var hunter = fixture.hunter(i);
                // The shared mechanics fixture freezes gravity. A normal native
                // bout needs it back: ground navigation rejects airborne path
                // updates, and a native evade's upward impulse otherwise leaves
                // the original body floating above its supported arena floor.
                hunter.setNoGravity(false);
                hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
                hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, fixture.level.getGameTime() - 20);
                hunter.setNoAi(false);
            }
            fixture.observeNativeAttack(160);
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_player_hit", timeoutTicks = 12_000)
    public static void playerKnockoutDoesNotBecomeAnAssaultOrDeathReward(GameTestHelper helper) {
        var fixture = new Fixture(helper, 1);
        fixture.open(Kind.TRAINING, true);
        fixture.afterStart(() -> {
            var player = fixture.player.player;
            var reputation = fixture.nativeData.getOrCreatePlayerProfile(player.getUUID());
            long assaults = reputation.hunterAssaults, kills = reputation.hunterKills, lost = reputation.reputationLost;
            int reputationScore = reputation.publicReputation, cases = fixture.services.civic().investigations().size();
            double xp = fixture.player.state().Xp, gold = fixture.player.state().golds;
            int vanillaXp = player.totalExperience, orbs = fixture.orbs();
            fixture.knockout(player, fixture.hunter(0));
            helper.assertTrue(fixture.match().outcome() == Outcome.KNOCKOUT && fixture.match().contested()
                            && fixture.match().winner().equals(player.getUUID()) && fixture.hunter(0).isAlive(),
                    "A registered survival player's real native hits can end the sanctioned bout nonlethally");
            helper.assertTrue(reputation.hunterAssaults == assaults && reputation.hunterKills == kills
                            && reputation.reputationLost == lost && reputation.publicReputation == reputationScore
                            && fixture.services.civic().investigations().size() == cases,
                    "Sanctioned hits do not create native assault counters, lost reputation or civic criminal cases");
            helper.assertTrue(fixture.player.state().Xp == xp && fixture.player.state().golds == gold
                            && player.totalExperience == vanillaXp && fixture.orbs() == orbs
                            && fixture.state.standings().isEmpty(),
                    "Training neither invokes native kill rewards nor mints official ranking points");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_surrender", timeoutTicks = 12_000)
    public static void surrenderUsesTheActiveBoutAndDoesNotRefillResources(GameTestHelper helper) {
        var fixture = new Fixture(helper, 1);
        fixture.open(Kind.NATIONAL, true);
        fixture.afterStart(() -> {
            var player = fixture.player.player;
            fixture.hit(player, fixture.hunter(0), 1);
            helper.assertTrue(fixture.hunter(0).getHealth() < fixture.hunter(0).getMaxHealth(),
                    "The surrender follows an actual contested exchange");
            float health = player.getHealth();
            double mana = NativeHunterAccess.mana(player);
            var result = TournamentService.action(player, "tournament_surrender", "", "");
            helper.assertTrue(result.ok() && fixture.match().outcome() == Outcome.SURRENDER
                            && fixture.match().winner().equals(fixture.profile(0).hunterId)
                            && fixture.match().contested(),
                    "Authenticated surrender resolves only the caller's current bout: " + result.message());
            helper.assertTrue(player.isAlive() && !TournamentService.participating(player)
                            && !TournamentSuppression.limited(player) && player.getHealth() <= health
                            && NativeHunterAccess.mana(player) <= mana,
                    "Surrender clears its limiter and effects without restoring health or mana");
            long revision = fixture.state.revision();
            helper.assertTrue(!TournamentService.action(player, "tournament_surrender", "", "").ok()
                            && fixture.state.revision() == revision,
                    "Replayed surrender cannot create another result");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_limiter", timeoutTicks = 12_000)
    public static void releasingLimiterDisqualifiesWithoutUncontestedAwards(GameTestHelper helper) {
        var fixture = new Fixture(helper, 1);
        fixture.open(Kind.NATIONAL, true);
        fixture.afterStart(() -> {
            var player = fixture.player.player;
            float health = player.getHealth(); double mana = NativeHunterAccess.mana(player);
            var result = TournamentService.action(player, "tournament_limiter_release", "", "");
            helper.assertTrue(result.ok() && fixture.match().outcome() == Outcome.DISQUALIFICATION
                            && !fixture.match().contested()
                            && fixture.state.prizeEntitlement(fixture.eventId, fixture.profile(0).hunterId) == 0
                            && fixture.state.standings().isEmpty(),
                    "Releasing a limiter forfeits the bout without manufacturing a contested title: " + result.message());
            helper.assertTrue(!TournamentSuppression.limited(player) && !TournamentSuppression.limited(fixture.hunter(0))
                            && !TournamentService.participating(player) && player.getHealth() <= health
                            && NativeHunterAccess.mana(player) <= mana,
                    "Release removes both bout leases without refilling native resources");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_ring_out", timeoutTicks = 12_000)
    public static void leavingThePhysicalRingRecordsTheObservedResult(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.open(Kind.NATIONAL, false);
        fixture.afterStart(() -> {
            fixture.hit(fixture.hunter(0), fixture.hunter(1), 1);
            fixture.hunter(1).setPos(fixture.arena.x() + fixture.arena.radius() + 1.5,
                    fixture.arena.y(), fixture.arena.z() + .5);
            TournamentService.tick(fixture.server);
            helper.assertTrue(fixture.match().outcome() == Outcome.RING_OUT && fixture.match().contested()
                            && fixture.match().winner().equals(fixture.profile(0).hunterId)
                            && fixture.hunter(1).isAlive() && !TournamentService.participating(fixture.hunter(1)),
                    "The server observes a real boundary crossing after damage and ends the bout safely");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_native_unload", timeoutTicks = 12_000)
    public static void physicalNpcUnloadRevokesTournamentArrowsWithoutTakingReassignedOwnership(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.open(Kind.NATIONAL, false);
        fixture.whenStarted(() -> {
            var actor = fixture.hunter(0);
            var other = fixture.hunter(1);
            var chunk = new ChunkPos(actor.blockPosition());
            var manager = EntityDepartureGameTests.manager(fixture.level);
            var extras = new ArrayList<net.minecraft.world.entity.Entity>();
            try {
                long adjacent = fixture.arenaTickets.stream().filter(key -> key != chunk.toLong()).findFirst().orElseThrow();
                var point = new net.minecraft.world.phys.Vec3((ChunkPos.getX(adjacent) << 4) + 8.5,
                        actor.getY(), (ChunkPos.getZ(adjacent) << 4) + 8.5);
                helper.assertTrue(TournamentArena.bounds(fixture.arena).inflate(32).contains(point),
                        "Both native arrows occupy another loaded section inside the existing bout cleanup area");
                var owned = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, fixture.level);
                var reassigned = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, fixture.level);
                for (var arrow : List.of(owned, reassigned)) {
                    arrow.setOwner(actor); arrow.setNoGravity(true); arrow.setPos(point);
                    extras.add(arrow); helper.assertTrue(fixture.level.addFreshEntity(arrow), "Original owned arrow is admitted before departure");
                }
                var summon = EntityType.WOLF.create(fixture.level);
                helper.assertTrue(summon != null, "Native intermediary owner exists");
                summon.setNoAi(true); summon.setNoGravity(true); summon.setPos(point.add(0, 0, 2));
                summon.getPersistentData().putString("huntersgates_summoner", actor.getUUID().toString());
                extras.add(summon); helper.assertTrue(fixture.level.addFreshEntity(summon), "The original summoner attribution chain is present before departure");
                var indirect = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, fixture.level);
                indirect.setOwner(summon); indirect.setNoGravity(true); indirect.setPos(point);
                extras.add(indirect); helper.assertTrue(fixture.level.addFreshEntity(indirect)
                                && TournamentService.damageOwner(indirect) == actor,
                        "A native projectile retains its real direct summon owner and original participant attribution");
                var outside = EntityType.HUSK.create(fixture.level);
                helper.assertTrue(outside != null, "Independent native damage target exists");
                outside.setNoAi(true); outside.setNoGravity(true);
                outside.setPos(fixture.arena.x() + 14.5, fixture.arena.y(), fixture.arena.z() + .5);
                extras.add(outside); helper.assertTrue(fixture.level.addFreshEntity(outside), "Outside target enters the loaded venue boundary");
                helper.assertTrue(!TournamentService.protectedEntity(outside), "The target is outside all tournament protection before the pending-arrow check");
                float outsideHealth = outside.getHealth(), actorHealth = actor.getHealth(), otherHealth = other.getHealth();
                double actorMana = NativeHunterAccess.mana(actor), otherMana = NativeHunterAccess.mana(other);
                var firstDeparture = new LivingEntity[1];
                Consumer<net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent> observe = event -> {
                    if (firstDeparture[0] == null && (event.getEntity() == actor || event.getEntity() == other))
                        firstDeparture[0] = (LivingEntity) event.getEntity();
                };
                NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class, observe);
                try { manager.updateChunkStatus(chunk, net.minecraft.world.level.entity.Visibility.HIDDEN); }
                finally { NeoForge.EVENT_BUS.unregister(observe); }
                helper.assertTrue(firstDeparture[0] != null, "The original native traversal reports its actual first departing contestant");
                UUID expectedWinner = firstDeparture[0] == actor ? fixture.profile(1).hunterId : fixture.profile(0).hunterId;
                helper.assertTrue(com.huntersandgates.platform.EntityDepartureCleanup.pending(actor)
                                && !owned.isRemoved() && !reassigned.isRemoved()
                                && !TournamentService.opponents(actor, other),
                        "Native section traversal revokes combat but leaves projectile destruction to the safe boundary");
                // This is the same native removal reason used by processUnloads.
                // It invalidates Projectile.getOwner's cached body before Post.
                actor.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
                manager.updateChunkStatus(chunk, net.minecraft.world.level.entity.Visibility.TICKING);
                helper.assertTrue(actor.isRemoved() && actor.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK
                                && fixture.level.getEntity(actor.getUUID()) == null && owned.getOwner() == null,
                        "The original native body is physically unloaded, not merely hidden or rapidly re-tracked");
                reassigned.setOwner(outside);
                helper.assertTrue(TournamentService.damageOwner(owned) == actor && TournamentService.protectedEntity(owned)
                                && TournamentService.damageOwner(reassigned) == outside
                                && indirect.getOwner() == summon && TournamentService.damageOwner(indirect) == actor,
                        "Temporary attribution survives native owner removal while a real owner reassignment remains authoritative");
                outside.invulnerableTime = 0;
                outside.hurt(outside.damageSources().arrow(owned, null), 4);
                outside.invulnerableTime = 0;
                outside.hurt(outside.damageSources().arrow(indirect, summon), 4);
                helper.assertTrue(outside.getHealth() == outsideHealth,
                        "An already-fired vanilla arrow cannot deal one extra hit after its participant's authority is revoked");
                helper.runAfterDelay(1, () -> {
                    try {
                        helper.assertTrue(fixture.match().outcome() == Outcome.DISQUALIFICATION && !fixture.match().contested()
                                        && expectedWinner.equals(fixture.match().winner())
                                        && fixture.state.standings().isEmpty() && fixture.state.prizeEntitlement(fixture.eventId, fixture.profile(0).hunterId) == 0,
                                "FIFO cleanup preserves the first native departure's outcome without progress or a prize");
                        helper.assertTrue(owned.isRemoved() && indirect.isRemoved() && !summon.isRemoved()
                                        && !reassigned.isRemoved() && TournamentService.damageOwner(reassigned) == outside
                                        && !com.huntersandgates.platform.EntityDepartureCleanup.pending(actor)
                                        && !TournamentSuppression.limited(other)
                                        && actor.getHealth() <= actorHealth && other.getHealth() <= otherHealth
                                        && NativeHunterAccess.mana(actor) <= actorMana && NativeHunterAccess.mana(other) <= otherMana,
                                "Deferred cleanup removes only still-owned arrows, releases the limiter and grants no native health or mana");
                        fixture.close(); extras.forEach(net.minecraft.world.entity.Entity::discard); helper.succeed();
                    } catch (RuntimeException | Error failure) {
                        fixture.close(); extras.forEach(net.minecraft.world.entity.Entity::discard); throw failure;
                    }
                });
            } catch (RuntimeException | Error failure) {
                manager.updateChunkStatus(chunk, net.minecraft.world.level.entity.Visibility.TICKING);
                fixture.close(); extras.forEach(net.minecraft.world.entity.Entity::discard); throw failure;
            }
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_gear", timeoutTicks = 12_000)
    public static void equipmentChangedAfterEntryIsCheckedAgainDuringTheBout(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.open(Kind.NATIONAL, false);
        fixture.afterStart(() -> {
            fixture.hunter(0).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            TournamentService.tick(fixture.server);
            helper.assertTrue(fixture.match().outcome() == Outcome.DISQUALIFICATION
                            && fixture.match().winner().equals(fixture.profile(1).hunterId)
                            && !fixture.match().contested() && fixture.state.standings().isEmpty()
                            && fixture.hunter(0).isAlive() && !TournamentSuppression.limited(fixture.hunter(0)),
                    "An over-ceiling weapon swapped in after the draw causes a live disqualification without free standings");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_restart", timeoutTicks = 12_000)
    public static void restartCancelsAnUnfinishedSavedBoutAndRestoresEntrants(GameTestHelper helper) {
        var fixture = new Fixture(helper, 2);
        fixture.open(Kind.NATIONAL, false);
        fixture.afterStart(() -> {
            CompoundTag checkpoint = TournamentService.data(fixture.server).save(new CompoundTag(), fixture.server.registryAccess());
            CompoundTag actorMarker = fixture.hunter(0).getPersistentData().getCompound(TournamentSuppression.MARKER).copy();
            helper.assertTrue(!actorMarker.isEmpty() && fixture.event().status() == Status.RUNNING,
                    "The checkpoint contains a genuinely running bout and an attached actor lease");
            TournamentService.stopped(fixture.server);
            helper.assertTrue(!TournamentService.participating(fixture.hunter(0))
                            && !TournamentSuppression.limited(fixture.hunter(0))
                            && !TournamentSuppression.limited(fixture.hunter(1))
                            && fixture.hunter(0).getTarget() == null && fixture.hunter(1).getTarget() == null,
                    "The actual server stop boundary clears live targets and temporary suppression");
            var restored = TournamentSavedData.load(checkpoint, fixture.server.registryAccess());
            helper.assertTrue(restored.healthy() && restored.state().event(fixture.eventId).status() == Status.RUNNING,
                    "The real SavedData codec retains the unfinished bracket until runtime recovery");
            fixture.level.getDataStorage().set(TournamentSavedData.NAME, restored);
            var recovered = TournamentService.data(fixture.server).state();
            helper.assertTrue(recovered.event(fixture.eventId).status() == Status.CANCELLED
                            && recovered.event(fixture.eventId).champion() == null && recovered.standings().isEmpty(),
                    "Startup cancels a saved unfinished bout instead of guessing a winner or awarding progress");
            fixture.hunter(0).getPersistentData().put(TournamentSuppression.MARKER, actorMarker);
            TournamentService.joined(fixture.hunter(0));
            helper.assertTrue(!TournamentSuppression.limited(fixture.hunter(0))
                            && !fixture.hunter(0).getPersistentData().contains(TournamentSuppression.MARKER)
                            && fixture.hunter(0).isAlive(),
                    "A later entity load removes its stale persisted limiter safely");
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_escrow", timeoutTicks = 12_000)
    public static void prizeEscrowDebitsNativeGoldAndRefundsAtMostOnce(GameTestHelper helper) {
        var fixture = new Fixture(helper, 0);
        fixture.open(Kind.NATIONAL, false);
        fixture.afterPrepared(() -> {
            var sponsor = fixture.player.player;
            fixture.player.state().golds = 500;
            long balance = PlayerGuildFunds.balance(sponsor);
            var funded = TournamentService.action(sponsor, "tournament_fund", fixture.eventId.toString(), "125");
            helper.assertTrue(funded.ok() && PlayerGuildFunds.balance(sponsor) == balance - 125
                            && fixture.event().prizePool() == 125 && fixture.event().sponsor().equals(sponsor.getUUID()),
                    "Funding transfers existing native gold into the real event ledger: " + funded.message());
            var toppedUp = TournamentService.action(sponsor, "tournament_fund", fixture.eventId.toString(), "75");
            helper.assertTrue(toppedUp.ok() && PlayerGuildFunds.balance(sponsor) == balance - 200
                            && fixture.event().prizePool() == 200,
                    "An explicitly authorized top-up conserves the same sponsor's native balance plus escrow");
            helper.assertTrue(!TournamentService.action(sponsor, "tournament_fund", fixture.eventId.toString(), "-1").ok()
                            && !TournamentService.action(sponsor, "tournament_fund", fixture.eventId.toString(), "501").ok()
                            && PlayerGuildFunds.balance(sponsor) == balance - 200 && fixture.event().prizePool() == 200,
                    "Invalid or unfunded additional deposits cannot alter either native funds or escrow");
            TournamentService.cancel(fixture.server, fixture.eventId);
            var refund = TournamentService.action(sponsor, "tournament_claim", fixture.eventId.toString(), "");
            helper.assertTrue(refund.ok() && PlayerGuildFunds.balance(sponsor) == balance
                            && fixture.event().refundClaimed() && fixture.state.standings().isEmpty(),
                    "Cancelling an unplayed event returns only its finite escrow: " + refund.message());
            helper.assertTrue(!TournamentService.action(sponsor, "tournament_claim", fixture.eventId.toString(), "").ok()
                            && PlayerGuildFunds.balance(sponsor) == balance,
                    "Replayed refund claims cannot mint native currency");
            fixture.open(Kind.TRAINING, false);
            helper.assertTrue(!TournamentService.action(sponsor, "tournament_fund", fixture.eventId.toString(), "125").ok()
                            && PlayerGuildFunds.balance(sponsor) == balance && fixture.event().prizePool() == 0,
                    "Training refuses prize escrow and preserves the sponsor wallet");
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final ServerLevel level;
        final HunterSocietySavedData nativeData;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState priorServices;
        final Tag priorQuarantine;
        final TournamentSavedData priorTournaments;
        final SocietyServicesState services = new SocietyServicesState();
        final TournamentState state = new TournamentState();
        final List<NativeSocietyCombatGameTests.Fixture> hunters = new ArrayList<>();
        final Set<Long> originalForced = new HashSet<>(), arenaTickets = new HashSet<>();
        final Arena arena;
        final int count;
        final long preparationTick;
        TestHunters player;
        UUID eventId;
        LivingEntity first, second;
        Kind queuedKind;
        boolean queuedPlayerBout, populated, closed;
        boolean dependenciesPrepared;
        int dependencyChunks;
        Consumer<LivingIncomingDamageEvent> aiIncoming;
        int aiContacts, aiCanceled, lastAiContact = -1;
        float lastAiAmount;
        Consumer<LivingDamageEvent.Post> aiDamage;
        boolean observedAiDamage;
        int aiObservations;

        Fixture(GameTestHelper helper, int count) {
            this.helper = helper; this.count = count; level = helper.getLevel(); server = level.getServer();
            preparationTick = helper.getTick();
            nativeData = HunterSocietySavedData.get(server.overworld());
            carrier = (SocietyServicesCarrier) (Object) nativeData;
            priorServices = carrier.hg$getServices(); priorQuarantine = carrier.hg$getQuarantinedServices();
            priorTournaments = TournamentService.data(server);
            TournamentService.stopped(server);
            server.overworld().getDataStorage().set(TournamentSavedData.NAME, new TournamentSavedData(state));
            carrier.hg$setServices(services); carrier.hg$setQuarantinedServices(null);
            services.life().settings(false, true);
            BlockPos center = helper.absolutePos(new BlockPos(0, 2, 48));
            arena = new Arena(level.dimension().location().toString(), center.getX(), center.getY(), center.getZ(), 8);
            try {
                for (long chunk : level.getForcedChunks()) originalForced.add(chunk);
                for (int x = (arena.x() - 14) >> 4; x <= (arena.x() + 14) >> 4; x++)
                    for (int z = (arena.z() - 14) >> 4; z <= (arena.z() + 14) >> 4; z++) {
                        arenaTickets.add(ChunkPos.asLong(x, z)); level.getChunk(x, z); level.setChunkForced(x, z, true);
                    }
                for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
                    BlockPos floor = new BlockPos(arena.x() + x, arena.y() - 1, arena.z() + z);
                    level.setBlock(floor, Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                    for (int y = 1; y <= 7; y++) level.setBlock(floor.above(y), Blocks.AIR.defaultBlockState(), 3);
                }
                TournamentArena.build(level, arena);
                helper.assertTrue(state.registerArena(new ArenaSite(UUID.randomUUID(), "Native test arena", arena))
                                && TournamentArena.ready(level, arena),
                        "A real loaded arena has its ring, floor and safe headroom");
                state.configure(true, 365);
                state.recordOffer(Math.max(0, nativeData.getSimulationCycle()));
            } catch (Throwable failure) { close(); throw failure; }
        }

        int readyChunks() {
            int ready = 0;
            for (long chunk : arenaTickets) {
                BlockPos center = new BlockPos((ChunkPos.getX(chunk) << 4) + 8, arena.y(), (ChunkPos.getZ(chunk) << 4) + 8);
                if (level.areEntitiesLoaded(chunk) && level.isPositionEntityTicking(center)) ready++;
            }
            return ready;
        }

        void completeNativeChunkDependencies() {
            if (dependenciesPrepared) return;
            // Entity-ticking admission requires the native radius-two FULL
            // neighbourhood of each existing forced arena chunk. Complete only
            // those prerequisites when this fixture explicitly asks to prepare;
            // no custom forced ticket, actor tick or admission is introduced.
            var required = new java.util.TreeSet<Long>();
            for (long chunk : arenaTickets) {
                int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                    required.add(ChunkPos.asLong(x + dx, z + dz));
            }
            for (long chunk : required) level.getChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk),
                    net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            dependencyChunks = required.size(); dependenciesPrepared = true;
            LOGGER.info("TOURNAMENT_NATIVE_PREPARATION completed {} FULL dependencies for {} forced arena chunks; elapsedTicks={}",
                    dependencyChunks, arenaTickets.size(), helper.getTick() - preparationTick);
        }

        void prepareThen(Runnable continuation) {
            if (closed) return;
            try {
                completeNativeChunkDependencies();
                // A generated FULL block chunk is not necessarily an accessible entity
                // section. Use the same physical preparation boundary as the population
                // workload before native presence reconciliation can see these actors.
                int ready = readyChunks();
                if (ready != arenaTickets.size()) {
                    helper.assertTrue(helper.getTick() - preparationTick < PREPARATION_TIMEOUT_TICKS,
                            "The fixture arena becomes entity-ticking before actors are created: ready="
                                    + ready + "/" + arenaTickets.size() + "; FULL=" + dependencyChunks
                                    + "; elapsedTicks=" + (helper.getTick() - preparationTick));
                    helper.runAfterDelay(1, () -> prepareThen(continuation));
                    return;
                }
                if (!populated) {
                    LOGGER.info("TOURNAMENT_NATIVE_PREPARATION actual readiness={}/{}; FULL={}; elapsedTicks={}",
                            ready, arenaTickets.size(), dependencyChunks, helper.getTick() - preparationTick);
                    populate(); populated = true;
                    if (queuedKind != null) open(queuedKind, queuedPlayerBout);
                }
                continuation.run();
            } catch (Throwable failure) { close(); throw failure; }
        }

        void populate() {
                player = TestHunters.awakened(helper);
                var actor = player.player;
                var initial = CommonListenerCookie.createInitial(actor.getGameProfile(), false);
                var cookie = new CommonListenerCookie(actor.getGameProfile(), 0, initial.clientInformation(), false, ConnectionType.NEOFORGE);
                server.getPlayerList().placeNewPlayer(actor.connection.getConnection(), actor, cookie);
                actor.setGameMode(GameType.SURVIVAL); actor.getAbilities().instabuild = false; actor.getAbilities().invulnerable = false;
                actor.setNoGravity(true);
                actor.connection.teleport(arena.x() + .5, arena.y(), arena.z() + 11.5, 0, 0);
                clearEquipment(actor); PowerCombat.clear(actor);
                if (queuedPlayerBout) {
                    var tablet = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("hunter_society", "hunter_tablet"));
                    helper.assertTrue(tablet != Items.AIR, "The pinned native Hunter tablet exists");
                    actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tablet));
                    helper.assertTrue(TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty(),
                            "A held native Hunter tablet passes real entry and active-bout equipment checks");
                }
                player.state().ranking = "E"; player.state().Level = 1;
                helper.assertTrue(server.getPlayerList().getPlayer(actor.getUUID()) == actor && !actor.isCreative(),
                        "The survival fixture is registered through the real PlayerList connection path");
                for (int i = 0; i < count; i++) {
                    var npc = NativeSocietyCombatGameTests.fixture(helper, PowerFamily.SANS);
                    hunters.add(npc); npc.target().discard();
                    var profile = npc.profile(); profile.ambition = 80; profile.discipline = 80;
                    profile.status = HunterLifeStatus.ACTIVE; profile.operationalState = HunterOperationalState.IDLE;
                    profile.presenceEntityId = npc.hunter().getUUID();
                    var body = npc.hunter(); body.setNoAi(true); body.setTarget(null);
                    // The pinned native baseTick calls its custom tactical AI even with
                    // vanilla NoAI enabled. Keep its normal decision deadline closed while
                    // tests arrange a specific observed outcome; the AI test releases it.
                    body.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
                    body.setPos(arena.x() + (i == 0 ? -2.5 : 2.5), arena.y(), arena.z() + 4.5);
                    profile.presenceAnchored = true; profile.presenceAmbient = false;
                    profile.presenceGroupId = UUID.randomUUID(); profile.presenceExpiresTick = 0;
                    profile.presenceX = body.getX(); profile.presenceY = body.getY(); profile.presenceZ = body.getZ();
                    profile.presenceLastSeenTick = level.getGameTime();
                    clearEquipment(body); body.removeAllEffects(); PowerCombat.clear(body);
                    helper.assertTrue(level.getEntity(body.getUUID()) == body,
                            "A native actor is query-visible at its loaded venue before enrollment");
                    register(profile.hunterId, false, profile.name);
                }
                register(actor.getUUID(), true, actor.getGameProfile().getName());
                state.configure(true, 365);
                state.recordOffer(Math.max(0, nativeData.getSimulationCycle()));
        }

        void register(UUID id, boolean isPlayer, String name) {
            services.civic().observe(id, isPlayer, name, 0, "E", CivicState.LicenseStatus.ACTIVE,
                    Math.max(0, nativeData.getSimulationCycle()));
        }

        SocietyView.Snapshot uiRead() {
            return SocietyPortal.handle(player.player, new SocietyNetwork.Request(1, 0,
                    SocietyView.Page.TOURNAMENTS, 0, "browse", "organizer", ""));
        }
        SocietyView.Snapshot uiAction(long revision, String action, String target, String value) {
            return SocietyPortal.handle(player.player, new SocietyNetwork.Request(2, revision,
                    SocietyView.Page.TOURNAMENTS, 0, action, target, value));
        }
        void assertUiDenied(UUID hunter, String description) {
            String target = eventId + "/" + hunter;
            String before = TournamentCodec.write(state);
            var view = uiRead();
            helper.assertTrue(view.rows().stream().noneMatch(row -> row.id().equals(target)), description + " (candidate projection)");
            var denied = uiAction(view.revision(), "tournament_enroll_selected", target, "");
            helper.assertTrue(denied.status().equals("denied") && before.equals(TournamentCodec.write(state)),
                    description + " (fresh confirmation leaves the event untouched)");
        }

        void open(Kind kind, boolean playerBout) {
            if (!populated) { queuedKind = kind; queuedPlayerBout = playerBout; return; }
            eventId = UUID.randomUUID();
            Event created = state.create(eventId, "Native observed bout", new Rules(kind, Division.OPEN_SUPPRESSED,
                    Format.INDIVIDUAL, Rank.E, 0, 2, 2400, 200), arena,
                    Math.max(0, nativeData.getSimulationCycle()), 41, 0);
            helper.assertTrue(created != null, "The server opens registration at the real registered venue");
            int wanted = playerBout ? 1 : Math.min(2, hunters.size());
            for (int i = 0; i < wanted; i++) {
                var profile = profile(i);
                helper.assertTrue(state.enroll(eventId, new Entrant(profile.hunterId, false, profile.name,
                                0, null, Rank.E, Rank.E, true, true)),
                        "The native identity is enrolled in fixture setup before any outcome exists");
            }
            if (playerBout) {
                var entered = TournamentService.action(player.player, "tournament_enter", eventId.toString(), "");
                helper.assertTrue(entered.ok(), "The real licensed player passes public entry validation: " + entered.message());
                first = player.player; second = hunter(0);
            } else if (wanted == 2) {
                first = hunter(0); second = hunter(1);
                helper.assertTrue(!HunterThreatRules.isHostile(hunter(0), hunter(1)),
                        "Managed hunters remain neutral before a physical bout begins");
            }
        }

        void afterDeparture(LivingEntity actor, int ticksLeft, Runnable checks) {
            // Always cross at least one real server tick; never drain production work
            // from inside a fixture or carry the temporary owner profile over a tick.
            helper.runAfterDelay(1, () -> {
                if (closed) return;
                try {
                    if (EntityDepartureCleanup.pending(actor) || level.getEntity(actor.getUUID()) != actor) {
                        helper.assertTrue(ticksLeft > 0, "The same native body returns after ordinary departure cleanup; pending="
                                + EntityDepartureCleanup.pending(actor) + diagnostics());
                        afterDeparture(actor, ticksLeft - 1, checks); return;
                    }
                    helper.assertTrue(actor.isAlive() && !actor.isRemoved(), "The original native body remains alive after its physical excursion");
                    try (this) { checks.run(); helper.succeed(); }
                } catch (Throwable failure) { close(); throw failure; }
            });
        }

        void afterPrepared(Runnable checks) {
            prepareThen(() -> {
                try (this) { checks.run(); helper.succeed(); }
            });
        }

        void afterStart(Runnable checks) {
            whenStarted(() -> {
                try (this) { checks.run(); helper.succeed(); }
            });
        }

        void whenStarted(Runnable checks) {
            prepareThen(() -> {
                var started = TournamentService.start(server, eventId);
                helper.assertTrue(started.ok(), "The authoritative start validates all loaded actors: " + started.message() + diagnostics());
                helper.runAfterDelay(81, () -> {
                    try {
                        helper.assertTrue(TournamentService.participating(first) && TournamentService.opponents(first, second)
                                        && TournamentSuppression.limited(first) && TournamentSuppression.limited(second),
                                "Normal server ticks start the drawn physical bout after its real countdown" + diagnostics());
                        checks.run();
                    } catch (Throwable failure) { close(); throw failure; }
                });
            });
        }

        void observeNativeAttack(int ticksLeft) {
            if (closed) return;
            try {
                observeNativeDecisionState(ticksLeft);
                helper.assertTrue(first.isAlive() && second.isAlive(),
                        "Normal native AI keeps both contestants alive while exchanging sanctioned attacks" + diagnostics());
                helper.assertTrue(!first.isNoGravity()&&!second.isNoGravity()&&!first.noPhysics&&!second.noPhysics,
                        "The original contestants keep ordinary native gravity and collision throughout the observed bout" + diagnostics());
                if (observedAiDamage) {
                    // This test never calls hurt, score, resolve or a selected skill.
                    // A positive native Post event proves normal AI produced damage.
                    close(); helper.succeed(); return;
                }
                helper.assertTrue(ticksLeft > 0,
                        "Normal ticking native AI must produce actual attributed damage, beyond target assignment" + diagnostics());
                helper.runAfterDelay(1, () -> observeNativeAttack(ticksLeft - 1));
            } catch (Throwable failure) { close(); throw failure; }
        }

        void observeNativeDecisionState(int ticksLeft) {
            if (aiObservations >= 10 || ticksLeft % 20 != 0 && !observedAiDamage) return;
            aiObservations++;
            // The isolated original case passes while the full inventory can
            // finish with two healthy PROBE/STRAFE actors. Retain only their
            // already-owned state; do not ask the native AI to decide again,
            // force a tactic, cast, attack, reset recovery or extend the window.
            var row = new java.util.LinkedHashMap<String, Object>();
            row.put("scope", "read_only_original_native_tournament_observation");
            row.put("event", eventId.toString()); row.put("native_tick", server.getTickCount());
            row.put("world_tick", level.getGameTime()); row.put("ticks_remaining", ticksLeft);
            row.put("original_damage_observed", observedAiDamage);
            row.put("opponent_contacts",aiContacts);
            row.put("canceled_contacts",aiCanceled);
            row.put("last_contact_tick",lastAiContact);
            row.put("last_contact_amount",lastAiAmount);
            var actors = new ArrayList<java.util.Map<String, Object>>();
            for (var fixture : hunters) {
                var actor = fixture.hunter(); var profile = fixture.profile();
                var tag = actor.getPersistentData(); var target = actor.getTarget();
                var detail = new java.util.LinkedHashMap<String, Object>();
                detail.put("body", actor.getStringUUID()); detail.put("profile", profile.hunterId.toString());
                detail.put("class", profile.hunterClass); detail.put("level", profile.level);
                detail.put("position", actor.position().toString()); detail.put("health", actor.getHealth());
                detail.put("ground", actor.onGround()); detail.put("no_ai", actor.isNoAi());
                detail.put("native_body_ticks", actor.tickCount);
                detail.put("absorption",actor.getAbsorptionAmount());
                detail.put("hurt_window",actor.invulnerableTime);
                detail.put("defense_cd",tag.getInt("slr_hunter_defense_cd"));
                detail.put("target", target == null ? "none" : target.getStringUUID());
                detail.put("target_distance_squared", target == null ? -1 : actor.distanceToSqr(target));
                detail.put("initialized", tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED));
                detail.put("fatigue", tag.getInt(HunterCombatAIManager.TAG_FATIGUE));
                detail.put("global_ready", tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
                detail.put("combat_started", tag.getLong(HunterCombatAIManager.TAG_COMBAT_STARTED));
                detail.put("last_decision", tag.getLong(HunterCombatAIManager.TAG_LAST_DECISION));
                detail.put("native_skills_used", profile.combatSkillsUsed);
                for (var key : List.of(HunterCombatAIManager.TAG_LAST_SKILL, HunterCombatMovementManager.TAG_INTENT,
                        "hs_ai_personality", "hs_ai_strategy", "hs_ai_skills")) {
                    String value = tag.getString(key);
                    detail.put(key, value.length() <= 512 ? value : value.substring(0, 512));
                }
                actors.add(detail);
            }
            row.put("actors", actors);
            LOGGER.info("TOURNAMENT_NATIVE_AI_OBSERVATION {}", new com.google.gson.Gson().toJson(row));
            // Keep the same already-read facts in the existing bounded passive
            // transcript. The full JSON line is neither an allowlisted prefix
            // nor guaranteed to fit its unchanged 1,024-byte line bound.
            var summary = new java.util.LinkedHashMap<String, Object>(row);
            summary.remove("actors");
            String observation = "tournament_native_ai/" + aiObservations;
            new NativeFailureObservation(observation + "/summary", LOGGER::info).capture(() -> summary);
            for (int index = 0; index < actors.size(); index++) {
                var detail = actors.get(index);
                new NativeFailureObservation(observation + "/actor/" + index, LOGGER::info).capture(() -> detail);
            }
        }

        void hit(LivingEntity attacker, LivingEntity target, float amount) {
            target.invulnerableTime = 0;
            // Keep the fixture's deterministic native defense cooldown; damage still goes
            // through LivingEntity.hurt, every installed event observer and its real armor.
            target.getPersistentData().putInt("slr_hunter_defense_cd", 20);
            DamageSource source = attacker instanceof ServerPlayer serverPlayer
                    ? target.damageSources().playerAttack(serverPlayer) : target.damageSources().mobAttack(attacker);
            target.hurt(source, amount);
        }

        void knockout(LivingEntity attacker, LivingEntity target) {
            float health = target.getHealth();
            for (int i = 0; i < 128 && TournamentService.participating(target); i++) hit(attacker, target, 100);
            helper.assertTrue(target.getHealth() < health && !TournamentService.participating(target),
                    "Real rank-capped native hits reach the nonlethal knockout threshold");
        }

        HunterEntity hunter(int index) { return hunters.get(index).hunter(); }
        SocietyHunterProfile profile(int index) { return hunters.get(index).profile(); }
        Event event() { return state.event(eventId); }
        Match match() { return event().matches().stream().filter(m -> m.outcome() != Outcome.BYE).findFirst().orElseThrow(); }
        int orbs() { return level.getEntitiesOfClass(ExperienceOrb.class, TournamentArena.bounds(arena).inflate(8)).size(); }
        String diagnostics() {
            var detail = new StringBuilder("; event=").append(event() == null ? "missing" : event().status())
                    .append("; matches=").append(event() == null ? List.of() : event().matches().stream()
                            .map(match -> match.outcome() == null ? "pending" : match.outcome() + "/" + match.contested()).toList())
                    .append("; ticking=").append(readyChunks()).append('/').append(arenaTickets.size());
            for (var fixture : hunters) {
                var actor = fixture.hunter(); var profile = fixture.profile();
                var license = services.civic().registration(profile.hunterId);
                detail.append("; NPC ").append(profile.hunterId.toString(), 0, 8).append(" alive=").append(actor.isAlive())
                        .append(" removed=").append(actor.isRemoved()).append(" profileStatus=").append(profile.status)
                        .append(" presenceMatches=").append(actor.getUUID().equals(profile.presenceEntityId))
                        .append(" anchored=").append(profile.presenceAnchored)
                        .append(" sameLoadedBody=").append(level.getEntity(actor.getUUID()) == actor)
                        .append(" position=").append(actor.position()).append(" health=").append(actor.getHealth())
                        .append(" noGravity=").append(actor.isNoGravity()).append(" ground=").append(actor.onGround())
                        .append(" intent=").append(actor.getPersistentData().getString(HunterCombatMovementManager.TAG_INTENT))
                        .append(" license=").append(license == null ? "none" : license.status())
                        .append(" equipment=").append(TournamentSuppression.equipmentIssue(actor, Rank.E));
            }
            if (player != null) detail.append("; playerPosition=").append(player.player.position())
                    .append(" playerEquipment=").append(TournamentSuppression.equipmentIssue(player.player, Rank.E));
            // The native test reporter stores assertions in a 1,024-character book page.
            return detail.length() > 820 ? detail.substring(0, 817) + "..." : detail.toString();
        }
        static void clearEquipment(LivingEntity actor) {
            for (EquipmentSlot slot : List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
                actor.setItemSlot(slot, ItemStack.EMPTY);
        }

        @Override public void close() {
            if (closed) return; closed = true;
            if (aiIncoming != null) NeoForge.EVENT_BUS.unregister(aiIncoming);
            if (aiDamage != null) NeoForge.EVENT_BUS.unregister(aiDamage);
            TournamentService.stopped(server);
            for (var hunter : hunters) hunter.close();
            if (player != null) {
                var profile = nativeData.getPlayerProfile(player.player.getUUID());
                if (server.getPlayerList().getPlayer(player.player.getUUID()) == player.player) server.getPlayerList().remove(player.player);
                player.close();
                if (profile != null) nativeData.allPlayerProfiles().remove(profile);
            }
            carrier.hg$setServices(priorServices); carrier.hg$setQuarantinedServices(priorQuarantine);
            server.overworld().getDataStorage().set(TournamentSavedData.NAME, priorTournaments);
            for (long chunk : arenaTickets) if (!originalForced.contains(chunk))
                level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            nativeData.setDirty();
        }
    }
}
