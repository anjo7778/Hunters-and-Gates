package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import com.mojang.logging.LogUtils;
import java.util.Optional;
import java.util.Map;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.neoforged.fml.ModList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Actual optional Curios inventory integration in the disposable client world only. */
final class CuriosArtifactClientProbe {
    private static volatile Map<String,Object> evidence=Map.of();
    static Map<String,Object> evidence(){return evidence;}
    private static int command(ServerPlayer player,String action){
        try{return player.getServer().getCommands().getDispatcher().execute("hgartifact "+action,player.createCommandSourceStack().withPermission(0));}
        catch(CommandSyntaxException failure){throw new IllegalStateException("Actual authenticated artifact command",failure);}
    }
    private record Slots(Object inventory,IItemHandlerModifiable items,java.lang.reflect.Method active,java.lang.reflect.Method setActive,String id){
        boolean active(int index)throws ReflectiveOperationException{return Boolean.TRUE.equals(active.invoke(inventory,id,index));}
    }
    private static Slots slots(ServerPlayer player,String id)throws ReflectiveOperationException{
        var api=Class.forName("top.theillusivec4.curios.api.CuriosApi");
        var inventoryClass=Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
        var slotClass=Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
        var inventory=((Optional<?>)api.getMethod("getCuriosInventory",LivingEntity.class).invoke(null,player)).orElseThrow();
        var slot=((Optional<?>)inventoryClass.getMethod("getStacksHandler",String.class).invoke(inventory,id)).orElseThrow();
        var stacks=(IItemHandlerModifiable)slotClass.getMethod("getStacks").invoke(slot);
        return new Slots(inventory,stacks,inventoryClass.getMethod("isSlotActive",String.class,int.class),
            inventoryClass.getMethod("setSlotActive",String.class,int.class,boolean.class),id);
    }
    static void run(ServerPlayer player){
        check(player.getServer()!=null&&player.getServer().isSameThread()
            &&Boolean.getBoolean("huntersgates.clientSmoke")&&"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName()),
            "Disposable integrated client only");
        evidence=Map.of();
        String version=ModList.get().getModContainerById("curios").orElseThrow().getModInfo().getVersion().toString();
        check(version.equals("9.5.1+1.21.1"),"Exact locked Curios loaded: "+version);
        var hand=player.getMainHandItem().copy();var off=player.getOffhandItem().copy();float health=player.getHealth();
        var nativeState=player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        double originalMana=nativeState.MP;
        var priorSpeed=player.getEffect(MobEffects.MOVEMENT_SPEED);
        var originalSpeed=priorSpeed==null?null:new net.minecraft.world.effect.MobEffectInstance(priorSpeed);
        boolean catalogSpeedTouched=false;
        Slots rings=null,necklace=null,back=null;boolean wrote=false;
        try{
            rings=slots(player,"ring");necklace=slots(player,"necklace");back=slots(player,"back");
            check(rings.items().getSlots()==2&&necklace.items().getSlots()==1&&back.items().getSlots()==1,"Actual registered two ring slots, necklace and back slot");
            check(rings.active(0)&&rings.active(1)&&necklace.active(0)&&back.active(0),"Actual active Curios slots");
            check(rings.items().getStackInSlot(0).isEmpty()&&rings.items().getStackInSlot(1).isEmpty()
                &&necklace.items().getStackInSlot(0).isEmpty()&&back.items().getStackInSlot(0).isEmpty(),"Test accessory slots start empty");
            check(!player.hasEffect(MobEffects.REGENERATION)&&!player.hasEffect(MobEffects.ABSORPTION)
                &&player.getAbsorptionAmount()==0F,"No pre-existing healing or ward effect");
            var ring=new ItemStack(ArtifactContent.REGENERATION_RING.get());
            var pendant=new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get());
            check(rings.items().isItemValid(0,ring)&&necklace.items().isItemValid(0,pendant)
                &&!rings.items().isItemValid(0,pendant)&&!necklace.items().isItemValid(0,ring),
                "Native slot validators accept the correct artifact and reject the other type");
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.REGENERATION)==ArtifactActivation.Result.NOT_EQUIPPED,
                "No inventory or cosmetic artifact can substitute for an actual equipped ring");
            wrote=true;
            check(rings.items().insertItem(0,ring.copy(),false).isEmpty()&&rings.items().insertItem(1,ring.copy(),false).isEmpty()
                &&necklace.items().insertItem(0,pendant.copy(),false).isEmpty(),"Actual Curios inventory inserts");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            player.setHealth(Math.max(1F,player.getMaxHealth()-6F));
            int result=command(player,"regeneration");
            check(result==1&&player.hasEffect(MobEffects.REGENERATION)
                &&RegenerationRingItem.remaining(rings.items().getStackInSlot(0))==5
                &&RegenerationRingItem.remaining(rings.items().getStackInSlot(1))==6,"Equipped ring activates and only one real slot pays");
            player.removeEffect(MobEffects.REGENERATION);
            player.getCooldowns().removeCooldown(ring.getItem());
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.REGENERATION)==ArtifactActivation.Result.COOLDOWN,
                "Second equipped ring cannot reset saved cooldown");
            player.setItemInHand(InteractionHand.OFF_HAND,ring.copy());
            ring.getItem().use(player.level(),player,InteractionHand.OFF_HAND);
            check(!player.hasEffect(MobEffects.REGENERATION)&&RegenerationRingItem.remaining(player.getOffhandItem())==6,
                "Hand copy shares equipped ring cooldown");
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.GUARDIAN)==ArtifactActivation.Result.ACTIVATED
                &&player.hasEffect(MobEffects.ABSORPTION)&&necklace.items().getStackInSlot(0).getDamageValue()==1
                &&player.getMainHandItem().is(Items.IRON_SWORD),"Equipped necklace activates without consuming weapon hand");
            check(ArtifactCooldowns.remaining(player,ArtifactCooldowns.REGENERATION_RING)==1800
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.GUARDIAN_PENDANT)==900,
                "Both native equipped artifacts use their exact separate persisted player deadlines");
            // Exercise the real world-unique accessory through the same actual
            // Curios slot, not a fake Access implementation. The smoke world is
            // disposable; its issued ledger is deliberately never reset.
            player.removeEffect(MobEffects.ABSORPTION);player.setAbsorptionAmount(0);
            necklace.items().setStackInSlot(0,ItemStack.EMPTY);
            var ledger=UniqueAegisLedger.get(player.getServer());
            check(ledger.healthy()&&!ledger.issued(),"Fresh disposable world has no unique Aegis");
            player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ArtifactContent.AEGIS_FRAME.get()));
            check(UniqueAegisService.awaken(player,InteractionHand.OFF_HAND)==ArtifactActivation.Result.INELIGIBLE
                &&!ledger.discovered(),"Real survival frame alone is not a relic");
            // Controlled receipt fixture: this is equipped restoration/activation
            // acceptance, not evidence of an authentic live boss-room discovery.
            var core=AegisClientTestDiscoveryFixture.seed(player);
            player.setItemInHand(InteractionHand.MAIN_HAND,core);
            check(UniqueAegisService.awaken(player,InteractionHand.OFF_HAND)==ArtifactActivation.Result.ACTIVATED
                &&player.getMainHandItem().isEmpty(),"Real survival restoration consumes authenticated fixture core and shell");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            var originalClaim=ledger.current().orElseThrow();
            var relic=player.getOffhandItem().copy();
            check(UniqueAegisService.authorized(originalClaim,player.getUUID(),relic)
                &&necklace.items().isItemValid(0,relic)&&!rings.items().isItemValid(0,relic),
                "Actual necklace recognizes the authentic relic, but rings reject it");
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.AEGIS)==ArtifactActivation.Result.NOT_EQUIPPED,
                "Holding an authentic Aegis is not equipped activation");
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            check(necklace.items().insertItem(0,relic.copy(),false).isEmpty(),"Native Curios inserts the authentic Aegis");
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.AEGIS)==ArtifactActivation.Result.ACTIVATED
                &&player.hasEffect(MobEffects.ABSORPTION)
                &&player.getEffect(MobEffects.ABSORPTION).getAmplifier()==UniqueAegisService.AMPLIFIER
                &&player.getMainHandItem().is(Items.IRON_SWORD),"Real equipped Aegis ward preserves weapon hand");
            var newClaim=ledger.current().orElseThrow();
            check(newClaim.identity().equals(originalClaim.identity())&&newClaim.owner().equals(originalClaim.owner())
                &&newClaim.revision()==originalClaim.revision()+1&&!newClaim.token().equals(originalClaim.token())
                &&newClaim.readyAt()-player.getServer().overworld().getGameTime()==UniqueAegisService.COOLDOWN
                &&UniqueAegisService.authorized(newClaim,player.getUUID(),necklace.items().getStackInSlot(0))
                &&!UniqueAegisService.authorized(newClaim,player.getUUID(),relic),"Same unique lineage and rotated real slot token");
            player.removeEffect(MobEffects.ABSORPTION);player.setAbsorptionAmount(0);
            player.getCooldowns().removeCooldown(relic.getItem());
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.AEGIS)==ArtifactActivation.Result.COOLDOWN,
                "Authoritative world deadline cannot be cleared by the native item cooldown");
            player.setItemInHand(InteractionHand.OFF_HAND,relic.copy());
            relic.getItem().use(player.level(),player,InteractionHand.OFF_HAND);
            check(!player.hasEffect(MobEffects.ABSORPTION)&&ledger.current().filter(newClaim::equals).isPresent(),
                "Old hand copy cannot activate after real equipped token rotation");
            player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ArtifactContent.AEGIS_FRAME.get()));
            check(UniqueAegisService.awaken(player,InteractionHand.OFF_HAND)==ArtifactActivation.Result.UNAVAILABLE
                &&player.getOffhandItem().is(ArtifactContent.AEGIS_FRAME.get())
                &&ledger.current().filter(newClaim::equals).isPresent(),"Second precursor cannot mint another relic");
            var cloak=new ItemStack(ArtifactContent.PHANTOM_CLOAK.get());
            check(!player.hasEffect(MobEffects.INVISIBILITY)&&!player.isInvisible(),"Fresh actor is not concealed");
            check(back.items().isItemValid(0,cloak)&&!back.items().isItemValid(0,pendant)
                &&!rings.items().isItemValid(0,cloak)&&!necklace.items().isItemValid(0,cloak),"Exact real back-slot validation");
            player.setItemInHand(InteractionHand.OFF_HAND,cloak.copy());
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.PHANTOM)==ArtifactActivation.Result.NOT_EQUIPPED,
                "A held cloak cannot substitute for its equipped activation");
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            check(back.items().insertItem(0,cloak.copy(),false).isEmpty(),"Actual Curios back-slot insertion");
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.PHANTOM)==ArtifactActivation.Result.ACTIVATED
                &&player.hasEffect(MobEffects.INVISIBILITY)&&player.getEffect(MobEffects.INVISIBILITY).getDuration()==200
                &&PhantomCloakItem.remaining(back.items().getStackInSlot(0))==3
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.PHANTOM_CLOAK)==1800
                &&player.getMainHandItem().is(Items.IRON_SWORD),"Equipped cloak pays exactly one charge and preserves weapon hand");
            player.removeEffect(MobEffects.INVISIBILITY);
            player.getCooldowns().removeCooldown(cloak.getItem());
            player.setItemInHand(InteractionHand.OFF_HAND,cloak.copy());
            cloak.getItem().use(player.level(),player,InteractionHand.OFF_HAND);
            check(!player.hasEffect(MobEffects.INVISIBILITY)&&PhantomCloakItem.remaining(player.getOffhandItem())==4
                &&PhantomCloakItem.remaining(back.items().getStackInSlot(0))==3,"Held copy cannot bypass equipped cloak cooldown");
            // Real native MP and the same equipped necklace inventory. No
            // class assignment, synthetic mana pool or free charge injection.
            necklace.items().setStackInSlot(0,ItemStack.EMPTY);
            var heart=new ItemStack(ArtifactContent.MANA_HEART.get());
            check(necklace.items().isItemValid(0,heart)&&!rings.items().isItemValid(0,heart)&&!back.items().isItemValid(0,heart),
                "Mana Heart belongs only to the real necklace slot");
            player.setItemInHand(InteractionHand.OFF_HAND,heart.copy());
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.MANA_HEART)==ArtifactActivation.Result.NOT_EQUIPPED,
                "A held Mana Heart is not equipped activation");
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            check(necklace.items().insertItem(0,heart.copy(),false).isEmpty(),"Actual Curios Mana Heart insertion");
            double maximum=net.solocraft.api.HunterMana.maximum(player);
            check(Double.isFinite(maximum)&&maximum>0,"Actual native max mana");
            nativeState.MP=maximum;
            check(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.MANA_HEART)==ArtifactActivation.Result.INELIGIBLE
                &&ManaHeartItem.remaining(necklace.items().getStackInSlot(0))==5
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.MANA_HEART)==0,"Full mana denies use without spending charge");
            nativeState.MP=maximum/2;
            double prior=nativeState.MP,delta=ManaHeartItem.gain(prior,maximum);
            check(delta>0&&CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.MANA_HEART)==ArtifactActivation.Result.ACTIVATED
                &&Math.abs(net.solocraft.api.HunterMana.current(player)-(prior+delta))<1e-7
                &&ManaHeartItem.remaining(necklace.items().getStackInSlot(0))==4
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.MANA_HEART)==2400
                &&player.getMainHandItem().is(Items.IRON_SWORD),"Real equipped heart restores native MP and pays one charge");
            nativeState.MP=prior;player.getCooldowns().removeCooldown(heart.getItem());
            player.setItemInHand(InteractionHand.OFF_HAND,heart.copy());
            heart.getItem().use(player.level(),player,InteractionHand.OFF_HAND);
            check(nativeState.MP==prior&&ManaHeartItem.remaining(player.getOffhandItem())==5,
                "Held copy cannot bypass equipped Mana Heart cooldown");
            // All catalogue items use the actual pinned Curios tag validators.
            int reviewedCatalogSlots=0;
            for(var d:CatalogArtifactContent.all()){
                var item=new ItemStack(d.item());
                check(rings.items().isItemValid(0,item)==d.slot().equals("ring")
                    &&necklace.items().isItemValid(0,item)==d.slot().equals("necklace")
                    &&back.items().isItemValid(0,item)==d.slot().equals("back"),
                    "Exact native Curios slot validation: "+d.id());
                reviewedCatalogSlots++;
            }
            check(reviewedCatalogSlots==28,"Actual slot validation for all catalogue accessories");
            var wind=CatalogArtifactContent.find("windstep_ring").orElseThrow();
            var gale=CatalogArtifactContent.find("gale_strider_ring").orElseThrow();
            rings.items().setStackInSlot(0,ItemStack.EMPTY);rings.items().setStackInSlot(1,ItemStack.EMPTY);
            var windStack=new ItemStack(wind.item());
            player.setItemInHand(InteractionHand.OFF_HAND,windStack.copy());
            check(CuriosArtifactAccess.activate(player,wind)==ArtifactActivation.Result.NOT_EQUIPPED,
                "Held catalog accessory cannot substitute for actual equipped item");
            player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            check(rings.items().insertItem(0,windStack.copy(),false).isEmpty()
                &&rings.items().insertItem(1,new ItemStack(gale.item()),false).isEmpty(),"Actual two native Curios ring slots");
            catalogSpeedTouched=true;player.removeEffect(MobEffects.MOVEMENT_SPEED);
            check(CuriosArtifactAccess.activate(player,wind)==ArtifactActivation.Result.ACTIVATED
                &&player.hasEffect(MobEffects.MOVEMENT_SPEED)&&player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration()==160
                &&wind.remaining(rings.items().getStackInSlot(0))==7
                &&ArtifactCooldowns.remaining(player,wind.key())==900&&player.getMainHandItem().is(Items.IRON_SWORD),
                "Actual equipped catalog effect pays exactly one charge");
            player.removeEffect(MobEffects.MOVEMENT_SPEED);player.getCooldowns().removeCooldown(wind.item());
            check(CuriosArtifactAccess.activate(player,gale)==ArtifactActivation.Result.COOLDOWN
                &&gale.remaining(rings.items().getStackInSlot(1))==6&&!player.hasEffect(MobEffects.MOVEMENT_SPEED),
                "A different-grade equipped variant cannot bypass shared family cooldown");
            evidence=Map.ofEntries(
                Map.entry("catalog_slot_validated_count",reviewedCatalogSlots),Map.entry("catalog_equipped_activation",true),
                Map.entry("catalog_unequipped_denied",true),Map.entry("catalog_variant_cooldown_denied",true),
                Map.entry("catalog_charges_after",7),Map.entry("catalog_cooldown_ticks",900),
                Map.entry("mana_heart_equipped_activation",true),Map.entry("mana_heart_slot_validation",true),
                Map.entry("mana_heart_full_denied",true),Map.entry("mana_heart_unequipped_denied",true),
                Map.entry("mana_heart_hand_copy_denied",true),Map.entry("mana_heart_charges_after",4),
                Map.entry("mana_heart_cooldown_ticks",2400),
                Map.entry("back_slots",back.items().getSlots()),Map.entry("cloak_equipped_activation",true),
                Map.entry("cloak_charges_after",3),Map.entry("cloak_cooldown_ticks",1800),
                Map.entry("cloak_slot_validation",true),Map.entry("cloak_hand_copy_denied",true),
                Map.entry("cloak_unequipped_denied",true),
                Map.entry("version",version),Map.entry("ring_slots",rings.items().getSlots()),
                Map.entry("necklace_slots",necklace.items().getSlots()),Map.entry("native_slot_validation",true),
                Map.entry("authenticated_player_command",true),Map.entry("ring_charges_after",5),
                Map.entry("second_ring_charges_after",6),Map.entry("pendant_charges_after",7),
                Map.entry("regeneration_cooldown_ticks",1800),Map.entry("guardian_cooldown_ticks",900),
                Map.entry("unequipped_denied",true),Map.entry("equipped_copy_denied",true),
                Map.entry("hand_copy_denied",true),Map.entry("main_hand_preserved",true),
                Map.entry("aegis_equipped_activation",true),Map.entry("aegis_token_rotated",true),
                Map.entry("aegis_stale_copy_denied",true),Map.entry("aegis_duplicate_mint_denied",true),
                Map.entry("aegis_unequipped_denied",true),Map.entry("aegis_world_cooldown_denied",true),
                Map.entry("aegis_cooldown_ticks",UniqueAegisService.COOLDOWN),
                Map.entry("aegis_frame_only_denied",true),Map.entry("aegis_core_consumed",true),
                Map.entry("aegis_discovery_fixture",true),Map.entry("aegis_live_discovery",false),Map.entry("actual_reconnect",false));
            LogUtils.getLogger().info("HG_CURIOS_ARTIFACTS_PASS {}",evidence);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native Curios API",failure);}
        finally{
            if(wrote){
                if(rings!=null)for(int i=0;i<2;i++)rings.items().setStackInSlot(i,ItemStack.EMPTY);
                if(necklace!=null)necklace.items().setStackInSlot(0,ItemStack.EMPTY);
                if(back!=null)back.items().setStackInSlot(0,ItemStack.EMPTY);
                player.removeEffect(MobEffects.INVISIBILITY);
                player.removeEffect(MobEffects.REGENERATION);player.removeEffect(MobEffects.ABSORPTION);player.setAbsorptionAmount(0);
            }
            if(catalogSpeedTouched){
                player.removeEffect(MobEffects.MOVEMENT_SPEED);
                if(originalSpeed!=null)player.addEffect(originalSpeed);
            }
            nativeState.MP=originalMana;nativeState.syncPlayerVariables(player);
            player.setItemInHand(InteractionHand.MAIN_HAND,hand);player.setItemInHand(InteractionHand.OFF_HAND,off);
            if(player.isAlive())player.setHealth(Math.min(health,player.getMaxHealth()));
        }
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private CuriosArtifactClientProbe(){}
}
