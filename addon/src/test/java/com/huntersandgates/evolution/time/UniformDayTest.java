package com.huntersandgates.evolution.time;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;

class UniformDayTest {
    @Test void exactWeekForAllPresetsAndAnOddCustomPeriod() {
        assertEquals(List.of(60,90,120,180,240,360,720,1440),LivingTimeSettings.PRESETS);
        var inputs=new ArrayList<>(LivingTimeSettings.PRESETS);
        inputs.addAll(List.of(1,121,10080));
        for(int n:inputs) {
            var s=LivingTimeSettings.uniform(true,n);
            var p=CalendarPosition.fromNativeDayTime(0);
            long total=0;
            for(var phase:CalendarPhase.values()) {
                var at=CalendarPosition.fromNativeDayTime(phase.start());
                assertEquals(p.nativeRate(s),at.nativeRate(s));
                total+=s.durationTicks(phase);
            }
            assertEquals(n*1200L,total);
            assertEquals(7*24000,p.advance(total*7,s).nativeDayTime());
            assertEquals(1000,p.advance(n*50L,s).nativeDayTime());
            assertEquals(s,s.withEnabled(false).withEnabled(true));
        }
    }

    @Test void threeHoursWithNoElapsedClockRescale() {
        var s=LivingTimeSettings.uniform(true,LivingTimeSettings.NEW_WORLD_MINUTES);
        assertEquals(216000,s.cycleTicks());
        var p=CalendarPosition.fromNativeDayTime(18000);
        String[] names={"late night","sunrise","morning","afternoon","sunset","evening","late night"};
        int[] hours={0,5,7,12,18,20,24};
        for(int i=0;i<hours.length;i++) {
            var point=p.advance(9000L*hours[i],s);
            assertEquals(hours[i]%24*60,point.civilMinute());
            assertEquals(names[i],s.period(point));
        }
        var state=LivingTimeState.create(9,0,0,UUID.randomUUID()).configure(0,s,0,0,UUID.randomUUID());
        for(int i=0;i<9000;i++) {
            long now=state.lastDayTime();
            float advance=state.position().nativeFraction()+state.position().nativeRate(s);
            state=state.tick(i,now,true,i+1,now+(long)advance,true,(long)advance).state();
        }
        assertEquals(LivingTimeState.PauseReason.NONE,state.pauseReason());
        assertEquals(9000,state.lastGameTime());
        assertEquals(1000,state.lastDayTime());
    }

    @Test void checkpointAndEditsRetainFractionAndHistory() {
        var old=LivingTimeState.create(43,104,18001,UUID.randomUUID());
        var legacy=LivingTimeSavedData.create(old).save(new CompoundTag(),null);
        assertEquals(1,legacy.getInt("schema"));
        assertEquals(old,LivingTimeSavedData.load(legacy,null).state());
        var s=LivingTimeSettings.uniform(true,180);
        var start=old.configure(0,s,104,18001,UUID.randomUUID(),new NativeTimeBaseline(-1,0.25f));
        var saved=LivingTimeSavedData.create(start).save(new CompoundTag(),null);
        assertEquals(2,saved.getInt("schema"));
        var reopened=LivingTimeSavedData.load(saved,null);
        assertTrue(reopened.healthy(43));
        assertEquals(start,reopened.state());
        var edited=reopened.state().configure(1,LivingTimeSettings.uniform(true,90),104,18001,UUID.randomUUID());
        assertEquals(start.epoch(),edited.epoch());
        assertEquals(start.position(),edited.position());
        assertEquals(start.ecology(),edited.ecology());
        assertEquals(start.lastGameTime(),edited.lastGameTime());
        assertEquals(legacy,LivingTimeSavedData.load(legacy,null).save(new CompoundTag(),null));
        for(int n:new int[]{0,-1,10081}) {
            var corrupt=saved.copy();
            corrupt.getCompound("settings").putInt("uniform_minutes",n);
            var read=LivingTimeSavedData.load(corrupt,null);
            assertFalse(read.healthy());
            assertEquals(corrupt,read.save(new CompoundTag(),null));
        }
        var mixed=saved.copy();
        mixed.getCompound("settings").putInt("night_minutes",1);
        assertFalse(LivingTimeSavedData.load(mixed,null).healthy());
    }

    @Test void excludeOldAndAmbiguousWorlds(@TempDir Path root) throws Exception {
        Files.createDirectory(root.resolve("playerdata"));
        assertTrue(LivingTimeServer.eligibleForDefault(root,false,0,0,-1,0));
        assertFalse(LivingTimeServer.eligibleForDefault(root,true,0,0,-1,0));
        assertFalse(LivingTimeServer.eligibleForDefault(root,false,1,0,-1,0));
        assertFalse(LivingTimeServer.eligibleForDefault(root,false,0,1,-1,0));
        assertFalse(LivingTimeServer.eligibleForDefault(root,false,0,0,2,0));
        assertFalse(LivingTimeServer.eligibleForDefault(root,false,0,0,-1,0.1f));
        for(String key:List.of("level.dat","level.dat_old","level.dat_new","playerdata","region","entities")) {
            Path sample=Files.createTempDirectory(root,"test");
            if(key.startsWith("level."))Files.createFile(sample.resolve(key));
            else Files.createFile(Files.createDirectory(sample.resolve(key)).resolve("saved"));
            assertFalse(LivingTimeServer.eligibleForDefault(sample,false,0,0,-1,0),key);
        }
    }
}
