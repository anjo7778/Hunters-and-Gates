package com.huntersandgates.test;

/** Positive controller only. The shop's own quote, wallet and item delivery
 * are authoritative. No borrowing future earnings or retrying failed payments. */
final class TrialSupplyRules {
    private TrialSupplyRules() {}
    static boolean inputDue(int elapsed,int sinceInput,boolean injured,boolean using) {
        return injured && !using && elapsed>=0 && elapsed<600 && sinceInput>=40;
    }
    // The solo challenge separately requires nine full hunger icons.
    static boolean fieldInputDue(int elapsed,int sinceInput,boolean injured,int food,boolean using) {
        return food>=0 && food<=20 && inputDue(elapsed,sinceInput,injured || food<18,using);
    }
    static boolean mayShop(int food,boolean ownsFood,boolean freeHotbar,boolean tried,long wallet) {
        return food>=0 && food<18 && !ownsFood && freeHotbar && !tried && wallet>0;
    }
    // One serving per stage at most. Prefer a staple that can reach the
    // ordinary recovery threshold, then lower price, then higher nutrition.
    record Offer(int row,int price,int stock,int nutrition) {
        boolean eligible(long wallet) {
            return row>=0 && row<24 && price>0 && price<=16 && price<=wallet
                    && stock>0 && nutrition>=1 && nutrition<=40;
        }
        boolean prefer(Offer other,int hunger,long wallet) {
            if(hunger<0 || hunger>=18 || !eligible(wallet))return false;
            if(other==null || !other.eligible(wallet))return true;
            boolean enough=hunger+nutrition>=18, alternative=hunger+other.nutrition>=18;
            if(enough!=alternative)return enough;
            if(!enough && nutrition!=other.nutrition)return nutrition>other.nutrition;
            return price<other.price || price==other.price && nutrition>other.nutrition;
        }
    }
    record Snapshot(long wallet,long merchant,int stock,int held) {
        boolean settled(Snapshot after,Offer item) {
            return item.eligible(wallet) && stock==item.stock() && held==0 && merchant>=0
                    && merchant<=Long.MAX_VALUE-item.price()
                    && after.wallet==wallet-item.price() && after.merchant==merchant+item.price()
                    && after.stock==stock-1 && after.held==1;
        }
    }
}
