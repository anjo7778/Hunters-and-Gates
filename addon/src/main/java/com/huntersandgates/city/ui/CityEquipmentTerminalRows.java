package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.citylife.CityEquipmentCounter;
import java.util.ArrayList;
import java.util.List;

/** Presents the original counter quote without copying its stock or issuing another lease. */
final class CityEquipmentTerminalRows {
    private CityEquipmentTerminalRows() {}

    static List<Row> rows(CityEquipmentCounter.View view) {
        List<Row> rows=new ArrayList<>();
        rows.add(new Row("Workshop equipment",List.of(fit(view.message(),256),
                "Collect purchases in the Market warehouse.","Refresh for current stock and prices."),
                List.of(new Action("Market warehouse","market_open","",""))));
        for(int index=0;index<view.rows().size();index++){
            var offer=view.rows().get(index);
            String condition=offer.maxDamage()>0
                    ?"Durability "+(offer.maxDamage()-offer.damage())+"/"+offer.maxDamage()
                    :"Collect the original stack after purchase.";
            // Index the complete owner quote before terminal pagination adds or removes display rows.
            var actions=view.open()&&view.token()!=null
                    ?List.of(new Action("Buy stack · "+offer.totalPrice()+" gold","equipment_buy",view.token().toString(),Integer.toString(index)))
                    :List.<Action>of();
            rows.add(new Row(fit(offer.title(),160),List.of(fit(offer.item(),256),
                    "Stack: "+offer.quantity()+" · Total: "+offer.totalPrice()+" gold",condition),actions));
        }
        return List.copyOf(rows);
    }

    private static String fit(String text,int limit){
        if(text.length()<=limit)return text;
        int end=limit-1;
        if(Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end)+"…";
    }
}
