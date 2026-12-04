package com.huntersandgates.test;

import com.huntersandgates.phone.*;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPhoneGameTests {
    private static final String BATCH="society_phone";
    private static void bind(GameTestHelper helper,TestHunters actor){
        var phone=new ItemStack(PhoneItems.SMARTPHONE.get());
        actor.player.setItemSlot(EquipmentSlot.MAINHAND,phone);
        helper.assertTrue(!SmartphoneItem.ownedBy(phone,actor.player),"A blank device starts without ownership");
        phone.getItem().use(actor.player.level(),actor.player,InteractionHand.MAIN_HAND);
        helper.assertTrue(SmartphoneItem.ownedBy(actor.player.getMainHandItem(),actor.player),"First actual held-item use binds the authenticated actor");
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void phoneBidsAndCollectsRealNativeGoldExactlyOnce(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;
        var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();
        try(var seller=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper);var outsider=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);
            seller.state().golds=1000;buyer.state().golds=1000;outsider.state().golds=1000;
            var sword=new ItemStack(Items.DIAMOND_SWORD);sword.setDamageValue(23);
            sword.set(DataComponents.CUSTOM_NAME,Component.literal("Phone escrow original"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,sword.copy());
            var opened=CommerceService.openAuction(seller.player,data,services.commerce(),100,2);
            helper.assertTrue(opened.ok()&&seller.player.getMainHandItem().isEmpty(),"Native auction holds the original stack");
            bind(helper,buyer);
            var view=PhoneMarketService.open(buyer.player,services);
            helper.assertTrue(view.available()&&view.token()!=null&&view.rows().size()==1
                    &&view.rows().getFirst().debit()==100,"Phone offers the exact native minimum and debit");
            var request=new PhoneNetwork.MarketRequest(view.token(),0,PhoneMarket.Action.BID_MINIMUM);
            var denied=PhoneMarketService.act(outsider.player,request);
            helper.assertTrue(!denied.market().available()&&PlayerGuildFunds.balance(outsider.player)==1000,
                    "Another real player cannot spend using the buyer's token");
            var bid=PhoneMarketService.act(buyer.player,request);
            var lot=services.commerce().lot(opened.id());
            helper.assertTrue(bid.market().available()&&lot.bid==100&&lot.bidder.equals(CommerceState.Owner.player(buyer.player.getUUID()))
                    &&PlayerGuildFunds.balance(buyer.player)==900,"Phone bids once against the actual native wallet and escrow");
            helper.assertTrue(!PhoneMarketService.act(buyer.player,request).market().available()&&lot.bid==100
                    &&PlayerGuildFunds.balance(buyer.player)==900,"Replay returns a denial without debiting");
            helper.assertTrue(ItemStack.matches(sword,ItemStack.parseOptional(server.registryAccess(),lot.stack)),
                    "The exact original sword remains in native escrow");
            helper.assertTrue(CommerceService.bid(outsider.player,data,services.commerce(),opened.id(),120).ok(),
                    "Real native outbid creates an actual refund");
            var bank=PhoneBankService.open(buyer.player,services);
            helper.assertTrue(bank.wallet()==900&&bank.pending()==100&&bank.token()!=null,"Bank distinguishes native spendable funds from refund escrow");
            helper.assertTrue(!PhoneBankService.collect(outsider.player,bank.token()).available()
                    &&PlayerGuildFunds.balance(outsider.player)==880,"Foreign token cannot collect somebody else's proceeds");
            helper.assertTrue(PlayerGuildFunds.spend(buyer.player,1),"Native spend makes the quoted balance stale");
            var stale=PhoneBankService.collect(buyer.player,bank.token());
            helper.assertTrue(stale.available()&&stale.pending()==100&&PlayerGuildFunds.balance(buyer.player)==899,
                    "Changed wallet refuses the old quote without consuming the refund");
            bank=PhoneBankService.open(buyer.player,services);
            var paid=PhoneBankService.collect(buyer.player,bank.token());
            helper.assertTrue(paid.pending()==0&&paid.wallet()==999&&services.commerce().payments().isEmpty(),
                    "Collection removes the existing native payable and restores its exact amount once");
            helper.assertTrue(!PhoneBankService.collect(buyer.player,bank.token()).available()&&PlayerGuildFunds.balance(buyer.player)==999,
                    "Replayed collection cannot create extra gold");
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void heldStackListingAndCustomBidUseNativeEscrow(GameTestHelper helper){
        var server=helper.getLevel().getServer();var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();
        try(var seller=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);
            seller.state().golds=500;buyer.state().golds=500;
            bind(helper,seller);
            seller.player.setItemSlot(EquipmentSlot.OFFHAND,seller.player.getMainHandItem().copy());
            var sword=new ItemStack(Items.DIAMOND_SWORD);sword.setDamageValue(19);
            sword.set(DataComponents.CUSTOM_NAME,Component.literal("Exact offhand listing"));
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,sword.copy());
            var view=PhoneMarketService.open(seller.player,services);
            helper.assertTrue(view.rows().size()==2&&view.rows().getFirst().action()==PhoneMarket.Action.OPEN_AUCTION
                    &&view.rows().get(1).action()==PhoneMarket.Action.OPEN_FIXED_PRICE,"Owned offhand phone offers auction and fixed-price review of the exact eligible stack");
            var request=new PhoneNetwork.MarketRequest(view.token(),0,PhoneMarket.Action.OPEN_AUCTION,100,3);
            seller.player.getMainHandItem().setDamageValue(20);
            PhoneMarketService.act(seller.player,request);
            helper.assertTrue(services.commerce().lots().isEmpty()&&seller.player.getMainHandItem().getDamageValue()==20,"Changing the original held item invalidates the listing");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,sword.copy());
            view=PhoneMarketService.open(seller.player,services);
            request=new PhoneNetwork.MarketRequest(view.token(),0,PhoneMarket.Action.OPEN_AUCTION,100,3);
            PhoneMarketService.act(seller.player,request);
            helper.assertTrue(services.commerce().lots().size()==1&&seller.player.getMainHandItem().isEmpty(),"Native auction consumes the exact original stack");
            var lot=services.commerce().lots().getFirst();
            helper.assertTrue(ItemStack.matches(sword,ItemStack.parseOptional(server.registryAccess(),lot.stack))&&lot.reserve==100
                    &&lot.endsCycle-lot.openedCycle==3,"Native escrow preserves original components, reserve and duration");
            bind(helper,buyer);var bids=PhoneMarketService.open(buyer.player,services);
            PhoneMarketService.act(buyer.player,new PhoneNetwork.MarketRequest(bids.token(),0,PhoneMarket.Action.BID_CUSTOM,150,0));
            helper.assertTrue(lot.bid==150&&PlayerGuildFunds.balance(buyer.player)==350&&PlayerGuildFunds.balance(seller.player)==500,
                    "Custom bid funds the actual native auction, without early payout or a second wallet");
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void phoneFixedPriceListingPaysSellerOnceAndPreservesOriginalAcrossReload(GameTestHelper helper){
        var server=helper.getLevel().getServer();var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();
        try(var seller=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper);var rival=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);
            seller.state().golds=100;buyer.state().golds=500;rival.state().golds=500;
            bind(helper,seller);seller.player.setItemSlot(EquipmentSlot.OFFHAND,seller.player.getMainHandItem().copy());
            var sword=new ItemStack(Items.DIAMOND_SWORD);sword.setDamageValue(47);
            sword.set(DataComponents.CUSTOM_NAME,Component.literal("Original fixed-price equipment"));
            sword.enchant(server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),3);
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,sword.copy());
            var listing=PhoneMarketService.open(seller.player,services);
            int index=-1;for(int i=0;i<listing.rows().size();i++)if(listing.rows().get(i).action()==PhoneMarket.Action.OPEN_FIXED_PRICE)index=i;
            helper.assertTrue(index>=0&&listing.token()!=null,"Fixed-price review uses the actual offhand phone and held item");
            var open=new PhoneNetwork.MarketRequest(listing.token(),index,PhoneMarket.Action.OPEN_FIXED_PRICE,175,3);
            PhoneMarketService.act(seller.player,open);
            helper.assertTrue(services.commerce().lots().size()==1&&seller.player.getMainHandItem().isEmpty()
                    &&PlayerGuildFunds.balance(seller.player)==100,"Listing moves the one original item, not money");
            var lot=services.commerce().lots().getFirst();
            var restored=CommerceState.fromTag(services.commerce().toTag());
            helper.assertTrue(restored.lot(lot.id).status==CommerceState.LotStatus.FIXED_PRICE
                    &&restored.lot(lot.id).reserve==175&&restored.lot(lot.id).stack.equals(lot.stack),"Native commerce NBT preserves the exact open listing");
            helper.assertTrue(!CommerceService.bid(buyer.player,data,services.commerce(),lot.id,175).ok()
                    &&!CommerceService.buyFixedPrice(buyer.player,data,services.commerce(),lot.id,174).ok()
                    &&!CommerceService.buyFixedPrice(seller.player,data,services.commerce(),lot.id,175).ok()
                    &&PlayerGuildFunds.balance(buyer.player)==500,"Auction bid, altered price and self-purchase are refused");
            bind(helper,buyer);bind(helper,rival);
            var first=PhoneMarketService.open(buyer.player,services);var second=PhoneMarketService.open(rival.player,services);
            helper.assertTrue(first.rows().getFirst().action()==PhoneMarket.Action.BUY_FIXED_PRICE&&first.rows().getFirst().reserve()==175,
                    "Buyer sees the exact total asking price");
            helper.assertTrue(first.rows().getFirst().details().contains("Grade: UNGRADED · Rarity: UNCLASSIFIED · Type: UNCLASSIFIED")
                &&first.rows().getFirst().details().contains("Durability: "+(sword.getMaxDamage()-sword.getDamageValue())+"/"+sword.getMaxDamage())
                &&PhoneMarket.matchingRows(first,PhoneMarket.Category.FIXED_PRICE,"grade:ungraded").equals(java.util.List.of(0))
                &&PhoneMarket.matchingRows(first,PhoneMarket.Category.FIXED_PRICE,"grade:god").isEmpty(),
                "Phone projects exact native original and filter preserves quote index");
            var preview=first.rows().getFirst().preview();
            helper.assertTrue(preview.rarity().name().equals(sword.getRarity().name())
                    &&preview.enchantments().equals(List.of(new PhoneMarket.EnchantmentLine("minecraft:sharpness",3,false)))
                    &&!preview.partial(),"The original enchanted item supplies actual native rarity and exact enchantment level");
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
            try{
                var reply=new PhoneNetwork.MarketReply(first.token(),first,PhoneBank.unavailable("No bank quote"));
                PhoneNetwork.MarketReply.CODEC.encode(wire,reply);
                helper.assertTrue(reply.equals(PhoneNetwork.MarketReply.CODEC.decode(wire))&&wire.readableBytes()==0,
                        "The bounded real item preview survives the actual market packet codec");
            }finally{wire.release();}
            var buy=new PhoneNetwork.MarketRequest(first.token(),0,PhoneMarket.Action.BUY_FIXED_PRICE);
            PhoneMarketService.act(buyer.player,buy);
            PhoneMarketService.act(rival.player,new PhoneNetwork.MarketRequest(second.token(),0,PhoneMarket.Action.BUY_FIXED_PRICE));
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))&&lot.status==CommerceState.LotStatus.STORED
                    &&PlayerGuildFunds.balance(buyer.player)==325&&PlayerGuildFunds.balance(rival.player)==500
                    &&services.commerce().payments().size()==1&&services.commerce().payments().getFirst().amount==175,
                    "Competing stale buyer cannot obtain a second item or create a second payable");
            helper.assertTrue(!PhoneMarketService.act(buyer.player,buy).market().available(),"Consumed purchase token cannot replay");
            var saved=CommerceState.fromTag(services.commerce().toTag());
            helper.assertTrue(saved.lot(lot.id).owner.equals(lot.owner)&&saved.lot(lot.id).stack.equals(lot.stack)
                    &&saved.payments().getFirst().owner.equals(CommerceState.Owner.player(seller.player.getUUID())),
                    "Native save retains original buyer ownership and funded seller proceeds");
            helper.assertTrue(CommerceService.claimLot(buyer.player,data,services.commerce(),lot.id).ok()
                    &&!CommerceService.claimLot(buyer.player,data,services.commerce(),lot.id).ok(),"One exact item can be claimed");
            boolean original=false;for(int i=0;i<buyer.player.getInventory().getContainerSize();i++)
                if(ItemStack.matches(sword,buyer.player.getInventory().getItem(i)))original=true;
            helper.assertTrue(original,"Claim retains original custom name and wear");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,data,services.commerce()).ok()
                    &&!CommerceService.claimProceeds(seller.player,data,services.commerce()).ok()
                    &&PlayerGuildFunds.balance(seller.player)+PlayerGuildFunds.balance(buyer.player)+PlayerGuildFunds.balance(rival.player)==1100,
                    "Native payment collection conserves total gold and cannot replay");
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void offlinePhoneTransferUsesRegisteredNativeEscrow(GameTestHelper helper){
        var server=helper.getLevel().getServer();var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;
        var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();
        try(var owner=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);
            owner.state().golds=1000;other.state().golds=100;
            var id=other.player.getUUID();long day=Math.max(0,data.getSimulationCycle());
            helper.assertTrue(server.getPlayerList().getPlayer(id)==null,"Fixture recipient is outside the online player list");
            var countries=com.huntersandgates.country.CountryServer.data(server);
            helper.assertTrue(countries.healthy(),"Native country records are healthy");
            var citizen=countries.state().enroll(id,true,"",0,0,false,null,day);
            countries.setDirty();
            data.getOrCreatePlayerProfile(id);
            services.civic().observe(id,true,"Offline phone recipient",citizen.nationality(),"E",CivicState.LicenseStatus.ACTIVE,day);
            bind(helper,owner);
            var view=PhoneFinanceService.open(owner.player);
            int index=offlineTransferIndex(view);
            helper.assertTrue(index>=0&&view.token()!=null,"Previously registered offline account has a real funded transfer quote");
            var stale=new PhoneNetwork.FinanceRequest(view.token(),index,PhoneFinance.Action.TRANSFER,200);
            services.civic().conceal(id,true);
            PhoneFinanceService.act(owner.player,stale);
            helper.assertTrue(PlayerGuildFunds.balance(owner.player)==1000&&services.commerce().payments().isEmpty()
                    &&offlineTransferIndex(PhoneFinanceService.open(owner.player))<0,
                    "Concealment invalidates the issued quote and removes the offline recipient");
            services.civic().conceal(id,false);
            view=PhoneFinanceService.open(owner.player);index=offlineTransferIndex(view);
            helper.assertTrue(index>=0&&view.token()!=null,"Disclosed native account can be selected again");
            var request=new PhoneNetwork.FinanceRequest(view.token(),index,PhoneFinance.Action.TRANSFER,200);
            helper.assertTrue(!PhoneFinanceService.act(other.player,request).finance().available(),"Foreign actor cannot use an offline quote");
            PhoneFinanceService.act(owner.player,request);
            helper.assertTrue(PlayerGuildFunds.balance(owner.player)==800&&PlayerGuildFunds.balance(other.player)==100
                    &&services.commerce().payments().size()==1,"Transfer funds escrow without mutating the offline wallet");
            helper.assertTrue(!PhoneFinanceService.act(owner.player,request).finance().available()
                    &&PlayerGuildFunds.balance(owner.player)==800,"Replaying the quote cannot fund a second transfer");
            helper.assertTrue(!CommerceService.claimProceeds(owner.player,data,services.commerce()).ok(),"Sender cannot collect the recipient payment");
            helper.assertTrue(CommerceService.claimProceeds(other.player,data,services.commerce()).ok()
                    &&PlayerGuildFunds.balance(other.player)==300&&services.commerce().payments().isEmpty(),"Recipient alone collects the exact funded gold");
            helper.assertTrue(!CommerceService.queueOfflinePlayerTransfer(owner.player,java.util.UUID.randomUUID(),data,services.commerce(),1).ok()
                    &&PlayerGuildFunds.balance(owner.player)==800,"Unknown identities cannot receive a new funded transfer");
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }

    private static int offlineTransferIndex(PhoneFinance.View view){
        for(int i=0;i<view.rows().size();i++){
            var row=view.rows().get(i);
            if(row.action()==PhoneFinance.Action.TRANSFER&&row.title().equals("Send to Offline phone recipient")
                    &&row.detail().startsWith("Offline registered player"))return i;
        }
        return -1;
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void currencyCandidateReadOnlyNeverChangesNativeWallet(GameTestHelper helper)throws Exception{
        try(var player=TestHunters.unawakened(helper)){
            player.state().golds=1234;
            var initial=PhoneCurrencyService.snapshot(player.player);
            if(!net.neoforged.fml.ModList.get().isLoaded("lightmanscurrency")){
                helper.assertTrue(initial.status()==PhoneCurrency.Status.NOT_INSTALLED&&initial.holdings().isEmpty(),
                        "Optional currency absence is explicit without linking external classes");
            }else{
                helper.assertTrue(initial.status()==PhoneCurrency.Status.READ_ONLY,
                        "The exact installed candidate must resolve its real public money viewer: "+initial.status());
                var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("lightmanscurrency","coin_copper");
                var coin=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
                helper.assertTrue(coin!=Items.AIR,"The pinned LC candidate exposes its registered copper coin");
                // LC 2.3.0.6 reads the equipped wallet, not loose inventory coins.
                // Fixture-only setup via the exact installed mod; production never mutates it.
                var walletItem=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("lightmanscurrency","wallet_copper"));
                helper.assertTrue(walletItem!=Items.AIR,"The pinned candidate exposes its actual copper wallet");
                var loader=PhoneCurrencyService.class.getClassLoader();
                Class<?> handler=Class.forName("io.github.lightman314.lightmanscurrency.common.attachments.WalletHandler",true,loader);
                Object wallet=handler.getMethod("get",net.minecraft.world.entity.LivingEntity.class).invoke(null,player.player);
                var get=handler.getMethod("getWallet");var set=handler.getMethod("setWallet",ItemStack.class);
                ItemStack original=((ItemStack)get.invoke(wallet)).copy();
                try{
                    set.invoke(wallet,new ItemStack(walletItem));
                    ItemStack remainder=(ItemStack)handler.getMethod("PickupCoins",ItemStack.class).invoke(wallet,new ItemStack(coin,11));
                    helper.assertTrue(remainder.isEmpty(),"The native equipped wallet accepts the fixture's eleven coins");
                    ItemStack before=((ItemStack)get.invoke(wallet)).copy();
                    var after=PhoneCurrencyService.snapshot(player.player);
                    helper.assertTrue(after.status()==PhoneCurrency.Status.READ_ONLY&&!after.holdings().isEmpty()
                                    &&after.holdings().stream().anyMatch(v->v.units()>=11)
                                    &&ItemStack.isSameItemSameComponents(before,(ItemStack)get.invoke(wallet)),
                            "Actual equipped LC wallet holdings are visible without changing the native wallet");
                }finally{set.invoke(wallet,original);}
            }
            helper.assertTrue(PlayerGuildFunds.balance(player.player)==1234,"Optional money projection cannot mint or debit native gold");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void savingsAndTransfersConserveNativeGold(GameTestHelper helper){
        var server=helper.getLevel().getServer();var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();
        try(var owner=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);
            owner.state().golds=1000;other.state().golds=100;
            bind(helper,owner);
            var view=PhoneFinanceService.open(owner.player);
            int deposit=-1;for(int i=0;i<view.rows().size();i++)if(view.rows().get(i).action()==PhoneFinance.Action.DEPOSIT)deposit=i;
            helper.assertTrue(deposit>=0&&view.token()!=null&&view.savingsAvailable(),"Actual native wallet can reserve principal");
            var request=new PhoneNetwork.FinanceRequest(view.token(),deposit,PhoneFinance.Action.DEPOSIT,400);
            helper.assertTrue(!PhoneFinanceService.act(other.player,request).finance().available(),"Another actor cannot use the account quote");
            var deposited=PhoneFinanceService.act(owner.player,request).finance();
            helper.assertTrue(deposited.wallet()==600&&deposited.savings()==400&&PlayerGuildFunds.balance(owner.player)==600,
                    "A deposit debits the original native wallet and stores the same principal");
            helper.assertTrue(!PhoneFinanceService.act(owner.player,request).finance().available(),"Replay cannot debit a second time");
            view=PhoneFinanceService.open(owner.player);
            int withdraw=-1;for(int i=0;i<view.rows().size();i++)if(view.rows().get(i).action()==PhoneFinance.Action.WITHDRAW)withdraw=i;
            var withdrawn=PhoneFinanceService.act(owner.player,new PhoneNetwork.FinanceRequest(view.token(),withdraw,PhoneFinance.Action.WITHDRAW,150)).finance();
            helper.assertTrue(withdrawn.wallet()==750&&withdrawn.savings()==250,"Withdrawal returns reserved principal to the same native wallet");
            var paid=CommerceService.queuePlayerTransfer(owner.player,other.player,data,services.commerce(),200);
            helper.assertTrue(paid.ok()&&PlayerGuildFunds.balance(owner.player)==550&&PlayerGuildFunds.balance(other.player)==100
                    &&services.commerce().payments().size()==1,"Funded native transfer reserves exactly its amount for the recipient");
            helper.assertTrue(!CommerceService.claimProceeds(owner.player,data,services.commerce()).ok(),"Sender cannot collect recipient escrow");
            helper.assertTrue(CommerceService.claimProceeds(other.player,data,services.commerce()).ok()
                    &&PlayerGuildFunds.balance(other.player)==300&&services.commerce().payments().isEmpty(),"Recipient receives the same native gold once");
            helper.assertTrue(PlayerGuildFunds.balance(owner.player)+PlayerGuildFunds.balance(other.player)
                    +withdrawn.savings()==1100&&owner.player.getData(PhoneProfiles.SAVINGS).equals("1:"+owner.player.getUUID()+":250"),
                    "Wallets and persisted reserved savings conserve the original total");
            // Exercise corruption through the same authenticated request as the client, not a private mutator.
            var valid=PhoneFinanceService.open(owner.player);
            int staleDeposit=-1;
            for(int i=0;i<valid.rows().size();i++)if(valid.rows().get(i).action()==PhoneFinance.Action.DEPOSIT)staleDeposit=i;
            helper.assertTrue(staleDeposit>=0&&valid.token()!=null,"A valid saved account offers a deposit");
            String corrupt="2:"+owner.player.getUUID()+":250";owner.player.setData(PhoneProfiles.SAVINGS,corrupt);
            PhoneFinanceService.act(owner.player,new PhoneNetwork.FinanceRequest(valid.token(),staleDeposit,PhoneFinance.Action.DEPOSIT,1));
            var blocked=PhoneFinanceService.open(owner.player);
            helper.assertTrue(!blocked.savingsAvailable()
                    &&blocked.rows().stream().noneMatch(r->r.action()==PhoneFinance.Action.DEPOSIT||r.action()==PhoneFinance.Action.WITHDRAW)
                    &&owner.player.getData(PhoneProfiles.SAVINGS).equals(corrupt)&&PlayerGuildFunds.balance(owner.player)==550,
                    "Unknown saved schema preserves the original data and denies both directions");
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void phonePreferencesAreOwnerBoundAndPreserveUnknownData(GameTestHelper helper){
        try(var owner=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)){
            bind(helper,owner);
            var view=PhonePreferencesService.open(owner.player);
            helper.assertTrue(view.available()&&view.token()!=null&&!view.settings().master()&&!view.settings().sharesMana(),
                    "Default owner phone keeps alerts and mana disclosure off");
            var request=new PhoneNetwork.PreferencesRequest(view.token(),true,PhonePreferences.GATES|PhonePreferences.SHARE_MANA);
            helper.assertTrue(!PhonePreferencesService.apply(other.player,request).preferences().available(),"Another actor cannot alter this phone's settings");
            var result=PhonePreferencesService.apply(owner.player,request).preferences();
            helper.assertTrue(result.available()&&result.settings().notification(PhonePreferences.GATES)
                    &&!result.settings().notification(PhonePreferences.MESSAGES)&&result.settings().sharesMana()
                    &&owner.player.getData(PhoneProfiles.PREFERENCES)==(PhonePreferences.GATES|PhonePreferences.SHARE_MANA),
                    "Selected categories and explicit disclosure are saved on the actual player");
            helper.assertTrue(!PhonePreferencesService.apply(owner.player,request).preferences().available(),"One-use preferences request cannot replay");
            owner.player.setData(PhoneProfiles.PREFERENCES,128);
            helper.assertTrue(!PhonePreferencesService.open(owner.player).available()&&owner.player.getData(PhoneProfiles.PREFERENCES)==128,
                    "Unknown preference schema fails closed without replacing saved data");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void passportUsesCurrentRegisteredCitizenAndActualHolder(GameTestHelper helper){
        try(var actor=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)){
            var saved=com.huntersandgates.country.CountryServer.data(helper.getLevel().getServer());
            helper.assertTrue(saved.healthy(),"Country record is available");
            var c=saved.state().enroll(actor.player.getUUID(),true,"",0,0,false,null,0);saved.setDirty();
            var card=new ItemStack(PhoneItems.PASSPORT.get());var tag=new net.minecraft.nbt.CompoundTag();
            tag.putInt("credential_schema",1);tag.putUUID("holder",actor.player.getUUID());tag.putString("credential_target","country/"+c.nationality());
            card.set(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(tag));
            actor.player.getInventory().setItem(5,card.copy());other.player.getInventory().setItem(5,card.copy());
            helper.assertTrue(PhoneCredentialService.carriesPassport(actor.player)&&!PhoneCredentialService.carriesPassport(other.player),
                    "Current passport authenticates only its actual citizen, not a copied physical item");
            actor.player.getInventory().setItem(5,ItemStack.EMPTY);
            helper.assertTrue(!PhoneCredentialService.carriesPassport(actor.player),"The actual passport must still be carried at boarding");
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void phoneCredentialCannotOverrideForeignOrSuspendedLicense(GameTestHelper helper){
        var server=helper.getLevel().getServer();var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();
        try(var owner=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);
            long day=Math.max(0,data.getSimulationCycle());
            services.civic().observe(owner.player.getUUID(),true,"Phone test owner",0,"B",CivicState.LicenseStatus.ACTIVE,day);
            services.civic().observe(other.player.getUUID(),true,"Concealed test identity",0,"S",CivicState.LicenseStatus.ACTIVE,day);
            services.civic().conceal(other.player.getUUID(),true);
            bind(helper,owner);
            var view=PhoneCredentialService.open(owner.player);
            int index=-1;for(int i=0;i<view.rows().size();i++)if(view.rows().get(i).kind()==PhoneCredentials.Kind.HUNTER_LICENSE)index=i;
            helper.assertTrue(index>=0&&view.token()!=null&&!view.toString().contains("Concealed test identity"),
                    "Credential view contains only the actor's own identity");
            var request=new PhoneNetwork.CredentialRequest(view.token(),index);
            helper.assertTrue(!PhoneCredentialService.issue(other.player,request).credentials().available(),
                    "A foreign device token is rejected before issuance");
            var issued=PhoneCredentialService.issue(owner.player,request);
            helper.assertTrue(issued.credentials().message().startsWith("Issued"),"Real inventory receives the native-linked item");
            ItemStack card=ItemStack.EMPTY;
            int count=0;
            for(int i=0;i<owner.player.getInventory().getContainerSize();i++){
                var stack=owner.player.getInventory().getItem(i);
                if(stack.is(PhoneItems.HUNTER_LICENSE.get())){card=stack;count+=stack.getCount();}
            }
            helper.assertTrue(count==1&&PhoneCredentialService.inspect(owner.player,PhoneCredentials.Kind.HUNTER_LICENSE,card).startsWith("Verified:"),
                    "Issued card verifies against current civic license");
            helper.assertTrue(com.huntersandgates.immersion.ImmersionItems.HUNTER_LICENSE.get()==PhoneItems.HUNTER_LICENSE.get()
                &&owner.player.getUUID().equals(com.huntersandgates.immersion.HunterLicenseCard.holder(card)),
                "Association and phone resolve the same actual registered card and holder");
            var legacy=card.copy();var legacyTag=new net.minecraft.nbt.CompoundTag();
            legacyTag.putUUID("huntersgates_license_holder",owner.player.getUUID());
            legacy.set(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(legacyTag));
            helper.assertTrue(owner.player.getUUID().equals(com.huntersandgates.immersion.HunterLicenseCard.holder(legacy))
                &&PhoneCredentialService.inspect(owner.player,PhoneCredentials.Kind.HUNTER_LICENSE,legacy).startsWith("Verified:"),
                "Original legacy card remains a native identity selector, never a new licence grant");
            var conflicting=card.copy();var bad=conflicting.getOrDefault(DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
            bad.putUUID("huntersgates_license_holder",other.player.getUUID());
            conflicting.set(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(bad));
            helper.assertTrue(com.huntersandgates.immersion.HunterLicenseCard.holder(conflicting)==null
                &&!PhoneCredentialService.inspect(owner.player,PhoneCredentials.Kind.HUNTER_LICENSE,conflicting).startsWith("Verified:"),
                "Ambiguous original/new holder metadata cannot authenticate");
            helper.assertTrue(!PhoneCredentialService.inspect(other.player,PhoneCredentials.Kind.HUNTER_LICENSE,card).startsWith("Verified:"),
                    "A copied or stolen card cannot authenticate another holder");
            helper.assertTrue(!PhoneCredentialService.issue(owner.player,request).credentials().available(),"Issuance token is single-use");
            services.civic().observe(owner.player.getUUID(),true,"Phone test owner",0,"B",CivicState.LicenseStatus.SUSPENDED,day+1);
            helper.assertTrue(!PhoneCredentialService.inspect(owner.player,PhoneCredentials.Kind.HUNTER_LICENSE,card).startsWith("Verified:"),
                    "The same physical item immediately loses validity after native suspension");
            var screen=PhoneSociety.open(owner.player);
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
            try{
                PhoneNetwork.Open.CODEC.encode(wire,screen);
                helper.assertTrue(screen.equals(PhoneNetwork.Open.CODEC.decode(wire))&&wire.readableBytes()==0,
                        "Actual server projection round-trips through the complete phone codec");
            }finally{wire.release();}
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }
}
