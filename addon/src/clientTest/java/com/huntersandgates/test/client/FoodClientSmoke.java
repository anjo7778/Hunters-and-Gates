package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.food.FoodItems;
import com.huntersandgates.food.FoodNetwork;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.client.FoodShopScreen;
import com.huntersandgates.food.compat.FoodCompatibility;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.currency.WorldCreditsSavedData;
import com.huntersandgates.currency.WorldCurrencyConfig;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.ModList;

/** Actual isolated client, native world-creation controls, physical stores, server quote and paid purchase. */
public final class FoodClientSmoke {
    private static final String WORLD="hunters-gates-food-smoke",DISTRICT="food_render";
    private final Minecraft mc=Minecraft.getInstance();
    private final Path output;
    private final Queue<Step> steps=new ArrayDeque<>();
    private final List<String> checks=new ArrayList<>();
    private final List<String> currencyChoices=new ArrayList<>(),currencyLabels=new ArrayList<>();
    private final Map<String,Object> captures=new LinkedHashMap<>(),evidence=new LinkedHashMap<>();
    private final Map<String,Object> currencyCreation=new LinkedHashMap<>();
    private final long started=System.nanoTime();
    private Step current;
    private long stepStarted;
    private int tick,frames,lastGuiFrame=-1;
    private boolean finished,creating,reloading,inTick;
    private UUID playerId;
    private String folder=WORLD,capture;
    private Path createdWorld;
    private int currencyClicks;
    private int captureAfter;
    private volatile FoodDistrictPlan plan;
    private volatile long worldCreditsBefore,worldCreditsAfter;
    private volatile double systemGoldBefore;
    private WorldMoneyClientWitness money;
    private volatile int breadBefore,breadAfter;
    private int selectedPrice;
    private String selectedItem;
    private long savedFoodMoney;

