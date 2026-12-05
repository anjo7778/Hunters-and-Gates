package com.huntersandgates.society;

import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.immersion.MedicalSupportEvidence;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.MinecraftServer;

/** Prospective clinical opportunities from the real original professional-work transaction. */
public final class NativeNpcSystemBridge {
    private NativeNpcSystemBridge() {}

    public static void medicalSupportCompleted(MedicalSupportEvidence.Completion completion) {
        if (completion == null) return;
        var receipt = completion.consume(); if (receipt == null || !completion.current()) return;
        var server = completion.server(); var data = completion.owner(); var profile = completion.hunter();
        if (profile == null || !profile.hunterId.equals(receipt.hunter())) return;
        var carrier = NativeNpcSystemStorage.carrier(profile);
        if (carrier.hg$getQuarantinedNpcSystem() != null) return;
        var previous = carrier.hg$getNpcSystem();
        if (previous == null) {
            var growth = (NativeGrowthCarrier) (Object) profile;
            if (!EvolutionPolicyServer.npcSystemsEnabled(server) || growth.hg$getQuarantinedGrowth() != null
                    || !NativeNpcSystemState.fullTreatment(receipt)
                    || !NativeNpcSystemState.cohort(server.overworld().getSeed(), profile.hunterId)) return;
            var acquired = NativeNpcSystemState.acquire(server.overworld().getSeed(), receipt);
            if (!completion.current() || !NativeNpcSystemStorage.absent(profile)) return;
            carrier.hg$setNpcSystem(acquired); data.setDirty();
            return; // Acquisition cannot complete its own prospective objective or pay XP.
        }
        if (!previous.hunter().equals(profile.hunterId) || previous.worldSeed() != server.overworld().getSeed()
                || !previous.newSource(receipt)) return;
        if (previous.completes(receipt)) {
            NativeSocietyGrowthBridge.systemQuestCompleted(new CompletedQuest(completion, previous, receipt));
        } else {
            var observed = previous.observe(receipt);
            if (completion.current() && carrier.hg$getNpcSystem() == previous) {
                carrier.hg$setNpcSystem(observed); data.setDirty();
            }
        }
    }

    /** Only this original producer path can construct a prospective completed-quest capability. */
    public static final class CompletedQuest {
        private final MedicalSupportEvidence.Completion source;
        private final NativeNpcSystemState previous;
        private final NativeMedicalSupportReceipt receipt;
        private boolean consumed;
        private CompletedQuest(MedicalSupportEvidence.Completion source, NativeNpcSystemState previous,
                               NativeMedicalSupportReceipt receipt) {
            this.source = source; this.previous = previous; this.receipt = receipt;
        }
        QuestPlan consume() {
            if (consumed) return null; consumed = true;
            var plan = new QuestPlan(source, previous, receipt);
            return plan.current() ? plan : null;
        }
    }
    record QuestPlan(MedicalSupportEvidence.Completion source, NativeNpcSystemState previous,
                     NativeMedicalSupportReceipt receipt) {
        MinecraftServer server() { return source.server(); }
        HunterSocietySavedData owner() { return source.owner(); }
        SocietyHunterProfile profile() { return source.hunter(); }
        boolean current() {
            var profile = profile();
            return source.current() && profile != null && profile.hunterId.equals(previous.hunter())
                    && previous.worldSeed() == server().overworld().getSeed()
                    && owner().getHunterProfile(profile.hunterId) == profile
                    && NativeNpcSystemStorage.carrier(profile).hg$getQuarantinedNpcSystem() == null
                    && NativeNpcSystemStorage.carrier(profile).hg$getNpcSystem() == previous
                    && previous.completes(receipt);
        }
        NativeNpcSystemState terminal(NativeNpcSystemState.Settlement result) { return previous.finish(receipt, result); }
    }
}
