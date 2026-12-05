package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.city.ui.CityTerminalNetwork.Reply;
import com.huntersandgates.city.ui.CityTerminalNetwork.Request;
import com.huntersandgates.city.ui.CityTerminalNetwork.Section;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs in both Society profiles. The actual denial handler and reply codec
 * must work without loading optional wallet APIs; this is not packet-delivery
 * or generated-city evidence. All method signatures use mandatory types. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeCityTerminalNetworkGameTests {
    @GameTest(template="empty",batch="city_terminal_network",timeoutTicks=100)
    public static void terminalNetworkUnavailableWorldRepliesWithoutOptionalSociety(GameTestHelper helper) {
        helper.assertTrue(!ModernWorldServer.enabled(helper.getLevel()),
                "The ordinary native test world must remain outside modern-city activation");
        boolean societyLoaded=ModList.get().isLoaded("hunter_society");
        try(var actor=TestHunters.unawakened(helper)) {
            actor.state().golds=137;
            double nativeGold=actor.state().golds;
            var position=actor.player.position();
            String facility="f/0/0/training_center/0";
            for(var request:List.of(
                    new Request(1,facility,Section.TRAINING,0,"read","","",0),
                    new Request(2,facility,Section.TRAINING,0,"train","DUMMY","E",0))) {
                var reply=CityTerminalNetwork.handle(actor.player,request);
                helper.assertTrue(reply!=null&&reply.request()==request.request()
                                &&reply.snapshot().facility().equals(facility)&&reply.snapshot().section()==request.section(),
                        "Unavailable-world reads and paid actions return an explicit reply to their own request");
                var snapshot=reply.snapshot();
                helper.assertTrue(snapshot.rows().isEmpty()&&snapshot.offset()==0&&snapshot.total()==0&&snapshot.revision()==0
                                &&!snapshot.message().isBlank()&&snapshot.message().length()<=512
                                &&snapshot.title().length()<=128&&snapshot.address().length()<=192&&snapshot.gold()>=0,
                        "Denial is a bounded, non-actionable snapshot without a fabricated facility revision");
                if(!societyLoaded)helper.assertTrue(snapshot.gold()==0,
                        "An absent optional wallet owner is not loaded to populate the denial balance");
                var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),helper.getLevel().registryAccess());
                try {
                    Reply.CODEC.encode(buffer,reply);
                    helper.assertTrue(reply.equals(Reply.CODEC.decode(buffer))&&buffer.readableBytes()==0,
                            "The actual native reply codec preserves the complete denial and request identity");
                } finally {buffer.release();}
                helper.assertTrue(actor.state().golds==nativeGold&&actor.player.position().equals(position)
                                &&!ModernWorldServer.enabled(helper.getLevel()),
                        "Refusing either request preserves native gold, player position and modern-world activation");
            }
        }
        LogUtils.getLogger().info("City terminal unavailable-world denial completed with hunter_society loaded={}",societyLoaded);
        helper.succeed();
    }
}
