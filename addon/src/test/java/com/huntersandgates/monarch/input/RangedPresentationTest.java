package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.client.ranged.RangedPresentationPreferences;
import com.huntersandgates.families.sans.client.ranged.RangedSoundtrackIntent;
import com.huntersandgates.families.sans.ranged.RangedHudSnapshot;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedPresentationTest {
    @Test void existingHudRetainsItsVisibilityAndNewAutoHideSurvivesDrag() throws Exception {
        var gson=new com.google.gson.Gson();
        var root=new com.google.gson.JsonObject();root.addProperty("schema",2);
        var prefs=RangedPresentationPreferences.DEFAULT.played(UUID.randomUUID());
        root.add("preferences",gson.toJsonTree(prefs));
        var saved=com.huntersandgates.families.sans.client.ranged.RangedPresentationConfig.decode(root.toString());
        assertEquals(prefs,saved);
        assertFalse(saved.hud().shows(false));
        assertTrue(saved.hud().placed(.4,.5).autoHide());
        var active=snapshot(false,0,false,0,0,false,0);
        assertTrue(active.activity());
        assertTrue(saved.hud().shows(active.activity()));
        assertFalse(active.unavailable(101,active.world()).activity());
        var hud=root.getAsJsonObject("preferences").getAsJsonObject("hud");
        hud.remove("autoHide");
        assertThrows(java.io.IOException.class,()->com.huntersandgates.families.sans.client.ranged.RangedPresentationConfig.decode(root.toString()));
        root.addProperty("schema",1);
        var legacy=com.huntersandgates.families.sans.client.ranged.RangedPresentationConfig.decode(root.toString());
        assertTrue(legacy.hud().shows(false));
        assertEquals(prefs.audio(),legacy.audio());
        assertEquals(prefs.playedTrials(),legacy.playedTrials());
        root.addProperty("schema",3);
        assertThrows(java.io.IOException.class,()->com.huntersandgates.families.sans.client.ranged.RangedPresentationConfig.decode(root.toString()));
    }
    @Test void onlyTheCurrentReadyControlSessionMayPresentAndWithdrawalWinsATie(){
        var state=snapshot(false,0,false,0,0,false,0);
        var ready=MonarchControlStatePacket.Status.READY;
        assertTrue(state.belongsTo(new MonarchControlStatePacket.State(state.session(),state.owner(),"sans",ready,0,"","")));
        assertFalse(state.belongsTo(null));
        assertFalse(state.belongsTo(new MonarchControlStatePacket.State(UUID.randomUUID(),state.owner(),"sans",ready,0,"","")));
        assertFalse(state.belongsTo(new MonarchControlStatePacket.State(state.session(),UUID.randomUUID(),"sans",ready,0,"","")));
        assertFalse(state.belongsTo(new MonarchControlStatePacket.State(state.session(),state.owner(),"frost",ready,0,"","")));
        for(var status:MonarchControlStatePacket.Status.values())if(status!=ready)
            assertFalse(state.belongsTo(new MonarchControlStatePacket.State(state.session(),state.owner(),"sans",status,0,"","")));
        var withdrawn=state.unavailable(state.nativeTick(),state.world());
        assertTrue(withdrawn.follows(state));
        assertFalse(state.follows(withdrawn));
        assertFalse(state.follows(state));
        assertFalse(state.follows(state.unavailable(state.nativeTick()+1,state.world())));
        assertTrue(state.follows(state.unavailable(state.nativeTick()-1,state.world())));
    }
    @Test void aSustainedSourceRetainsItsMusicEpisodeAcrossCastsAndIntensityUpdates(){
        var policy=new RangedSoundtrackIntent();var source=UUID.randomUUID();
        assertTrue(policy.observe(true,source,null,Set.of()).newlyObserved());
        for(int i=0;i<80;i++){
            var next=policy.observe(true,source,null,Set.of());
            assertTrue(next.requested());assertFalse(next.newlyObserved());assertFalse(next.episode().trial());
        }
        assertFalse(policy.observe(true,null,null,Set.of()).requested());
        assertTrue(policy.observe(true,UUID.randomUUID(),null,Set.of()).newlyObserved());
    }
    @Test void theOriginalTrialHasPriorityAndCannotReplayAfterReturnOrRejoin(){
        var policy=new RangedSoundtrackIntent();var manifestation=UUID.randomUUID();var trial=UUID.randomUUID();
        policy.observe(true,manifestation,null,Set.of());
        var enter=policy.observe(true,manifestation,trial,Set.of());
        assertTrue(enter.requested());assertTrue(enter.newlyObserved());assertTrue(enter.episode().trial());
        assertEquals(trial,enter.episode().identity());
        // Persisting actual playback must not interrupt its currently playing episode.
        assertTrue(policy.observe(true,manifestation,trial,Set.of(trial)).requested());
        assertFalse(policy.observe(true,manifestation,trial,Set.of(trial)).newlyObserved());
        policy.clear();
        assertFalse(policy.observe(true,manifestation,trial,Set.of(trial)).requested());
        assertTrue(policy.observe(true,manifestation,UUID.randomUUID(),Set.of(trial)).requested());
    }
    @Test void deathDisconnectDisableAndUnavailableObservationsCannotRequestAudio(){
        var policy=new RangedSoundtrackIntent();var source=UUID.randomUUID();
        policy.observe(true,source,null,Set.of());
        assertFalse(policy.observe(false,source,null,Set.of()).requested());
        assertTrue(policy.observe(true,source,null,Set.of()).newlyObserved());
        assertFalse(policy.observe(true,null,null,Set.of()).requested());
        policy.clear();assertFalse(policy.observe(false,null,null,Set.of()).requested());
    }
    @Test void aTrialRemainsOnceOnlyDuringItsEntireDeactivationFade(){
        var policy=new RangedSoundtrackIntent();var trial=UUID.randomUUID();
        assertTrue(policy.observe(true,null,trial,Set.of()).playbackTrial(false));
        var fading=policy.observe(true,null,null,Set.of(trial));
        assertFalse(fading.requested());assertNull(fading.episode());
        assertTrue(fading.playbackTrial(true));
        assertFalse(fading.playbackTrial(false));
        assertTrue(policy.observe(false,null,null,Set.of(trial)).playbackTrial(true));
    }
    @Test void audioFilesStayInsideTheExplicitLocalDirectory(){
        for(String file:new String[]{"../sans.ogg","/tmp/sans.ogg","C:\\music\\sans.ogg","https://host/song.ogg","a/b.ogg","a\\b.ogg","sans.mp3","sans..ogg"})
            assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences.Audio(true,file,true,.5,15,false),file);
        assertEquals("my-track.ogg",new RangedPresentationPreferences.Audio(true,"my-track.ogg",true,.5,15,false).file());
        assertFalse(RangedPresentationPreferences.DEFAULT.audio().enabled());
    }
    @Test void presentationSettingsRejectNonfiniteOffscreenAndUnboundedValues(){
        assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences.Hud(true,Double.NaN,.5,1,.8));
        assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences.Hud(true,1.1,.5,1,.8));
        assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences.Hud(true,.5,.5,4,.8));
        assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences.Audio(true,"sans.ogg",true,Double.POSITIVE_INFINITY,10,false));
        assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences.Audio(true,"sans.ogg",true,.5,101,false));
    }
    @Test void trialPlaybackHistoryIsBoundedDistinctAndPreservesTheLatestAttempt(){
        var prefs=RangedPresentationPreferences.DEFAULT;var latest=UUID.randomUUID();
        for(int i=0;i<40;i++)prefs=prefs.played(UUID.randomUUID());prefs=prefs.played(latest);
        assertEquals(32,prefs.playedTrials().size());assertEquals(latest,prefs.playedTrials().getLast());
        assertEquals(prefs,prefs.played(latest));
        var fixed=prefs;assertThrows(UnsupportedOperationException.class,()->fixed.playedTrials().add(UUID.randomUUID()));
        assertThrows(IllegalArgumentException.class,()->new RangedPresentationPreferences(fixed.hud(),fixed.audio(),List.of(latest,latest)));
    }
    private RangedHudSnapshot snapshot(boolean net,double change,boolean recovery,double base,double stage,boolean focus,double karma){
        return snapshot(net,change,recovery,base,stage,focus,karma,1430);
    }
    private RangedHudSnapshot snapshot(boolean net,double change,boolean recovery,double base,double stage,boolean focus,double karma,double maximum){
        return new RangedHudSnapshot(UUID.randomUUID(),UUID.randomUUID(),"minecraft:overworld",100,true,4,8,8,64,1,
                "AUTO","AUTO","AUTO","ADAPTIVE","WELL","BALANCED","WING","VOLLEY","STANDARD",4,
                net,change,recovery,base,stage,"RECOVERY_READY",0,true,focus,karma,"IDLE",null,"LOCKED","LOCKED","LOCKED",null,maximum);
    }
    @Test void onlyLiveObservationsCarryAValidNativeManaMaximum(){
        var live=snapshot(false,0,false,0,0,false,0);
        assertEquals(1430,live.nativeMaximum());
        var gone=live.unavailable(101,"minecraft:overworld");
        assertFalse(gone.available());
        assertEquals(0,gone.nativeMaximum());
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1,0})
            assertThrows(IllegalArgumentException.class,()->snapshot(false,0,false,0,0,false,0,invalid));
    }
    @Test void actualRecoveryAndObservedNetManaRemainIndependent(){
        var observed=snapshot(true,-20,true,6,2,false,0);
        assertEquals(-20,observed.netMana());assertEquals(6,observed.baseRecovery());assertEquals(2,observed.stageRecovery());
        assertThrows(IllegalArgumentException.class,()->snapshot(false,8,false,0,0,false,0));
        assertThrows(IllegalArgumentException.class,()->snapshot(true,8,false,8,0,false,0));
        assertThrows(IllegalArgumentException.class,()->snapshot(true,Double.NaN,true,2,0,false,0));
    }
    @Test void hiddenOrUnavailableFocusCannotCarryKarmaAndRetiredStateDropsAudioIdentity(){
        assertThrows(IllegalArgumentException.class,()->snapshot(true,0,true,1,0,false,12));
        var original=snapshot(true,-2,true,1,0,true,12);
        var expired=original.unavailable(101,"minecraft:the_nether");
        assertFalse(expired.available());assertFalse(expired.focusVisible());assertEquals(0,expired.karma());
        assertFalse(expired.recoveryObserved());assertFalse(expired.netObserved());
        assertNull(expired.manifestationSource());assertNull(expired.trial());
    }
}
