package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.monarch.Alpha2NativeMonarchClaims;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** Controlled component starting records, never an earned native campaign.
 * Reflection calls the complete private guard with all real prerequisites; it
 * cannot install an authorized token, alter the frozen release profile, bypass
 * the native selector/claim owner or qualify a closed Alpha 2 release route. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class Alpha2NativeMonarchClaimsGameTests {
    static final List<String> BUILT_INS=List.of("antares","sillad","rakan");
    private static final Class<?>[] SELECT={ServerPlayer.class,String.class,String.class,Runnable.class};
    private static final Class<?>[] ASSIGN={ServerPlayer.class,VesselManager.VesselDefinition.class,boolean.class,boolean.class,Supplier.class};
    private static final Class<?>[] RESTORE={ServerPlayer.class,Runnable.class};
    private Alpha2NativeMonarchClaimsGameTests(){}

    static Object invoke(String name,Class<?>[] signature,Object... args){
        try{
            var method=Alpha2NativeMonarchClaims.class.getDeclaredMethod(name,signature);
            method.setAccessible(true);return method.invoke(null,args);
        }catch(InvocationTargetException failure){
            if(failure.getCause() instanceof RuntimeException runtime)throw runtime;
            if(failure.getCause() instanceof Error error)throw error;
            throw new AssertionError("Original protected native owner failed",failure.getCause());
        }catch(ReflectiveOperationException failure){throw new AssertionError("Original protected owner API changed",failure);}
    }
    static void protectedSelect(ServerPlayer player,String identity){
        invoke("selectProtected",SELECT,player,"monarch",identity,
                (Runnable)()->JobChangeQuestManager.selectVessel(player,"monarch",identity));
    }
    static void protectedReconcile(ServerPlayer player,Runnable original){invoke("reconcileProtected",RESTORE,player,original);}
    static VesselManager.VesselDefinition definition(String identity){
        var definition=VesselManager.definition("monarch",identity);
        if(definition==null)throw new AssertionError("Missing pinned built-in "+identity);
        return definition;
    }
    static void prepare(GameTestHelper helper,TestHunters fixture){
        fixture.observeNativePresences();var player=fixture.player;
        player.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());player.onUpdateAbilities();
        helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.FIGHTER),"Native ordinary class is assigned by its original owner");
        fixture.state().Player=true;
        fixture.state().Level=Math.max(100,player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
        fixture.state().prevLevel=fixture.state().Level;
        fixture.state().jobtimer=JobChangeQuestManager.STATE_SELECTION;
        fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player);
        helper.assertTrue(HunterClassAccess.role(player).isPresent()&&JobChangeQuestManager.isSelectionPending(player),
                "Explicit native eligibility fixture is observed; no combat completion is inferred");
    }
    static void legacy(GameTestHelper helper){
        helper.assertTrue(!Alpha1Profile.scopedAcquisitions(),"Protected component acceptance uses the unchanged legacy profile, never a runtime release override");
    }
    static CompoundTag claims(GameTestHelper helper){
        return VesselClaimSavedData.get(helper.getLevel().getServer().overworld()).save(new CompoundTag(),helper.getLevel().registryAccess()).copy();
    }
    static void unchanged(GameTestHelper helper,ServerPlayer player,CompoundTag nativeBefore,CompoundTag claimsBefore,String reason){
        var state=player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        var nativeAfter=state.serializeNBT(player.registryAccess());var claimsAfter=claims(helper);
        var sameNative=java.util.Arrays.equals(encoded(nativeBefore),encoded(nativeAfter));
        var sameClaims=claimsBefore.equals(claimsAfter);
        if(!sameNative||!sameClaims){
            var keys=new java.util.TreeSet<String>(nativeBefore.getAllKeys());keys.addAll(nativeAfter.getAllKeys());
            var changed=keys.stream().filter(key->{
                var oldField=new CompoundTag();var newField=new CompoundTag();
                if(nativeBefore.contains(key))oldField.put(key,nativeBefore.get(key));
                if(nativeAfter.contains(key))newField.put(key,nativeAfter.get(key));
                return !java.util.Arrays.equals(encoded(oldField),encoded(newField));
            }).limit(16).toList();
            helper.assertTrue(false,reason+"; changed native fields="+changed+"; original claims changed="+!sameClaims);
        }
    }
    private static byte[] encoded(CompoundTag tag){
        try{
            var bytes=new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.write(tag,new java.io.DataOutputStream(bytes));return bytes.toByteArray();
        }catch(java.io.IOException failure){throw new AssertionError("Cannot compare original native variable bytes",failure);}
    }
    private static final class PolicyScope implements AutoCloseable{
        private final net.minecraft.server.MinecraftServer server;private final PowerPolicy prior;
        PolicyScope(GameTestHelper helper){
            server=helper.getLevel().getServer();prior=PowerPolicyServer.policy(server);
            var selected=prior.withMonarchs(new MonarchRules(MonarchRules.Mode.UNIQUE,false,1_000));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),selected);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(selected),"Controlled original policy enables the native component mode");
        }
        @Override public void close(){PowerPolicyServer.update(server,PowerPolicyServer.revision(server),prior);}
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_selection",setupTicks=4,timeoutTicks=100)
    public static void guardedBuiltInSelectionUsesTheOriginalClaimAndQuestOwner(GameTestHelper helper){
        legacy(helper);var before=claims(helper);
        try(var policy=new PolicyScope(helper)){
            for(String identity:BUILT_INS)try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);var player=fixture.player;var definition=definition(identity);
                var ledger=VesselClaimSavedData.get(player.serverLevel());
                try{
                    double level=fixture.state().Level,mana=HunterMana.current(player);var ordinaryClass=HunterClassAccess.role(player);
                    protectedSelect(player,identity);
                    helper.assertTrue(VesselRegistry.of(player).orElse(null)==VesselRegistry.byStoredIdentity(identity).orElseThrow()
                                    &&fixture.state().JOB==definition.jobId()&&JobChangeQuestManager.isFinished(player)
                                    &&!JobChangeQuestManager.isSelectionPending(player)
                                    &&MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),definition.key()),
                            "Original native selection commits exactly its own stable built-in job/claim and quest finish: "+identity);
                    helper.assertTrue(fixture.state().Level==level&&HunterMana.current(player)==mana
                                    &&HunterClassAccess.role(player).equals(ordinaryClass)
                                    &&!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player),
                            "Native selection adds no levels, refill, replacement ordinary class or later Authority/God: "+identity);
                    var committed=claims(helper);protectedSelect(player,identity);
                    helper.assertTrue(committed.equals(claims(helper)),"Replayed guarded selection cannot issue a second claim: "+identity);
                }finally{ledger.release(player.getUUID());}
            }
        }
        helper.assertTrue(before.equals(claims(helper)),"Original native claim ledger survives all controlled component selections");helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_rejections",setupTicks=4,timeoutTicks=100)
    public static void guardedBuiltInSelectionRejectsMissingNativePrerequisitesAndForeignClaims(GameTestHelper helper){
        legacy(helper);var before=claims(helper);
        try(var policy=new PolicyScope(helper)){
            for(String identity:BUILT_INS)try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);var player=fixture.player;var definition=definition(identity);var foreign=UUID.randomUUID();
                var ledger=VesselClaimSavedData.get(player.serverLevel());
                try{
                    var eligible=fixture.state().serializeNBT(player.registryAccess()).copy();
                    for(int variant=0;variant<9;variant++){
                        fixture.state().deserializeNBT(player.registryAccess(),eligible.copy());
                        if(variant==0)fixture.state().Player=false;
                        if(variant==1)fixture.state().Level=99;
                        if(variant==2)fixture.state().jobtimer=JobChangeQuestManager.STATE_IDLE;
                        if(variant==3)fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player)-1;
                        if(variant==4)fixture.state().JOB=.25;
                        if(variant==5)fixture.state().vesselIdentity="unknown_saved_identity";
                        if(variant==6)player.getPersistentData().putBoolean("slr_command_vessel_selection_authorized",true);
                        if(variant==7)player.setGameMode(GameType.CREATIVE);
                        if(variant==8)fixture.state().vesselType="monarch";
                        var original=fixture.state().serializeNBT(player.registryAccess()).copy();var originalClaims=claims(helper);
                        protectedSelect(player,identity);
                        unchanged(helper,player,original,originalClaims,"Missing actual native prerequisite is refused without mutation: "+identity+"/"+variant);
                        player.getPersistentData().remove("slr_command_vessel_selection_authorized");
                        player.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
                    }
                    fixture.state().deserializeNBT(player.registryAccess(),eligible.copy());
                    var callback=new AtomicInteger();
                    invoke("selectProtected",SELECT,player,"ruler",identity,(Runnable)callback::incrementAndGet);
                    helper.assertTrue(callback.get()==0,"Wrong native category cannot reach an assignment");
                    helper.assertTrue(ledger.tryClaim(definition.key(),foreign,0),"Explicit foreign native owner fixture");
                    var original=fixture.state().serializeNBT(player.registryAccess()).copy();var originalClaims=claims(helper);
                    protectedSelect(player,identity);
                    unchanged(helper,player,original,originalClaims,"A unique occupied native claim cannot be stolen: "+identity);
                    ledger.release(foreign);ledger.claimExisting("ruler:thomas_andre",player.getUUID());
                    originalClaims=claims(helper);protectedSelect(player,identity);
                    unchanged(helper,player,original,originalClaims,"An actor's unrelated native claim cannot be moved: "+identity);
                }finally{ledger.release(player.getUUID());ledger.release(foreign);}
            }
        }
        helper.assertTrue(before.equals(claims(helper)),"Negative component fixtures restore original native claims");helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_one_use",setupTicks=4,timeoutTicks=100)
    public static void originalSelectionScopeRejectsForeignDirectForgedAndReplayedAssignments(GameTestHelper helper){
        legacy(helper);var before=claims(helper);
        try(var policy=new PolicyScope(helper)){
            for(String identity:BUILT_INS)try(var fixture=TestHunters.unawakened(helper);var stranger=TestHunters.opposing(helper)){
                prepare(helper,fixture);stranger.observeNativePresences();var player=fixture.player;var definition=definition(identity);
                var ledger=VesselClaimSavedData.get(player.serverLevel());
                try{
                    var vacant=fixture.state().serializeNBT(player.registryAccess()).copy();var originalClaims=claims(helper);
                    for(boolean enforce:new boolean[]{false,true})for(boolean grant:new boolean[]{false,true}){
                        var denied=invoke("assignProtected",ASSIGN,player,definition,enforce,grant,
                                (Supplier<VesselManager.AssignmentResult>)()->VesselManager.assignPlayer(player,definition,enforce,grant));
                        helper.assertTrue(denied==VesselManager.AssignmentResult.INVALID,"Public native flags alone cannot authorize protected assignment");
                    }
                    unchanged(helper,player,vacant,originalClaims,"No-scope assignment calls preserve native state and claims");
                    invoke("selectProtected",SELECT,player,"monarch",identity,(Runnable)()->{
                        helper.assertTrue(VesselManager.assignPlayer(stranger.player,definition,true,false)==VesselManager.AssignmentResult.INVALID,
                                "A real scope is bound to its original player object");
                        var forged=new VesselManager.VesselDefinition(definition.type(),definition.identity(),definition.jobId(),
                                definition.name(),definition.powerName(),definition.description());
                        helper.assertTrue(VesselManager.assignPlayer(player,forged,true,false)==VesselManager.AssignmentResult.INVALID,
                                "An equal-looking caller-supplied definition cannot replace the registered native instance");
                        helper.assertTrue(VesselManager.assignPlayer(player,definition,false,false)==VesselManager.AssignmentResult.INVALID
                                        &&VesselManager.assignPlayer(player,definition,true,true)==VesselManager.AssignmentResult.INVALID,
                                "New selection cannot use unlimited claimExisting or operator entitlement flags");
                        helper.assertTrue(!VesselRegistry.assign(player,VesselRegistry.byStoredIdentity(identity).orElseThrow()),
                                "The independent direct Registry path remains closed even inside a valid selection scope");
                        unchanged(helper,player,vacant,originalClaims,"Rejected nested calls neither spend nor move the native claim");
                        JobChangeQuestManager.selectVessel(player,"monarch",identity);
                        var committed=claims(helper);
                        helper.assertTrue(MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),definition.key())
                                        &&VesselManager.assignPlayer(player,definition,true,false)==VesselManager.AssignmentResult.INVALID
                                        &&committed.equals(claims(helper)),
                                "Only one actual original native assignment consumes the selection scope");
                    });
                    helper.assertTrue(JobChangeQuestManager.isFinished(player),"The original successful selector still completes its quest");
                }finally{ledger.release(player.getUUID());ledger.release(stranger.player.getUUID());}
            }
        }
        helper.assertTrue(before.equals(claims(helper)),"One-use scope fixtures restore original native claims");helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_restore",setupTicks=4,timeoutTicks=100)
    public static void actualNativeReconciliationPreservesOnlyExactExistingOwnedBuiltIns(GameTestHelper helper){
        legacy(helper);var before=claims(helper);
        try(var policy=new PolicyScope(helper)){
            for(String identity:BUILT_INS)try(var fixture=TestHunters.unawakened(helper)){
                prepare(helper,fixture);var player=fixture.player;var definition=definition(identity);var foreign=UUID.randomUUID();
                var ledger=VesselClaimSavedData.get(player.serverLevel());
                try{
                    protectedSelect(player,identity);
                    // Reconciliation preserves an existing native job; current
                    // acquisition eligibility is deliberately no longer present.
                    fixture.state().Level=12;fixture.state().Player=false;
                    // The controlled lower-level starting record must first
                    // have its native skill projection synchronized. The
                    // original lifecycle legitimately does this too.
                    net.solocraft.util.VesselProgressionManager.reconcileEntitlements(player);
                    helper.assertTrue(fixture.state().Level==12&&!fixture.state().Player
                                    &&fixture.state().JOB==definition.jobId()
                                    &&MonarchNativeAccess.holdsClaim(player.server,player.getUUID(),definition.key()),
                            "Settling the original native skill projection neither re-earns nor removes its existing identity");
                    var original=fixture.state().serializeNBT(player.registryAccess()).copy();var originalClaims=claims(helper);
                    protectedReconcile(player,()->VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player)));
                    protectedReconcile(player,()->VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player,false)));
                    unchanged(helper,player,original,originalClaims,"Actual original lifecycle preserves an owned native record without re-earning it: "+identity);
                    for(int variant=0;variant<7;variant++){
                        fixture.state().deserializeNBT(player.registryAccess(),original.copy());
                        if(variant==0)fixture.state().JOB=definition.jobId()+.25;
                        if(variant==1)fixture.state().JOB=Double.NaN;
                        if(variant==2)fixture.state().vesselIdentity="unknown_saved_identity";
                        if(variant==3)fixture.state().vesselType="ruler";
                        if(variant==4)fixture.state().vesselIdentity="";
                        if(variant==5){fixture.state().vesselIdentity="unknown_saved_identity";fixture.state().JOB=Double.NaN;}
                        if(variant==6){fixture.state().vesselIdentity="";fixture.state().vesselType="";fixture.state().JOB=0;}
                        var malformed=fixture.state().serializeNBT(player.registryAccess()).copy();
                        protectedReconcile(player,()->VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player)));
                        unchanged(helper,player,malformed,originalClaims,"Ambiguous saved identity cannot be normalized into owned restoration: "+identity+"/"+variant);
                    }
                    fixture.state().deserializeNBT(player.registryAccess(),original.copy());ledger.release(player.getUUID());
                    helper.assertTrue(ledger.tryClaim(definition.key(),foreign,0),"Explicit other-owner claim fixture");
                    var foreignClaims=claims(helper);
                    protectedReconcile(player,()->VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player,false)));
                    unchanged(helper,player,original,foreignClaims,"An existing identity cannot invent its missing claim or borrow another owner's claim");
                    ledger.release(foreign);
                    VesselManager.resetPlayer(player);
                    var reset=fixture.state().serializeNBT(player.registryAccess()).copy();var resetClaims=claims(helper);
                    protectedReconcile(player,()->VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player)));
                    unchanged(helper,player,reset,resetClaims,"Original native reset does not resurrect a former protected job");
                }finally{ledger.release(player.getUUID());ledger.release(foreign);}
            }
        }
        helper.assertTrue(before.equals(claims(helper)),"Lifecycle component fixtures restore the original native ledger");helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_exception",setupTicks=4,timeoutTicks=100)
    public static void rejectedOrThrowingSelectionCannotLeaveAnAuthorizationBehind(GameTestHelper helper){
        legacy(helper);var before=claims(helper);
        try(var policy=new PolicyScope(helper);var fixture=TestHunters.unawakened(helper)){
            prepare(helper,fixture);var player=fixture.player;var definition=definition("sillad");
            var original=fixture.state().serializeNBT(player.registryAccess()).copy();
            var failure=new IllegalStateException("Controlled original callback interruption");
            boolean observed=false;
            try{invoke("selectProtected",SELECT,player,"monarch","sillad",(Runnable)()->{throw failure;});}
            catch(IllegalStateException thrown){observed=thrown==failure;}
            helper.assertTrue(observed,"Original synchronous exception propagates while the scope closes");
            var denied=invoke("assignProtected",ASSIGN,player,definition,true,false,
                    (Supplier<VesselManager.AssignmentResult>)()->VesselManager.assignPlayer(player,definition,true,false));
            helper.assertTrue(denied==VesselManager.AssignmentResult.INVALID,"A thrown selection leaves no reusable native assignment permission");
            unchanged(helper,player,original,before,"Interrupted selection creates no new claim or identity");
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_class",setupTicks=4,timeoutTicks=100)
    public static void nativeClassCannotBeReplacedBySelectionFieldsOrALegacyFamily(GameTestHelper helper){
        legacy(helper);var before=claims(helper);
        try(var policy=new PolicyScope(helper);var fixture=TestHunters.unawakened(helper)){
            fixture.observeNativePresences();var player=fixture.player;
            player.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
            fixture.state().Player=true;fixture.state().Level=100;fixture.state().prevLevel=100;
            fixture.state().jobtimer=JobChangeQuestManager.STATE_SELECTION;
            fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player);
            player.getPersistentData().putString("huntersgates_family_v1","destruction");
            helper.assertTrue(HunterClassAccess.role(player).isEmpty(),"The fixture genuinely has no original native class");
            var original=fixture.state().serializeNBT(player.registryAccess()).copy();
            for(String identity:BUILT_INS)protectedSelect(player,identity);
            unchanged(helper,player,original,before,"Neither original quest fields nor a legacy family tag creates a native class or Monarch claim");
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",batch="alpha2_monarch_native_hard_limit",setupTicks=4,timeoutTicks=100)
    public static void nativeHardClaimLimitStillDecidesAnOtherwiseQualifiedSelection(GameTestHelper helper){
        legacy(helper);var before=claims(helper);var server=helper.getLevel().getServer();
        var rules=helper.getLevel().getGameRules();int previousLimit=rules.getInt(SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT);
        var foreign=UUID.randomUUID();var ledger=VesselClaimSavedData.get(server.overworld());
        try(var policy=new PolicyScope(helper);var fixture=TestHunters.unawakened(helper)){
            prepare(helper,fixture);var player=fixture.player;
            var current=PowerPolicyServer.policy(server);
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),current.withMonarchs(
                    new MonarchRules(MonarchRules.Mode.UNRESTRICTED,false,1_000)));
            rules.getRule(SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT).set(1,server);
            var definition=definition("sillad");helper.assertTrue(ledger.tryClaim(definition.key(),foreign,0),"Original native slot is occupied");
            var original=fixture.state().serializeNBT(player.registryAccess()).copy();var occupied=claims(helper);
            helper.assertTrue(MonarchNativeAccess.selectionDenial(player,"monarch","sillad").isEmpty(),
                    "The addon population mode does not reject this controlled request before the native hard limit");
            protectedSelect(player,"sillad");
            unchanged(helper,player,original,occupied,"The original native claim hard limit still rejects the qualified request without stealing its slot");
        }finally{
            ledger.release(foreign);rules.getRule(SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT).set(previousLimit,server);
        }
        helper.assertTrue(before.equals(claims(helper)),"Native hard-limit fixture leaves the original ledger intact");helper.succeed();
    }
}
