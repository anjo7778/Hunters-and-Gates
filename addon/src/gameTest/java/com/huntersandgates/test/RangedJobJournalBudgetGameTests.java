package com.huntersandgates.test;

import java.lang.reflect.InvocationTargetException;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.network.SololevelingModVariables;

/** Detached, bounded native codec boundary only. Fixture journals are never
 * installed in SavedData, attached to a player or used for a certificate. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedJobJournalBudgetGameTests {
    private static final String SELECTED="unrelated_native_selected_"+"x".repeat(230);
    private static Class<?> type(){try{return Class.forName("com.huntersandgates.families.sans.ranged.RangedJobJournal");}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    private static Object call(Object target,String name,Class<?>[] types,Object... args){
        try{var method=(target instanceof Class<?> c?c:target.getClass()).getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(target instanceof Class<?>?null:target,args);}
        catch(InvocationTargetException failure){throw new AssertionError("Original native journal failed",failure.getCause());}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static CompoundTag candidate(int count){
        var root=new CompoundTag();root.putInt("schema",2);root.putLong("revision",4);var rows=new ListTag();
        for(int i=0;i<count;i++){
            var row=new CompoundTag();row.putUUID("owner",new UUID(0,i+1));row.putUUID("attempt",new UUID(1,i+1));row.putInt("completed",0);
            row.putString("dimension","minecraft:overworld");row.putDouble("x",.5);row.putDouble("y",64);row.putDouble("z",.5);
            row.putFloat("yaw",0);row.putFloat("pitch",0);row.putBoolean("return",false);
            var loan=new CompoundTag();loan.putInt("learned",0);loan.putString("selected",SELECTED);row.put("loan",loan);rows.add(row);
        }
        root.put("owners",rows);return root;
    }
    private static boolean fits(CompoundTag candidate){return (Boolean)call(type(),"withinReadBudget",new Class<?>[]{CompoundTag.class},candidate);}
    @GameTest(template="formation_arena",timeoutTicks=160,batch="alpha2_ranged_originaljobloanadmissionrespectsnativefourmibboundarywithoutmutation")
    public static void originalJobLoanAdmissionRespectsNativeFourMibBoundaryWithoutMutation(GameTestHelper h){
        h.assertTrue(SELECTED.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=256,"Exact bounded unrelated selected-name fixture");
        int low=0,high=4096;h.assertTrue(fits(candidate(low))&&!fits(candidate(high)),"Real native parser, not compressed size or owner count, defines this boundary");
        while(low+1<high){int middle=(low+high)/2;if(fits(candidate(middle)))low=middle;else high=middle;}
        var original=candidate(low);var copy=original.copy();
        h.assertTrue(fits(original)&&!fits(candidate(low+1))&&original.equals(copy),"Largest exact native readable row count is retained; its next row is refused without editing the candidate");
        var detached=call(type(),"load",new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},original,null);
        h.assertTrue((Boolean)call(detached,"healthy",new Class<?>[]{}),"Exact original boundary fixture remains a healthy detached journal");
        try(var fixture=TestHunters.opposing(h)){
            var vars=fixture.player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
            String before=vars.PselectedPower;vars.PselectedPower=SELECTED;
            try{
                h.assertTrue(call(detached,"enter",new Class<?>[]{ServerPlayer.class},fixture.player)==null,"A new loan cannot commit a payload its unchanged native parser would reject");
                h.assertTrue(copy.equals(call(detached,"save",new Class<?>[]{CompoundTag.class,HolderLookup.Provider.class},new CompoundTag(),null)),"Overflow refusal preserves every original owner, return, loan and revision");
                h.assertTrue(!((net.minecraft.world.level.saveddata.SavedData)detached).isDirty(),"Refusal does not schedule an original journal rewrite");
            }finally{vars.PselectedPower=before;}
        }
        h.succeed();
    }
}
