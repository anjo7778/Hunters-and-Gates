package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.SanctuaryLayout;
import com.huntersandgates.endgame.SanctuaryLedger;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.dimension.LevelStem;
import com.mojang.serialization.JsonOps;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SystemSanctuaryGameTests {
    @GameTest(template="empty",batch="private_system_sanctuary",timeoutTicks=40)
    public static void sanctuaryDimensionDefinitionPlotIdentityAndReturnCheckpointAreBounded(GameTestHelper helper)throws Exception{
        var server=helper.getLevel().getServer();
        try(var reader=server.getResourceManager().getResource(ResourceLocation.parse(
                "huntersgates:dimension/system_sanctuary.json")).orElseThrow().openAsReader()){
            helper.assertTrue(LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,server.registryAccess()),
                JsonParser.parseReader(reader)).result().isPresent(),"Actual Minecraft dimension codec accepts the shipped sanctuary");
        }
        var ledger=new SanctuaryLedger();var a=UUID.randomUUID();var b=UUID.randomUUID();
        var allocate=SanctuaryLedger.class.getDeclaredMethod("allocate",UUID.class);allocate.setAccessible(true);
        var first=((java.util.Optional<SanctuaryLedger.Plot>)allocate.invoke(ledger,a)).orElseThrow();
        var second=((java.util.Optional<SanctuaryLedger.Plot>)allocate.invoke(ledger,b)).orElseThrow();
        helper.assertTrue(first.index()!=second.index()&&Math.abs(first.x()-second.x())==2048
            &&!first.contains(second.x(),64,second.z()),"Different owners have disjoint distant plot bounds");
        var layout=SanctuaryLayout.plan(first);
        var foreign=SanctuaryLayout.plan(new SanctuaryLedger.Plot(b,first.index()));
        helper.assertTrue(!layout.equals(foreign)&&layout.size()<4000
            &&layout.keySet().stream().map(p->new net.minecraft.world.level.ChunkPos(p)).distinct().count()==4
            &&first.contains(first.x(),64,first.z()+6)
            &&!layout.containsKey(SanctuaryLayout.landing(first)),"Exact owner signature, finite layout and empty protected landing");
        var registries=helper.getLevel().registryAccess();var tag=ledger.save(new CompoundTag(),registries);
        var restored=SanctuaryLedger.load(tag,registries);
        helper.assertTrue(restored.healthy()&&restored.plot(a).orElseThrow().equals(first)
            &&restored.plot(b).orElseThrow().equals(second)
            &&((java.util.Optional<?>)allocate.invoke(restored,a)).orElseThrow().equals(first),
            "Stable owner plots survive native save and cannot reallocate on repeated entry");
        var duplicate=tag.copy();var rows=duplicate.getList("plots",Tag.TAG_COMPOUND);
        rows.getCompound(1).putInt("index",first.index());
        var invalid=SanctuaryLedger.load(duplicate,registries);
        helper.assertTrue(!invalid.healthy()&&duplicate.equals(invalid.save(new CompoundTag(),registries)),
            "Conflicting persisted plot identities quarantine the save");
        var point=new PrivateSanctuary.ReturnPoint(a,first.index(),12.5,80,-21.5,90,0);
        helper.assertTrue(PrivateSanctuary.ReturnPoint.load(point.save(),a).orElseThrow().equals(point)
            &&PrivateSanctuary.ReturnPoint.load(point.save(),b).isEmpty(),"Exact private return checkpoint and foreign denial");
        var malformed=point.save();malformed.putDouble("x",Double.NaN);
        helper.assertTrue(PrivateSanctuary.ReturnPoint.load(malformed,a).isEmpty(),"Invalid coordinates denied");
        try(var player=TestHunters.awakened(helper)){
            player.state().Player=false;player.state().Level=200;
            helper.assertTrue(!PrivateSanctuary.enter(player.player)&&!player.player.hasData(PrivateSanctuary.RETURN),
                "Native locked System cannot allocate or enter");
            player.state().Player=true;player.state().Level=199;
            helper.assertTrue(!PrivateSanctuary.enter(player.player),"Provisional native level unlock is enforced");
            player.state().Level=200;player.state().dungeoning=true;
            helper.assertTrue(!PrivateSanctuary.enter(player.player)&&!player.player.hasData(PrivateSanctuary.RETURN),
                "Native dungeon session cannot be bypassed by sanctuary travel");
        }
        helper.succeed();
    }
}
