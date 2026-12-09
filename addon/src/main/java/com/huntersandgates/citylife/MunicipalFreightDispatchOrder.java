package com.huntersandgates.citylife;

import java.util.function.IntPredicate;

/** Rotate only after a successful booking. Each original destination gets at
 * most one attempt per pass; existing booking/custody logic remains the owner. */
final class MunicipalFreightDispatchOrder {
    private MunicipalFreightDispatchOrder(){}

    static int next(int cursor,int size,IntPredicate book){
        if(size<=0)return 0;
        int start=Math.floorMod(cursor,size);
        for(int inspected=0;inspected<size;inspected++){
            int index=(start+inspected)%size;
            if(book.test(index))return (index+1)%size;
        }
        return start;
    }
}
