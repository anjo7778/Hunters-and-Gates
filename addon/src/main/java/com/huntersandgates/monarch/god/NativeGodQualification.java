package com.huntersandgates.monarch.god;

import com.huntersandgates.families.sans.ranged.RangedAscensionQualification;
import com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification;
import com.huntersandgates.families.sans.ranged.JudgmentDevelopment;
import com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits;
import com.huntersandgates.monarch.MonarchEndgameQualification;
import com.huntersandgates.monarch.NaturalMonarchProgress;
import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Read-only donor compatibility, never native Shadow identity or an award.
 * A world history, copied player tag, legacy Complete stage or level alone
 * cannot stand in for live natural evidence or an original returned Divine chain. */
public final class NativeGodQualification {
    private NativeGodQualification() {}

    static final class Earned {
        private final ServerPlayer owner;
        private final JudgmentAscension original;
        private final JudgmentDevelopment.Qualification natural;
        private final MonarchEndgameQualification.EarnedGod shared;
        private final java.util.UUID registration;
        private Earned(ServerPlayer owner,JudgmentAscension original) { this.owner=owner;this.original=original;shared=null;natural=null;registration=null; }
        private Earned(ServerPlayer owner,MonarchEndgameQualification.EarnedGod shared) { this.owner=owner;this.shared=shared;original=null;natural=null;registration=null; }
        private Earned(ServerPlayer owner,JudgmentDevelopment.Qualification natural) {
            this.owner=owner;this.natural=natural;original=null;shared=null;registration=null;
        }
        private Earned(ServerPlayer owner,java.util.UUID registration) {
            this.owner=owner;this.registration=registration;original=null;shared=null;natural=null;
        }
        boolean current() {
            if(registration!=null)return physical(owner)
                    &&NaturalMonarchProgress.divineRegistration(owner).filter(registration::equals).isPresent();
            if(natural!=null)return physical(owner)&&naturalDivine(owner).isPresent()&&natural.current(owner);
            return physical(owner)&&(shared!=null?shared.current(owner)
                    :RangedAscensionQualification.earned(owner).orElse(null)==RangedDevelopmentLimits.DIVINE
                    &&PowerPolicyServer.judgmentAscension(owner.server,owner.getUUID(),JudgmentAscension.Kind.DIVINE)
                            .filter(now->now==original).isPresent());
        }
    }

    static boolean physical(ServerPlayer owner) {
        return owner!=null&&owner.server!=null&&owner.server.isSameThread()&&Alpha1Profile.monarchsDevelopment()
                &&PowerPolicyServer.authorityHealthy(owner.server)&&owner.isAlive()&&!owner.isRemoved()
                &&!owner.isSpectator()&&!owner.getAbilities().instabuild
                &&owner.server.getPlayerList().getPlayer(owner.getUUID())==owner
                &&owner.serverLevel().getEntity(owner.getUUID())==owner;
    }

    // Natural Divine permits the same original, scoped counter as a returned
    // Divine trial. It grants neither a God title nor any trial payment.
    private static Optional<JudgmentDevelopment.Qualification> naturalDivine(ServerPlayer p) {
        if(!com.huntersandgates.families.sans.ranged.JudgmentAwakening.awakened(p)
                ||PowerPolicyServer.sharedProgressionVersion(p.server)!=1
                ||!com.huntersandgates.monarch.MonarchWorldSettings.active(p.server))return Optional.empty();
        return RangedLastJudgmentQualification.natural(p).filter(q->q.tier()==RangedDevelopmentLimits.DIVINE);
    }
    static Optional<Earned> original(ServerPlayer owner) {
        if(!physical(owner))return Optional.empty();
        var natural=naturalDivine(owner);
        if(natural.isPresent())return Optional.of(new Earned(owner,natural.get()));
        if(RangedAscensionQualification.earned(owner).orElse(null)==RangedDevelopmentLimits.DIVINE)
            return PowerPolicyServer.judgmentAscension(owner.server,owner.getUUID(),JudgmentAscension.Kind.DIVINE)
                    .filter(JudgmentAscension::returnedVictory).map(record->new Earned(owner,record)).filter(Earned::current);
        var independent=NaturalMonarchProgress.divineRegistration(owner);
        if(independent.isPresent())return Optional.of(new Earned(owner,independent.get()));
        // The shared facade exposes only its private, original returned
        // Divine chain. Incomplete/unimplemented routes simply stay absent.
        return MonarchEndgameQualification.earnedGod(owner).map(record->new Earned(owner,record)).filter(Earned::current);
    }

    /** This observation opens no hit, session, ability, resource or claim. */
    public static boolean earned(ServerPlayer owner) { return original(owner).isPresent(); }
}
