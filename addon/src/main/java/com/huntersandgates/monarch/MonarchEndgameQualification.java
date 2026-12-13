package com.huntersandgates.monarch;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;
import net.solocraft.util.JobChangeQuestManager;

/** Read-only exact native ownership and returned lineage. Levels, copied tags,
 * legacy Authority rows and Complete alone cannot become earned God. */
public final class MonarchEndgameQualification {
    private MonarchEndgameQualification(){}
    static Optional<MonarchRoster.Definition> identity(ServerPlayer p){
        if(!rewardActor(p)||!JobChangeQuestManager.isFinished(p))return Optional.empty();
        var definition=HunterAdvancements.definition(p).orElse(null);
        if(definition==null||!MonarchAuthorityRules.IDENTITIES.contains(definition.id()))return Optional.empty();
        var claim=MonarchNativeAccess.claimKey(definition).orElse(null);
        return claim!=null&&MonarchNativeAccess.holdsClaim(p.server,p.getUUID(),claim)?Optional.of(definition):Optional.empty();
    }
    // Physical participation and world policy only. Each route must also
    // prove its native job and original trial chain independently.
    static boolean rewardActor(ServerPlayer p){
        return !(p==null||p.server==null||!p.server.isSameThread()||!p.isAlive()||p.isRemoved()||p.isCreative()||p.isSpectator()
                ||p.isInvulnerable()||p.noPhysics||HunterMana.isFree(p)||p.server.getPlayerList().getPlayer(p.getUUID())!=p
                ||p.serverLevel().getEntity(p.getUUID())!=p||!com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                ||!PowerPolicyServer.authorityHealthy(p.server)||PowerPolicyServer.sharedProgressionVersion(p.server)!=1
                ||!MonarchWorldSettings.active(p.server)||!NativeHunterAccess.isSystemPlayer(p)
                ||p.getPersistentData().getBoolean("slr_command_vessel_selection_authorized")
                ||p.getPersistentData().getBoolean(com.huntersandgates.citylife.TrainingService.SIMULATION)
                ||com.huntersandgates.citylife.TrainingService.active(p)
                ||com.huntersandgates.tournament.TournamentService.protectedEntity(p)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(p));
    }
    static boolean mayBegin(ServerPlayer p){
        var identity=identity(p).orElse(null);if(identity==null)return false;
        return NativeHunterAccess.level(p)>=100&&PowerProgression.earned(p,identity.familyId())==PowerMastery.TRANSCENDENT
                &&PowerProgression.effective(p,identity.familyId())==PowerMastery.TRANSCENDENT;
    }
    public static Optional<AuthorityLedger.Stage> earnedAuthority(ServerPlayer p){
        var common=NaturalMonarchProgress.qualified(p);
        if(common.isPresent())return common.get().stage(true);
        var identity=identity(p).orElse(null);if(identity==null)return Optional.empty();
        for(var kind:List.of(MonarchAuthorityJourney.Kind.COMPLETE,MonarchAuthorityJourney.Kind.PARTIAL,MonarchAuthorityJourney.Kind.ATTUNEMENT))
            if(returned(p,identity.id(),kind).isPresent())return Optional.of(kind==MonarchAuthorityJourney.Kind.COMPLETE?AuthorityLedger.Stage.COMPLETE
                    :kind==MonarchAuthorityJourney.Kind.PARTIAL?AuthorityLedger.Stage.PARTIAL:AuthorityLedger.Stage.ATTUNED);
        return Optional.empty();
    }
    static Optional<MonarchAuthorityJourney> returned(ServerPlayer p,String identity,MonarchAuthorityJourney.Kind kind){
        if(p==null||!PowerPolicyServer.authorityHealthy(p.server))return Optional.empty();
        var ledger=PowerPolicyServer.authorityLedger(p.server);var h=ledger.monarchJourney(p.getUUID(),identity,kind).orElse(null);
        if(h==null||!retained(p,h))return Optional.empty();return Optional.of(h);
    }
    static boolean retained(ServerPlayer p,MonarchAuthorityJourney h){
        if(p==null||h==null||!PowerPolicyServer.authorityHealthy(p.server)||!h.returnedVictory()||!h.owner().equals(p.getUUID()))return false;
        var ledger=PowerPolicyServer.authorityLedger(p.server);var definition=identity(p).orElse(null);
        if(definition==null||!definition.id().equals(h.monarch())||!MonarchNativeAccess.claimKey(definition).filter(h.claim()::equals).isPresent())return false;
        for(int depth=0;depth<5;depth++){
            if(ledger.monarchJourneys().get(h.attempt())!=h||!h.returnedVictory()||!MonarchAuthorityNativeCheckpoint.ownsCertificate(p,h))return false;
            if(h.kind()==MonarchAuthorityJourney.Kind.DISCOVERY)return true;
            var fragment=ledger.fragments().get(h.fragment());var transaction=ledger.transactions().get(h.transaction());
            if(fragment==null||!fragment.monarch().equals(h.monarch())||!fragment.consumed()||transaction==null
                    ||transaction.kind()!=AuthorityLedger.TxKind.CONSUME||transaction.state()!=AuthorityLedger.TxStatus.COMMITTED
                    ||!transaction.fragment().equals(fragment.id())||transaction.source().holder().filter(PowerHolder.player(p.getUUID())::equals).isEmpty())return false;
            if(h.kind()==MonarchAuthorityJourney.Kind.ATTUNEMENT){var attempt=ledger.attempts().get(h.attempt());
                return attempt!=null&&attempt.status()==AuthorityLedger.AttemptStatus.COMPLETED&&h.attempt().equals(transaction.attempt())&&h.transaction().equals(attempt.consumedBy());}
            h=ledger.monarchJourneys().get(h.parent().orElse(null));if(h==null)return false;
        }
        return false;
    }
    public static final class EarnedGod {
        private final ServerPlayer owner;private final MonarchAuthorityJourney original;
        private EarnedGod(ServerPlayer owner,MonarchAuthorityJourney original){this.owner=owner;this.original=original;}
        public String monarch(){return original.monarch();}
        public UUID attempt(){return original.attempt();}
        public UUID returnReceipt(){return original.returned().orElseThrow().receipt();}
        public boolean current(ServerPlayer player){return player==owner&&original.kind()==MonarchAuthorityJourney.Kind.DIVINE&&retained(player,original);}
    }
    public static Optional<EarnedGod> earnedGod(ServerPlayer p){
        var definition=identity(p).orElse(null);if(definition==null)return Optional.empty();
        return returned(p,definition.id(),MonarchAuthorityJourney.Kind.DIVINE).map(h->new EarnedGod(p,h));
    }
}
