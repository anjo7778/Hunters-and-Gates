package com.huntersandgates.test;

import com.huntersandgates.endgame.PrivateSystemObjectives;
import com.huntersandgates.endgame.SystemObjectiveState;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.endgame.SystemObjectiveState.*;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SystemObjectiveGameTests {
    @GameTest(template="empty",batch="private_system_objectives",timeoutTicks=40)
    public static void privateObjectivesPersistOneAcceptedSourceAndRejectForeignCorruption(GameTestHelper helper){
        var owner=UUID.randomUUID();var target=UUID.randomUUID();
        var hidden=new Key(Kind.HIDDEN,target,0);
        var emergency=new Key(Kind.EMERGENCY,target,3);
        var state=new SystemObjectiveState().accept(hidden,10).orElseThrow();
        helper.assertTrue(state.accept(hidden,11).isEmpty()
                &&state.accept(new Key(Kind.HIDDEN,UUID.randomUUID(),0),11).isEmpty(),
            "One active objective per kind, no duplicate source");
        state=state.accept(emergency,12).orElseThrow();
        helper.assertTrue(state.finish(hidden,Status.COMPLETED,9).isEmpty()
                &&state.finish(hidden,Status.ACTIVE,13).isEmpty(),"No reversed clock or active completion");
        state=state.finish(hidden,Status.COMPLETED,13).orElseThrow()
            .finish(emergency,Status.ABANDONED,14).orElseThrow();
        var tag=state.save(owner);
        var restored=SystemObjectiveState.load(owner,tag).orElseThrow();
        helper.assertTrue(restored.entries().equals(state.entries())&&!restored.canAccept(hidden)
                &&!restored.canAccept(emergency)&&restored.canAccept(new Key(Kind.EMERGENCY,target,4))
                &&restored.finish(hidden,Status.COMPLETED,15).isEmpty(),
            "Terminal history persists and only a new actual episode may qualify");
        helper.assertTrue(SystemObjectiveState.load(UUID.randomUUID(),tag).isEmpty(),"Foreign owner data denied");
        var duplicate=tag.copy();var rows=duplicate.getList("entries",Tag.TAG_COMPOUND);
        rows.add(rows.getCompound(0).copy());
        helper.assertTrue(SystemObjectiveState.load(owner,duplicate).isEmpty(),"Duplicate saved key denied");
        try(var player=TestHunters.awakened(helper)){
            player.state().Player=false;
            helper.assertTrue(PrivateSystemObjectives.own(player.player).isEmpty()
                &&!PrivateSystemObjectives.accept(player.player,Kind.HIDDEN),"Locked System cannot accept objectives");
            player.state().Player=true;
            player.player.getPersistentData().putString("slr_dungeon_instance",target.toString());
            helper.assertTrue(!PrivateSystemObjectives.accept(player.player,Kind.HIDDEN)
                    &&PrivateSystemObjectives.own(player.player).orElseThrow().entries().isEmpty(),
                "Forged-looking ordinary-world identity cannot reveal a hidden objective");
            var corrupt=duplicate.copy();corrupt.putUUID("owner",player.player.getUUID());
            player.player.setData(PrivateSystemObjectives.DATA,corrupt);
            helper.assertTrue(PrivateSystemObjectives.own(player.player).isEmpty()
                    &&!PrivateSystemObjectives.accept(player.player,Kind.EMERGENCY)
                    &&player.player.getData(PrivateSystemObjectives.DATA).equals(corrupt),
                "Malformed native attachment is preserved and grants no objective");
        }
        helper.succeed();
    }
}
