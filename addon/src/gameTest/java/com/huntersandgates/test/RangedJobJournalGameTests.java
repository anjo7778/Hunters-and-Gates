package com.huntersandgates.test;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled codec/disk negatives only. Deliberate fixture rows are never
 * installed in a world journal, attached to an actor or used to award a job. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedJobJournalGameTests {
    private static final String NAME="com.huntersandgates.families.sans.ranged.RangedJobJournal";
    private static Object call(Object target,String name,Class<?>[] types,Object... args){
        try{var method=(target instanceof Class<?> type?type:target.getClass()).getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(target instanceof Class<?>?null:target,args);}
        catch(InvocationTargetException failure){throw new AssertionError("Original Job journal owner failed",failure.getCause());}
        catch(ReflectiveOperationException failure){throw new AssertionError("Original Job journal API changed",failure);}
    }
    private static Class<?> type(){try{return Class.forName(NAME);}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}}
    private static CompoundTag row(UUID owner){
        var row=new CompoundTag();row.putUUID("owner",owner);row.putUUID("attempt",UUID.randomUUID());row.putInt("completed",3);
        row.putString("dimension","minecraft:overworld");row.putDouble("x",.5);row.putDouble("y",64);row.putDouble("z",.5);
        row.putFloat("yaw",0);row.putFloat("pitch",0);row.putBoolean("return",true);return row;
    }
    private static CompoundTag fixture(){var root=new CompoundTag();root.putInt("schema",1);root.putLong("revision",4);var rows=new ListTag();rows.add(row(UUID.randomUUID()));root.put("owners",rows);return root;}
    private static Path fixtureDirectory()throws Exception{
        var evidence=net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().toAbsolutePath().normalize().getParent().resolve("sans-ranged-evidence").resolve("native-job-journal-fixtures");
        Files.createDirectories(evidence);return Files.createTempDirectory(evidence,"original-").toRealPath();
    }
    private static Object load(CompoundTag root){return call(type(),"load",new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},root,null);}
    private static boolean healthy(Object journal){return (Boolean)call(journal,"healthy",new Class<?>[]{});}
    private static CompoundTag saved(Object journal){return (CompoundTag)call(journal,"save",new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},new CompoundTag(),null);}
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_originaljobjournalpreservesfutureandmalformedrecordswithoutreplacement")
    public static void originalJobJournalPreservesFutureAndMalformedRecordsWithoutReplacement(GameTestHelper h){
        for(int variant=0;variant<4;variant++){
            var raw=fixture();if(variant==0)raw.putInt("schema",2);else if(variant==1)raw.putString("revision","original");
            else if(variant==2)raw.putString("unknown_original_field","retained");else raw.putString("owners","original-mistyped-list");
            var original=raw.copy();var journal=load(raw);raw.putInt("changed_after_read",7);
            h.assertTrue(!healthy(journal)&&original.equals(saved(journal)),"Unknown/malformed native Job journal remains complete and read-only; no empty replacement");
        }h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_originaljobjournalrejectsduplicateownersnonfinitereturnandimpossibleprogress")
    public static void originalJobJournalRejectsDuplicateOwnersNonfiniteReturnAndImpossibleProgress(GameTestHelper h){
        for(int variant=0;variant<7;variant++){
            var raw=fixture();var rows=raw.getList("owners",Tag.TAG_COMPOUND);var first=rows.getCompound(0);
            if(variant==0)rows.add(first.copy());else if(variant==1)first.putDouble("x",Double.NaN);else if(variant==2)first.putInt("completed",7);
            else if(variant==3)first.putByte("return",(byte)2);else if(variant==4)first.putString("dimension","minecraft:the_nether");
            else if(variant==5)first.putString("owner","copied-untyped-owner");else first.putFloat("pitch",Float.POSITIVE_INFINITY);
            h.assertTrue(!healthy(load(raw)),"Copied, mistyped or impossible native checkpoint cannot become a trial certificate");
        }h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_originaljobjournalroundtripdetachessavedrowswithoutgrantinganactor")
    public static void originalJobJournalRoundtripDetachesSavedRowsWithoutGrantingAnActor(GameTestHelper h){
        var fixture=fixture();var original=fixture.copy();var journal=load(fixture);
        h.assertTrue(healthy(journal)&&original.equals(saved(journal)),"Exact controlled native payload roundtrips");
        fixture.getList("owners",Tag.TAG_COMPOUND).getCompound(0).putInt("completed",6);var detached=saved(journal);detached.putInt("schema",999);
        h.assertTrue(original.equals(saved(journal)),"Caller mutation of input and readout cannot alter original server checkpoint");
        try(var f=TestHunters.opposing(h)){
            h.assertTrue(!com.huntersandgates.families.sans.ranged.RangedJobTrial.certified(f.player),"A codec fixture does not attach to a player or satisfy native job eligibility");
        }h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_originaljobnativesaveproofrequiresexactregularfileandrejectslinkedorchangeddata")
    public static void originalJobNativeSaveProofRequiresExactRegularFileAndRejectsLinkedOrChangedData(GameTestHelper h){
        Path directory=null;
        try{
            directory=fixtureDirectory();var file=directory.resolve("huntersgates_sans_ranged_job.dat");
            var expected=fixture();var wrapper=new CompoundTag();wrapper.put("data",expected.copy());NbtIo.writeCompressed(wrapper,file);
            var proofType=Class.forName(NAME+"$DiskProof");var constructor=proofType.getDeclaredConstructor(Path.class,CompoundTag.class);constructor.setAccessible(true);
            var proof=constructor.newInstance(directory,expected);expected.putInt("schema",999);
            h.assertTrue((Boolean)call(proof,"matches",new Class<?>[]{}),"Readback proves exact original native saved payload, detached from caller input");
            wrapper.getCompound("data").putLong("revision",5);NbtIo.writeCompressed(wrapper,file);
            h.assertTrue(!(Boolean)call(proof,"matches",new Class<?>[]{}),"A later or altered native save is not the original pending checkpoint");
            Files.delete(file);h.assertTrue(!(Boolean)call(proof,"matches",new Class<?>[]{}),"Missing original native save cannot authorize travel or a checkpoint");
            var target=directory.resolve("original.dat");NbtIo.writeCompressed(wrapper,target);Files.createSymbolicLink(file,target);
            h.assertTrue(!(Boolean)call(proof,"matches",new Class<?>[]{}),"Linked native journal cannot authorize progression or be followed");
            Files.delete(file);Files.delete(target);Files.delete(directory);directory=null;
        }catch(Exception failure){throw new AssertionError("Native checkpoint proof failed; fixture retained at "+directory,failure);}
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_originaljobjournalblocksqueuedwriteswhenoriginalcheckpointpathchanges")
    public static void originalJobJournalBlocksQueuedWritesWhenOriginalCheckpointPathChanges(GameTestHelper h){
        Path directory=null;
        try{
            directory=fixtureDirectory();var target=directory.resolve("original.dat");var file=directory.resolve("huntersgates_sans_ranged_job.dat");var linked=directory.resolve("huntersgates_sans_ranged_job.dat_old");
            var original=fixture();var wrapper=new CompoundTag();wrapper.put("data",original.copy());NbtIo.writeCompressed(wrapper,target);NbtIo.writeCompressed(wrapper,file);
            var bytes=Files.readAllBytes(target);var journal=load(original);var path=type().getDeclaredField("storageDirectory");path.setAccessible(true);path.set(journal,directory);
            ((net.minecraft.world.level.saveddata.SavedData)journal).setDirty();Files.createSymbolicLink(linked,target);
            var save=type().getDeclaredMethod("save",CompoundTag.class,HolderLookup.Provider.class);save.setAccessible(true);boolean denied=false;
            try{save.invoke(journal,new CompoundTag(),null);}catch(InvocationTargetException failure){denied=failure.getCause() instanceof IllegalStateException;}
            h.assertTrue(denied&&!healthy(journal)&&!((net.minecraft.world.level.saveddata.SavedData)journal).isDirty()&&Arrays.equals(bytes,Files.readAllBytes(target)),
                    "A changed linked original checkpoint blocks the cached native write and all eligibility, without overwriting the original target");
            Files.delete(linked);Files.delete(file);Files.delete(target);Files.delete(directory);directory=null;
        }catch(Exception failure){throw new AssertionError("Original changed-path fixture retained at "+directory,failure);}
        h.succeed();
    }
}
