package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.*;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.*;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyInstitutionGameTests {
    @GameTest(template="empty",batch="society_institutions",timeoutTicks=100)
    public static void physicalInsuranceCounterBindsQuoteAndChargesOriginalWalletExactlyOnce(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.INSURANCE);
            var activation=new Activation(fixture.level);var actor=TestHunters.awakened(helper)) {
            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();
            var counter=plan.facilities().stream().filter(f->f.kind()==FacilityKind.INSURANCE).findFirst().orElseThrow();
            actor.state().golds=1000;actor.player.setPos(Vec3.atCenterOf(counter.terminal()));
            var opened=CityTerminalPortal.handle(actor.player,new CityTerminalNetwork.Request(1,counter.id(),CityTerminalNetwork.Section.SERVICES,0,"read","","",0));
            helper.assertTrue(opened.rows().stream().flatMap(r->r.actions().stream()).anyMatch(a->a.verb().equals("institution_open")),
                    "The real physical terminal exposes its existing insurance service");
            var browsed=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SERVICES,"browse","contracts",""));
            var forbiddenBrowse=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SETTINGS,"browse","all",""));
            helper.assertTrue(browsed.status().equals("loaded")&&forbiddenBrowse.status().equals("denied")&&actor.state().golds==1000,
                    "Typed native directory browsing remains read-only and cannot expand a physical counter's advertised pages");
            var quoted=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SERVICES,"insurance","insurance",""));
            var offer=quoted.rows().stream().filter(r->r.actions().stream().anyMatch(a->a.verb().equals("accept_offer"))).findFirst().orElseThrow();
            helper.assertTrue(quoted.status().equals("applied")&&actor.state().golds==1000,
                    "The facility requests the original priced quote without charging before acceptance");
            helper.assertTrue(offer.card() instanceof QuotePreview preview&&preview.gold()==350&&preview.days()==7,
                    "The physical counter retains the priced native quote card and its location binding");
            var filteredBrowse=CityInstitutionService.handle(actor.player,counter.id(),
                    request(Page.SERVICES,"browse","insurance","no matching policy text"));
            helper.assertTrue(filteredBrowse.status().equals("loaded")&&filteredBrowse.rows().stream().anyMatch(r->r.id().equals(offer.id())
                    &&r.card() instanceof QuotePreview)&&actor.state().golds==1000,
                    "A permitted directory browse retains the pending physical quote despite section search without charging");
            actor.player.setPos(Vec3.atCenterOf(fixture.workshop.terminal()));
            var other=CityInstitutionService.handle(actor.player,fixture.workshop.id(),request(Page.SERVICES,"accept_offer",offer.id(),""));
            var global=SocietyPortal.handle(actor.player,request(Page.SERVICES,"accept_offer",offer.id(),""));
            var remote=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SERVICES,"accept_offer",offer.id(),""));
            helper.assertTrue(other.status().equals("denied")&&global.status().equals("denied")&&remote.status().equals("denied")&&actor.state().golds==1000,
                    "Another institution, a global packet and a remote copy cannot accept a physical quote or consume it");
            actor.player.setPos(Vec3.atCenterOf(counter.terminal()));
            var accepted=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SERVICES,"accept_offer",offer.id(),""));
            var repeated=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SERVICES,"accept_offer",offer.id(),""));
            helper.assertTrue(accepted.status().equals("applied")&&repeated.status().equals("denied")&&actor.state().golds==650
                    &&SocietyServices.state(actor.player.server).commerce().contracts().size()==1,
                    "Returning to the issuing institution funds one original insurance contract and one exact premium");
            InfrastructureServer.clear(fixture.level);
            var unfinished=CityInstitutionService.handle(actor.player,counter.id(),request(Page.SERVICES,"insurance","insurance",""));
            helper.assertTrue(unfinished.status().equals("denied")&&actor.state().golds==650,
                    "A retained terminal identity cannot transact once its completed construction is unavailable");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="society_institutions",timeoutTicks=100)
    public static void physicalAuctionUsesOriginalEscrowAndRejectsOtherFacilityPages(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,FacilityKind.AUCTION_HOUSE);
            var activation=new Activation(fixture.level);var actor=TestHunters.awakened(helper)) {
            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();
            var auction=plan.facilities().stream().filter(f->f.kind()==FacilityKind.AUCTION_HOUSE).findFirst().orElseThrow();
            var original=new ItemStack(Items.DIAMOND_SWORD);original.setDamageValue(71);
            actor.player.setItemInHand(InteractionHand.MAIN_HAND,original.copy());actor.player.setPos(Vec3.atCenterOf(fixture.workshop.terminal()));
            var denied=CityInstitutionService.handle(actor.player,fixture.workshop.id(),request(Page.MARKET,"auction_open","","1000"));
            helper.assertTrue(denied.status().equals("denied")&&ItemStack.matches(original,actor.player.getMainHandItem()),
                    "Changing a packet's page cannot turn a workshop into an auction house or consume held items");
            actor.player.setPos(Vec3.atCenterOf(auction.terminal()));
            var opened=CityInstitutionService.handle(actor.player,auction.id(),request(Page.MARKET,"auction_open","","1000"));
            var commerce=SocietyServices.state(actor.player.server).commerce();var lot=commerce.lots().getFirst();
            helper.assertTrue(opened.status().equals("applied")&&actor.player.getMainHandItem().isEmpty()&&commerce.lots().size()==1,
                    "The physical auction counter transfers the one original item into existing native escrow");
            var browsed=CityInstitutionService.handle(actor.player,auction.id(),request(Page.MARKET,"browse","auctions",""));
            var record=browsed.rows().stream().filter(r->r.id().equals(lot.id.toString())).findFirst().orElseThrow();
            helper.assertTrue(browsed.status().equals("loaded")&&record.card() instanceof ItemPreview preview
                    &&preview.itemId().equals("minecraft:diamond_sword")&&preview.damage()==71
                    &&preview.maxDamage()==original.getMaxDamage()&&browsed.rows().stream().noneMatch(r->r.id().equals("proceeds")),
                    "The physical auction directory preserves exact original condition and native item metadata in its section");
            var packet=new CityTerminalNetwork.InstitutionRequest(auction.id(),request(Page.MARKET,"auction_cancel",lot.id.toString(),""));
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),fixture.level.registryAccess());
            try{CityTerminalNetwork.InstitutionRequest.CODEC.encode(wire,packet);
                helper.assertTrue(packet.equals(CityTerminalNetwork.InstitutionRequest.CODEC.decode(wire)),"The real institution payload preserves its facility and full original request");
            }finally{wire.release();}
            var cancelled=CityInstitutionService.handle(actor.player,auction.id(),packet.action());
            var claimed=CityInstitutionService.handle(actor.player,auction.id(),request(Page.MARKET,"lot_claim",lot.id.toString(),""));
            helper.assertTrue(cancelled.status().equals("applied")&&claimed.status().equals("applied")&&lot.status==CommerceState.LotStatus.CLAIMED
                    &&actor.player.getInventory().items.stream().anyMatch(item->ItemStack.matches(item,original)),
                    "Cancellation and pickup return the same saved damaged item through the original claim transaction");
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable {
        private final ServerLevel level;private final Map<ServerLevel,Boolean> active;private final Boolean previous;
        Activation(ServerLevel level)throws Exception {
            this.level=level;var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        @Override public void close(){active.remove(level);if(previous!=null)active.put(level,previous);}
    }
    private static SocietyNetwork.Request request(Page page,String verb,String target,String value){return new SocietyNetwork.Request(1,0,page,0,verb,target,value);}
}
