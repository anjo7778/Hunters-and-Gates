package com.huntersandgates.client.controls;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

final class ControlPlanTest {
    @Test void diagnosticInspectionPreservesNativeContextsIntentionalActionsAndExactBounds(){
        var original=snapshot(binding("key.attack","key.mouse.left"),binding("key.epicfight.attack","key.mouse.left"),
                binding("key.jump","key.keyboard.space"),binding("key.parcool.WallJump","key.keyboard.space"),
                binding("key.other.game","key.keyboard.p","NONE","GAME"),
                binding("key.other.gui","key.keyboard.p","NONE","GUI"),
                binding("key.other.shortcut","key.keyboard.p","CONTROL","GAME"));
        var observed=ControlPlan.inspect(original,1);
        assertEquals(1,observed.pairs().size());assertFalse(observed.truncated());
        assertEquals(Set.of("key.other.game","key.other.shortcut"),Set.of(observed.pairs().getFirst().first().id(),observed.pairs().getFirst().second().id()));
        assertEquals("key.keyboard.p",original.get("key.other.game").chord().key());
        assertThrows(UnsupportedOperationException.class,()->observed.pairs().clear());
        var triple=snapshot(binding("one","key.keyboard.p"),binding("two","key.keyboard.p"),binding("three","key.keyboard.p"));
        assertTrue(ControlPlan.inspect(triple,1).truncated());assertFalse(ControlPlan.inspect(triple,3).truncated());
        assertEquals(3,ControlPlan.inspect(triple,3).pairs().size());
        assertTrue(ControlPlan.inspect(nativeRunShortcut(),64).pairs().isEmpty());
        assertThrows(IllegalArgumentException.class,()->ControlPlan.inspect(original,0));
        assertThrows(IllegalArgumentException.class,()->ControlPlan.inspect(original,129));
        var tooMany=java.util.stream.IntStream.range(0,2049).mapToObj(i->binding("key/"+i,"key.keyboard.unknown")).toArray(ControlPlan.Binding[]::new);
        assertThrows(IllegalArgumentException.class,()->ControlPlan.inspect(snapshot(tooMany),64));
    }
    private static ControlPlan.Binding binding(String id,String key){return binding(id,key,"NONE","GAME");}
    private static ControlPlan.Binding binding(String id,String key,String mod,String context){
        return new ControlPlan.Binding(id,id,new ControlPlan.Chord(key,mod),context);
    }
    private static ControlPlan.Snapshot snapshot(ControlPlan.Binding... bindings){
        return new ControlPlan.Snapshot(Arrays.stream(bindings).sorted(Comparator.comparing(ControlPlan.Binding::id)).toList(),
                Set.of(ControlPlan.ContextPair.of("GAME","GAME"),ControlPlan.ContextPair.of("GUI","GUI")),Set.of("GAME"),
                Map.of("SHIFT",Set.of("key.keyboard.left.shift","key.keyboard.right.shift"),
                        "ALT",Set.of("key.keyboard.left.alt","key.keyboard.right.alt"),
                        "CONTROL",Set.of("key.keyboard.left.control","key.keyboard.right.control")));
    }
    private static ControlPlan.Snapshot with(ControlPlan.Snapshot s,String id,ControlPlan.Chord value){
        return new ControlPlan.Snapshot(s.bindings().stream().map(b->b.id().equals(id)?
                new ControlPlan.Binding(id,b.label(),value,b.context()):b).toList(),s.overlaps(),s.inGame(),s.modifierKeys());
    }
    private static ControlPlan.Snapshot applied(ControlPlan.Review r){
        var s=r.source();for(var c:r.changes())for(String id:c.ids())s=with(s,id,c.after());return s;
    }
    private static List<String> free(){return List.of("key.keyboard.f1","key.keyboard.f6","key.keyboard.f7","key.keyboard.f8","key.keyboard.f9","key.keyboard.f10","key.keyboard.comma","key.keyboard.period");}
    @Test void separatesPowerCrawlModeAndGuardWhileKeepingNativeTraversalGroups(){
        var original=snapshot(binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),
                binding("key.parcool.HideInBlock","key.keyboard.c"),binding("key.epicfight.switch_mode","key.keyboard.r"),
                binding("key.sololeveling.skill_cycle_button","key.keyboard.r"),binding("key.parcool.Breakfall","key.keyboard.r"),
                binding("key.parcool.Dodge","key.keyboard.r"),binding("key.parcool.HorizontalWallRun","key.keyboard.r"),
                binding("key.use","key.mouse.right"),binding("key.epicfight.guard","key.mouse.right"),
                binding("key.parcool.Vault","key.mouse.right"),binding("key.parcool.ClingToCliff","key.mouse.right"));
        var review=ControlPlan.suggest(original,free());
        assertEquals(5,review.changes().size());assertEquals(0,review.unresolved());
        assertEquals(3,review.changes().stream().filter(c->c.ids().contains("key.parcool.Dodge")).findFirst().orElseThrow().ids().size());
        assertEquals(2,review.changes().stream().filter(c->c.ids().contains("key.parcool.Vault")).findFirst().orElseThrow().ids().size());
        assertTrue(review.changes().stream().noneMatch(c->c.ids().contains("key.epicfight.guard")||c.ids().contains("key.epicfight.switch_mode")));
        assertDoesNotThrow(()->ControlPlan.validate(review,review.changes(),original));
        assertEquals(original,review.source());
    }
    @Test void retainsIntentionalAttackJumpSprintAndCreativeChords(){
        var original=snapshot(binding("key.attack","key.mouse.left"),binding("key.epicfight.attack","key.mouse.left"),
                binding("key.epicfight.weapon_innate_skill","key.mouse.left"),binding("key.jump","key.keyboard.space"),
                binding("key.parcool.WallJump","key.keyboard.space"),binding("key.sololeveling.triple_jump","key.keyboard.space"),
                binding("key.sprint","key.keyboard.left.control"),binding("key.parcool.FastRun","key.keyboard.left.control"),
                binding("key.saveToolbarActivator","key.keyboard.c"),binding("key.sololeveling.ability_2","key.keyboard.c"));
        assertTrue(ControlPlan.suggest(original,free()).changes().isEmpty());
    }
    private static ControlPlan.Snapshot nativeRunShortcut(ControlPlan.Binding... others){
        var rows=new ArrayList<>(List.of(
                binding("key.sprint","key.keyboard.left.control","NONE","IN_GAME"),
                binding("key.parcool.FastRun","key.keyboard.left.control","NONE","UNIVERSAL"),
                binding("key.parcool.Enable","key.keyboard.p","CONTROL","UNIVERSAL")));
        rows.addAll(Arrays.asList(others));
        return new ControlPlan.Snapshot(rows.stream().sorted(Comparator.comparing(ControlPlan.Binding::id)).toList(),
                Set.of(ControlPlan.ContextPair.of("IN_GAME","IN_GAME"),ControlPlan.ContextPair.of("UNIVERSAL","UNIVERSAL"),
                        ControlPlan.ContextPair.of("IN_GAME","UNIVERSAL")),Set.of("IN_GAME","UNIVERSAL"),
                snapshot().modifierKeys());
    }
    @Test void nativeControlCarrierRetainsSharedSprintAndFastRun(){
        var original=nativeRunShortcut();
        // Keep the native diagnostic truthful; the planner deliberately retains
        // this known carrier relationship instead of splitting the run action.
        assertTrue(ControlPlan.collides(original,original.get("key.parcool.FastRun"),original.get("key.parcool.FastRun").chord(),
                original.get("key.parcool.Enable"),original.get("key.parcool.Enable").chord()));
        var review=ControlPlan.suggest(original,free());
        assertTrue(review.changes().isEmpty());assertEquals(0,review.unresolved());
    }
    @Test void samePrimaryConflictMovesEnableShortcutAndPreservesBothRunChordsThroughUndo(){
        var original=nativeRunShortcut(binding("key.socialInteractions","key.keyboard.p","NONE","UNIVERSAL"));
        var review=ControlPlan.suggest(original,free());
        assertEquals(1,review.changes().size());assertEquals(0,review.unresolved());
        var change=review.changes().getFirst();
        assertEquals(List.of("key.parcool.Enable"),change.ids());
        assertEquals(new ControlPlan.Chord("key.keyboard.f6","CONTROL"),change.after());
        assertDoesNotThrow(()->ControlPlan.validate(review,review.changes(),original));
        var current=applied(review);
        for(String id:List.of("key.sprint","key.parcool.FastRun"))assertEquals(original.get(id).chord(),current.get(id).chord());
        var undo=ControlPlan.safeUndo(new ControlPlan.Receipt(original,review.changes()),current);
        assertEquals(0,undo.skipped());assertEquals(1,undo.changes().size());
        for(var reverted:undo.changes())for(String id:reverted.ids())current=with(current,id,reverted.after());
        assertEquals(original,current);
    }
    @Test void retainedRunCarrierDoesNotExemptOtherShortcutsOrSamePrimaryActions(){
        var ordinary=nativeRunShortcut(binding("key.other.shortcut","key.keyboard.o","CONTROL","UNIVERSAL"));
        var review=ControlPlan.suggest(ordinary,free());
        assertTrue(review.changes().isEmpty());assertTrue(review.unresolved()>0);
        var primary=nativeRunShortcut(binding("key.sls.custom_action","key.keyboard.left.control","NONE","UNIVERSAL"));
        var changes=ControlPlan.suggest(primary,free()).changes();
        assertEquals(1,changes.size());assertEquals(List.of("key.sls.custom_action"),changes.getFirst().ids());
        var split=with(nativeRunShortcut(),"key.parcool.FastRun",new ControlPlan.Chord("key.keyboard.left.alt","NONE"));
        assertTrue(ControlPlan.suggest(split,free()).unresolved()>0);
    }
    @Test void preservesActualModifierAndDistinguishesGuiContext(){
        var a=binding("key.parcool.openSetting","key.keyboard.p","CONTROL","GUI");
        var b=binding("key.parcool.Enable","key.keyboard.p","SHIFT","GUI");
        var c=binding("key.socialInteractions","key.keyboard.p","NONE","GAME");
        assertTrue(ControlPlan.suggest(snapshot(a,b,c),free()).changes().isEmpty());
        var game=snapshot(binding("key.parcool.openSetting","key.keyboard.p","CONTROL","GAME"),c);
        var result=ControlPlan.suggest(game,free());
        assertEquals("CONTROL",result.changes().getFirst().after().modifier());
    }
    @Test void keyUsedAsModifierIsNotSuggestedAndAltExchangeMovesAwayFromDodge(){
        var s=snapshot(binding("key.epicfight.dodge","key.keyboard.left.alt"),binding("key.slrdungeons.power_exchange","key.keyboard.left.alt"),
                binding("key.other.shortcut","key.keyboard.o","SHIFT","GAME"));
        var review=ControlPlan.suggest(s,List.of("key.keyboard.left.shift","key.keyboard.f10","key.keyboard.f6"));
        assertEquals("key.slrdungeons.power_exchange",review.changes().getFirst().ids().getFirst());
        assertEquals("key.keyboard.f6",review.changes().getFirst().after().key());
    }
    @Test void occupiedFKeysAndOtherModsAreNeverTaken(){
        var s=snapshot(binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),
                binding("key.other.action","key.keyboard.f6"));
        assertEquals("key.keyboard.f7",ControlPlan.suggest(s,free()).changes().getFirst().after().key());
        var exhausted=ControlPlan.suggest(s,List.of("key.keyboard.f1","key.keyboard.f6","key.keyboard.f10"));
        assertTrue(exhausted.changes().isEmpty());assertEquals(1,exhausted.unresolved());
    }
    @Test void anyStaleNativeInventoryRejectsApplyWithoutMutation(){
        var s=snapshot(binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),binding("key.other.action","key.keyboard.o"));
        var r=ControlPlan.suggest(s,free());
        var changed=with(s,"key.other.action",new ControlPlan.Chord("key.keyboard.f6","NONE"));
        assertThrows(IllegalStateException.class,()->ControlPlan.validate(r,r.changes(),changed));
        assertEquals("key.keyboard.c",changed.get("key.parcool.Crawl").chord().key());
    }
    @Test void partialSelectionIntroducesNoNewCollisions(){
        var s=snapshot(binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),binding("key.parcool.HideInBlock","key.keyboard.c"));
        var r=ControlPlan.suggest(s,free());
        assertDoesNotThrow(()->ControlPlan.validate(r,List.of(r.changes().getFirst()),s));
        assertThrows(IllegalArgumentException.class,()->ControlPlan.validate(r,List.of(r.changes().getFirst(),r.changes().getFirst()),s));
    }
    @Test void undoRestoresOriginalGroupsButRetainsSubsequentPersonalEdit(){
        var s=snapshot(binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),binding("key.parcool.HideInBlock","key.keyboard.c"));
        var r=ControlPlan.suggest(s,free());var receipt=new ControlPlan.Receipt(s,r.changes());
        var now=with(applied(r),"key.parcool.Crawl",new ControlPlan.Chord("key.keyboard.z","NONE"));
        var undo=ControlPlan.safeUndo(receipt,now);
        assertEquals(1,undo.changes().size());assertEquals(1,undo.skipped());
        assertEquals(List.of("key.parcool.HideInBlock"),undo.changes().getFirst().ids());
    }
    @Test void undoDoesNotCreateConflictWithLaterOccupantOfOriginalKey(){
        var s=snapshot(binding("key.sololeveling.ability_2","key.keyboard.c"),binding("key.parcool.Crawl","key.keyboard.c"),binding("key.other.action","key.keyboard.o"));
        var r=ControlPlan.suggest(s,free());
        var now=with(applied(r),"key.other.action",new ControlPlan.Chord("key.keyboard.c","NONE"));
        var undo=ControlPlan.safeUndo(new ControlPlan.Receipt(s,r.changes()),now);
        assertEquals(1,undo.skipped());assertTrue(undo.changes().isEmpty());
    }
    @Test void customizedSplitTraversalKeysStaySplitAndUnboundActionsStayUnbound(){
        var s=snapshot(binding("key.use","key.mouse.right"),binding("key.parcool.Vault","key.mouse.right"),
                binding("key.parcool.HangDown","key.keyboard.b"),binding("key.parcool.QuickTurn","key.keyboard.unknown"));
        var r=ControlPlan.suggest(s,free());
        assertEquals(1,r.changes().size());assertEquals(List.of("key.parcool.Vault"),r.changes().getFirst().ids());
    }
}
