package com.huntersandgates.test;

import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.MonarchAuthorityProof;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerMasteryEvents;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.policy.AuthorityLedger.*;

/** Actual native inventory/claim admission tests. Discovery and earned mastery are explicit prerequisites, not a raid playthrough. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchAuthorityAdmissionGameTests {
    private static final String BATCH = "monarch_authority_native_admission";
    private static final String IDENTITY = "evolution";

    @GameTest(template="empty",batch="monarch_solo_admission",timeoutTicks=100)
    public static void personalTrialOpensItsOwnNativeInstanceAndReturnsWithoutCompanions(GameTestHelper helper){
        try(var scene=new Scene(helper)){
            scene.transcendent();var actor=scene.fixture.player;
            var entry=helper.absolutePos(new net.minecraft.core.BlockPos(2,3,2));
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                helper.getLevel().setBlock(entry.offset(dx,-1,dz),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                for(int dy=0;dy<3;dy++)helper.getLevel().setBlock(entry.offset(dx,dy,dz),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            }
            actor.connection.teleport(entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
            helper.assertTrue(!actor.isCreative()&&!actor.isSpectator(),"The entry fixture is survival after real login");
            helper.assertTrue(helper.getLevel().noCollision(actor,actor.getBoundingBox()),"The entry fixture occupies clear supported ground");
            AuthorityFragmentFixture.issue(helper,actor,IDENTITY);MonarchAuthorityTrials.attune(actor);
            var home=actor.position();var level=actor.serverLevel();
            String message=MonarchAuthorityTrials.begin(actor,Stage.PARTIAL);
            try{
                helper.assertTrue(actor.level().dimension().equals(com.huntersandgates.monarch.MonarchSoloTrials.DIMENSION)
                        &&MonarchAuthorityTrials.observing(actor),"Real solo entry begins a continuous original-body trial: "+message);
                var data=com.huntersandgates.monarch.MonarchSoloTrialSavedData.get(actor.server);
                var visit=data.state().active(scene.holder()).orElseThrow();
                var instance=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(actor.serverLevel()).getInstance(visit.instance()).orElseThrow();
                helper.assertTrue(instance.participants().equals(java.util.Set.of(actor.getUUID()))
                        &&instance.encounter("vanguard").orElseThrow().trackedMobs().size()==4
                        &&!instance.encounter("sovereign").orElseThrow().activated(),"Only the candidate is admitted; four original native guards precede an untriggered boss");
                helper.assertTrue(!MonarchAuthorityTrials.partialQualified(actor)&&!MonarchAuthorityTrials.completeQualified(actor),"Entry creates no later award");
                MonarchAuthorityTrials.abandon(actor);
                helper.assertTrue(actor.level()==level&&actor.position().distanceToSqr(home)<.01&&!MonarchAuthorityTrials.observing(actor)
                        &&data.state().visits().get(visit.instance()).status()==com.huntersandgates.monarch.MonarchSoloTrialState.Status.CLOSED,
                        "Abandonment returns the original player and closes the exact room reservation");
            }finally{MonarchAuthorityTrials.abandon(actor);}
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void actualOriginalFragmentRequiresTranscendenceThenAttunesExactlyOnce(GameTestHelper helper) {
        try (var scene = new Scene(helper)) {
            var player = scene.fixture.player;
            var fragment = AuthorityFragmentFixture.issue(helper, player, IDENTITY);
            var item = player.getMainHandItem().copy(); long before = PowerPolicyServer.revision(player.server);
            MonarchAuthorityTrials.attune(player);
            helper.assertTrue(PowerPolicyServer.revision(player.server) == before && ItemStack.matches(item, player.getMainHandItem())
                            && AuthorityFragmentCustody.authentic(player.server, fragment, true)
                            && PowerPolicyServer.authorityLedger(player.server).progress(scene.holder(), IDENTITY).isEmpty(),
                    "A real native Monarch claim and genuine physical Fragment at Master cannot replace the separate earned Transcendent prerequisite");
            scene.transcendent();
            String result = MonarchAuthorityTrials.attune(player);
            var ledger = PowerPolicyServer.authorityLedger(player.server); var progress = ledger.progress(scene.holder(), IDENTITY).orElseThrow();
            helper.assertTrue(progress.stage() == Stage.ATTUNED && progress.fragment().equals(fragment.id())
                            && ledger.fragment(fragment.id()).orElseThrow().consumed()
                            && AuthorityFragmentCustody.physicalCopies(player.server, fragment.id(), fragment.custody(), null) == 0
                            && MonarchAuthorityProof.qualified(ledger, scene.holder(), IDENTITY, Stage.ATTUNED),
                    "Production attunement removes and saves the sole original native item with its exact committed custody receipt: " + result);
            before = PowerPolicyServer.revision(player.server);
            MonarchAuthorityTrials.attune(player);
            helper.assertTrue(PowerPolicyServer.revision(player.server) == before
                            && ledger.transactions().values().stream().filter(t -> t.kind() == TxKind.CONSUME && t.fragment().equals(fragment.id())).count() == 1
                            && !MonarchAuthorityTrials.partialQualified(player) && !MonarchAuthorityTrials.completeQualified(player)
                            && PowerRuntime.activeCount(player) == 0,
                    "Retry does not consume twice, grant a later trial, spawn an effect or replace the original native power payment owner");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void copiedDungeonTagsCannotAdmitAnOverworldAuthorityExpedition(GameTestHelper helper) {
        try (var scene = new Scene(helper)) {
            scene.transcendent(); var player = scene.fixture.player;
            AuthorityFragmentFixture.issue(helper, player, IDENTITY); MonarchAuthorityTrials.attune(player);
            var initial = PowerPolicyServer.authorityLedger(player.server); long before = PowerPolicyServer.revision(player.server);
            player.getPersistentData().putString("slr_dungeon_instance", UUID.randomUUID().toString());
            player.getPersistentData().putBoolean("hs_active_gate_entered", true);
            player.getPersistentData().putUUID("hs_active_gate", UUID.randomUUID());
            player.getPersistentData().putUUID("hs_active_gate_party_id", UUID.randomUUID());
            MonarchAuthorityTrials.begin(player, Stage.PARTIAL);
            MonarchAuthorityTrials.begin(player, Stage.COMPLETE);
            helper.assertTrue(PowerPolicyServer.revision(player.server) == before
                            && PowerPolicyServer.authorityLedger(player.server) == initial
                            && !MonarchAuthorityTrials.observing(player) && MonarchAuthorityTrials.preferredAbility(player).isEmpty(),
                    "Client-like copied instance and party tags cannot supply the actual dimension, participant/room state or original exceptional deposit receipt");
            helper.assertTrue(initial.progress(scene.holder(), IDENTITY).orElseThrow().stage() == Stage.ATTUNED,
                    "Failed battlefield admission preserves the independently completed original fragment attunement");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void persistedActiveJournalCannotCreateALiveSessionOrCreditStringOnlyOutcomes(GameTestHelper helper) {
        try (var scene = new Scene(helper)) {
            scene.transcendent(); var player = scene.fixture.player;
            AuthorityFragmentFixture.issue(helper, player, IDENTITY); MonarchAuthorityTrials.attune(player);
            var ledger = PowerPolicyServer.authorityLedger(player.server); var fragment = ledger.progress(scene.holder(), IDENTITY).orElseThrow().fragment();
            UUID attempt = UUID.randomUUID(), instance = UUID.randomUUID(); long now = player.server.overworld().getGameTime();
            // Explicit interrupted-save prerequisite. No native encounter, runtime Session, outcome or later qualification is supplied.
            scene.update(old -> old.beginAttempt(attempt, scene.holder(), IDENTITY, Stage.PARTIAL, fragment, now));
            scene.update(old -> old.recordFact(attempt, new Fact(attempt, MonarchAuthorityProof.header(IDENTITY, Stage.PARTIAL), instance, player.getUUID(), null, now)));
            var original = PowerPolicyServer.authorityLedger(player.server); long revision = PowerPolicyServer.revision(player.server);
            var target = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(target != null, "The native negative observer fixture has an ordinary real hostile entity");
            target.setPos(player.position().add(0, 0, 2));
            helper.getLevel().addFreshEntity(target);
            try {
                var ability = PowerCatalog.get().abilities().get(MonarchTechniques.EVOLUTION_MANIFESTATION);
                PowerMasteryEvents.damage(player, target, ability.steps().getFirst(), ability.id(), 4, true);
                MonarchAuthorityTrials.outcome(null); MonarchAuthorityTrials.exceptionalDefeat(null);
                helper.assertTrue(PowerPolicyServer.revision(player.server) == revision
                                && PowerPolicyServer.authorityLedger(player.server) == original
                                && !MonarchAuthorityTrials.observing(player) && !MonarchAuthorityTrials.partialQualified(player)
                                && original.attempts().get(attempt).facts().size() == 1,
                        "A persisted active header is insufficient to recreate the original live body/session or turn string-only compatibility evidence into a paid Authority fact");
                MonarchAuthorityTrials.abandon(player);
                var abandoned = PowerPolicyServer.authorityLedger(player.server);
                helper.assertTrue(abandoned.attempts().get(attempt).status() == AttemptStatus.ABANDONED
                                && abandoned.progress(scene.holder(), IDENTITY).orElseThrow().stage() == Stage.ATTUNED
                                && abandoned.fragment(fragment).orElseThrow().consumed(),
                        "Explicit stale-attempt abandonment retains original consumed custody and earned attunement without a refund or later grant");
            } finally { target.discard(); }
        }
        helper.succeed();
    }

    static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final FamilyTestFixture fixture;
        final PowerPolicy original;
        final String primaryFamily;
        MonarchQualificationFixture.Scope qualification;
        Scene(GameTestHelper helper) {this(helper,IDENTITY);}
        Scene(GameTestHelper helper,String identity) {
            primaryFamily=com.huntersandgates.monarch.MonarchRoster.byId(identity).orElseThrow().familyId();
            this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer());
            fixture = FamilyTestFixture.opposing(helper);
            try {
                fixture.observeNativePresences();
                PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId(primaryFamily).orElseThrow());
                earned(PowerMastery.MASTER);
                qualification = MonarchQualificationFixture.prepare(fixture.player, "monarch_"+(identity.equals("iron_body")?"iron":identity)+"_manifestation");
                var server = fixture.player.server;
                var configured = PowerPolicyServer.policy(server).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0));
                PowerPolicyServer.update(server, PowerPolicyServer.revision(server), configured);
                helper.assertTrue(PowerPolicyServer.policy(server).equals(configured),
                        "The explicit native admission fixture enables the living-world mode without any progression grant");
            } catch (Throwable failure) { close(); throw failure; }
        }
        PowerHolder holder() { return PowerHolder.player(fixture.player.getUUID()); }
        void earned(PowerMastery stage) {
            var before = PowerProgression.get(fixture.player).orElseThrow(); var family = before.families().get(primaryFamily);
            helper.assertTrue(PowerProgression.updatePlayer(fixture.player, before.revision(),
                            before.progress(primaryFamily, family.preserveLegacy(stage, family.legacyAbilities()))),
                    "Earned mastery is explicit disposable prerequisite setup, never claimed as natural progression");
        }
        void transcendent() { earned(PowerMastery.TRANSCENDENT); }
        void update(UnaryOperator<AuthorityLedger> change) {
            var server = fixture.player.server; long revision = PowerPolicyServer.revision(server); var ledger = PowerPolicyServer.authorityLedger(server);
            helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, revision, ledger, change.apply(ledger)),
                    "One explicit stale-journal fixture transition reaches the same original durable owner");
        }
        @Override public void close() {
            PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                    () -> PowerPolicyServer.update(fixture.player.server, PowerPolicyServer.revision(fixture.player.server), original), fixture::close);
        }
    }
}
