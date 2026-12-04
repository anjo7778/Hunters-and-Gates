package com.huntersandgates.test;

import com.huntersandgates.society.*;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.*;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPortalGameTests {
    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 60)
    public static void publicPortalRedactsConcealedIdentityAndRejectsUnauthorizedPolicy(GameTestHelper helper) {
        var data = SocietyServices.nativeData(helper.getLevel().getServer());
        var carrier = (SocietyServicesCarrier) (Object) data;
        var previous = carrier.hg$getServices(); var quarantine = carrier.hg$getQuarantinedServices();
        var services = new SocietyServicesState();
        UUID id = UUID.randomUUID();
        var hunter = new SocietyHunterProfile(id, null, "Private portal identity", "C", "Fighter");
        hunter.marketGold = 8675309; hunter.potential = 987654;
        try (var actor = TestHunters.unawakened(helper)) {
            carrier.hg$setServices(services); carrier.hg$setQuarantinedServices(null); data.putHunterProfile(hunter);
            services.civic().observe(id, false, hunter.name, 0, "C", CivicState.LicenseStatus.ACTIVE, 0);
            services.civic().conceal(id, true);
            for (Page page : Page.values()) {
                var reply = SocietyPortal.handle(actor.player, request(0, page, "read", ""));
                helper.assertTrue(reply.healthy() && !reply.canEdit(), "Ordinary connections can read but cannot become world owners");
                String serialized = reply.toString();
                helper.assertTrue(!serialized.contains(hunter.name) && !serialized.contains(id.toString())
                        && !serialized.contains("987654") && !serialized.contains("8675309"),
                        "Public pages contain no concealed identity, hidden potential or private Hunter wallet");
                var wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
                try {
                    var packet = new SocietyNetwork.Reply(1, reply); SocietyNetwork.Reply.CODEC.encode(wire, packet);
                    helper.assertTrue(packet.equals(SocietyNetwork.Reply.CODEC.decode(wire)), "Actual portal page encodes with all action tooltips");
                } finally { wire.release(); }
            }
            for(Page page:Page.values())for(var section:com.huntersandgates.society.network.SocietyDirectory.Section.forPage(page)){
                var browsed=SocietyPortal.handle(actor.player,new SocietyNetwork.Request(2,0,page,0,"browse",section.key(),""));
                helper.assertTrue(browsed.healthy()&&!browsed.canEdit()&&!browsed.toString().contains(hunter.name)
                        &&!browsed.toString().contains(id.toString())&&!browsed.toString().contains("987654")
                        &&!browsed.toString().contains("8675309"),"Section selection cannot reveal concealed data or grant owner access");
            }
            var denied = SocietyPortal.handle(actor.player, request(0, Page.SETTINGS, "careers_toggle", "life"));
            helper.assertTrue(denied.status().equals("denied") && services.life().autonomousCareers()
                    && services.policyRevision() == 0, "Forged owner action leaves all settings untouched");
            services.advancePolicyRevision();
            var stale = SocietyPortal.handle(actor.player, request(0, Page.SETTINGS, "relations_toggle", "life"));
            helper.assertTrue(stale.status().equals("conflict") && services.life().relationshipsEnabled(),
                    "Stale choices are rejected before an action can mutate the current world");
        } finally {
            data.allHunterProfiles().remove(hunter); carrier.hg$setServices(previous); carrier.hg$setQuarantinedServices(quarantine); data.setDirty();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 40)
    public static void disclosedHunterDossierUsesOnlyPublicRegistration(GameTestHelper helper) {
        var data=SocietyServices.nativeData(helper.getLevel().getServer());
        var carrier=(SocietyServicesCarrier)(Object)data;
        var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        var services=new SocietyServicesState();UUID id=UUID.randomUUID();
        var hunter=new SocietyHunterProfile(id,null,"Dossier verification identity","B","Fighter");
        hunter.marketGold=8675309;hunter.potential=987654;
        try(var actor=TestHunters.unawakened(helper)){
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);data.putHunterProfile(hunter);
            services.civic().observe(id,false,hunter.name,0,"B",CivicState.LicenseStatus.ACTIVE,0);
            var query=new SocietyNetwork.Request(1,0,Page.HUNTERS,0,"browse","all",hunter.name);
            var reply=SocietyPortal.handle(actor.player,query);
            var row=reply.rows().stream().filter(r->r.id().equals(id.toString())).findFirst().orElseThrow();
            var published=services.civic().publicProfile(id).orElseThrow();
            helper.assertTrue(row.card() instanceof Dossier d&&d.registered()&&d.license().equals(published.license().name())
                    &&d.raids()==published.raids()&&d.rescues()==published.rescues()&&d.discoveries()==published.discoveries(),
                    "Dossier uses actual disclosed Association records");
            helper.assertTrue(!reply.toString().contains("987654")&&!reply.toString().contains("8675309"),
                    "Public dossier never includes native potential or wallet");
            helper.assertTrue(((Dossier)row.card()).presenceEntityId()==null,
                    "An offline native profile does not invent a portrait entity");
            hunter.presenceEntityId=UUID.randomUUID();
            var absent=SocietyPortal.handle(actor.player,query).rows().stream().filter(r->r.id().equals(id.toString())).findFirst().orElseThrow();
            helper.assertTrue(((Dossier)absent.card()).presenceEntityId()==null,
                    "A saved presence UUID without an actual tracked native entity is not projected");
            services.civic().conceal(id,true);
            helper.assertTrue(services.civic().publicProfile(id).isEmpty()
                    &&SocietyPortal.handle(actor.player,query).rows().stream().noneMatch(r->r.id().equals(id.toString())),
                    "Concealment removes the dossier from the public directory");
        }finally{
            data.allHunterProfiles().remove(hunter);carrier.hg$setServices(previous);
            carrier.hg$setQuarantinedServices(quarantine);data.setDirty();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 40)
    public static void quarantinedNativeServicesDenyActionsWithoutDiscardingOriginal(GameTestHelper helper) {
        var data = SocietyServices.nativeData(helper.getLevel().getServer());
        var carrier = (SocietyServicesCarrier) (Object) data;
        var previous = carrier.hg$getServices(); var old = carrier.hg$getQuarantinedServices();
        CompoundTag future = new CompoundTag(); future.putInt("schema", 999); future.putString("evidence", "retain");
        try (var actor = TestHunters.unawakened(helper)) {
            carrier.hg$setServices(null); carrier.hg$setQuarantinedServices(future.copy());
            for (Page page : Page.values()) {
                var denied = SocietyPortal.handle(actor.player, request(0, page, "auction_open", ""));
                helper.assertTrue(!denied.healthy() && denied.status().equals("unavailable") && denied.rows().isEmpty(),
                        "Unreadable native society records stop all page actions");
            }
            helper.assertTrue(carrier.hg$getServices() == null && future.equals(carrier.hg$getQuarantinedServices()),
                    "UI access neither initializes a replacement record nor mutates the preserved future data");
        } finally { carrier.hg$setServices(previous); carrier.hg$setQuarantinedServices(old); data.setDirty(); }
        helper.succeed();
    }

    private static SocietyNetwork.Request request(long revision, Page page, String verb, String target) {
        return new SocietyNetwork.Request(1, revision, page, 0, verb, target, "");
    }

    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 40)
    public static void itemMetadataRespectsNativeTooltipVisibility(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();
        var sharpness=registries.registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        var sword=new ItemStack(Items.DIAMOND_SWORD);sword.enchant(sharpness,2);
        var modifiers=net.minecraft.world.item.component.ItemAttributeModifiers.builder().add(
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_test","preview_attack"),3.25,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND).build();
        sword.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,modifiers);
        var metadata=com.huntersandgates.society.commerce.CommerceService.previewItem(sword,registries).metadata();
        helper.assertTrue(metadata.available()&&metadata.rarity().name().equals(sword.getRarity().name())
                &&metadata.enchantments().contains(net.minecraft.world.item.enchantment.Enchantment.getFullname(sharpness,2).getString())
                &&metadata.modifiers().size()==1&&metadata.modifiers().getFirst().amount()==3.25
                &&metadata.modifiers().getFirst().slot().equals("MAINHAND"),
                "Projection records actual visible enchantment, native rarity and exact component modifier");
        sword.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                sword.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).withTooltip(false));
        sword.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,modifiers.withTooltip(false));
        var hidden=com.huntersandgates.society.commerce.CommerceService.previewItem(sword,registries).metadata();
        helper.assertTrue(hidden.available()&&hidden.enchantments().isEmpty()&&hidden.modifiers().isEmpty(),
                "Hidden native component tooltips are not disclosed");
        sword.set(net.minecraft.core.component.DataComponents.HIDE_TOOLTIP,net.minecraft.util.Unit.INSTANCE);
        helper.assertTrue(!com.huntersandgates.society.commerce.CommerceService.previewItem(sword,registries).metadata().available(),
                "An entirely hidden tooltip does not disclose extended metadata");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 40)
    public static void deadConnectionsCannotConsumeSavedItemEntitlements(GameTestHelper helper) {
        var data = SocietyServices.nativeData(helper.getLevel().getServer());
        var carrier = (SocietyServicesCarrier) (Object) data;
        var previous = carrier.hg$getServices(); var quarantine = carrier.hg$getQuarantinedServices();
        try (var buyer = TestHunters.awakened(helper)) {
            var state = new SocietyServicesState(); carrier.hg$setServices(state); carrier.hg$setQuarantinedServices(null);
            var original = new ItemStack(Items.DIAMOND_SWORD); original.setDamageValue(71);
            buyer.player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
            var opened = SocietyPortal.handle(buyer.player, new SocietyNetwork.Request(1, 0, Page.MARKET, 0, "auction_open", "", "1000"));
            helper.assertTrue(opened.status().equals("applied"), "The original item enters native escrow");
            var lot = state.commerce().lots().getFirst();
            var market=opened.rows().stream().filter(row->row.id().equals(lot.id.toString())).findFirst().orElseThrow();
            helper.assertTrue(market.card() instanceof ItemPreview preview&&preview.itemId().equals("minecraft:diamond_sword")
                    &&preview.damage()==71&&preview.count()==1&&preview.maxDamage()==original.getMaxDamage()
                    &&preview.metadata().available()&&preview.metadata().rarity().name().equals(original.getRarity().name()),
                    "Public auction preview reflects the exact escrowed type, count, wear and native rarity");
            var cancelled = SocietyPortal.handle(buyer.player, request(0, Page.MARKET, "auction_cancel", lot.id.toString()));
            helper.assertTrue(cancelled.status().equals("applied") && lot.status == CommerceState.LotStatus.STORED,
                    "Cancelled auction retains one collectable item");
            try(var stranger=TestHunters.unawakened(helper)){
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.previewLot(stranger.player,state.commerce(),lot.id)==null,
                        "Private stored lot is not an item preview entitlement");
                var privateMarket=SocietyPortal.handle(stranger.player,request(0,Page.MARKET,"read",""));
                helper.assertTrue(privateMarket.rows().stream().noneMatch(row->row.id().equals(lot.id.toString())),
                        "Private warehouse items are absent from other customers' public records");
            }
            buyer.player.setHealth(0);
            var denied = SocietyPortal.handle(buyer.player, request(0, Page.MARKET, "lot_claim", lot.id.toString()));
            helper.assertTrue(denied.status().equals("denied") && lot.status == CommerceState.LotStatus.STORED
                            && buyer.player.getInventory().countItem(Items.DIAMOND_SWORD) == 0,
                    "A dead authenticated connection cannot consume escrow into its discarded inventory");
            helper.assertTrue(SocietyPortal.handle(buyer.player, request(0, Page.MARKET, "read", "")).healthy(),
                    "Dead connections can still inspect their retained records");
            buyer.player.setHealth(20);
            var claimed = SocietyPortal.handle(buyer.player, request(0, Page.MARKET, "lot_claim", lot.id.toString()));
            helper.assertTrue(claimed.status().equals("applied") && lot.status == CommerceState.LotStatus.CLAIMED
                            && buyer.player.getInventory().countItem(Items.DIAMOND_SWORD) == 1
                            && buyer.player.getInventory().items.stream().anyMatch(item -> ItemStack.matches(item, original)),
                    "A living connection later collects the exact original item once");
        } finally { carrier.hg$setServices(previous); carrier.hg$setQuarantinedServices(quarantine); data.setDirty(); }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 40)
    public static void serviceQuotesDoNotChargeUntilAcceptedAndCannotBeReplayed(GameTestHelper helper) {
        var data = SocietyServices.nativeData(helper.getLevel().getServer());
        var carrier = (SocietyServicesCarrier) (Object) data;
        var previous = carrier.hg$getServices(); var quarantine = carrier.hg$getQuarantinedServices();
        try (var buyer = TestHunters.awakened(helper); var stranger = TestHunters.awakened(helper)) {
            carrier.hg$setServices(new SocietyServicesState()); carrier.hg$setQuarantinedServices(null);
            buyer.state().golds = 1000; stranger.state().golds = 1000;
            var insurance = SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(2,0,Page.SERVICES,0,"browse","insurance",""));
            helper.assertTrue(insurance.total()==1&&insurance.rows().getFirst().id().equals("insurance"),"Insurance section contains the actual policy offer only");
            var invalidSection=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(3,0,Page.SERVICES,0,"browse","auctions",""));
            helper.assertTrue(invalidSection.status().equals("invalid")&&invalidSection.total()==1&&invalidSection.rows().getFirst().id().equals("insurance"),
                    "A section from another page is rejected without changing the current selection");
            var quoted = SocietyPortal.handle(buyer.player, request(0, Page.SERVICES, "insurance", "insurance"));
            var offer = quoted.rows().stream().filter(row -> row.actions().stream().anyMatch(a -> a.verb().equals("accept_offer"))).findFirst().orElseThrow();
            helper.assertTrue(offer.card() instanceof QuotePreview preview&&preview.gold()==350&&preview.days()==7
                            &&preview.subject()==null&&preview.offhand()==null,
                    "Quote projection exposes only real insurance terms, not the customer's inventory");
            helper.assertTrue(quoted.status().equals("applied") && offer.title().contains("350 Gold") && buyer.state().golds == 1000,
                    "Reviewing a real service exposes the exact price without spending gold");
            var filtered=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(4,0,Page.SERVICES,0,"browse","orders","no matching records"));
            helper.assertTrue(filtered.total()==1&&filtered.rows().getFirst().id().equals(offer.id())&&buyer.state().golds==1000,
                    "Pending authenticated quote survives section and text filtering without charging");
            var privateView=SocietyPortal.handle(stranger.player,new SocietyNetwork.Request(4,0,Page.SERVICES,0,"browse","orders",""));
            helper.assertTrue(privateView.rows().stream().noneMatch(row->row.id().equals(offer.id())),"Quote cannot leak to another customer");
            var impersonation = SocietyPortal.handle(stranger.player, request(0, Page.SERVICES, "accept_offer", offer.id()));
            helper.assertTrue(impersonation.status().equals("denied") && stranger.state().golds == 1000,
                    "Another connection cannot accept a customer's quote");
            var accepted = SocietyPortal.handle(buyer.player, request(0, Page.SERVICES, "accept_offer", offer.id()));
            var repeated = SocietyPortal.handle(buyer.player, request(0, Page.SERVICES, "accept_offer", offer.id()));
            helper.assertTrue(accepted.status().equals("applied") && repeated.status().equals("denied")
                            && buyer.state().golds == 650 && carrier.hg$getServices().commerce().contracts().size() == 1,
                    "One acceptance pays one quoted premium; replay never creates another charge or contract");
            var contracts=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(5,0,Page.SERVICES,0,"browse","contracts",""));
            helper.assertTrue(contracts.total()==1&&contracts.rows().getFirst().title().toLowerCase(java.util.Locale.ROOT).contains("insurance"),
                    "Paid policy appears in the customer's contract section");
            var strangerContracts=SocietyPortal.handle(stranger.player,new SocietyNetwork.Request(5,0,Page.SERVICES,0,"browse","contracts",""));
            helper.assertTrue(strangerContracts.total()==0,"Another customer's private contract is excluded");
            var market=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(6,0,Page.MARKET,0,"browse","payments",""));
            helper.assertTrue(market.total()==1&&market.rows().getFirst().id().equals("proceeds"),"Market payments have their own section");
        } finally { carrier.hg$setServices(previous); carrier.hg$setQuarantinedServices(quarantine); data.setDirty(); }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "society_portal", timeoutTicks = 40)
    public static void fixedPricePortalUsesExactWholeLotQuoteAndOriginalEscrow(GameTestHelper helper) {
        var server=helper.getLevel().getServer();
        var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;
        var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();
        try(var seller=TestHunters.awakened(helper);var buyer=TestHunters.awakened(helper)){
            var state=new SocietyServicesState();carrier.hg$setServices(state);carrier.hg$setQuarantinedServices(null);
            seller.state().golds=500;buyer.state().golds=1000;
            var original=new ItemStack(Items.DIAMOND_SWORD);original.setDamageValue(71);
            seller.player.setItemInHand(InteractionHand.MAIN_HAND,original.copy());
            var first=SocietyPortal.handle(seller.player,request(0,Page.MARKET,"read",""));
            helper.assertTrue(first.rows().stream().anyMatch(r->r.actions().stream().anyMatch(a->a.verb().equals("fixed_price_open"))),
                "Eligible original held equipment has a fixed-price action");
            var opened=SocietyPortal.handle(seller.player,new SocietyNetwork.Request(2,first.revision(),Page.MARKET,0,
                "fixed_price_open","fixed-listing","100"));
            helper.assertTrue(opened.status().equals("applied")&&seller.player.getMainHandItem().isEmpty()
                &&state.commerce().lots().size()==1&&seller.state().golds==500,"Listing escrows the exact original without creating gold");
            var lot=state.commerce().lots().getFirst();String id=lot.id.toString();
            helper.assertTrue(lot.status==CommerceState.LotStatus.FIXED_PRICE
                &&opened.rows().stream().anyMatch(r->r.id().equals(id)&&r.actions().stream().anyMatch(a->a.verb().equals("fixed_price_cancel"))),
                "Seller sees the native fixed-price listing and cancellation action");
            var offer=SocietyPortal.handle(buyer.player,request(0,Page.MARKET,"read",""));
            var row=offer.rows().stream().filter(r->r.id().equals(id)).findFirst().orElseThrow();
            helper.assertTrue(row.lines().contains("Fixed price · 100 Gold total")&&row.title().endsWith("×1")
                &&row.actions().stream().anyMatch(a->a.verb().equals("fixed_price_buy"))
                &&row.actions().stream().noneMatch(a->a.verb().equals("auction_bid")||a.verb().equals("fixed_price_cancel")),
                "Buyer sees the exact whole-lot price, not an auction or a foreign cancellation");
            helper.assertTrue(row.lines().contains("Grade: UNGRADED · Rarity: UNCLASSIFIED · Type: UNCLASSIFIED")
                &&row.lines().contains("Durability: "+(original.getMaxDamage()-71)+"/"+original.getMaxDamage())
                &&row.lines().size()<=5,"Actual damaged original preview does not invent a grade");
            helper.assertTrue(row.card() instanceof ItemPreview preview&&preview.itemId().equals("minecraft:diamond_sword")
                &&preview.count()==1&&preview.damage()==71&&preview.maxDamage()==original.getMaxDamage(),
                "Fixed-price listings retain the same native item card and original condition as auctions");
            var section=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(10,offer.revision(),Page.MARKET,0,
                "browse","auctions","grade:ungraded"));
            helper.assertTrue(section.rows().stream().anyMatch(r->r.id().equals(id)&&r.card() instanceof ItemPreview)
                &&section.rows().stream().noneMatch(r->r.id().equals("proceeds")),
                "Structured equipment filters compose with the new authoritative market sections and native previews");
            var filtered=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(11,offer.revision(),Page.MARKET,0,"filter","","grade:S"));
            helper.assertTrue(filtered.rows().stream().noneMatch(r->r.id().equals(id))
                &&filtered.rows().stream().anyMatch(r->r.id().equals("proceeds")),"Grade filter retains payment access but excludes ungraded gear");
            var ungraded=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(12,offer.revision(),Page.MARKET,0,"filter","","grade:ungraded"));
            helper.assertTrue(ungraded.rows().stream().anyMatch(r->r.id().equals(id)),"Ungraded filter finds actual original");
            var cleared=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(13,offer.revision(),Page.MARKET,0,"filter","",""));
            helper.assertTrue(cleared.rows().stream().anyMatch(r->r.id().equals(id))&&buyer.state().golds==1000
                &&lot.status==CommerceState.LotStatus.FIXED_PRICE&&state.commerce().payments().isEmpty(),
                "Filtering and clearing preserve original custody and funds");
            for(var bad:java.util.List.of(
                new SocietyNetwork.Request(3,offer.revision(),Page.MARKET,0,"fixed_price_buy",id,"99"),
                new SocietyNetwork.Request(4,offer.revision(),Page.MARKET,0,"fixed_price_cancel",id,"100"),
                new SocietyNetwork.Request(5,offer.revision(),Page.SERVICES,0,"fixed_price_buy",id,"100"))){
                var denied=SocietyPortal.handle(buyer.player,bad);
                helper.assertTrue(denied.status().equals("denied")&&buyer.state().golds==1000
                    &&state.commerce().payments().isEmpty()&&lot.status==CommerceState.LotStatus.FIXED_PRICE,
                    "Stale price, foreign cancellation and wrong-page purchase leave the original and money unchanged");
            }
            var bought=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(6,offer.revision(),Page.MARKET,0,"fixed_price_buy",id,"100"));
            helper.assertTrue(bought.status().equals("applied")&&buyer.state().golds==900
                &&lot.owner.equals(CommerceState.Owner.player(buyer.player.getUUID()))&&lot.status==CommerceState.LotStatus.STORED
                &&state.commerce().payments().size()==1&&state.commerce().payments().getFirst().amount==100,
                "Native buyer wallet funds one original item and one seller payable");
            var replay=SocietyPortal.handle(buyer.player,new SocietyNetwork.Request(7,bought.revision(),Page.MARKET,0,"fixed_price_buy",id,"100"));
            helper.assertTrue(replay.status().equals("denied")&&buyer.state().golds==900,"The same purchase cannot be replayed");
            var claimed=SocietyPortal.handle(buyer.player,request(replay.revision(),Page.MARKET,"lot_claim",id));
            helper.assertTrue(claimed.status().equals("applied")&&ItemStack.matches(original,buyer.player.getMainHandItem())
                &&lot.status==CommerceState.LotStatus.CLAIMED,"Warehouse claim returns the exact damaged original");
            helper.assertTrue(SocietyPortal.handle(buyer.player,request(claimed.revision(),Page.MARKET,"lot_claim",id)).status().equals("denied"),
                "The original cannot be claimed twice");
            var paid=SocietyPortal.handle(seller.player,request(claimed.revision(),Page.MARKET,"proceeds_claim","proceeds"));
            helper.assertTrue(paid.status().equals("applied")&&seller.state().golds==600
                &&state.commerce().payments().isEmpty(),"Original seller receives exactly the buyer's debit");

            seller.player.setItemInHand(InteractionHand.MAIN_HAND,original.copy());
            var again=SocietyPortal.handle(seller.player,new SocietyNetwork.Request(8,paid.revision(),Page.MARKET,0,"fixed_price_open","fixed-listing","125"));
            helper.assertTrue(again.status().equals("applied"),"Another actual original can be listed");
            var second=state.commerce().lots().stream().filter(l->l.status==CommerceState.LotStatus.FIXED_PRICE).findFirst().orElseThrow();
            var wrong=SocietyPortal.handle(seller.player,new SocietyNetwork.Request(9,again.revision(),Page.MARKET,0,"fixed_price_cancel",second.id.toString(),"124"));
            helper.assertTrue(wrong.status().equals("denied")&&second.status==CommerceState.LotStatus.FIXED_PRICE,"Cancellation requires the exact displayed price");
            var cancel=SocietyPortal.handle(seller.player,new SocietyNetwork.Request(10,wrong.revision(),Page.MARKET,0,"fixed_price_cancel",second.id.toString(),"125"));
            helper.assertTrue(cancel.status().equals("applied")&&second.status==CommerceState.LotStatus.STORED
                &&state.commerce().payments().isEmpty()&&seller.state().golds==600,"Cancellation returns only the original, with no debit");
            helper.assertTrue(SocietyPortal.handle(seller.player,request(cancel.revision(),Page.MARKET,"lot_claim",second.id.toString())).status().equals("applied")
                &&ItemStack.matches(original,seller.player.getMainHandItem()),"Cancelled original is collectable once");
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        helper.succeed();
    }

}
