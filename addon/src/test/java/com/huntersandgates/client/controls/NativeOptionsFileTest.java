package com.huntersandgates.client.controls;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class NativeOptionsFileTest {
    @TempDir Path folder;
    private static final String BEFORE="version:3955\nmouseSensitivity:0.42\nkey.action:c\nkey.unrelated:g\nsoundCategory_master:0.7\nmodelPart_hat:true\n";
    private static final String AFTER=BEFORE.replace("key.action:c","key.action:f6");
    private static final Set<String> ROWS=Set.of("version","soundCategory_master","modelPart_hat");
    private static final Map<String,String> KEYS=Map.of("key.action","f6","key.unrelated","g");
    private static void write(Path path,String text){try{Files.writeString(path,text);}catch(IOException ex){throw new IllegalStateException(ex);}}
    private Path original()throws IOException{Path file=folder.resolve("options.txt");Files.writeString(file,BEFORE);return file;}
    private long backups()throws IOException{try(var files=Files.list(folder)){return files.filter(p->p.getFileName().toString().endsWith(".backup")).count();}}

    @Test void successfulNativeOutputKeepsUnrelatedRowsAndRemovesTemporaryRecoveryCopy()throws IOException{
        Path file=original();var memory=new AtomicReference<>("c");
        NativeOptionsFile.save(file,ROWS,KEYS,()->memory.set("f6"),()->memory.set("c"),()->write(file,AFTER));
        assertEquals("f6",memory.get());assertEquals(AFTER,Files.readString(file));assertEquals(0,backups());
    }
    @Test void silentlyTruncatedNativeWriterAfterSelectedKeysRestoresEveryOriginalByte()throws IOException{
        Path file=original();var memory=new AtomicReference<>("c");var saves=new AtomicInteger();
        var failure=assertThrows(NativeOptionsFile.SaveFailure.class,()->NativeOptionsFile.save(file,ROWS,KEYS,
                ()->memory.set("f6"),()->memory.set("c"),()->{saves.incrementAndGet();write(file,AFTER.substring(0,AFTER.indexOf("soundCategory")));}));
        assertTrue(failure.memoryRestored());assertTrue(failure.diskRestored());assertNull(failure.recoveryFile());
        assertEquals("c",memory.get());assertEquals(BEFORE,Files.readString(file));assertEquals(1,saves.get());assertEquals(0,backups());
    }
    @Test void lossOfUnrelatedKeyOrEarlierPersonalRowAlsoRollsBack()throws IOException{
        for(String omitted:List.of("key.unrelated:g\n","mouseSensitivity:0.42\n")){
            Path file=original();
            var failure=assertThrows(NativeOptionsFile.SaveFailure.class,()->NativeOptionsFile.save(file,ROWS,KEYS,()->{},()->{},
                    ()->write(file,AFTER.replace(omitted,""))));
            assertTrue(failure.diskRestored());assertEquals(BEFORE,Files.readString(file));
        }
    }
    @Test void malformedFinalLineCannotCountAsCompleteNativeSave()throws IOException{
        Path file=original();
        assertThrows(NativeOptionsFile.SaveFailure.class,()->NativeOptionsFile.save(file,ROWS,KEYS,()->{},()->{},
                ()->write(file,AFTER.substring(0,AFTER.length()-1))));
        assertEquals(BEFORE,Files.readString(file));
    }
    @Test void failedAtomicRollbackKeepsRecoveryBytesAndReportsMemoryOnlyRestoration()throws IOException{
        Path file=original();var memory=new AtomicReference<>("c");
        var failure=assertThrows(NativeOptionsFile.SaveFailure.class,()->NativeOptionsFile.save(file,ROWS,KEYS,
                ()->memory.set("f6"),()->memory.set("c"),()->{
                    try{Files.delete(file);Files.createDirectory(file);Files.writeString(file.resolve("blocker"),"occupied");}
                    catch(IOException ex){throw new IllegalStateException(ex);}
                }));
        assertTrue(failure.memoryRestored());assertFalse(failure.diskRestored());assertEquals("c",memory.get());
        assertNotNull(failure.recoveryFile());assertEquals(BEFORE,Files.readString(failure.recoveryFile()));
        assertTrue(failure.getMessage().contains("could not be verified"));
        assertFalse(failure.getMessage().contains("0.42"));
    }
    @Test void unreadableOriginalRejectsBeforeMemoryMutation()throws IOException{
        Path file=folder.resolve("options.txt");Files.createDirectory(file);var mutations=new AtomicInteger();
        assertThrows(IllegalStateException.class,()->NativeOptionsFile.save(file,ROWS,KEYS,mutations::incrementAndGet,()->{},()->{}));
        assertEquals(0,mutations.get());assertTrue(Files.isDirectory(file));
    }
    @Test void failedFirstSaveRestoresOriginalAbsence()throws IOException{
        Path file=folder.resolve("options.txt");
        var failure=assertThrows(NativeOptionsFile.SaveFailure.class,()->NativeOptionsFile.save(file,ROWS,KEYS,()->{},()->{},()->write(file,"key.action:f6\n")));
        assertTrue(failure.diskRestored());assertFalse(Files.exists(file));
    }
}
