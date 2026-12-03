package com.huntersandgates.test.client;

import com.huntersandgates.client.PhoneScreen;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.phone.PhoneItems;
import com.huntersandgates.phone.PhoneNetwork;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

/** Actual registered device use, native payload and original same-world reconnect. */
final class PhoneClientProbe {
    private static final String OWNER="hg_phone_owner";
    private static final Map<String,Object> EVIDENCE=new LinkedHashMap<>();
    private static ItemStack oldMain,oldOff,valid;
    private static UUID owner;
    private static long wallet;
    private static WorldMoneyClientWitness money;
    private static int sites;
    private PhoneClientProbe(){}
    private static void require(boolean condition,String message){
        if(!condition)throw new IllegalStateException(message);
    }
    private static long wallet(ServerPlayer p){
        return money.balance(p);
    }
    private static boolean bound(ItemStack stack,UUID id){
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return stack.is(PhoneItems.SMARTPHONE.get())&&stack.getCount()==1&&data.hasUUID(OWNER)&&id.equals(data.getUUID(OWNER));
    }
    static void prepare(ServerPlayer p){
        require(p.server.isSingleplayer()&&PhoneNetwork.connected(p)&&p.isAlive()&&!p.isSpectator(),
                "Phone acceptance needs the real connected singleplayer owner");
        EVIDENCE.clear();owner=p.getUUID();oldMain=p.getMainHandItem().copy();oldOff=p.getOffhandItem().copy();
        money=new WorldMoneyClientWitness(p,EVIDENCE);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(PhoneItems.SMARTPHONE.get()));
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        p.containerMenu.broadcastChanges();
        require(!p.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().contains(OWNER),
                "First use must start from an unbound registered device");
    }
    static boolean ready(ServerPlayer p){
        return !p.getCooldowns().isOnCooldown(PhoneItems.SMARTPHONE.get());
    }
    static void use(ServerPlayer p,InteractionHand hand){
        require(owner.equals(p.getUUID())&&PhoneNetwork.connected(p)&&ready(p)&&!p.isShiftKeyDown(),
                "Connected normal-use phone fixture ready");
        var stack=p.getItemInHand(hand);
        require(stack.is(PhoneItems.SMARTPHONE.get()),"Correct registered item held");
        wallet=wallet(p);
        var country=CountryServer.data(p.server);
        require(country.healthy(),"Authoritative regional records available");
        sites=country.state().countries().stream().mapToInt(c->c.cities().size()).sum();
        var result=stack.getItem().use(p.serverLevel(),p,hand);
        require(result.getResult().consumesAction()&&bound(stack,owner)
                &&p.getCooldowns().isOnCooldown(PhoneItems.SMARTPHONE.get()),
                "Real registered use must bind the owner, succeed and start the native cooldown");
        require(wallet(p)==wallet,"Opening the phone cannot spend or mint Credits or private System Gold");
        valid=stack.copy();p.containerMenu.broadcastChanges();
        EVIDENCE.put(hand==InteractionHand.MAIN_HAND?"main_hand_use":"off_hand_use",true);
    }
    static void observe(PhoneScreen screen){
        var view=screen.initialSnapshot();
        require(!screen.isPauseScreen(),"Phone must not pause the world");
        require(view.map().available()&&sites>0&&view.map().sites().size()==sites,
                "Phone map must receive the actual saved regional sites");
        require(view.bank().available()&&view.bank().wallet()==wallet,
                "The standalone public Credits bank must report the actual account with or without Society");
        if(ModList.get().isLoaded("hunter_society")){
            require(view.feed().available()&&view.bank().available()&&view.bank().wallet()==wallet
                    &&view.inbox().available()&&view.market().available(),
                    "Phone must receive real Society records and the exact Credits account");
        }else{
            require(!view.feed().available()&&!view.market().available(),
                    "Absent Society retains its public Credits bank without fabricating Society news or market records");
        }
        EVIDENCE.put("native_wallet",wallet);EVIDENCE.put("map_sites",sites);
        EVIDENCE.put("authenticated_payload",true);EVIDENCE.put("non_pausing",true);
    }
    static void invalidOwners(ServerPlayer p){
        require(ready(p)&&bound(p.getMainHandItem(),owner),"Wait for real use cooldown");
        ItemStack original=p.getMainHandItem().copy();
        long before=wallet(p);
        try{
            for(boolean malformed:new boolean[]{false,true}){
                ItemStack other=new ItemStack(PhoneItems.SMARTPHONE.get());
                CustomData.update(DataComponents.CUSTOM_DATA,other,tag->{
                    if(malformed)tag.putString(OWNER,"malformed-owner");
                    else tag.putUUID(OWNER,new UUID(owner.getMostSignificantBits()^1,owner.getLeastSignificantBits()));
                });
                var data=other.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                p.setItemInHand(InteractionHand.MAIN_HAND,other);
                var result=other.getItem().use(p.serverLevel(),p,InteractionHand.MAIN_HAND);
                require(result.getResult()==InteractionResult.FAIL
                        &&other.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().equals(data)
                        &&ready(p)&&wallet(p)==before,"Foreign or malformed owner must fail without rebinding, cooldown or payment");
                EVIDENCE.put(malformed?"malformed_denied":"foreign_denied",true);
            }
        }finally{
            p.setItemInHand(InteractionHand.MAIN_HAND,original);p.containerMenu.broadcastChanges();
        }
    }
    static void rejoined(ServerPlayer p){
        money.afterRejoin(p);
        require(owner.equals(p.getUUID())&&bound(p.getMainHandItem(),owner)
                &&p.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
                .equals(valid.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)),
                "Same actual bound device must persist across the original disconnect/reopen");
        var restored=p.getMainHandItem().copy();
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,restored);
        p.containerMenu.broadcastChanges();EVIDENCE.put("owner_rejoined",true);
    }
    static void cleanup(ServerPlayer p){
        money.balance(p);
        require(bound(p.getOffhandItem(),owner),"Restore only the disposable phone fixture");
        p.setItemInHand(InteractionHand.MAIN_HAND,oldMain);p.setItemInHand(InteractionHand.OFF_HAND,oldOff);
        p.containerMenu.broadcastChanges();EVIDENCE.put("fixture_restored",true);
    }
    static Map<String,Object> evidence(){return Map.copyOf(EVIDENCE);}
}
