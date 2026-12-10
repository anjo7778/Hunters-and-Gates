package com.huntersandgates.citylife;

import com.google.gson.Gson;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** The actual nonempty plant extension must remain usable by the same minimal
 * fresh-JVM Society re-encoder as legacy repair custody. No Minecraft runtime
 * or test-runner dependencies are added to either child process. */
final class MunicipalPlantCustodyProcessTest {
    private static final String PLANT="f/0/0/government/0", SUPPLIER="f/0/0/workshop/0";
    @TempDir Path directory;

    @Test void carriedPlantInputsRetainExactBytesAndMoneyAcrossTwoMinimalFreshJvms()throws Exception{
        roundTrip(MunicipalPlantCustody.Phase.CARRY,7);
    }

    @Test void retiredHoldRetainsNoReusableCargoAcrossTwoMinimalFreshJvms()throws Exception{
        roundTrip(MunicipalPlantCustody.Phase.HOLD,0);
    }

    private void roundTrip(MunicipalPlantCustody.Phase phase,int count)throws Exception{
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        assertTrue(state.registerFacility(PLANT,"GOVERNMENT",0,0,"Government"));
        assertTrue(state.registerFacility(SUPPLIER,"WORKSHOP",0,0,"Workshop"));
        assertTrue(state.registerFacility("f/0/0/house/1","HOUSE",0,0,"Inhabited house"));
        var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(worker.id(),SUPPLIER));
        var original=new MunicipalPlantCustody.Job(PLANT,SUPPLIER,worker.id(),MunicipalPlantCustody.Work.INPUT,2,
                "minecraft:oak_log",phase,count);
        original.lastActionTick=73;state.plantOperations.put(PLANT,original);
        long gold=state.totalGold();byte[] expected=CityLifeCodec.encode(state).getBytes(StandardCharsets.UTF_8);
        Path input=directory.resolve("original.json");Files.write(input,expected);
        var processes=new LinkedHashSet<Long>();
        for(String name:List.of("first.json","second.json")){
            Path output=directory.resolve(name);processes.add(reencode(input,output));
            assertArrayEquals(expected,Files.readAllBytes(output),"Every original JSON byte survives a separate minimal JVM");
            var loaded=CityLifeCodec.decode(Files.readString(output,StandardCharsets.UTF_8));
            assertEquals(1,loaded.plantOperations.size());var held=loaded.plantOperations.get(PLANT);
            assertNotNull(held);assertEquals(PLANT,held.facility());assertEquals(SUPPLIER,held.supplier());
            assertEquals(worker.id(),held.worker());assertEquals(MunicipalPlantCustody.Work.INPUT,held.work());
            assertEquals(2,held.bank());assertEquals("minecraft:oak_log",held.item());
            assertEquals(phase,held.phase());assertEquals(count,held.count());
            assertEquals(gold,loaded.totalGold(),"A pure reopen cannot create payment or material credit");
            assertEquals(phase!=MunicipalPlantCustody.Phase.HOLD,MunicipalPlantCustody.assigned(loaded,loaded.civilian(held.worker())));
            assertEquals(phase!=MunicipalPlantCustody.Phase.HOLD,MunicipalPlantCustody.holdsProperty(loaded,SUPPLIER));
            assertFalse(held.writing);assertEquals(Long.MIN_VALUE,held.lastActionTick,"Native reentry/tick guards are not another saved clock");
            input=output;
        }
        assertEquals(2,processes.size(),"Both reopens run in distinct fresh JVMs");
    }

    private long reencode(Path input,Path output)throws Exception{
        var classpath=new LinkedHashSet<String>();
        for(Class<?> type:List.of(MunicipalPlantCustodyProcessTest.class,CityLifeCodec.class,Gson.class))
            classpath.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        Path executable=Path.of(System.getProperty("java.home"),"bin",
                System.getProperty("os.name").startsWith("Windows")?"java.exe":"java");
        Path log=directory.resolve(output.getFileName()+".log");
        var builder=new ProcessBuilder(executable.toString(),"-Xmx128m","-Xms32m","-XX:ActiveProcessorCount=2",
                "-cp",String.join(File.pathSeparator,classpath),RepairCodecProcessTest.ReencodeWorker.class.getName(),
                input.toAbsolutePath().toString(),output.toAbsolutePath().toString())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        for(String inherited:List.of("JAVA_TOOL_OPTIONS","JDK_JAVA_OPTIONS","_JAVA_OPTIONS"))builder.environment().remove(inherited);
        var process=builder.start();
        try{
            assertTrue(process.waitFor(20,TimeUnit.SECONDS),"Bounded pure plant-codec child JVM timed out");
            assertTrue(Files.size(log)<=64*1024,"Unexpected child diagnostics");
            assertEquals(0,process.exitValue(),Files.readString(log,StandardCharsets.UTF_8));
            assertNotEquals(ProcessHandle.current().pid(),process.pid());
            assertTrue(Files.size(output)>0&&Files.size(output)<=CityLifeCodec.MAX_BYTES);
            return process.pid();
        }finally{if(process.isAlive())process.destroyForcibly().waitFor(5,TimeUnit.SECONDS);}
    }
}
