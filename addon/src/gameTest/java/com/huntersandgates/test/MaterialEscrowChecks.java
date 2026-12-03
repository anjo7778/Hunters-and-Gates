package com.huntersandgates.test;

import com.huntersandgates.society.commerce.CommerceState;
import java.util.Map;
import java.lang.reflect.InvocationTargetException;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.gametest.framework.GameTestHelper;
import java.util.Objects;

public final class MaterialEscrowChecks {
    private MaterialEscrowChecks(){}
    // The native tests live in a different named module. Keep test-only access
    // narrow and explicit without creating a production/test split package.
    @SuppressWarnings("unchecked")
    private static Map<UUID,CommerceState.Lot> lots(CommerceState state){
        try{
            var field=CommerceState.class.getDeclaredField("lots");
            field.setAccessible(true);
            return (Map<UUID,CommerceState.Lot>)field.get(state);
        }catch(ReflectiveOperationException ex){throw new IllegalStateException("Native lot fixture access failed",ex);}
    }
    private static Object invoke(CommerceState state,String name,Class<?>[] signature,Object... args){
        try{
            var method=CommerceState.class.getDeclaredMethod(name,signature);
            method.setAccessible(true);
            return method.invoke(state,args);
        }catch(InvocationTargetException ex){
            if(ex.getCause() instanceof RuntimeException cause)throw cause;
            if(ex.getCause() instanceof Error cause)throw cause;
            throw new IllegalStateException("Native escrow check failed",ex.getCause());
        }catch(ReflectiveOperationException ex){throw new IllegalStateException("Native escrow check access failed",ex);}
    }
    private static boolean canRecover(CommerceState state,UUID source){
        return (Boolean)invoke(state,"canRecoverMaterial",new Class<?>[]{UUID.class},source);
    }
    private static boolean prune(CommerceState state){
        return (Boolean)invoke(state,"pruneClaimedLots",new Class<?>[0]);
    }
    private static int sourceCount(CommerceState state){
        return (Integer)invoke(state,"materialSourceCount",new Class<?>[0]);
    }
    private static void assertTrue(GameTestHelper h,boolean value){h.assertTrue(value,"Material escrow assertion must hold");}
    private static void assertFalse(GameTestHelper h,boolean value){h.assertTrue(!value,"Material escrow rejection must hold");}
    private static void assertNull(GameTestHelper h,Object value){h.assertTrue(value==null,"Claimed lot was compacted");}
    private static void assertEquals(GameTestHelper h,Object expected,Object actual){h.assertTrue(Objects.equals(expected,actual),"Material escrow expected="+expected+" actual="+actual);}
    private static void assertThrows(GameTestHelper h,Class<? extends RuntimeException> type,Runnable action){
        boolean rejected=false;try{action.run();}catch(RuntimeException ex){if(!type.isInstance(ex))throw ex;rejected=true;}
        h.assertTrue(rejected,"Invalid material escrow record must be rejected");
    }
    public static void claimedMaterialRetainsSourceAfterWarehousePruneAndSave(GameTestHelper helper){
        var state=new CommerceState();UUID source=UUID.randomUUID(),buyer=UUID.randomUUID();
        var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.player(buyer),
                new CompoundTag(),"Already claimed material",5);
        lot.dungeonMaterialSource=source;lot.status=CommerceState.LotStatus.CLAIMED;
        lots(state).put(lot.id,lot);
        assertTrue(helper,state.materialRecovered(source));assertFalse(helper,canRecover(state,source));
        assertTrue(helper,prune(state));assertNull(helper,state.lot(lot.id));
        assertTrue(helper,state.materialRecovered(source));assertFalse(helper,canRecover(state,source));
        assertEquals(helper,1,sourceCount(state));assertFalse(helper,prune(state));
        var restored=CommerceState.fromTag(state.toTag());
        assertTrue(helper,restored.materialRecovered(source));assertFalse(helper,canRecover(restored,source));
        assertTrue(helper,canRecover(restored,UUID.randomUUID()));
        var corrupt=state.toTag();var receipts=(ListTag)corrupt.get("retired_material_sources");
        receipts.add(receipts.get(0).copy());
        assertThrows(helper,IllegalArgumentException.class,()->CommerceState.fromTag(corrupt));
        var overlap=state.toTag();var active=new CommerceState();lots(active).put(lot.id,lot);
        overlap.put("lots",active.toTag().get("lots").copy());
        assertThrows(helper,IllegalArgumentException.class,()->CommerceState.fromTag(overlap));
    }
    public static void recoveryHistoryNeverEvictsReceiptsAtCapacity(GameTestHelper helper){
        var state=new CommerceState();UUID buyer=UUID.randomUUID();
        for(int i=0;i<CommerceState.MAX_MATERIAL_SOURCES;i++){
            UUID source=new UUID(0,i+1L);
            var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.player(buyer),
                    new CompoundTag(),"Claimed",1);
            lot.dungeonMaterialSource=source;lot.status=CommerceState.LotStatus.CLAIMED;
            lots(state).put(lot.id,lot);assertTrue(helper,prune(state));
        }
        assertEquals(helper,CommerceState.MAX_MATERIAL_SOURCES,sourceCount(state));
        assertTrue(helper,state.materialRecovered(new UUID(0,1)));
        assertFalse(helper,canRecover(state,UUID.randomUUID()));
        assertTrue(helper,state.lots().isEmpty());
    }
    public static void onlySourceBoundMaterialLotsMayHaveGuildOwnership(GameTestHelper helper){
        var state=new CommerceState();UUID source=UUID.randomUUID(),guild=UUID.randomUUID();
        var exact=new CompoundTag();exact.putString("id","minecraft:bone");exact.putInt("count",7);
        var lot=new CommerceState.Lot(CommerceState.materialLotId(source),CommerceState.Owner.guild(guild),exact,"Original material",4);
        lot.dungeonMaterialSource=source;lots(state).put(lot.id,lot);
        var restored=CommerceState.fromTag(state.toTag()).lot(lot.id);
        assertEquals(helper,source,restored.dungeonMaterialSource);assertEquals(helper,lot.owner,restored.owner);assertEquals(helper,exact,restored.stack);
        var missing=state.toTag();((CompoundTag)((ListTag)missing.get("lots")).getFirst()).remove("dungeon_material_source");
        assertThrows(helper,IllegalArgumentException.class,()->CommerceState.fromTag(missing));
        var wrong=state.toTag();((CompoundTag)((ListTag)wrong.get("lots")).getFirst()).putUUID("dungeon_material_source",UUID.randomUUID());
        assertThrows(helper,IllegalArgumentException.class,()->CommerceState.fromTag(wrong));
        lot.dutyArmament=true;assertThrows(helper,IllegalArgumentException.class,()->CommerceState.fromTag(state.toTag()));
        lot.dutyArmament=false;lot.owner=CommerceState.Owner.player(UUID.randomUUID());
        assertEquals(helper,source,CommerceState.fromTag(state.toTag()).lot(lot.id).dungeonMaterialSource);
        lot.owner=CommerceState.Owner.hunter(UUID.randomUUID());lot.materialProcessed=true;
        var product=CommerceState.fromTag(state.toTag()).lot(lot.id);
        assertTrue(helper,product.materialProcessed);assertEquals(helper,lot.owner,product.owner);assertEquals(helper,source,product.dungeonMaterialSource);
        lot.owner=CommerceState.Owner.guild(guild);
        assertThrows(helper,IllegalArgumentException.class,()->CommerceState.fromTag(state.toTag()));
    }
}
