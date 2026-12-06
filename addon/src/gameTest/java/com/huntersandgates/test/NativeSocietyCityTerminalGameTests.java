package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalNetwork.Reply;
import com.huntersandgates.city.ui.CityTerminalNetwork.Request;
import com.huntersandgates.city.ui.CityTerminalNetwork.Section;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the registered handler's actual decision path and wire codec with
 * disposable native players and facilities; not a rendered client or walked visit. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityTerminalGameTests {
    @GameTest(template="empty",batch="huntersgates_city_terminal",timeoutTicks=100)
    public static void terminalAccessLossRepliesWithoutSettlementAndReturningRefreshCannotReplayPurchase(GameTestHelper helper) throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            var activation=new Activation(fixture.level);
            var actor=TestHunters.unawakened(helper)) {
            actor.state().golds=1_000;
            var shop=fixture.shop;
            var business=fixture.state.business(shop.id());
            int stock=business.stock().get(CityLifeState.Good.BREAD);
            int inventory=actor.player.getInventory().countItem(Items.BREAD);
            long cash=business.cash();
            actor.player.setPos(Vec3.atCenterOf(shop.terminal()));
            var first=respond(actor.player,request(1,shop.id(),"read"));
            helper.assertTrue(first!=null&&first.request()==1&&!first.snapshot().rows().isEmpty(),
                    "An admitted request receives the real authoritative service page");

            actor.player.setPos(Vec3.atCenterOf(shop.terminal()).add(0,0,64));
            var before=CityLifeCodec.encode(fixture.state);
            int chunks=fixture.level.getChunkSource().getLoadedChunksCount();
            var purchase=request(2,shop.id(),"shop_buy");
            var denied=respond(actor.player,purchase);
            helper.assertTrue(denied!=null&&denied.request()==2&&denied.snapshot().facility().equals(shop.id())
                            &&!denied.snapshot().message().isBlank()&&denied.snapshot().rows().isEmpty()
                            &&denied.snapshot().address().isEmpty()&&denied.snapshot().gold()==0,
                    "Losing access returns matching bounded feedback without disclosing a current facility page");
            helper.assertTrue(before.equals(CityLifeCodec.encode(fixture.state))&&actor.state().golds==1_000
                            &&actor.player.getInventory().countItem(Items.BREAD)==inventory,
                    "Rejected access never invokes stock, wallet, payment or service mutation");
            var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),fixture.level.registryAccess());
            try {
                Reply.CODEC.encode(wire,denied);
                helper.assertTrue(denied.equals(Reply.CODEC.decode(wire)),
                        "The unchanged native reply codec preserves the rejection and request identity");
            } finally {wire.release();}

            actor.player.setPos(Vec3.atCenterOf(shop.terminal()));
            helper.assertTrue(respond(actor.player,purchase)==null,
                    "Returning to the counter cannot replay a request already rejected for lost access");
            var refreshed=respond(actor.player,request(3,shop.id(),"read"));
            helper.assertTrue(refreshed!=null&&!refreshed.snapshot().rows().isEmpty()&&refreshed.snapshot().gold()==1_000
                            &&business.stock().get(CityLifeState.Good.BREAD)==stock&&business.cash()==cash,
                    "An explicit fresh read restores the current page without replaying the previous purchase");
            var confirmed=request(4,shop.id(),"shop_buy");
            var bought=respond(actor.player,confirmed);
            helper.assertTrue(bought!=null&&bought.snapshot().message().startsWith("Purchased")
                            &&actor.state().golds==984&&business.cash()==cash+16
                            &&business.stock().get(CityLifeState.Good.BREAD)==stock-4
                            &&actor.player.getInventory().countItem(Items.BREAD)==inventory+4,
                    "Only a new deliberate purchase transfers four actual bread items and sixteen native gold");
            helper.assertTrue(respond(actor.player,confirmed)==null&&actor.state().golds==984
                            &&business.stock().get(CityLifeState.Good.BREAD)==stock-4,
                    "The original server replay guard still prevents duplicate settlement");
            InfrastructureServer.clear(fixture.level);
            before=CityLifeCodec.encode(fixture.state);
            var unavailable=respond(actor.player,request(5,shop.id(),"shop_buy"));
            helper.assertTrue(unavailable!=null&&unavailable.request()==5&&unavailable.snapshot().rows().isEmpty()
                            &&before.equals(CityLifeCodec.encode(fixture.state))&&actor.state().golds==984,
                    "Missing construction authority returns feedback without consulting an absent service plan");
            helper.assertTrue(fixture.level.getChunkSource().getLoadedChunksCount()==chunks,
                    "Reply, rejection, refresh and settlement never load additional world chunks");
        }
        helper.succeed();
    }

    private static Request request(long id,String facility,String verb) {
        return new Request(id,facility,Section.SERVICES,0,verb,
                verb.equals("shop_buy")?"bread":"",verb.equals("shop_buy")?"4":"",0);
    }
    private static Reply respond(ServerPlayer player,Request request) throws Exception {
        var method=CityTerminalNetwork.class.getDeclaredMethod("respond",ServerPlayer.class,Request.class);
        method.setAccessible(true);
        return (Reply)method.invoke(null,player,request);
    }
    @SuppressWarnings("unchecked")
    private static final class Activation implements AutoCloseable {
        final ServerLevel level;
        final Map<ServerLevel,Boolean> active;
        final Boolean previous;
        Activation(ServerLevel level) throws Exception {
            this.level=level;
            var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            active=(Map<ServerLevel,Boolean>)field.get(null);previous=active.put(level,true);
        }
        @Override public void close(){active.remove(level);if(previous!=null)active.put(level,previous);}
    }
}