    public FoodClientSmoke(){
        if(!Boolean.getBoolean("huntersgates.foodSmoke"))throw new IllegalStateException("Food client test requires its isolated profile");
        output=mc.gameDirectory.toPath().resolve("food-evidence");
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e)->{if(mc.screen==null)mc.mouseHandler.releaseMouse();});
        schedule();report("running",null);
    }
    private void schedule(){
        waitFor("title screen ready",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
        action("open native food world creation",()->{
            mc.options.pauseOnLostFocus=false;mc.options.guiScale().set(2);mc.options.renderDistance().set(8);mc.options.simulationDistance().set(8);
            mc.options.framerateLimit().set(30);mc.options.enableVsync().set(false);mc.options.setCameraType(CameraType.FIRST_PERSON);
            CreateWorldScreen.openFresh(mc,new TitleScreen());
        });
        waitFor("native creation screen loaded",()->mc.screen instanceof CreateWorldScreen);
        action("configure disposable flat fixture",()->{
            var state=((CreateWorldScreen)mc.screen).getUiState();state.setName(WORLD);folder=state.getTargetFolder();
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);state.setDifficulty(Difficulty.NORMAL);state.setAllowCommands(true);
            state.setSeed("4192026");state.setGenerateStructures(false);state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            state.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            state.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            state.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,null);
        });
        action("open actual Hunters and Gates tab",()->click("Hunters & Gates"));
        action("verify default relaxed hunger and isolated disabled food economy",()->{
            require(widget("Hunger: Relaxed")!=null,"New world must default to relaxed hunger");
            require(widget("Food economy: Disabled")!=null,"Food must remain explicitly opt-in on this isolated feature");
            currencyCreation.put("screen",mc.screen.getClass().getName());
            recordCurrencyChoice("CREDITS",creditsChoiceLabel());
        });
        action("select Classic Gold through the native money control",()->{
            click(creditsChoiceLabel());currencyClicks++;
            recordCurrencyChoice("CLASSIC_GOLD","Money: Classic Gold");
        });
        capture("01-world-creation-food-options");
        action("select Credits through the native money control",()->{
            click("Money: Classic Gold");currencyClicks++;
            recordCurrencyChoice("CREDITS",creditsChoiceLabel());
        });
        action("enable food with native control",()->click("Food economy: Disabled"));
        for(String label:List.of("Relaxed","Normal","Realistic","Disabled"))action("cycle native hunger mode "+label,()->click("Hunger: "+label));
        action("restore recommended relaxed hunger",()->require(widget("Hunger: Relaxed")!=null,"The four modes must cycle back to relaxed"));
        capture("02-relaxed-food-world-selected");
        action("create actual disposable food world",()->{
            createdWorld=mc.getLevelSource().getLevelPath(folder).toAbsolutePath().normalize();
            boolean absent=Files.notExists(createdWorld);
            require(absent,"Currency selection must create a fresh disposable world, never replace a saved authority");
            currencyCreation.put("world_folder",folder);currencyCreation.put("world_absent_before_create",absent);
            creating=true;click(Component.translatable("selectWorld.create").getString());
        });
        waitFor("food world joins",this::joined);
        action("retain native owner identity",()->{creating=false;playerId=mc.player.getUUID();});
        serverAction("verify native new-world currency selection before fixture funding",this::attestCurrencyCreation);
        serverAction("verify exact-world food selection and prepare clear test district",p->{
            attestRuntime(p);
            var data=FoodRuntime.data(p.server);require(data.healthy()&&data.settings().enabled()&&data.settings().hunger()==FoodSettings.Hunger.RELAXED,
                    "The actual created world must consume its enabled/relaxed draft");
            p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
            p.teleportTo(p.serverLevel(),-8.5,160,-8.5,0,10);p.serverLevel().setDayTime(6000);
            // Explicit disposable fixture preparation: the production builder never force-loads these chunks.
            for(int x=-1;x<=6;x++)for(int z=-1;z<=7;z++)p.serverLevel().getChunk(x,z);
            String result=FoodRuntime.commission(p,DISTRICT);require(result.startsWith("Food district queued:"),result);
            evidence.put("creation_settings",Map.of("enabled",true,"hunger","RELAXED"));
        });
        serverAwait("bounded physical district construction completes",p->{
            var data=FoodRuntime.data(p.server);
            var district=data.districts().stream().filter(d->d.id.equals(DISTRICT)).findFirst().orElse(null);
            if(district==null||!district.commissioned)return false;
            plan=district.plan();require(plan.sites().size()==19,"All nineteen physical business/production types must be present");
            for(var site:plan.sites())require(FoodDistrictBuilder.ready(p.serverLevel(),site),"Physical station missing: "+site.kind());
            evidence.put("physical_sites",plan.sites().stream().map(FoodDistrictPlan.Site::kind).toList());
            evidence.put("placed_blocks",plan.placements().size());return true;
        });
        serverAction("frame the real convenience store and six registered Hunter meal icons",p->{
            var site=site(FoodEconomy.BusinessKind.CONVENIENCE_STORE);
            for(int i=0;i<9;i++)p.getInventory().setItem(i,ItemStack.EMPTY);
            int slot=0;for(var meal:FoodItems.MEALS.entrySet()){
                var stack=new ItemStack(meal.getValue().get());require(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(meal.getKey()),"Native meal item registration mismatch");
                p.getInventory().setItem(slot++,stack);
            }
            p.getInventory().selected=6;p.containerMenu.broadcastChanges();
            // The previous row occupies the straight-on camera location. Frame from outside the left
            // service lane and synchronize orientation in the actual teleport packet sent to this client.
            p.teleportTo(p.serverLevel(),site.floorOrigin().getX()-10.5,site.floorOrigin().getY()+3,
                    site.floorOrigin().getZ()-10.5,-52,8);
            p.getAbilities().flying=true;p.onUpdateAbilities();
        });
        waitTicks("allow actual store and items to render",60);
        capture("03-convenience-store-six-hunter-meals");
        serverAction("frame the functional restaurant tables and kitchen",p->{
            var site=site(FoodEconomy.BusinessKind.KOREAN_RESTAURANT);
            p.teleportTo(p.serverLevel(),site.floorOrigin().getX()+2.5,site.floorOrigin().getY()+1,site.floorOrigin().getZ()+2.5,-35,12);
            p.getAbilities().flying=false;p.onUpdateAbilities();
        });
        waitTicks("allow dining room rendering",30);capture("04-restaurant-tables-kitchen-menu");
        serverAwait("paid convenience-store staff arrive through native navigation",p->{
            var saved=FoodRuntime.data(p.server);var business=saved.economy().business(site(FoodEconomy.BusinessKind.CONVENIENCE_STORE).id());
            var gate=new FoodRuntime.NativeGate(p.server,saved);
            return gate.workAllowed(business)&&business.workers().stream().anyMatch(w->w.onDuty()
                    &&w.role()==FoodEconomy.WorkerRole.CLERK&&gate.canWork(w));
        });
        serverAction("open real funded convenience-store quote",p->{
            var site=site(FoodEconomy.BusinessKind.CONVENIENCE_STORE);
            p.teleportTo(p.serverLevel(),site.counter().getX()+.5,site.counter().getY(),site.counter().getZ()+.5,0,5);
            money=new WorldMoneyClientWitness(p,evidence);systemGoldBefore=money.systemGold(p);
            require(WorldCredits.add(p,1000),"The explicit fixture grant must fund public Credits");
            worldCreditsBefore=money.balance(p);evidence.put("world_credits_before",worldCreditsBefore);breadBefore=count(p,Items.BREAD);
            require(FoodRuntime.open(p,site.id(),""),"Connected nearby player must receive an authenticated native stock menu");
        });
        waitFor("server menu reaches actual client screen",()->mc.screen instanceof FoodShopScreen);
        action("check live menu Credits stock and non-pausing behavior",()->{
            var shop=shop();require(shop.wallet()==worldCreditsBefore&&!shop.rows().isEmpty(),"Menu must show the actual Credits account and finite rows");
            require(!mc.screen.isPauseScreen(),"Food purchases must not pause the independent economy");
            require(shop.rows().stream().allMatch(r->BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(r.item()))),"Menus may only reference installed registered items");
        });
        capture("05-live-convenience-menu");
        action("buy one serving through the rendered native buy button",()->{
            var menu=shop();
            // The first visible affordable row is exercised through the same button a player clicks.
            int index=-1;for(int i=0;i<Math.min(3,menu.rows().size());i++)if(menu.rows().get(i).stock()>0&&menu.rows().get(i).price()<=menu.wallet()){index=i;break;}
            require(index>=0,"Fixture menu needs a finite affordable serving");
            var row=menu.rows().get(index);selectedPrice=row.price();selectedItem=row.item();
            click("Buy · "+selectedPrice);
        });
        serverAwait("paid menu purchase settles in Credits and preserves private System Gold",p->{
            worldCreditsAfter=money.balance(p);
            if(worldCreditsAfter==worldCreditsBefore)return false;
            require(worldCreditsAfter==worldCreditsBefore-selectedPrice,"A native buy must charge exactly its server-quoted price once");
            var item=BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(selectedItem));
            require(count(p,item)>=1,"A real registered item stack must reach the actual player inventory");
            breadAfter=count(p,Items.BREAD);
            evidence.put("purchase",Map.of("item",selectedItem,"price",selectedPrice,"currency","Credits",
                    "world_credits_before",worldCreditsBefore,"world_credits_after",worldCreditsAfter,
                    "system_gold_before",systemGoldBefore,"system_gold_after",money.systemGold(p),"native_item_count",count(p,item)));
            return true;
        });
        waitTicks("updated receipt and stock render after the native recipe toast",110);capture("06-paid-menu-receipt");
        action("close actual food shop",()->click("Done"));
        serverAction("record physical store and funds before actual save",p->{
            require(money.balance(p)==worldCreditsAfter,"The saved public account retains the exact paid Credits balance");
            var data=FoodRuntime.data(p.server);savedFoodMoney=data.economy().totalMoney();data.setDirty();
            evidence.put("meal_items",FoodItems.MEALS.keySet().stream().toList());
        });
        action("save and disconnect actual food world",()->{reloading=true;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("food world fully disconnects",()->mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null);
        action("reopen original saved food world",()->mc.createWorldOpenFlows().openWorld(folder,()->fail(new IllegalStateException("Food world reopen cancelled"))));
        waitFor("original saved food world rejoins",this::joined);
        serverAction("verify district Credits private System Gold and purchased item after rejoin",p->{
            var data=FoodRuntime.data(p.server);require(data.healthy()&&data.settings().enabled()&&data.settings().hunger()==FoodSettings.Hunger.RELAXED,"Saved hunger selection must survive rejoin");
            require(data.districts().size()==1&&data.districts().getFirst().commissioned&&data.districts().getFirst().fingerprint.equals(plan.fingerprint()),"The same exact district must remain commissioned without a second founding grant");
            require(money.balance(p)==worldCreditsAfter,"The Credits purchase balance must survive actual disconnect/rejoin");
            money.afterRejoin(p);
            String backend=WorldCredits.data(p.server).ledger().backend().id();
            require(backend.equals(evidence.get("currency_backend")),"The selected Credits backend must survive the actual world save/rejoin");
            evidence.put("currency_backend_after_rejoin",backend);
            boolean sameWorld=createdWorld.equals(p.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize());
            boolean sameOwner=playerId.equals(p.getUUID())&&playerId.equals(p.server.getSingleplayerProfile().getId());
            String configuration=WorldCurrencyConfig.BACKEND.get();
            require(sameWorld&&sameOwner&&configuration.equals(currencyCreation.get("configuration"))
                    &&backend.equals(currencyCreation.get("authority_before_funding")),
                    "Reopening the same owner and world must preserve the authority selected before any fixture grant");
            currencyCreation.put("same_world_after_rejoin",sameWorld);currencyCreation.put("same_owner_after_rejoin",sameOwner);
            currencyCreation.put("configuration_after_rejoin",configuration);currencyCreation.put("authority_after_rejoin",backend);
            require(count(p,BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(selectedItem)))>=1,"The delivered item must survive actual player save");
            require(FoodDistrictBuilder.ready(p.serverLevel(),site(FoodEconomy.BusinessKind.CONVENIENCE_STORE)),"The same physical shop must survive rejoin");
            evidence.put("actual_save_rejoin",true);evidence.put("food_money_at_save",savedFoodMoney);evidence.put("food_money_after_rejoin",data.economy().totalMoney());
            // Inspect the saved interior after all persistence assertions; the purchase counter
            // leaves the player's camera directly against the back of its standing menu sign.
            var store=site(FoodEconomy.BusinessKind.CONVENIENCE_STORE);
            p.teleportTo(p.serverLevel(),store.floorOrigin().getX()+2.5,store.floorOrigin().getY()+1,
                    store.floorOrigin().getZ()+2.5,-35,12);
            p.getAbilities().flying=false;p.onUpdateAbilities();
        });
        waitTicks("rejoined store renders",20);capture("07-same-store-after-save-rejoin");
    }
    private FoodDistrictPlan.Site site(FoodEconomy.BusinessKind kind){return plan.site(FoodEconomy.businessId(DISTRICT,kind));}
    private String creditsChoiceLabel(){return ModList.get().isLoaded("lightmanscurrency")?"Money: Credits (bank)":"Money: Credits";}
    private void recordCurrencyChoice(String choice,String label){
        require(mc.screen instanceof CreateWorldScreen,"Money must be selected on the actual native creation screen");
        currencyLabels.add(widget(label).getMessage().getString());currencyChoices.add(choice);
    }
    private void attestCurrencyCreation(ServerPlayer player){
        require(currencyChoices.equals(List.of("CREDITS","CLASSIC_GOLD","CREDITS"))&&currencyClicks==2,
                "The real native money button must select Classic Gold and then Credits before creation");
        boolean exactWorld=createdWorld.equals(player.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize());
        var owner=player.server.getSingleplayerProfile();
        require(exactWorld&&owner!=null&&playerId.equals(owner.getId())&&playerId.equals(player.getUUID()),
                "The confirmed currency draft must belong to this exact new world and local owner");
        String expected=Boolean.getBoolean("huntersgates.currencyRuntime")?"lightmanscurrency":"builtin";
        String configuration=WorldCurrencyConfig.BACKEND.get();
        require(expected.equals("lightmanscurrency")?configuration.equals("preserve")
                        :configuration.equals("preserve")||configuration.equals("builtin"),
                "The bank client must prove native creation under preserve; a forced bank config would mask a broken selector");
        // Read the marker installed by the production creation hook. This fixture never installs,
        // clears or changes an authority, and this assertion precedes commissioning or wallet grants.
        var factory=new SavedData.Factory<WorldCreditsSavedData>(WorldCreditsSavedData::unreadableFile,WorldCreditsSavedData::load,null);
        var saved=player.server.overworld().getDataStorage().get(factory,WorldCreditsSavedData.NAME);
        require(saved!=null&&saved.healthy(),"Native creation must establish its currency marker before the fixture reads a wallet");
        var ledger=saved.ledger();String backend=ledger.backend().id();
        require(backend.equals(expected)&&saved.usable(WorldCurrencyConfig.configuredFor(ledger.backend())),
                "The selected native Credits choice must already own the newly created world's payments");
        require(ledger.revision()==0&&ledger.accounts().isEmpty()&&ledger.receipts().isEmpty(),
                "The new authority must start empty, without imported legacy balances or pending payments");
        require(WorldCredits.available(player)&&WorldCredits.usesCredits(player),"The selected public Credits authority must be usable");
        long initialBalance=WorldCredits.balance(player);
        require(initialBalance==0,"The selected public account must be empty before any explicit fixture funding");
        currencyCreation.put("choice_sequence",List.copyOf(currencyChoices));currencyCreation.put("label_sequence",List.copyOf(currencyLabels));
        currencyCreation.put("native_selector_clicks",currencyClicks);currencyCreation.put("exact_world_path",exactWorld);
        currencyCreation.put("owner_uuid",playerId.toString());currencyCreation.put("server_owner_uuid",owner.getId().toString());
        currencyCreation.put("configuration",configuration);currencyCreation.put("unselected_backend",WorldCurrencyConfig.selected().id());
        currencyCreation.put("authority_before_funding",backend);currencyCreation.put("authority_marker_present_before_funding",saved!=null);
        currencyCreation.put("public_balance_before_funding",initialBalance);currencyCreation.put("ledger_revision_before_funding",ledger.revision());
        currencyCreation.put("ledger_accounts_before_funding",ledger.accounts().size());currencyCreation.put("ledger_receipts_before_funding",ledger.receipts().size());
        evidence.put("currency_creation",currencyCreation);
    }
    private void attestRuntime(ServerPlayer player){
        String backend=WorldCredits.data(player.server).ledger().backend().id();
        String expected=Boolean.getBoolean("huntersgates.currencyRuntime")?"lightmanscurrency":"builtin";
        require(backend.equals(expected),"The actual new world must select the requested Credits backend: "+expected);
        String currencyVersion=ModList.get().getModContainerById("lightmanscurrency")
                .map(mod->mod.getModInfo().getVersion().toString()).orElse("");
        require(!expected.equals("lightmanscurrency")||currencyVersion.equals(com.huntersandgates.currency.compat.LightmanCredits.VERSION),
                "The currency client must load the exact supported Lightman's Currency release");
        evidence.put("currency_backend",backend);evidence.put("lightmanscurrency_version",currencyVersion);
        require(Boolean.getBoolean("huntersgates.foodRuntime"),"The food client must attest the actual nine-artifact optional fixture");
        var report=NativeFoodCatalog.installed();var mods=new LinkedHashMap<String,Object>();
        require(report.mods().size()==9&&report.mods().values().stream().allMatch(r->r.status()==FoodCompatibility.Status.READY),
                "All nine exact inspected native food artifacts must be installed and READY");
        try{
            for(var entry:report.mods().entrySet()){
                var result=entry.getValue();var path=ModList.get().getModFileById(entry.getKey()).getFile().getFilePath();
                var digest=MessageDigest.getInstance("SHA-256");
                try(var stream=Files.newInputStream(path)){
                    byte[] buffer=new byte[64*1024];int count;while((count=stream.read(buffer))!=-1)digest.update(buffer,0,count);
                }
                mods.put(entry.getKey(),Map.of("version",result.actualVersion(),"expected_version",result.expectedVersion(),
                        "status",result.status().name(),"filename",path.getFileName().toString(),"sha256",HexFormat.of().formatHex(digest.digest())));
            }
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException failure){throw new IllegalStateException("Cannot attest loaded food mod bytes",failure);}
        evidence.put("food_runtime",true);evidence.put("food_mods",Map.copyOf(mods));
    }
    private static int count(ServerPlayer p,net.minecraft.world.item.Item item){int total=0;for(ItemStack stack:p.getInventory().items)if(stack.is(item))total+=stack.getCount();return total;}
    private FoodNetwork.Shop shop(){
        try{var field=FoodShopScreen.class.getDeclaredField("shop");field.setAccessible(true);return (FoodNetwork.Shop)field.get(mc.screen);}
        catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
    }
    private boolean joined(){return mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null;}
    private void action(String name,Runnable begin){steps.add(new Step(name,begin,()->true));}
    private void waitFor(String name,BooleanSupplier done){steps.add(new Step(name,()->{},done));}
    private void waitTicks(String name,int amount){int[] until={0};steps.add(new Step(name,()->until[0]=tick+amount,()->tick>=until[0]));}
    private void serverAction(String name,Consumer<ServerPlayer> action){serverAwait(name,p->{action.accept(p);return true;});}
    private void serverAwait(String name,Function<ServerPlayer,Boolean> condition){
        class Poll implements BooleanSupplier{
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean(){
                if(pending==null){var server=mc.getSingleplayerServer();require(server!=null,"Integrated server absent");
                    pending=server.submit(()->{var p=server.getPlayerList().getPlayer(playerId);require(p!=null,"Native player absent");return condition.apply(p);});return false;}
                if(!pending.isDone())return false;boolean result=pending.join();pending=null;return result;
            }
        }
        waitFor(name,new Poll());
    }
    private void capture(String name){steps.add(new Step("capture "+name,()->{
        if(mc.level!=null)mc.gui.getChat().clearMessages(false);
        capture=name;captureAfter=frames+12;
    },()->capture==null));}
    private void render(RenderFrameEvent.Post event){
        if(finished)return;frames++;
        if(capture==null||frames<captureAfter)return;
        try{
            Files.createDirectories(output);
            String name=capture;Path file=output.resolve(name+".png");
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                require(image.getWidth()>=640&&image.getHeight()>=360,"Framebuffer is too small for visual review");
                image.writeToFile(file);
                captures.put(name,Map.of("file",file.getFileName().toString(),"width",image.getWidth(),"height",image.getHeight(),
                        "sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)))));
            }
            capture=null;report("running",null);
        }catch(Throwable error){fail(error);}
    }
    private void tick(ClientTickEvent.Post event){
        if(finished||inTick)return;inTick=true;
        try{
            tick++;if(System.nanoTime()-started>900_000_000_000L)throw new IllegalStateException("Food client smoke exceeded fifteen minutes");
            if(creating&&mc.screen instanceof ConfirmScreen screen&&(screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    ||screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))){click(Component.translatable("gui.yes").getString());return;}
            if(reloading&&mc.screen instanceof BackupConfirmScreen){click(Component.translatable("selectWorld.backupJoinSkipButton").getString());return;}
            if(dismissKnownTutorial())return;
            if(current==null){
                if(mc.screen!=null&&lastGuiFrame==frames)return;
                current=steps.poll();if(current==null){finished=true;report("passed",null);LogUtils.getLogger().info("HUNTERS_GATES_FOOD_CLIENT_PASSED: {} checks, {} captures",checks.size(),captures.size());mc.stop();return;}
                stepStarted=System.nanoTime();report("running",null);LogUtils.getLogger().info("Food client verification: {}",current.name());current.begin().run();
            }
            if(current.done().getAsBoolean()){checks.add(current.name());current=null;if(mc.screen!=null)lastGuiFrame=frames;}
            else if(System.nanoTime()-stepStarted>180_000_000_000L)throw new IllegalStateException("Food client timed out at "+current.name()+"; screen="+(mc.screen==null?"none":mc.screen.getClass().getName()));
        }catch(Throwable error){fail(error);}finally{inTick=false;}
    }
    private boolean dismissKnownTutorial(){
        if(mc.screen==null)return false;String cls=mc.screen.getClass().getName();
        boolean society=cls.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if(!society&&!cls.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen"))return false;
        var screen=mc.screen;int w=Math.min(society?560:590,screen.width-36),h=Math.min(society?300:318,screen.height-36);
        int left=(screen.width-w)/2,top=(screen.height-h)/2,bw=(w-60)/3;
        require(screen.mouseClicked(left+14+bw+8+bw/2.0,top+h-29,0)&&mc.screen!=screen,"Known native Later button must close the disposable tutorial");return true;
    }
    private AbstractWidget widget(String label){
        require(mc.screen!=null,"Missing screen for "+label);
        return widgets(mc.screen.children()).stream().filter(w->w.active&&w.visible&&w.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(()->new IllegalStateException("Missing visible native widget: "+label));
    }
    private void click(String label){
        var screen=mc.screen;AbstractWidget w=widget(label);
        require(w.getX()>=0&&w.getY()>=0&&w.getRight()<=screen.width&&w.getBottom()<=screen.height,"Native widget outside visible screen: "+label);
        double x=w.getX()+w.getWidth()/2.0,y=w.getY()+w.getHeight()/2.0;
        require(screen.mouseClicked(x,y,0),"Native screen rejected click: "+label);screen.mouseReleased(x,y,0);
        if(w instanceof TabButton tab)require(tab.isSelected(),"Native tab selection failed");
    }
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children){
        var result=new ArrayList<AbstractWidget>();for(var child:children){if(child instanceof AbstractWidget w)result.add(w);if(child instanceof ContainerEventHandler nested)result.addAll(widgets(nested.children()));}return result;
    }
    private void fail(Throwable error){
        if(finished)return;finished=true;
        try{Files.createDirectories(output);try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(output.resolve("failure-frame.png"));}}
        catch(Exception ignored){}
        report("failed",error.toString());LogUtils.getLogger().error("HUNTERS_GATES_FOOD_CLIENT_FAILED at {}",current==null?"startup":current.name(),error);mc.stop();
    }
    private void report(String status,String error){
        try{
            Files.createDirectories(output);var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",status);
            report.put("recorded_at",Instant.now().toString());report.put("source_commit",System.getProperty("huntersgates.sourceCommit",System.getenv().getOrDefault("GITHUB_SHA","local")));
            report.put("scope","Disposable native client: world-creation controls, all physical premises, original meal icons, authenticated stock menu, real Credits purchase with independent private System Gold, actual save/rejoin");
            report.put("fixture_grants","One explicit district commissioning grant; 1000 public test Credits, a nonzero private System Gold witness and six registered Hunter meal icons are test-only setup, not evidence of production");
            report.put("human_visual_acceptance","not claimed");report.put("physical_keyboard_input","not claimed");report.put("frame_count",frames);
            report.put("checks",List.copyOf(checks));report.put("captures",new LinkedHashMap<>(captures));report.put("observations",new LinkedHashMap<>(evidence));
            if(current!=null)report.put("current_step",current.name());if(error!=null)report.put("error",error);
            Files.writeString(output.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }catch(Exception errorWriting){LogUtils.getLogger().error("Unable to write food client evidence",errorWriting);}
    }
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private record Step(String name,Runnable begin,BooleanSupplier done){}
}
