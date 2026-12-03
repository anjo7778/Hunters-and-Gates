package com.huntersandgates.test;

import com.huntersandgates.endgame.PrivateMaterialResearch;
import com.huntersandgates.endgame.PrivateSystemArchive;
import com.huntersandgates.endgame.SystemArchiveLedger;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.MaterialAssay;
import com.huntersandgates.equipment.NativeRefiningCommission;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native recipe, original inventory, paid specialist work and existing archive custody. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMaterialResearchGameTests {
    @GameTest(template="empty",batch="native_material_research",timeoutTicks=160)
    public static void paidMaterialAssayConsumesOriginalsAndArchivesOnceAfterNativeWork(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCommerceGameTests.Fixture(h);var archive=new ArchiveFixture(f.server);
            var customer=TestHunters.awakened(h);var stranger=TestHunters.awakened(h)){
            customer.state().Player=true;stranger.state().Player=true;customer.state().golds=1_000_000;
            var smith=f.hunter("Material assay specialist",50);smith.professionalReputation=100;
            h.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual native specialist career");
            var recipe=NativeRefiningCommission.recipeId(GateDepositPlan.Metal.MITHRIL);
            var raw=BuiltInRegistries.ITEM.get(ResourceLocation.parse(GateDepositPlan.Metal.MITHRIL.rawId()));
            var ingot=BuiltInRegistries.ITEM.get(recipe);
            var untouched=marked(new ItemStack(raw,4),"Unselected original control");
            var sample=marked(new ItemStack(raw,3),"Held original assay sample");
            var fuel=marked(new ItemStack(Items.COAL,2),"Original assay fuel");
            customer.player.getInventory().setItem(0,untouched.copy());customer.player.getInventory().selected=4;
            customer.player.getInventory().setItem(4,sample.copy());
            long gold=PlayerGuildFunds.balance(customer.player);
            h.assertTrue(!CommerceService.commissionAssay(customer.player,f.data,f.state,smith.hunterId,recipe).ok()
                &&PlayerGuildFunds.balance(customer.player)==gold&&f.state.orders().isEmpty(),"No coal: no debit, reservation or discovery");
            customer.player.getInventory().setItem(1,fuel.copy());
            var before=f.state.toTag();
            var quote=CommerceService.quoteAssay(customer.player,f.data,f.state,smith.hunterId,recipe);
            h.assertTrue(quote.available()&&quote.fee()>0&&quote.days()>0&&before.equals(f.state.toTag())
                &&ItemStack.matches(sample,customer.player.getMainHandItem())&&PlayerGuildFunds.balance(customer.player)==gold,
                "The exact held sample quote is read-only");
            customer.state().Player=false;
            h.assertTrue(!CommerceService.commissionAssay(customer.player,f.data,f.state,smith.hunterId,recipe).ok()
                &&before.equals(f.state.toTag())&&PlayerGuildFunds.balance(customer.player)==gold,"Locked native System cannot start private research");
            customer.state().Player=true;
            h.assertTrue(!CommerceService.commissionAssay(customer.player,f.data,CommerceState.fromTag(before),smith.hunterId,recipe).ok(),
                "A copied commerce object cannot own a paid assay");
            var placed=CommerceService.commissionAssay(customer.player,f.data,f.state,smith.hunterId,recipe);
            h.assertTrue(placed.ok(),"Actual paid material assay accepted: "+placed.message());
            var state=f.state;var order=state.order(placed.id());
            h.assertTrue(order.assay!=null&&order.assay.recipe().equals(recipe.toString())
                &&ItemStack.matches(untouched,customer.player.getInventory().getItem(0))
                &&ItemStack.matches(sample.copyWithCount(2),customer.player.getInventory().getItem(4))
                &&ItemStack.matches(fuel.copyWithCount(1),customer.player.getInventory().getItem(1))
                &&ItemStack.matches(sample.copyWithCount(1),ItemStack.parseOptional(f.server.registryAccess(),order.inputs.getFirst()))
                &&PlayerGuildFunds.balance(customer.player)==gold-quote.fee(),"Exactly one selected original, one coal and native labor fee enter escrow");
            h.assertTrue(!CommerceService.commissionAssay(customer.player,f.data,state,smith.hunterId,recipe).ok()
                &&!CommerceService.claimOrder(customer.player,f.data,state,order.id).ok()
                &&!CommerceService.claimOrder(stranger.player,f.data,state,order.id).ok()
                &&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().isEmpty(),"Pending/foreign/uncompleted work cannot create or replay discovery");
            var pending=state.toTag();var duplicate=pending.copy();var rows=duplicate.getList("orders",Tag.TAG_COMPOUND);
            var duplicated=rows.getCompound(0).copy();duplicated.putUUID("id",UUID.randomUUID());rows.add(duplicated);
            boolean rejected=false;try{CommerceState.fromTag(duplicate);}catch(IllegalArgumentException expected){rejected=true;}
            h.assertTrue(rejected,"Duplicate saved reservations for the same player and recipe are quarantinable");
            state=reload(f,state);order=state.order(placed.id());
            h.assertTrue(order.assay!=null&&order.status==CommerceState.OrderStatus.WORKING,"Original paid assay survives native compressed save/reload");
            complete(f,state,order);
            h.assertTrue(order.status==CommerceState.OrderStatus.READY&&order.completedWork==order.requiredWork
                &&smith.marketGold==50+order.fee&&smith.xp==0&&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().isEmpty(),
                "Only real completed specialist work earns labor; no early discovery or combat XP");
            var inventory=customer.player.getInventory().items.stream().map(ItemStack::copy).toList();
            for(int i=0;i<inventory.size();i++)if(customer.player.getInventory().getItem(i).isEmpty())
                customer.player.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
            h.assertTrue(!CommerceService.claimOrder(customer.player,f.data,state,order.id).ok()
                &&order.status==CommerceState.OrderStatus.READY&&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().isEmpty(),
                "A full inventory preserves output and creates no premature archive receipt");
            for(int i=0;i<inventory.size();i++)customer.player.getInventory().setItem(i,inventory.get(i));
            var invalid=archive.ledger.save(new CompoundTag(),f.server.registryAccess());invalid.putInt("schema",99);
            archive.install(SystemArchiveLedger.load(invalid,f.server.registryAccess()));
            h.assertTrue(!CommerceService.claimOrder(customer.player,f.data,state,order.id).ok()&&order.outputs.size()==1
                &&order.status==CommerceState.OrderStatus.READY&&PlayerGuildFunds.balance(customer.player)==gold-quote.fee(),
                "An incompatible private archive cannot consume completed output or charge again");
            archive.install(archive.ledger);
            Files.createDirectory(archive.path);
            h.assertTrue(!CommerceService.claimOrder(customer.player,f.data,state,order.id).ok()
                &&order.status==CommerceState.OrderStatus.READY&&order.outputs.size()==1&&customer.player.getInventory().countItem(ingot)==0,
                "A real host-file checkpoint failure retains the completed original in escrow");
            var first=PrivateSystemArchive.ownResearch(customer.player).orElseThrow().getFirst();
            var nativeDisk=NbtIo.readCompressed(archive.nativePath,NbtAccounter.unlimitedHeap());
            var durable=CommerceState.fromTag(nativeDisk.getCompound("data")
                .getCompound(com.huntersandgates.society.SocietyServicesStorage.TAG_KEY).getCompound("commerce"));
            h.assertTrue(durable.order(order.id).status==CommerceState.OrderStatus.READY
                &&durable.order(order.id).lastWorkCycle==order.lastWorkCycle&&durable.order(order.id).assay.equals(order.assay),
                "The actual native Society file already owns this exact completed work before archive publication");
            state=install(f,durable);order=state.order(placed.id());
            Files.delete(archive.path);
            var manager=f.server.getRecipeManager();var recipes=List.copyOf(manager.getRecipes());
            try{
                manager.replaceRecipes(recipes.stream().filter(r->!r.id().equals(recipe)).toList());
                h.assertTrue(CommerceService.claimOrder(customer.player,f.data,state,order.id).ok(),
                    "Already completed native work remains collectible after a later recipe removal");
            }finally{manager.replaceRecipes(recipes);}
            h.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&customer.player.getInventory().countItem(ingot)==1
                &&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().equals(List.of(first))
                &&PrivateSystemArchive.ownResearch(stranger.player).orElseThrow().isEmpty()
                &&PlayerGuildFunds.balance(customer.player)==gold-quote.fee(),"One original output, one private receipt, no repeated fee or foreign disclosure");
            var disk=NbtIo.readCompressed(archive.path,NbtAccounter.unlimitedHeap());
            var saved=SystemArchiveLedger.load(disk.getCompound("data"),f.server.registryAccess());archive.install(saved);
            state=reload(f,state);
            h.assertTrue(saved.healthy()&&!saved.isDirty()&&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().equals(List.of(first))
                &&!CommerceService.claimOrder(customer.player,f.data,state,placed.id()).ok()
                &&!CommerceService.commissionAssay(customer.player,f.data,state,smith.hunterId,recipe).ok()
                &&customer.player.getInventory().countItem(ingot)==1,"Actual native archive file plus order reload deny duplicate discovery, charge and output");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="native_material_research",timeoutTicks=160)
    public static void unfundedCancelledAndInvalidRecipeAssaysPreserveOriginalCustody(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyCommerceGameTests.Fixture(h);var archive=new ArchiveFixture(f.server);var customer=TestHunters.awakened(h)){
            customer.state().Player=true;customer.state().golds=0;
            var smith=f.hunter("Partial assay specialist",50);smith.professionalReputation=0;
            h.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual native blacksmith");
            var recipe=NativeRefiningCommission.recipeId(GateDepositPlan.Metal.ARGENTITE);
            var raw=marked(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(GateDepositPlan.Metal.ARGENTITE.rawId()))),"Cancelled exact sample");
            var coal=marked(new ItemStack(Items.COAL),"Cancelled exact coal");
            customer.player.getInventory().setItem(0,raw.copy());customer.player.getInventory().setItem(1,coal.copy());
            h.assertTrue(!CommerceService.commissionAssay(customer.player,f.data,f.state,smith.hunterId,recipe).ok()
                &&f.state.orders().isEmpty()&&ItemStack.matches(raw,customer.player.getMainHandItem())
                &&ItemStack.matches(coal,customer.player.getInventory().getItem(1)),"Unfunded research retains both original component-bearing inputs");
            customer.state().golds=1_000_000;
            var accepted=CommerceService.commissionAssay(customer.player,f.data,f.state,smith.hunterId,recipe);
            h.assertTrue(accepted.ok(),"Funded native assay accepted");var order=f.state.order(accepted.id());
            h.assertTrue(order.requiredWork>1,"The actual inexperienced specialist requires multiple work days");
            for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            h.assertTrue(order.completedWork==1&&order.status==CommerceState.OrderStatus.WORKING,"One actual specialist work day completed");
            var manager=f.server.getRecipeManager();var recipes=List.copyOf(manager.getRecipes());
            try{
                manager.replaceRecipes(recipes.stream().filter(r->!r.id().equals(recipe)).toList());
                for(long day=f.cycle+2;day<=f.cycle+order.requiredWork+2;day++)
                    for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,f.state,day,8);
                h.assertTrue(order.completedWork==order.requiredWork-1&&order.status==CommerceState.OrderStatus.WORKING
                    &&order.inputs.size()==2&&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().isEmpty(),
                    "Elapsed days cannot complete an unavailable native recipe or consume its reserved originals");
                long earned=order.fee*order.completedWork/order.requiredWork;
                h.assertTrue(CommerceService.cancelOrder(customer.player,f.data,f.state,order.id).ok(),"Existing cancellation stops uncompleted work");
                customer.state().Player=false;
                var broken=archive.ledger.save(new CompoundTag(),f.server.registryAccess());broken.putInt("schema",99);
                archive.install(SystemArchiveLedger.load(broken,f.server.registryAccess()));
                h.assertTrue(CommerceService.claimOrder(customer.player,f.data,f.state,order.id).ok()
                    &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                    &&ItemStack.matches(raw,customer.player.getInventory().getItem(0))
                    &&ItemStack.matches(coal,customer.player.getInventory().getItem(1))
                    &&PlayerGuildFunds.balance(customer.player)==1_000_000-earned,
                    "Locked System and unreadable archive cannot prevent original return and unused-labor refund");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+order.requiredWork+3,8);
                h.assertTrue(smith.marketGold==50+earned&&smith.xp==0,"Only completed work is paid; cancellation creates no native combat XP");
            }finally{manager.replaceRecipes(recipes);archive.install(archive.ledger);customer.state().Player=true;}
            h.assertTrue(PrivateSystemArchive.ownResearch(customer.player).orElseThrow().isEmpty(),"Cancelled research creates no discovery");
            var ordinary=CommerceService.commissionRecipe(customer.player,f.data,f.state,smith.hunterId,recipe);
            h.assertTrue(ordinary.ok(),"Original ordinary refining service remains available");
            var legacy=f.state.order(ordinary.id());complete(f,f.state,legacy);
            h.assertTrue(legacy.assay==null&&CommerceService.claimOrder(customer.player,f.data,f.state,legacy.id).ok()
                &&PrivateSystemArchive.ownResearch(customer.player).orElseThrow().isEmpty(),"Ordinary paid refining cannot silently become private research");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="native_material_research",timeoutTicks=60)
    public static void privateResearchArchiveMigratesClearsAndQuarantinesDuplicateOrForeignReceipts(GameTestHelper h)throws Exception{
        var registries=h.getLevel().registryAccess();var owner=UUID.randomUUID();
        var legacy=new CompoundTag();legacy.putInt("schema",1);var rows=new ListTag();var clear=new CompoundTag();
        clear.putUUID("owner",owner);clear.putUUID("instance",UUID.randomUUID());clear.putString("dungeon","huntersgates:fixture");
        clear.putString("dimension","huntersgates:fixture_dimension");clear.putInt("level",30);clear.putInt("encounters",3);
        clear.putInt("bosses",1);clear.putLong("observed_at",100);rows.add(clear);legacy.put("entries",rows);
        var migrated=SystemArchiveLedger.load(legacy,registries);var tag=migrated.save(new CompoundTag(),registries);
        h.assertTrue(migrated.healthy()&&!migrated.isDirty()&&tag.getInt("schema")==2
            &&tag.getList("entries",Tag.TAG_COMPOUND).equals(rows)&&tag.getList("research",Tag.TAG_COMPOUND).isEmpty(),
            "Legacy native clear history migrates exactly with no invented discoveries");
        var append=SystemArchiveLedger.class.getDeclaredMethod("appendResearch",UUID.class,MaterialAssay.Discovery.class);append.setAccessible(true);
        var discovery=new MaterialAssay.Discovery(UUID.randomUUID(),UUID.randomUUID(),new MaterialAssay(GateDepositPlan.Metal.MITHRIL,20),50,2,22,100);
        h.assertTrue((Boolean)append.invoke(migrated,owner,discovery)&&!(Boolean)append.invoke(migrated,owner,discovery),"One owner/recipe/order receipt only");
        tag=migrated.save(new CompoundTag(),registries);
        var original=tag.copy();var output=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,output);
        var roundTrip=SystemArchiveLedger.load(NbtIo.readCompressed(new ByteArrayInputStream(output.toByteArray()),NbtAccounter.unlimitedHeap()),registries);
        h.assertTrue(roundTrip.healthy()&&tag.equals(roundTrip.save(new CompoundTag(),registries)),"Real compressed NBT preserves both original archive domains");
        for(String fault:List.of("same_recipe","foreign_order","missing_fee","future")){
            var corrupt=original.copy();var studies=corrupt.getList("research",Tag.TAG_COMPOUND);
            if(fault.equals("future"))corrupt.putInt("schema",3);
            else if(fault.equals("missing_fee"))studies.getCompound(0).remove("fee");
            else{
                var extra=studies.getCompound(0).copy();
                if(fault.equals("same_recipe"))extra.putUUID("order",UUID.randomUUID());
                else{extra.putUUID("owner",UUID.randomUUID());extra.putString("metal","ADAMANTITE");}
                studies.add(extra);
            }
            var blocked=SystemArchiveLedger.load(corrupt,registries);
            h.assertTrue(!blocked.healthy()&&corrupt.equals(blocked.save(new CompoundTag(),registries)),"Invalid research is retained intact: "+fault);
        }
        h.succeed();
    }

    private static ItemStack marked(ItemStack stack,String name){stack.set(DataComponents.CUSTOM_NAME,Component.literal(name));return stack;}
    private static void complete(NativeSocietyCommerceGameTests.Fixture f,CommerceState state,CommerceState.Order order){
        long start=order.lastWorkCycle;
        for(long day=start+1;day<=start+order.requiredWork;day++)
            for(int i=0;i<16;i++)CommerceService.advance(f.server,f.data,state,day,8);
    }
    private static CommerceState reload(NativeSocietyCommerceGameTests.Fixture f,CommerceState state)throws Exception{
        var output=new ByteArrayOutputStream();NbtIo.writeCompressed(state.toTag(),output);
        var restored=CommerceState.fromTag(NbtIo.readCompressed(new ByteArrayInputStream(output.toByteArray()),NbtAccounter.unlimitedHeap()));
        return install(f,restored);
    }
    private static CommerceState install(NativeSocietyCommerceGameTests.Fixture f,CommerceState restored){
        var services=SocietyServices.state(f.server);
        f.carrier.hg$setServices(new SocietyServicesState(services.life(),restored,services.civic(),services.policyRevision(),services.cityLife(),services.transport()));
        return restored;
    }
    private static final class ArchiveFixture implements AutoCloseable {
        final MinecraftServer server;final Path path,nativePath;final byte[] previousBytes,previousNativeBytes;final SystemArchiveLedger previous;
        final SystemArchiveLedger ledger=new SystemArchiveLedger();
        ArchiveFixture(MinecraftServer server)throws Exception{
            this.server=server;path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(SystemArchiveLedger.NAME+".dat");
            previous=server.overworld().getDataStorage().get(new SavedData.Factory<>(SystemArchiveLedger::new,SystemArchiveLedger::load,null),SystemArchiveLedger.NAME);
            previousBytes=Files.exists(path)?Files.readAllBytes(path):null;Files.deleteIfExists(path);install(ledger);
            var nativeData=SocietyServices.nativeData(server);
            var storage=(com.huntersandgates.society.mixin.WorkshopDataStorageAccessor)(Object)server.overworld().getDataStorage();
            var names=storage.huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==nativeData).map(java.util.Map.Entry::getKey).toList();
            if(names.size()!=1)throw new IllegalStateException("Ambiguous actual native Society save identity");
            nativePath=storage.huntersgates$dataFile(names.getFirst()).toPath();
            previousNativeBytes=Files.exists(nativePath)?Files.readAllBytes(nativePath):null;
            nativeData.setDirty();nativeData.save(nativePath.toFile(),server.registryAccess());
            if(nativeData.isDirty()||!Files.isRegularFile(nativePath))throw new IllegalStateException("Actual native initial checkpoint failed");
        }
        void install(SystemArchiveLedger value){server.overworld().getDataStorage().set(SystemArchiveLedger.NAME,value);}
        @Override public void close()throws Exception{
            Files.deleteIfExists(path);if(previousBytes!=null)Files.write(path,previousBytes);install(previous);
            Files.deleteIfExists(nativePath);if(previousNativeBytes!=null)Files.write(nativePath,previousNativeBytes);
        }
    }
}
