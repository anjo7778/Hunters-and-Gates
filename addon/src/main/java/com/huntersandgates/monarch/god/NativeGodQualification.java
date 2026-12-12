package com.huntersandgates.monarch.god;

import com.huntersandgates.families.sans.ranged.RangedAscensionQualification;
import com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits;
import com.huntersandgates.monarch.MonarchEndgameQualification;
import com.huntersandgates.policy.JudgmentAscension;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Read-only donor compatibility, never native Shadow identity or an award.
 * A world history, copied player tag, legacy Complete stage or level alone
 * cannot stand in for the original returned Divine chain. */
public final class NativeGodQualification {
    private NativeGodQualification() {}

    static final class Earned {
        private final ServerPlayer owner;
        private final JudgmentAscension original;
        private final MonarchEndgameQualification.EarnedGod shared;
        private Earned(ServerPlayer owner,JudgmentAscension original) { this.owner=owner;this.original=original;shared=null; }
        private Earned(ServerPlayer owner,MonarchEndgameQualification.EarnedGod shared) { this.owner=owner;this.shared=shared;original=null; }
        boolean current() {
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

    static Optional<Earned> original(ServerPlayer owner) {
        if(!physical(owner))return Optional.empty();
        if(RangedAscensionQualification.earned(owner).orElse(null)==RangedDevelopmentLimits.DIVINE)
            return PowerPolicyServer.judgmentAscension(owner.server,owner.getUUID(),JudgmentAscension.Kind.DIVINE)
                    .filter(JudgmentAscension::returnedVictory).map(record->new Earned(owner,record)).filter(Earned::current);
        // The shared facade exposes only its private, original returned
        // Divine chain. Incomplete/unimplemented routes simply stay absent.
        return MonarchEndgameQualification.earnedGod(owner).map(record->new Earned(owner,record)).filter(Earned::current);
    }

    /** This observation opens no hit, session, ability, resource or claim. */
    public static boolean earned(ServerPlayer owner) { return original(owner).isPresent(); }
}
