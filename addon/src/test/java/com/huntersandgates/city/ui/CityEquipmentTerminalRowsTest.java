package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.citylife.CityEquipmentCounter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityEquipmentTerminalRowsTest {
    private static final UUID TOKEN=UUID.fromString("00000000-0000-0000-0000-000000000123");

    @Test void allSixteenQuoteIndicesSurviveHeadersAndTerminalPageSlices() {
        var offers=new ArrayList<CityEquipmentCounter.Row>();
        for(int index=0;index<CityEquipmentCounter.MAX_ROWS;index++)
            offers.add(new CityEquipmentCounter.Row("Consignment "+index,"minecraft:iron_sword",1,index,250,100+index));
        var projected=CityEquipmentTerminalRows.rows(new CityEquipmentCounter.View(true,offers,TOKEN,"Original local consignments"));
        var terminalRows=new ArrayList<Row>();
        terminalRows.add(new Row("Existing institution",List.of(),List.of()));
        terminalRows.addAll(projected);

        int seen=0;
        for(int offset=0;offset<terminalRows.size();offset+=CityTerminalNetwork.PAGE_SIZE){
            var page=terminalRows.subList(offset,Math.min(terminalRows.size(),offset+CityTerminalNetwork.PAGE_SIZE));
            for(var row:page)for(var action:row.actions())if(action.verb().equals("equipment_buy")){
                assertEquals(offers.get(seen).title(),row.title());
                assertEquals(TOKEN.toString(),action.target(),"Every page uses the one original owner quote");
                assertEquals(Integer.toString(seen),action.value(),"Display headers and page offsets cannot renumber merchandise");
                seen++;
            }
        }
        assertEquals(16,seen);
    }

    @Test void completeStackPriceAndOriginalConditionRemainVisible() {
        var arrows=new CityEquipmentCounter.Row("Original arrows","minecraft:arrow",12,0,0,901);
        var bow=new CityEquipmentCounter.Row("Named bow","minecraft:bow",1,17,384,625);
        var merchandise=offers(CityEquipmentTerminalRows.rows(new CityEquipmentCounter.View(true,List.of(arrows,bow),TOKEN,"Available")));
        var row=merchandise.getFirst();
        assertEquals(arrows.title(),row.title());
        assertTrue(row.lines().contains(arrows.item()));
        assertTrue(row.lines().stream().anyMatch(line->line.contains("12")&&line.contains("901")&&line.toLowerCase(java.util.Locale.ROOT).contains("total")),
                "Quantity and price must describe the entire original stack, not a computed unit price");
        assertTrue(purchase(row).label().contains("901"));
        assertEquals(TOKEN.toString(),purchase(row).target());
        assertEquals("0",purchase(row).value());
        var weapon=merchandise.get(1);
        assertEquals(bow.title(),weapon.title());
        assertTrue(weapon.lines().stream().anyMatch(line->line.contains("367/384")),"The original damage determines remaining durability");
        assertTrue(purchase(weapon).label().contains("625"));
        assertEquals("1",purchase(weapon).value());
    }

    @Test void fullLengthUnicodeTitleIsPreservedWithoutAPrefix() {
        String title="鍛".repeat(158)+"🗡";
        assertEquals(160,title.length());
        var original=new CityEquipmentCounter.Row(title,"minecraft:iron_sword",1,0,250,1_000_000_000_000L);
        var projected=CityEquipmentTerminalRows.rows(new CityEquipmentCounter.View(true,List.of(original),TOKEN,"Available"));
        assertEquals(title,offers(projected).getFirst().title(),"The full admitted title already fills the terminal heading budget");
        projected.forEach(CityEquipmentTerminalRowsTest::assertWireBounds);
    }

    @Test void oversizedTextFitsTheWireWithoutSplittingUnicodeOrChangingTheQuote() {
        String title="名".repeat(158)+"🗡"+" long original title".repeat(20);
        String item="test:"+"材".repeat(249)+"🧾"+"original".repeat(40);
        String message="店".repeat(254)+"🧾"+" long owner message".repeat(30);
        var original=new CityEquipmentCounter.Row(title,item,64,0,0,1_000_000_000_000L);
        var view=new CityEquipmentCounter.View(true,List.of(original),TOKEN,message);
        var projected=CityEquipmentTerminalRows.rows(view);
        projected.forEach(CityEquipmentTerminalRowsTest::assertWireBounds);
        assertEquals(List.of(original),view.rows());
        assertEquals(title,view.rows().getFirst().title());
        assertEquals(item,view.rows().getFirst().item());
        assertEquals(message,view.message());
        assertEquals(TOKEN,view.token());
        assertEquals(TOKEN.toString(),purchase(offers(projected).getFirst()).target());
    }

    @Test void unavailableEmptyOrUnquotedViewsNeverOfferAPurchase() {
        var original=new CityEquipmentCounter.Row("Stored sword","minecraft:iron_sword",1,0,250,40);
        var views=List.of(
                new CityEquipmentCounter.View(false,List.of(),null,"An on-duty employee is required."),
                new CityEquipmentCounter.View(true,List.of(),null,"No eligible local consignments."),
                new CityEquipmentCounter.View(true,List.of(original),null,"The owner supplied no current quote."),
                new CityEquipmentCounter.View(false,List.of(original),TOKEN,"The counter is unavailable."));
        for(var view:views){
            var rows=CityEquipmentTerminalRows.rows(view);
            assertFalse(rows.isEmpty());
            assertTrue(rows.stream().flatMap(row->row.lines().stream()).anyMatch(view.message()::equals));
            assertTrue(offers(rows).isEmpty(),"Unavailable stock or a missing owner token must not become a purchase action");
            rows.forEach(CityEquipmentTerminalRowsTest::assertWireBounds);
        }
    }

    private static List<Row> offers(List<Row> rows) {
        return rows.stream().filter(row->row.actions().stream().anyMatch(action->action.verb().equals("equipment_buy"))).toList();
    }

    private static Action purchase(Row row) {
        var actions=row.actions().stream().filter(action->action.verb().equals("equipment_buy")).toList();
        assertEquals(1,actions.size());
        return actions.getFirst();
    }

    private static void assertWireBounds(Row row) {
        assertText(row.title(),160);
        assertTrue(row.lines().size()<=3);
        assertTrue(row.actions().size()<=3);
        row.lines().forEach(line->assertText(line,256));
        for(var action:row.actions()){
            assertText(action.label(),48);
            assertText(action.verb(),32);
            assertText(action.target(),192);
            assertText(action.value(),192);
        }
    }

    private static void assertText(String text,int maximum) {
        assertTrue(text.length()<=maximum,"Text must fit the terminal wire budget of "+maximum);
        for(int index=0;index<text.length();index++){
            char character=text.charAt(index);
            if(Character.isHighSurrogate(character)){
                assertTrue(index+1<text.length()&&Character.isLowSurrogate(text.charAt(index+1)),"Clipping must preserve complete Unicode characters");
                index++;
            }else assertFalse(Character.isLowSurrogate(character),"Text must not contain an orphaned surrogate");
        }
    }
}
