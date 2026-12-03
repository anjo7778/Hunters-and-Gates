package com.huntersandgates.test.client;

import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.PrivateSystemVault;
import com.huntersandgates.endgame.SanctuaryCombatPractice;
import com.huntersandgates.endgame.SanctuaryFacilities;
import com.huntersandgates.endgame.SanctuaryLayout;
import com.huntersandgates.endgame.SanctuaryLedger;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.network.SololevelingModVariables;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Production commands and an actual connected client in the disposable smoke
 * world. Native unlock/gear setup is explicitly a fixture, not acquisition proof. */
final class SanctuaryClientProbe {
    private static final Map<String,Object> EVIDENCE=new ConcurrentHashMap<>();
    private static final Map<EquipmentSlot,ItemStack> EQUIPMENT=new EnumMap<>(EquipmentSlot.class);
    private static volatile SanctuaryLedger.Plot plot;
    private static volatile UUID owner,targetId;
    private static volatile List<UUID> displays=List.of();
    private static volatile String scene="";
    private static volatile int sceneFrames;
    private static volatile boolean clientLayout;
    private static volatile String targetRenderer="";
    private static PlayerPatch.PlayerMode priorMode;
    private static boolean originalSystem,rejoining;
    private static double originalLevel,xp,gold;
    private static float originalHealth,targetHealth,sparHealth;
    private static int vanillaXp,killCount;
    private static Vec3 origin,sparStart;
    private static Mob body;
    private static long sparStarted;
    private static ItemStack vaultOriginal;
    private static UUID vaultSerial;
    private static int vaultSourceSlot;
    private static CompoundTag vaultSaved,insideCheckpoint;
    private static ServerPlayer disconnectedPlayer;
    private static Vec3 insidePosition;
    private SanctuaryClientProbe(){}
    static Map<String,Object> evidence(){
        var result=new java.util.LinkedHashMap<String,Object>(EVIDENCE);
        result.put("inside_rejoin_observation",SanctuaryRejoinObserver.evidence());return Map.copyOf(result);
    }
    private static void check(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
    private static void disposable(ServerPlayer p){
        check(p.getServer()!=null&&p.getServer().isSameThread()&&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(p.getServer().getWorldData().getLevelName()),"Sanctuary fixture requires disposable integrated world");
    }
    private static SololevelingModVariables.PlayerVariables state(ServerPlayer p){
        return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    private static int command(ServerPlayer p,String suffix){
        try{return p.getServer().getCommands().getDispatcher().execute("huntersystem sanctuary "+suffix,
            p.createCommandSourceStack().withPermission(0));}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){throw new IllegalStateException("Native sanctuary command",failure);}
    }
    static boolean prepare(ServerPlayer p){
        disposable(p);
        if(!p.onGround()||p.getLastDamageSource()!=null)return false;
        check(p.serverLevel().dimension().equals(Level.OVERWORLD)&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()
            &&!p.hasData(PrivateSanctuary.RETURN),"Safe survival Overworld fixture starts without a checkpoint");
        EVIDENCE.clear();rejoining=false;owner=p.getUUID();origin=p.position();
        var state=state(p);originalSystem=state.Player;originalLevel=state.Level;originalHealth=p.getHealth();
        xp=state.Xp;gold=state.golds;vanillaXp=p.totalExperience;
        killCount=p.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,net.minecraft.world.entity.EntityType.HUSK);
        EQUIPMENT.clear();
        for(var slot:List.of(EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND,EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)){
            EQUIPMENT.put(slot,p.getItemBySlot(slot).copy());p.setItemSlot(slot,ItemStack.EMPTY);
        }
        state.Player=true;state.Level=Math.max(PrivateSanctuary.UNLOCK_LEVEL,state.Level);state.syncPlayerVariables(p);
        p.setHealth(Math.min(20,p.getMaxHealth()));
        EVIDENCE.put("fixture","Temporary native System/level eligibility and empty gear in disposable world; no natural unlock claim");
        EVIDENCE.put("owner_uuid",owner.toString());EVIDENCE.put("unlock_level",PrivateSanctuary.UNLOCK_LEVEL);
        EVIDENCE.put("origin",List.of(origin.x,origin.y,origin.z));
        return true;
    }
    static void enterClient(){
        var mc=Minecraft.getInstance();check(mc.player!=null&&mc.screen==null,"Actual connected player ready for sanctuary command");
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);check(patch!=null,"Real native combat mode");
        if(priorMode==null)priorMode=patch.getPlayerMode();patch.toMode(PlayerPatch.PlayerMode.VANILLA,true);
        mc.player.connection.sendCommand("huntersystem sanctuary enter");
    }
    static boolean entered(ServerPlayer p){
        if(!PrivateSanctuary.isSanctuary(p.level()))return false;
        var point=PrivateSanctuary.ReturnPoint.load(p.getData(PrivateSanctuary.RETURN),p.getUUID()).orElseThrow();
        var actual=new SanctuaryLedger.Plot(p.getUUID(),point.plot());
        check(point.owner().equals(owner)&&p.position().distanceToSqr(Vec3.atBottomCenterOf(SanctuaryLayout.landing(actual)))<1
            &&SanctuaryLayout.plan(actual).entrySet().stream().allMatch(e->p.level().getBlockState(e.getKey()).equals(e.getValue())),
            "Native sanctuary entry must produce exact owned geometry and landing");
        check(PrivateSanctuary.ReturnPoint.load(point.save(),UUID.randomUUID()).isEmpty(),"Foreign checkpoint identity rejected");
        if(rejoining)check(actual.equals(plot),"A real save/rejoin retains the exact private plot");else plot=actual;
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),180,10);p.setDeltaMovement(Vec3.ZERO);
        scene=rejoining?"sanctuary_rejoined":"sanctuary_residence";sceneFrames=0;clientLayout=false;
        EVIDENCE.put(rejoining?"reentered_same_plot":"native_entry",true);EVIDENCE.put("plot_index",plot.index());
        EVIDENCE.put("owner_checkpoint_verified",true);EVIDENCE.put("foreign_checkpoint_rejected",true);
        return true;
    }
    static boolean clientReady(){
        var mc=Minecraft.getInstance();var actual=plot;
        if(mc.player==null||mc.level==null||actual==null||!PrivateSanctuary.isSanctuary(mc.level)
            ||!mc.player.getUUID().equals(owner)||!actual.contains(mc.player.getX(),mc.player.getY(),mc.player.getZ()))return false;
        if(!clientLayout){
            clientLayout=SanctuaryLayout.plan(actual).entrySet().stream().allMatch(e->mc.level.getBlockState(e.getKey()).equals(e.getValue()));
            if(!clientLayout)return false;
        }
        if(scene.equals("sanctuary_gallery"))return displays.size()==3&&displays.stream().allMatch(id->find(id) instanceof Display.TextDisplay);
        if(scene.equals("sanctuary_target")||scene.equals("sanctuary_sparring"))return find(targetId) instanceof Mob;
        if(scene.startsWith("sanctuary_vault_"))return vaultMenuReady(true);
        return true;
    }
    static void frame(Frustum frustum){
        if(scene.isEmpty()||!clientReady())return;
        if(scene.equals("sanctuary_gallery")&&displays.stream().anyMatch(id->{var e=find(id);return e==null||!frustum.isVisible(e.getBoundingBoxForCulling());}))return;
        if(scene.equals("sanctuary_target")||scene.equals("sanctuary_sparring")){
            var entity=find(targetId);if(entity==null||!frustum.isVisible(entity.getBoundingBoxForCulling()))return;
            targetRenderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity).getClass().getName();
        }
        sceneFrames=Math.min(10_000,sceneFrames+1);
    }
    static boolean frameReady(){return sceneFrames>=3&&clientReady();}
    static boolean vaultCaptureReady(String name){
        return ("sanctuary_vault_deposit".equals(name)||"sanctuary_vault_rejoined".equals(name))
            &&name.equals(scene)&&frameReady();
    }
    static Map<String,Object> captureProof(String name){
        check(name.equals(scene)&&frameReady(),"Sanctuary screenshot lost its exact synchronized scene");
        var proof=new java.util.LinkedHashMap<String,Object>();
        proof.put("dimension",PrivateSanctuary.DIMENSION.location().toString());proof.put("owner_uuid",owner.toString());
        proof.put("plot_index",plot.index());proof.put("scene_frames",sceneFrames);proof.put("physical_layout_verified",clientLayout);
        if(name.equals("sanctuary_gallery"))proof.put("display_uuids",displays.stream().map(UUID::toString).toList());
        if(name.equals("sanctuary_target")||name.equals("sanctuary_sparring")){
            check(find(targetId)!=null&&!targetRenderer.isBlank(),"Exact native opponent renderer");
            proof.put("target_uuid",targetId.toString());proof.put("renderer",targetRenderer);
            proof.put("entity_type",BuiltInRegistries.ENTITY_TYPE.getKey(find(targetId).getType()).toString());
        }
        if(name.startsWith("sanctuary_vault_")){
            check(vaultCaptureReady(name),"Only the current exact native vault scene can admit a container capture");
            var mc=Minecraft.getInstance();var menu=(ChestMenu)mc.player.containerMenu;
            proof.put("screen_class",mc.screen.getClass().getName());proof.put("menu_class",menu.getClass().getName());
            proof.put("screen_menu_identity",((ContainerScreen)mc.screen).getMenu()==menu);
            proof.put("menu_type","minecraft:generic_9x6");proof.put("menu_id",menu.containerId);
            proof.put("vault_slots",PrivateSystemVault.EXPANDED_SLOTS);
            proof.put("stack_sha256",stackHash(menu.getSlot(0).getItem(),mc.level.registryAccess()));
            proof.put("stack_serial",vaultSerial.toString());proof.put("stack_count",menu.getSlot(0).getItem().getCount());
        }
        EVIDENCE.put(name+"_captured",true);return Map.copyOf(proof);
    }
    private static Entity find(UUID id){
        var level=Minecraft.getInstance().level;if(level==null||id==null)return null;
        for(var entity:level.entitiesForRendering())if(entity.getUUID().equals(id))return entity;
        return null;
    }
    static void gallery(ServerPlayer p){
        p.connection.teleport(plot.x()-8.5,64,plot.z()-5.5,90,0);p.setDeltaMovement(Vec3.ZERO);
        check(command(p,"facilities gallery")==1,"Real owner gallery command");
        displays=p.serverLevel().getEntitiesOfClass(Display.TextDisplay.class,new AABB(plot.x()-12,64,plot.z()-10,plot.x()-9,68,plot.z()-2))
            .stream().filter(e->e.getPersistentData().hasUUID("huntersgates:sanctuary_display_owner")
                &&owner.equals(e.getPersistentData().getUUID("huntersgates:sanctuary_display_owner"))).map(Entity::getUUID).toList();
        check(displays.size()==3,"Three actual native owner trophy displays");
        EVIDENCE.put("native_gallery",true);scene="sanctuary_gallery";sceneFrames=0;
    }
    static void laboratory(ServerPlayer p){
        p.connection.teleport(plot.x()+8.5,64,plot.z()-6.5,0,0);p.setDeltaMovement(Vec3.ZERO);
        var raw=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:raw_mithril")),3);
        p.setItemInHand(InteractionHand.MAIN_HAND,raw.copy());
        var report=SanctuaryFacilities.labReport(p).orElseThrow();
        check(command(p,"facilities lab")==1&&report.stream().anyMatch(line->line.contains("huntersgates:mithril_ingot"))
            &&ItemStack.matches(p.getMainHandItem(),raw),"Native laboratory recipe preview preserves exact held material");
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);EVIDENCE.put("native_lab_preview",true);
    }
    static void prepareVault(ServerPlayer p){
        disposable(p);
        check(vaultOriginal==null&&(!p.hasData(PrivateSystemVault.DATA)
            ||p.getData(PrivateSystemVault.DATA).getList("items",net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty()),
            "Disposable vault fixture must not replace any stored item");
        vaultSourceSlot=p.getInventory().getFreeSlot();check(vaultSourceSlot>=0,"One empty real inventory slot for original custody fixture");
        vaultSerial=UUID.randomUUID();vaultOriginal=new ItemStack(Items.IRON_SWORD);
        vaultOriginal.setDamageValue(37);vaultOriginal.set(DataComponents.CUSTOM_NAME,Component.literal("Original sanctuary custody fixture"));
        var data=new CompoundTag();data.putString("sanctuary_fixture_serial",vaultSerial.toString());
        vaultOriginal.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        p.getInventory().setItem(vaultSourceSlot,vaultOriginal.copy());p.inventoryMenu.broadcastChanges();
        EVIDENCE.put("vault_fixture","One explicitly provisioned worn, named and serialized native sword; no acquisition or reward claim");
        EVIDENCE.put("vault_serial",vaultSerial.toString());EVIDENCE.put("vault_item","minecraft:iron_sword");
        EVIDENCE.put("vault_damage",37);EVIDENCE.put("vault_stack_sha256",stackHash(vaultOriginal,p.registryAccess()));
    }
    static void openVaultClient(boolean restored){
        var mc=Minecraft.getInstance();check(mc.player!=null&&mc.screen==null,"Connected owner ready for native vault command");
        scene=restored?"sanctuary_vault_rejoined":"sanctuary_vault_deposit";sceneFrames=0;
        mc.player.connection.sendCommand("huntersystem vault");
    }
    static boolean vaultMenuReady(boolean stored){
        var mc=Minecraft.getInstance();
        if(mc.player==null||!(mc.screen instanceof ContainerScreen screen)||!(mc.player.containerMenu instanceof ChestMenu menu)
            ||screen.getMenu()!=menu||menu.getType()!=net.minecraft.world.inventory.MenuType.GENERIC_9x6
            ||menu.slots.size()!=PrivateSystemVault.EXPANDED_SLOTS+36)return false;
        return stored?ItemStack.matches(menu.getSlot(0).getItem(),vaultOriginal)
            :menu.getSlot(0).getItem().isEmpty()&&ItemStack.matches(mc.player.getInventory().getItem(vaultSourceSlot),vaultOriginal);
    }
    static void transferVaultClient(boolean withdraw){
        var mc=Minecraft.getInstance();check(mc.gameMode!=null&&vaultMenuReady(withdraw),"Exact original native vault slot must reach client before transfer");
        var menu=(ChestMenu)mc.player.containerMenu;
        int slot=withdraw?0:PrivateSystemVault.EXPANDED_SLOTS+(vaultSourceSlot<9?27+vaultSourceSlot:vaultSourceSlot-9);
        mc.gameMode.handleInventoryMouseClick(menu.containerId,slot,0,ClickType.QUICK_MOVE,mc.player);
    }
    static boolean depositedVault(ServerPlayer p){
        if(!(p.containerMenu instanceof ChestMenu menu)||!ItemStack.matches(menu.getSlot(0).getItem(),vaultOriginal))return false;
        check(inventorySerialCount(p)==0&&menu.slots.size()==PrivateSystemVault.EXPANDED_SLOTS+36,
            "Actual client shift-click debits the original inventory stack exactly once");
        vaultSaved=p.getData(PrivateSystemVault.DATA).copy();
        check(vaultSaved.hasUUID("owner")&&vaultSaved.getUUID("owner").equals(owner)
            &&vaultSaved.getList("items",net.minecraft.nbt.Tag.TAG_COMPOUND).size()==1,"Exactly one private owner stack persists");
        EVIDENCE.put("vault_deposited",true);EVIDENCE.put("vault_slots",PrivateSystemVault.EXPANDED_SLOTS);
        EVIDENCE.put("vault_deposited_sha256",stackHash(menu.getSlot(0).getItem(),p.registryAccess()));
        EVIDENCE.put("vault_deposit_inventory_count",0);EVIDENCE.put("vault_deposit_storage_count",1);return true;
    }
    static void closeVaultClient(){
        var mc=Minecraft.getInstance();check(mc.player!=null&&mc.player.containerMenu instanceof ChestMenu,"Actual native menu is open");
        mc.player.closeContainer();
    }
    static boolean vaultClosed(ServerPlayer p){return p.containerMenu==p.inventoryMenu;}
    private static int inventorySerialCount(ServerPlayer p){
        return p.getInventory().items.stream().filter(SanctuaryClientProbe::hasVaultSerial).mapToInt(ItemStack::getCount).sum();
    }
    private static boolean hasVaultSerial(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return !stack.isEmpty()&&data!=null&&vaultSerial.toString().equals(data.copyTag().getString("sanctuary_fixture_serial"));
    }
    private static String stackHash(ItemStack stack,net.minecraft.core.HolderLookup.Provider registries){
        try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
            .digest(stack.save(registries).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    static boolean beginCombat(ServerPlayer p,boolean spar){
        // Teleport once into the fixture stance, then let the actual native
        // player tick establish grounded state before requesting production start.
        if(!scene.equals(spar?"prepare_spar":"prepare_target")){
            p.connection.teleport(plot.x()+(spar?4.5:6.5),64,plot.z()-1.5,-90,5);p.setDeltaMovement(Vec3.ZERO);
            scene=spar?"prepare_spar":"prepare_target";return false;
        }
        if(!p.onGround())return false;
        check(command(p,"facilities combat "+(spar?"spar":"target"))==1,"Actual authenticated combat command");
        var area=new AABB(plot.x()+3,64,plot.z()-3,plot.x()+10,69,plot.z());
        var found=p.serverLevel().getEntitiesOfClass(Mob.class,area,e->e.getPersistentData().getBoolean(SanctuaryCombatPractice.TARGET_TAG));
        check(found.size()==1,"One real native practice opponent");body=found.getFirst();targetId=body.getUUID();targetHealth=body.getHealth();
        check(body.isNoAi()!=spar,"Requested native practice mode");
        if(spar){sparStart=body.position();sparHealth=p.getHealth();sparStarted=p.level().getGameTime();}
        scene=spar?"sanctuary_sparring":"sanctuary_target";sceneFrames=0;targetRenderer="";
        EVIDENCE.put(spar?"spar_target_uuid":rejoining?"logout_target_uuid":"practice_target_uuid",targetId.toString());
        return true;
    }
    static void attackClient(){
        var mc=Minecraft.getInstance();var target=find(targetId);
        check(mc.gameMode!=null&&mc.player!=null&&target instanceof Mob&&mc.player.distanceToSqr(target)<9,
            "Real connected melee packet requires visible target in normal native reach");
        mc.gameMode.attack(mc.player,target);mc.player.swing(InteractionHand.MAIN_HAND);
    }
    static boolean observedClientAttack(ServerPlayer p){
        var report=SanctuaryCombatPractice.report(p);
        boolean defeated=report.isPresent()&&report.get().reason().equals("Opponent defeated");
        if(!defeated&&body.getHealth()>=targetHealth)return false;
        if(SanctuaryCombatPractice.active(p))check(command(p,"facilities combat stop")==1,"Stop observed target session");
        report=SanctuaryCombatPractice.report(p);check(report.isPresent()&&body.isRemoved(),"Observed target retired safely");
        EVIDENCE.put("client_melee_packet_observed",true);EVIDENCE.put("target_health_damage",report.get().damage());
        EVIDENCE.put("target_finisher_intercepted",defeated);return true;
    }
    static boolean observedNativeSpar(ServerPlayer p){
        long elapsed=p.level().getGameTime()-sparStarted;double moved=body.position().distanceTo(sparStart);
        if(p.getHealth()>=sparHealth||moved<.1){
            check(SanctuaryCombatPractice.active(p)&&elapsed<SanctuaryCombatPractice.MAX_TICKS,
                "Actual native AI must move and deal a nonlethal melee hit within the original session bound");return false;
        }
        float spent=p.getHealth();
        check(command(p,"facilities combat stop")==1&&body.isRemoved()&&p.getHealth()==spent
            &&!p.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER),"Stopping native sparring preserves spent health and leaves no opponent status");
        var report=SanctuaryCombatPractice.report(p).orElseThrow();
        check(report.received()>0,"Native post-mitigation sparring damage was recorded");
        EVIDENCE.put("native_ai_ticks",elapsed);EVIDENCE.put("native_ai_displacement",moved);
        EVIDENCE.put("native_ai_health_damage",report.received());EVIDENCE.put("health_not_refunded",true);
        EVIDENCE.put("native_sparring",true);return true;
    }
    static void returnHome(ServerPlayer p){
        var sanctuary=p.serverLevel();
        check(command(p,"return")==1&&p.serverLevel().dimension().equals(Level.OVERWORLD)
            &&p.position().distanceToSqr(origin)<1&&!p.hasData(PrivateSanctuary.RETURN)
            &&!SanctuaryCombatPractice.active(p)&&displays.stream().allMatch(id->sanctuary.getEntity(id)==null),
            "Actual return restores original position, consumes its checkpoint and cleans private transient bodies");
        var room=new AABB(plot.x()-12,60,plot.z()-12,plot.x()+13,70,plot.z()+13);
        check(sanctuary.getEntitiesOfClass(Mob.class,room,e->e.getPersistentData().getBoolean(SanctuaryCombatPractice.TARGET_TAG)).isEmpty()
            &&sanctuary.getEntitiesOfClass(Display.TextDisplay.class,room,e->e.getPersistentData().hasUUID("huntersgates:sanctuary_display_owner")
                &&owner.equals(e.getPersistentData().getUUID("huntersgates:sanctuary_display_owner"))).isEmpty(),
            "Return leaves neither an original nor a refreshed owner display or combat body behind");
        if(!rejoining){
            var state=state(p);
            check(state.Xp==xp&&state.golds==gold&&p.totalExperience==vanillaXp
                &&p.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED,net.minecraft.world.entity.EntityType.HUSK)==killCount,
                "Actual client practice must not grant progression, currency or kill credit");
            EVIDENCE.put("no_progression_rewards",true);EVIDENCE.put("native_return",true);EVIDENCE.put("transient_cleanup",true);
        }else EVIDENCE.put("rejoin_return",true);
        state(p).Player=originalSystem;state(p).Level=originalLevel;state(p).syncPlayerVariables(p);
        if(!rejoining){EQUIPMENT.forEach(p::setItemSlot);p.setHealth(Math.min(originalHealth,p.getMaxHealth()));}
        scene="";body=null;targetId=null;
    }
    static boolean returnedClient(){
        var mc=Minecraft.getInstance();return mc.level!=null&&mc.player!=null&&mc.level.dimension().equals(Level.OVERWORLD)
            &&mc.player.position().distanceToSqr(origin)<1;
    }
    static void restoreClient(){
        var mc=Minecraft.getInstance();var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        if(patch!=null&&priorMode!=null)patch.toMode(priorMode,true);priorMode=null;
    }
    static boolean prepareRejoin(ServerPlayer p){
        disposable(p);if(!p.onGround()||p.getLastDamageSource()!=null)return false;
        var saved=p.getServer().overworld().getDataStorage().get(new SavedData.Factory<>(SanctuaryLedger::new,SanctuaryLedger::load,null),SanctuaryLedger.NAME);
        check(saved!=null&&saved.healthy()&&saved.plot(owner).filter(plot::equals).isPresent()
            &&!p.hasData(PrivateSanctuary.RETURN)&&!SanctuaryCombatPractice.active(p),"Native plot ownership persists through actual save/rejoin with no resumed lease");
        check(p.hasData(PrivateSystemVault.DATA)&&p.getData(PrivateSystemVault.DATA).equals(vaultSaved)&&inventorySerialCount(p)==0,
            "Actual first world reopen retains only the original stored stack and all of its components");
        rejoining=true;origin=p.position();originalSystem=state(p).Player;originalLevel=state(p).Level;
        state(p).Player=true;state(p).Level=Math.max(PrivateSanctuary.UNLOCK_LEVEL,state(p).Level);state(p).syncPlayerVariables(p);
        EVIDENCE.put("native_save_rejoin",true);EVIDENCE.put("vault_first_rejoin",true);return true;
    }
    static void beforeInsideDisconnect(ServerPlayer p){
        check(rejoining&&PrivateSanctuary.isSanctuary(p.level())&&p.getUUID().equals(owner)
            &&SanctuaryCombatPractice.active(p)&&body!=null&&body.isAlive()&&body.isNoAi(),
            "A live passive native lease must exist inside the owned sanctuary at actual disconnect");
        insideCheckpoint=p.getData(PrivateSanctuary.RETURN).copy();insidePosition=p.position();disconnectedPlayer=p;
        check(p.getData(PrivateSystemVault.DATA).equals(vaultSaved),"Original vault custody remains unchanged before inside save");
        SanctuaryRejoinObserver.arm(p,plot,insideCheckpoint,insidePosition);
        EVIDENCE.put("inside_disconnect",true);scene="";
    }
    static void disconnected(){
        var mc=Minecraft.getInstance();check(mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null
            &&body!=null&&body.isRemoved()&&!SanctuaryCombatPractice.active(disconnectedPlayer),
            "Actual transport close and integrated-server stop retire the exact live lease");
        EVIDENCE.put("inside_logout_cleanup",true);
    }
    static boolean insideRejoined(ServerPlayer p){
        disposable(p);if(!PrivateSanctuary.isSanctuary(p.level()))return false;
        var saved=p.getServer().overworld().getDataStorage().get(new SavedData.Factory<>(SanctuaryLedger::new,SanctuaryLedger::load,null),SanctuaryLedger.NAME);
        var room=new AABB(plot.x()-12,60,plot.z()-12,plot.x()+13,70,plot.z()+13);
        check(p!=disconnectedPlayer&&p.getUUID().equals(owner)&&p.position().distanceToSqr(insidePosition)<1
            &&p.hasData(PrivateSanctuary.RETURN)&&p.getData(PrivateSanctuary.RETURN).equals(insideCheckpoint)
            &&saved!=null&&saved.healthy()&&saved.plot(owner).filter(plot::equals).isPresent(),
            "Actual inside login restores the exact owner, saved location, plot and original return checkpoint");
        check(!SanctuaryCombatPractice.active(p)&&SanctuaryCombatPractice.report(p).isEmpty()
            &&p.serverLevel().getEntity(targetId)==null
            &&p.serverLevel().getEntitiesOfClass(Mob.class,room,e->e.getPersistentData().getBoolean(SanctuaryCombatPractice.TARGET_TAG)).isEmpty(),
            "Actual reopened sanctuary cannot resume or deserialize the disconnected simulation");
        check(p.hasData(PrivateSystemVault.DATA)&&p.getData(PrivateSystemVault.DATA).equals(vaultSaved)&&inventorySerialCount(p)==0,
            "The second actual world reopen preserves the exact original private vault stack without inventory duplication");
        EVIDENCE.put("inside_rejoin",true);EVIDENCE.put("inside_checkpoint_retained",true);
        EVIDENCE.put("inside_no_resumed_simulation",true);EVIDENCE.put("vault_inside_rejoin",true);
        body=null;targetId=null;scene="sanctuary_inside_rejoined";sceneFrames=0;clientLayout=false;return true;
    }
    static void rejoinedVault(ServerPlayer p){
        check(p.containerMenu instanceof ChestMenu&&ItemStack.matches(p.containerMenu.getSlot(0).getItem(),vaultOriginal)
            &&inventorySerialCount(p)==0,"The original stack reaches a new real native menu after both world reopen cycles");
        EVIDENCE.put("vault_rejoined_sha256",stackHash(p.containerMenu.getSlot(0).getItem(),p.registryAccess()));
    }
    static boolean withdrawnVault(ServerPlayer p){
        if(!(p.containerMenu instanceof ChestMenu menu)||!menu.getSlot(0).getItem().isEmpty())return false;
        check(inventorySerialCount(p)==1&&p.getData(PrivateSystemVault.DATA).getList("items",net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty(),
            "Actual client withdrawal persists an empty vault and exactly one inventory original");
        var returned=p.getInventory().items.stream().filter(SanctuaryClientProbe::hasVaultSerial).findFirst().orElseThrow();
        check(ItemStack.matches(returned,vaultOriginal),"Native transfer retains all original wear, name and custom components");
        EVIDENCE.put("vault_withdrawn_sha256",stackHash(returned,p.registryAccess()));
        EVIDENCE.put("vault_withdrawn_inventory_count",1);EVIDENCE.put("vault_withdrawn_storage_count",0);
        EVIDENCE.put("vault_withdrawn",true);return true;
    }
    static void removeVaultFixture(ServerPlayer p){
        check(p.containerMenu==p.inventoryMenu&&inventorySerialCount(p)==1,"Only the verified original fixture can be retired after native menu close");
        for(int slot=0;slot<p.getInventory().items.size();slot++)if(hasVaultSerial(p.getInventory().getItem(slot)))
            p.getInventory().setItem(slot,ItemStack.EMPTY);
        p.inventoryMenu.broadcastChanges();
    }
}
