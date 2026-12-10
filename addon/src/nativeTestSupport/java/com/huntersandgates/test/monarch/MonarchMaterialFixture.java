package com.huntersandgates.test.monarch;

import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.solocraft.entity.HunterEntity;

/** Finite initial materials for an independent disposable case; never refill an active cast. */
public final class MonarchMaterialFixture {
    public interface Stock extends AutoCloseable {
        int remaining();
        @Override void close();
    }
    private MonarchMaterialFixture() {}
    public static Scope prepare(LivingEntity actor,ServerPlayer originalStockOwner,String abilityId){
        int required=switch(abilityId){case "monarch_creation_workshop"->1;case "monarch_creation_construct"->2;default->0;};
        if(required==0)return new Scope(null,0,"");
        if(actor.getServer()==null||!actor.getServer().isSameThread()||actor.getServer()!=originalStockOwner.getServer())
            throw new AssertionError("Controlled original material stock requires its owning server thread");
        int index=originalStockOwner.getInventory().getFreeSlot();
        if(index<0)throw new AssertionError("The disposable stock fixture requires one original empty inventory slot");
        originalStockOwner.getInventory().setItem(index,new ItemStack(Items.IRON_INGOT,3));
        originalStockOwner.getInventory().setChanged();
        Stock stock;
        if(actor instanceof ServerPlayer player){
            if(player!=originalStockOwner)throw new AssertionError("A player Creation case must own its original inventory");
            stock=new Stock(){
                @Override public int remaining(){var stack=player.getInventory().getItem(index);return stack.is(Items.IRON_INGOT)?stack.getCount():0;}
                @Override public void close(){
                    var stack=player.getInventory().getItem(index);
                    if(!stack.isEmpty()&&!stack.is(Items.IRON_INGOT))throw new AssertionError("Controlled material slot changed to an unrelated item");
                    player.getInventory().setItem(index,ItemStack.EMPTY);player.getInventory().setChanged();
                }
            };
        }else if(actor instanceof HunterEntity hunter){
            try{
                stock=(Stock)Class.forName("com.huntersandgates.test.monarch.NativeSocietyMonarchMaterialFixture")
                        .getMethod("transferInitialStock",HunterEntity.class,ServerPlayer.class,int.class)
                        .invoke(null,hunter,originalStockOwner,index);
            }catch(ReflectiveOperationException failure){
                originalStockOwner.getInventory().setItem(index,ItemStack.EMPTY);
                throw new AssertionError("Cannot transfer the actual initial material stack to its native Hunter owner",failure);
            }
        }else throw new AssertionError("Unsupported actual material owner");
        if(stock.remaining()!=3){stock.close();throw new AssertionError("Initial original material count must be exactly three");}
        return new Scope(stock,required,actor instanceof ServerPlayer?"player_inventory":"hunter_commerce");
    }
    public static final class Scope implements AutoCloseable {
        private final Stock stock;private final int required;private final String owner;private boolean closed,verified;
        private Scope(Stock stock,int required,String owner){this.stock=stock;this.required=required;this.owner=owner;}
        public boolean supplied(){return stock!=null;}
        public void verifySpent(){
            if(stock==null)return;
            if(closed||stock.remaining()!=3-required)throw new AssertionError("The real paid Creation cast must consume its exact finite original ingots");
            verified=true;
        }
        public Map<String,Object> evidence(){
            if(stock==null)return Map.of();
            if(!verified)throw new AssertionError("Material evidence requires the actual paid debit first");
            return Map.of("setup","controlled_initial_materials","natural_procurement_playthrough",false,
                    "initial_iron_ingots",3,"spent_iron_ingots",required,"remaining_iron_ingots",3-required,
                    "native_inventory_owner",owner,"no_refill_during_cast",true);
        }
        @Override public void close(){if(!closed){closed=true;if(stock!=null)stock.close();}}
    }
}
