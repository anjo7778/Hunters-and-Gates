package com.huntersandgates.test;

import com.huntersandgates.families.sans.JudgmentHall;
import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.families.sans.JudgmentTrialProgress;
import com.huntersandgates.families.sans.JudgmentTrialStore;
import com.huntersandgates.families.sans.JudgmentVesselClaim;
import com.huntersandgates.families.sans.SansMenuNetwork;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.network.VesselSelectionStateMessage;
import net.solocraft.network.compat.LegacyNetworkChannel;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/** Explicit pending native eligibility; actual Hall admission and native packets.
 * No combat, completed certificate, native job selection or rendered-frame claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class JudgmentSelectionPresentationGameTests {
    @GameTest(template="formation_arena",batch="judgment_owned_selection_presentation",setupTicks=4,timeoutTicks=100)
    public static void preparationWorksOutsideOverworldAndExpiresOnActualDimensionChange(GameTestHelper h)throws Exception{
        try(var owner=FormationGameTests.prepare(h,PowerMastery.INTERMEDIATE)){
            var player=owner.player;pending(owner);PowerProfiles.ensureAwakening(player);
            var before=custody(owner);var beforeTrial=JudgmentTrialStore.read(player).orElseThrow();
            var original=player.serverLevel();var position=player.position();
            var nether=player.server.getLevel(Level.NETHER);
            h.assertTrue(nether!=null,"The original native Nether exists for this presentation-only component");
            try{
                // Declared UI scene setup through the original native dimension
                // transfer; no travel, physical arrival or earned-trial claim.
                player.teleportTo(nether,position.x,80,position.z,java.util.Set.of(),0,0);
                presentationPackets(owner);
                h.assertTrue(player.level().dimension().equals(Level.NETHER),"The same original owner is actually in the Nether");
                JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),JudgmentNativeAccess.SOUL_WARDEN.toString());
                var prepared=presentationPackets(owner);
                h.assertTrue(JudgmentVesselClaim.preparing(player)&&prepared.menus().size()==1
                                &&prepared.menus().getFirst().open()&&prepared.menus().getFirst().world().equals(Level.NETHER.location())
                                &&prepared.selections().size()==1&&!prepared.selections().getFirst().open()
                                &&!JudgmentVesselClaim.ready(player),
                        "Native pending choice can prepare outside the Overworld without granting Hall entry or a native job");
                player.teleportTo(original,position.x,position.y,position.z,java.util.Set.of(),0,0);
                presentationPackets(owner);
                h.assertTrue(player.serverLevel()==original&&!JudgmentVesselClaim.preparing(player),
                        "The real native dimension-change lifecycle releases the original opted-in presentation owner");
                JobChangeQuestManager.requestSelectionScreen(player);
                var restored=selectionPackets(owner);
                h.assertTrue(restored.size()==1&&restored.getFirst().open()&&custody(owner).equals(before)
                                &&JudgmentTrialStore.read(player).orElseThrow().equals(beforeTrial)
                                &&VesselRegistry.of(player).isEmpty()&&owner.state().JOB==0,
                        "Ordinary native selection resumes after dimension change with the entire declared job and resource custody unchanged");
                h.succeed();
            }finally{
                if(player.serverLevel()!=original)player.teleportTo(original,position.x,position.y,position.z,java.util.Set.of(),0,0);
                owner.acknowledgeNativeTeleports();
            }
        }
    }

    @GameTest(template="formation_arena",batch="judgment_owned_selection_presentation",setupTicks=4,timeoutTicks=100)
    public static void nativeSoulWardenChoicePreparesMissingRootsAndReturnsWithoutGrantOrThrottleLock(GameTestHelper h)throws Exception{
        try(var owner=FormationGameTests.prepare(h,PowerMastery.INTERMEDIATE);
                var foreign=TestHunters.unawakened(h)){
            var player=owner.player;pending(owner);pending(foreign);PowerProfiles.ensureAwakening(player);
            // The shared awakening setup learns these roots. Explicitly author
            // this missing-root scene before taking the unchanged-custody baseline.
            var shortcut=PowerCatalog.get().abilities().get("shortcut").name();
            h.assertTrue(NativeHunterAccess.forget(player,shortcut)&&!NativeHunterAccess.hasLearned(player,shortcut),
                    "The declared pending owner lacks the actual Shortcut prerequisite and must be able to prepare");
            var before=custody(owner);var beforeTrial=JudgmentTrialStore.read(player).orElseThrow();
            var claims=VesselClaimSavedData.get(player.serverLevel());
            int claimCount=claims.count("vessel:"+JudgmentNativeAccess.SOUL_WARDEN);
            long tick=player.level().getGameTime();
            presentationPackets(owner);presentationPackets(foreign);
            JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),JudgmentNativeAccess.SOUL_WARDEN.toString());
            var prepared=presentationPackets(owner);
            h.assertTrue(JudgmentVesselClaim.preparing(player)&&!JudgmentVesselClaim.preparing(foreign.player)
                            &&prepared.menus().size()==1&&prepared.menus().getFirst().open()
                            &&prepared.menus().getFirst().owner().equals(player.getUUID())
                            &&prepared.selections().size()==1&&!prepared.selections().getFirst().open(),
                    "The actual native Soul Warden request sends the original owner a real Sans menu and native close payload");
            JobChangeQuestManager.requestSelectionScreen(player);
            var deferred=selectionPackets(owner);
            JobChangeQuestManager.requestSelectionScreen(foreign.player);
            var other=selectionPackets(foreign);
            h.assertTrue(deferred.size()==1&&!deferred.getFirst().open()&&other.size()==1&&other.getFirst().open(),
                    "Only this opted-in original owner defers native recovery; another pending owner still receives native selection");
            player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(),"hunterjudgment selection");
            var returned=presentationPackets(owner);
            h.assertTrue(!JudgmentVesselClaim.preparing(player)&&returned.menus().isEmpty()
                            &&returned.selections().size()==1&&returned.selections().getFirst().open(),
                    "The actual return command releases preparation and sends the unchanged native selection screen");
            // Same original tick: the real existing menu transport refuses its
            // second send. No throttle clock or native player tick is changed.
            JobChangeQuestManager.selectVessel(player,Vessel.Kind.MONARCH.legacyType(),JudgmentNativeAccess.SOUL_WARDEN.toString());
            var throttled=presentationPackets(owner);
            h.assertTrue(player.level().getGameTime()==tick&&!JudgmentVesselClaim.preparing(player)
                            &&throttled.menus().isEmpty()&&throttled.selections().size()==1&&throttled.selections().getFirst().open(),
                    "A real same-tick menu delivery refusal rolls back the opt-in and preserves the original native selection");
            h.assertTrue(custody(owner).equals(before)&&JudgmentTrialStore.read(player).orElseThrow().equals(beforeTrial)
                            &&claims.count("vessel:"+JudgmentNativeAccess.SOUL_WARDEN)==claimCount
                            &&VesselRegistry.of(player).isEmpty()&&owner.state().JOB==0
                            &&JobChangeQuestManager.isSelectionPending(player)&&!JobChangeQuestManager.isFinished(player)
                            &&!beforeTrial.certified(JudgmentTrialProgress.Trial.JOB_CHANGE),
                    "Preparation, return and failed delivery change no native eligibility, job, claims, learned roots, resources or certificate");
            h.succeed();
        }
    }

    @GameTest(template="formation_arena",batch="judgment_owned_selection_presentation",setupTicks=4,timeoutTicks=100)
    public static void actualOwnedHallDefersOnlyNativeSelectionPresentationAndRestoresItAfterLeave(GameTestHelper h)throws Exception{
        try(var owner=FormationGameTests.prepare(h,PowerMastery.INTERMEDIATE);
                var foreign=TestHunters.unawakened(h)){
            var player=owner.player;
            try{
                pending(owner);pending(foreign);
                var ground=h.absolutePos(new BlockPos(8,1,8));
                h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
                player.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);player.setNoGravity(false);
                PowerProfiles.ensureAwakening(player);
                for(String id:List.of("bone_barrage","sans_bone_lance","sans_bone_spikes","shortcut","sans_soul_impact"))
                    NativeHunterAccess.learn(player,PowerCatalog.get().abilities().get(id).name());
                h.assertTrue(!JudgmentHall.ownsLiveSession(player)&&VesselRegistry.of(player).isEmpty()
                                &&!JudgmentTrialStore.read(player).orElseThrow().certified(JudgmentTrialProgress.Trial.JOB_CHANGE),
                        "The declared pending owner begins without a Hall, certificate or native job");
                var before=custody(owner);var foreignBefore=custody(foreign);
                selectionPackets(owner);selectionPackets(foreign);
                JobChangeQuestManager.requestSelectionScreen(player);
                var ordinary=selectionPackets(owner);
                h.assertTrue(ordinary.size()==1&&ordinary.getFirst().open()
                                &&ordinary.getFirst().points()==JobChangeQuestManager.advancementPoints(player),
                        "Original native pending eligibility sends its actual ordinary open-state payload");

                String entered=JudgmentHallTestAccess.enter(player,JudgmentTrialProgress.Trial.JOB_CHANGE);
                h.assertTrue(player.level().dimension().equals(JudgmentHall.DIMENSION)&&JudgmentHall.ownsLiveSession(player),
                        "The original live Hall owns this exact native participant: "+entered);
                var admission=selectionPackets(owner);
                h.assertTrue(admission.size()==1&&!admission.getFirst().open()&&admission.getFirst().points()==0
                                &&admission.getFirst().required()==JobChangeQuestManager.requiredPoints(player)
                                &&admission.getFirst().claims()==0,
                        "Successful actual entry sends the original native close-state payload for an already opened selection");
                h.assertTrue(JudgmentHall.ownsLiveSession(player),"Native teleport acknowledgement preserves the same live Hall owner");
                JobChangeQuestManager.requestSelectionScreen(player);
                var during=selectionPackets(owner);
                h.assertTrue(during.size()==1&&!during.getFirst().open(),
                        "Repeated native selection requests remain closed only during the actual owned encounter");

                h.assertTrue(!JudgmentHall.ownsLiveSession(foreign.player),"Another actual native player does not own this Hall session");
                JobChangeQuestManager.requestSelectionScreen(foreign.player);
                var other=selectionPackets(foreign);
                h.assertTrue(other.size()==1&&other.getFirst().open()&&custody(foreign).equals(foreignBefore),
                        "The foreign owner's original native selection opens with its eligibility and resources unchanged");
                h.assertTrue(custody(owner).equals(before)&&owner.state().JOB==0&&VesselRegistry.of(player).isEmpty()
                                &&JobChangeQuestManager.isSelectionPending(player)&&!JobChangeQuestManager.isFinished(player)
                                &&!JudgmentTrialStore.read(player).orElseThrow().certified(JudgmentTrialProgress.Trial.JOB_CHANGE),
                        "Deferring presentation changes no native points, job, resources, inventory, progression or certificate");

                JudgmentHallTestAccess.leave(player,true);selectionPackets(owner);
                h.assertTrue(player.level().dimension().equals(Level.OVERWORLD)&&!JudgmentHall.ownsLiveSession(player),
                        "Actual native leave releases the presentation owner and recovers the original world");
                JobChangeQuestManager.requestSelectionScreen(player);
                var returned=selectionPackets(owner);
                h.assertTrue(returned.size()==1&&returned.getFirst().open()&&returned.getFirst().points()==ordinary.getFirst().points()
                                &&custody(owner).equals(before)&&owner.state().JOB==0&&VesselRegistry.of(player).isEmpty()
                                &&!JudgmentTrialStore.read(player).orElseThrow().certified(JudgmentTrialProgress.Trial.JOB_CHANGE),
                        "The original pending native selection resumes after leave without selecting or earning a job");
                h.succeed();
            }finally{
                JudgmentHallTestAccess.leave(player,true);owner.acknowledgeNativeTeleports();
            }
        }
    }

    private static void pending(TestHunters fixture){
        var state=fixture.state();state.Player=true;state.Level=state.prevLevel=40;
        state.jobtimer=JobChangeQuestManager.STATE_SELECTION;state.jobadvpoint=JobChangeQuestManager.requiredPoints(fixture.player);
        state.syncPlayerVariables(fixture.player);
    }
    private record Selection(boolean open,int points,int required,int claims){}
    private static List<Selection> selectionPackets(TestHunters fixture)throws ReflectiveOperationException{
        return presentationPackets(fixture).selections();
    }
    private record Presentation(List<Selection> selections,List<SansMenuNetwork.State> menus){}
    private static Presentation presentationPackets(TestHunters fixture)throws ReflectiveOperationException{
        var observed=new ArrayList<Selection>();
        var menus=new ArrayList<SansMenuNetwork.State>();
        for(var packet:fixture.drainOutboundPackets()){
            if(packet instanceof ClientboundPlayerPositionPacket move)
                fixture.player.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));
            if(packet instanceof ClientboundCustomPayloadPacket custom
                    &&custom.payload() instanceof LegacyNetworkChannel.LegacyPayload payload
                    &&payload.message() instanceof VesselSelectionStateMessage message){
                observed.add(new Selection((boolean)field(message,"open"),(int)field(message,"advancementPoints"),
                        (int)field(message,"requiredPoints"),((int[])field(message,"claimCounts")).length));
            }
            if(packet instanceof ClientboundCustomPayloadPacket custom&&custom.payload() instanceof SansMenuNetwork.State state)
                menus.add(state);
        }
        return new Presentation(List.copyOf(observed),List.copyOf(menus));
    }
    private static Object field(Object value,String name)throws ReflectiveOperationException{
        var field=value.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(value);
    }
    private record Custody(boolean player,double level,double previousLevel,double job,double timer,double points,
            double mana,double mp,double gold,String vessel,String abilities,CompoundTag progression,ListTag inventory){}
    private static Custody custody(TestHunters fixture){
        var state=fixture.state();var player=fixture.player;
        return new Custody(state.Player,state.Level,state.prevLevel,state.JOB,state.jobtimer,state.jobadvpoint,
                state.Mana,state.MP,state.golds,state.vesselIdentity,state.abilities,
                player.getData(PowerProfiles.PROGRESSION).copy(),player.getInventory().save(new ListTag()));
    }
}
