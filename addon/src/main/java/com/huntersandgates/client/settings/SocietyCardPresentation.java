package com.huntersandgates.client.settings;

import com.huntersandgates.currency.client.CurrencyClientLabels;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Read-only native item-type icons, exact projected condition and work progress. */
final class SocietyCardPresentation {
    private SocietyCardPresentation(){}
    static List<String> lines(Card card){
        var result=new ArrayList<String>();
        if(card instanceof ItemPreview item)
            result.add("Item type: "+itemLine(item));
        else if(card instanceof QuotePreview quote){
            result.add(String.format(java.util.Locale.ROOT,CurrencyClientLabels.text("Quoted cost: %,d Credits · %d society days"),quote.gold(),quote.days()));
            if(quote.subject()!=null)result.add((quote.recipeOutput()?"Recipe result preview: ":"Held input at quote: ")+itemLine(quote.subject()));
            if(quote.offhand()!=null)result.add("Off-hand at quote: "+itemLine(quote.offhand()));
            if(quote.subject()!=null||quote.offhand()!=null)
                result.add("Type and visible metadata only; actual required ingredients and consumption are checked by the service.");
        }
        return List.copyOf(result);
    }
    /** Full review details stay in the dedicated pager, not in every directory row. */
    static List<String> reviewLines(Card card){
        var result=new ArrayList<>(lines(card));
        if(card instanceof ItemPreview item)result.addAll(item.metadata().details());
        else if(card instanceof QuotePreview quote){
            if(quote.subject()!=null){result.add("Subject metadata");result.addAll(quote.subject().metadata().details());}
            if(quote.offhand()!=null){result.add("Off-hand metadata");result.addAll(quote.offhand().metadata().details());}
        }
        return List.copyOf(result);
    }
    static String itemLine(ItemPreview item){
        return item.itemId()+" · count "+item.count()+(item.maxDamage()>0?" · durability "+item.remaining()+"/"+item.maxDamage():"");
    }
    static boolean icon(GuiGraphics g,Card card,int x,int y){
        ItemPreview preview=card instanceof ItemPreview item?item:card instanceof QuotePreview quote?quote.subject():null;
        if(preview==null)return false;
        var key=ResourceLocation.tryParse(preview.itemId());
        if(key==null)return false;
        var item=BuiltInRegistries.ITEM.getOptional(key).orElse(null);
        if(item==null)return false;
        var stack=new ItemStack(item);
        if(stack.isEmpty())return false;
        // Only a default local stack is constructed for its type icon. No arbitrary server components are rendered.
        g.renderItem(stack,x,y);return true;
    }
    static void progress(GuiGraphics g,WorkProgress work,int x,int y,int w){
        if(w<3)return;
        CivicTheme.surface(g,x,y,w,6,CivicStyle.HEADER,CivicStyle.EDGE);
        int filled=(int)((long)(w-2)*work.completed()/work.required());
        if(filled>0)g.fill(x+1,y+1,x+1+filled,y+5,CivicStyle.GOOD);
    }
}
