package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;

/** The observed deed pays for one real item and one completed repair. The
 * existing job holds the invoice across native callbacks; no new wallet,
 * external money flow or transfer to a later property owner is introduced. */
final class CityPropertyRepairFunding {
    private static final java.util.Map<String,Long> ORIGINAL_MATERIALS=java.util.Map.of(
            "minecraft:barrel",8L,"minecraft:lectern",12L,"minecraft:light_blue_bed",18L,
            "minecraft:smoker",16L,"minecraft:furnace",16L,"minecraft:polished_blackstone_slab",4L,"minecraft:stone_bricks",6L);
    private CityPropertyRepairFunding(){}

    static boolean managed(RepairJob job){return job!=null&&(job.funding!=null||job.roadTarget!=null);}
    static long materialPrice(String item){
        long legacy=RepairMaterialPolicy.price(item);return legacy>0?legacy:item==null?0:ORIGINAL_MATERIALS.getOrDefault(item,0L);
    }
    static String itemFor(RepairJob job,String block){
        if(!managed(job))return RepairMaterialPolicy.itemFor(block);
        String item="minecraft:water_cauldron".equals(block)?"minecraft:cauldron":block;
        return materialPrice(item)>0?item:null;
    }
    static long invoice(String item){long material=materialPrice(item);return material>0?material+1:0;}
    private static Owner payer(CityLifeState state,RepairJob job){
        if(job.funding!=null)return job.funding.owner();
        return job.roadTarget==null?null:Owner.publicOwner(job.roadTarget.country());
    }
    private static int country(CityLifeState state,RepairJob job){
        var property=state.property(job.facility);return job.roadTarget!=null?job.roadTarget.country():property==null?-1:property.country;
    }
    private static int city(CityLifeState state,RepairJob job){
        var property=state.property(job.facility);return job.roadTarget!=null?job.roadTarget.city():property==null?-1:property.city;
    }
    /** A deed change, rental or deceased owner stops new automatic spending.
     * Refunds below deliberately retain the original payer instead. */
    static boolean authorized(CityLifeState state,RepairJob job){
        if(!managed(job)||state.repairs.get(job.id)!=job||job.work!=RepairWork.RESTORE_BLOCK)return false;
        var property=state.property(job.facility);var owner=payer(state,job);
        if(property==null||owner==null||property.renter!=null)return false;
        if(job.roadTarget!=null){
            if(job.funding!=null||property.country!=job.roadTarget.country()||property.city!=job.roadTarget.city()
                    ||property.locked||!property.owner.equals(owner))return false;
        }else if(!property.owner.equals(owner)||property.version!=job.funding.propertyVersion())return false;
        if(job.upgradePolicy!=null&&!CityBuildingUpgrade.authorized(state,job))return false;
        if(owner.kind()==OwnerKind.PUBLIC)return owner.equals(Owner.publicOwner(property.country))&&state.publicFunds.containsKey(property.country);
        if(owner.kind()!=OwnerKind.CIVILIAN)return false;
        var person=state.civilian(owner.id());
        return person!=null&&person.health>0&&person.country==property.country&&person.city==property.city;
    }
    private static long balance(CityLifeState state,RepairJob job){
        var owner=payer(state,job);int country=country(state,job);
        if(owner==null)return -1;
        if(owner.kind()==OwnerKind.PUBLIC)return country>=0&&owner.equals(Owner.publicOwner(country))&&state.publicFunds.containsKey(country)?state.publicBalance(country):-1;
        var person=owner.kind()==OwnerKind.CIVILIAN?state.civilian(owner.id()):null;
        return person==null?-1:person.gold;
    }
    private static void balance(CityLifeState state,RepairJob job,long value){
        var owner=payer(state,job);
        if(owner.kind()==OwnerKind.PUBLIC)state.publicFunds.put(country(state,job),value);
        else state.civilian(owner.id()).gold=value;
    }
    private static boolean seller(CityLifeState state,RepairJob job,Business company){
        var property=company==null?null:state.property(company.facility);
        return company!=null&&state.business(company.facility)==company&&company.country==country(state,job)
                &&company.job==Job.ENGINEER&&property!=null&&property.city==city(state,job)&&property.kind.equals("WORKSHOP");
    }
    static boolean payable(CityLifeState state,RepairJob job,Business company,String item){
        long due=invoice(item),material=materialPrice(item);
        return due>0&&authorized(state,job)&&seller(state,job,company)
                &&company.cash<=CityLifeState.MAX_MONEY-due&&company.totalSales<=Long.MAX_VALUE-material
                &&(job.repairEscrow==due&&job.repairCargo!=null||job.repairEscrow==0
                        &&balance(state,job)>=due+(job.upgradePolicy==null?0:CityBuildingUpgrade.TREASURY_RESERVE));
    }
    /** Called immediately before the guarded native write, after attendance
     * and material identity have been checked. The original real cargo is
     * replaced by a payment receipt only when it enters that native attempt. */
    static boolean reserve(CityLifeState state,RepairJob job,Business company){
        var cargo=job.repairCargo;
        if(job.complete()||job.repairPayment!=null||cargo==null||cargo.cursor()!=job.cursor
                ||!cargo.item().equals(itemFor(job,job.blocks.get(job.cursor).block()))
                ||!cargo.carrier().equals(job.repairWorker)||state.civilian(cargo.carrier())==null
                ||!cargo.supplier().equals(company==null?null:company.facility)
                ||!payable(state,job,company,cargo.item()))return false;
        if(job.repairEscrow==0){
            job.repairEscrow=invoice(cargo.item());balance(state,job,balance(state,job)-job.repairEscrow);
        }
        committed(state,job);return true;
    }
    /** Metadata only: the item has entered a native write/handoff and is no
     * longer a second inventory owned by the payment record. */
    static void committed(CityLifeState state,RepairJob job){
        if(!managed(job)||state.repairs.get(job.id)!=job||job.repairCargo==null||job.repairPayment!=null
                ||job.repairEscrow!=invoice(job.repairCargo.item())||job.repairEscrow==0)
            throw new IllegalStateException("Repair payment lost its exact reserved cargo");
        job.repairPayment=job.repairCargo;job.repairCargo=null;state.changed();
    }
    /** A proven rollback restores the actual item. A full original account
     * retains its reserved money until it can accept the refund; no overflow
     * or transfer to a new deed owner is permitted. */
    static boolean rollback(CityLifeState state,RepairJob job){
        if(!managed(job)||state.repairs.get(job.id)!=job||job.repairPayment==null||job.repairCargo!=null
                ||job.repairEscrow!=invoice(job.repairPayment.item()))return false;
        job.repairCargo=job.repairPayment;job.repairPayment=null;state.changed();
        return refundHeld(state,job);
    }
    static boolean refundHeld(CityLifeState state,RepairJob job){
        if(job.repairEscrow==0)return true;
        if(!managed(job)||state.repairs.get(job.id)!=job||job.repairPayment!=null||job.repairCargo==null
                ||job.repairEscrow!=invoice(job.repairCargo.item()))return false;
        long balance=balance(state,job);
        if(balance<0||balance>CityLifeState.MAX_MONEY-job.repairEscrow)return false;
        balance(state,job,balance+job.repairEscrow);job.repairEscrow=0;state.changed();return true;
    }
    /** A settled original item earns its actual supplier price once. Only a
     * successful live native attempt may also earn labor; interrupted saves
     * conservatively settle material alone, never mint or refund that item. */
    static boolean settle(CityLifeState state,RepairJob job,boolean completed){
        var receipt=job.repairPayment;
        if(!managed(job)||state.repairs.get(job.id)!=job||receipt==null||job.repairCargo!=null||job.complete()
                ||receipt.cursor()!=job.cursor||!receipt.item().equals(itemFor(job,job.blocks.get(job.cursor).block()))
                ||job.repairEscrow!=invoice(receipt.item())||job.repairEscrow==0)return false;
        var company=state.business(receipt.supplier());long material=materialPrice(receipt.item());
        long charge=material+(completed?1:0),refund=job.repairEscrow-charge,balance=balance(state,job);
        if(!seller(state,job,company)||company.cash>CityLifeState.MAX_MONEY-charge
                ||company.totalSales>Long.MAX_VALUE-material||balance<0||balance>CityLifeState.MAX_MONEY-refund)return false;
        company.cash+=charge;company.totalSales+=material;balance(state,job,balance+refund);
        job.repairEscrow=0;job.repairPayment=null;state.changed();return true;
    }
}
