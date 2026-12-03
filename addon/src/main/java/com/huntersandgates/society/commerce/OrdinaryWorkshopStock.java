package com.huntersandgates.society.commerce;

import static com.huntersandgates.society.commerce.CommerceState.*;

/** The original ordinary lot may be consumed only outside all other native
 * custody owners. Legacy unlocated stock keeps its existing local behavior;
 * a located lot must match the actual buyer's country. */
final class OrdinaryWorkshopStock {
    static boolean available(Lot lot,Owner owner,int country){
        return lot.owner.equals(owner)&&lot.status==LotStatus.STORED
            &&(lot.stockCountry==-1||lot.stockCountry==country)
            &&!lot.equipped&&!lot.uniqueAegis&&!lot.dutyArmament
            &&lot.dungeonMaterialSource==null&&!lot.materialProcessed&&lot.pressShop.isEmpty()
            &&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null&&lot.accessorySlot.isEmpty()
            &&lot.bidder==null&&lot.bid==0&&!lot.regionalBid&&lot.freight==null
            &&lot.workshopFor==null&&lot.refining==null&&lot.refiningFor==null;
    }
    private OrdinaryWorkshopStock(){}
}
