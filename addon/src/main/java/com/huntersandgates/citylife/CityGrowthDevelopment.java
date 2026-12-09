package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState.Household;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/** Existing demand may request another paid roadside lot. Reservation only
 * appends immutable land metadata; the original construction owner must pay
 * for and physically place every foundation, terminal and building item. */
final class CityGrowthDevelopment {
    private CityGrowthDevelopment(){}
    static long nextRetailSales(CityLifeState state,InfrastructurePlan.Facility supplier){
        long previous=0;
        for(var project:state.developments()){
            if(project.housing())continue;
            var source=state.property(project.supplier);
            if(source!=null&&source.country==supplier.countryId()&&source.city==supplier.cityId())
                previous=Math.max(previous,project.observedSales);
        }
        return previous>CityLifeState.MAX_MONEY-DevelopmentPolicy.SALES_THRESHOLD?-1:previous+DevelopmentPolicy.SALES_THRESHOLD;
    }
    static List<Household> applicants(CityLifeState state,InfrastructurePlan.Facility target,String proof){
        return state.households.values().stream().filter(h->state.housingPossible(h,target.id(),target.countryId(),target.cityId(),proof))
                .sorted(Comparator.comparing(Household::id)).limit(32).toList();
    }
    static void advance(ServerLevel level,CityLifeState state,InfrastructurePlan plan,long cycle){
        if(state.reconstructionCommit||!MunicipalPowerService.bound(state,plan)||!level.getServer().isSameThread())return;
        var suppliers=plan.repairSuppliers().stream().filter(InfrastructurePlan.Facility::municipalConstructionWorkshop)
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
        if(suppliers.isEmpty())return;
        // One expensive loaded-land search per existing scheduler pass.
        // This persisted source cursor also advances past held or unloaded cities.
        int start=Math.floorMod(state.cityGrowthCursor,suppliers.size());
        for(int inspected=0;inspected<Math.min(4,suppliers.size());inspected++){
            var source=suppliers.get((start+inspected)%suppliers.size());
            int next=(start+inspected+1)%suppliers.size();
            if(state.cityGrowthCursor!=next){state.cityGrowthCursor=next;state.changed();}
            if(!CityDevelopment.sourceReady(level,state,source)||!CityDevelopment.loaded(level,source)
                    ||!state.commissionedDevelopment(source.countryId(),source.cityId())
                    ||state.developments().size()>=CityLifeState.MAX_DEVELOPMENTS
                    ||plan.growthReservations().stream().anyMatch(r->r.facility().site().equals(source.site())
                        &&(state.development(r.facility().id())==null||!state.development(r.facility().id()).commissioned)))continue;
            var company=state.business(source.id());
            if(company==null||company.employees.stream().map(state::civilian)
                    .noneMatch(c->CityDevelopment.eligible(state,c,company)&&!CityDevelopment.assigned(state,c)))continue;
            boolean housing=state.households.values().stream().anyMatch(h->{var home=state.property(h.home());
                return home!=null&&home.country==source.countryId()&&home.city==source.cityId()&&home.kind.equals("APARTMENT")
                    &&h.members().stream().map(state::civilian).filter(java.util.Objects::nonNull)
                        .mapToLong(c->Math.max(0,c.gold-100)).sum()>=CityLifeState.price("HOUSE")
                    &&state.housingReservations().stream().noneMatch(r->r.household.equals(h.id()));});
            long required=nextRetailSales(state,source);
            if(!housing&&(required<0||CityDevelopment.realizedSales(state,source)<required))continue;
            var candidate=InfrastructureServer.previewGrowth(level,source.site(),housing?FacilityKind.HOUSE:FacilityKind.SHOP).orElse(null);
            if(candidate==null)return;
            if(housing&&applicants(state,candidate.facility(),candidate.fingerprint()).stream().noneMatch(h->InfrastructureServer.isReady(level,h.home()))){
                // An apartment owner or an otherwise ineligible household is
                // not housing demand. Reuse only this still-unreserved empty
                // 16x16 land survey for a separately priced retail proposal;
                // no second native search or construction mutation occurs.
                if(required<0||CityDevelopment.realizedSales(state,source)<required)return;
                candidate=retailProposal(plan,candidate);if(candidate==null)return;housing=false;
            }
            var target=candidate.facility();var steps=DevelopmentBlueprint.steps(target);
            if(!CityDevelopment.registrationAvailable(state,target.id(),housing)
                    ||state.publicBalance(source.countryId())<DevelopmentPolicy.commitment(steps.size(),housing)+100
                    ||housing&&(state.publicBalance(source.countryId())>CityLifeState.MAX_MONEY-CityLifeState.price("HOUSE")
                        ||applicants(state,target,candidate.fingerprint()).stream().noneMatch(h->InfrastructureServer.isReady(level,h.home()))))return;
            var preview=plan.withGrowthReservation(candidate);
            if(!CityDevelopment.spareUtilities(level,state,preview,target))return;
            // Revalidate the identical native footprint/frontage after all
            // economic checks. No replacement candidate may inherit approval.
            if(InfrastructureServer.reserveLoaded(level,candidate).isPresent())state.changed();
            return;
        }
    }
    private static InfrastructurePlan.GrowthReservation retailProposal(InfrastructurePlan plan,InfrastructurePlan.GrowthReservation surveyed){
        var old=surveyed.facility();String prefix="f/"+old.countryId()+"/"+old.cityId()+"/shop/";int ordinal=1;
        while(plan.facility(prefix+ordinal).isPresent())ordinal++;
        if(ordinal>InfrastructurePlan.MAX_GROWTH_LOTS_PER_SITE||old.footprint().width()!=FacilityKind.SHOP.width()
                ||old.footprint().depth()!=FacilityKind.SHOP.depth())return null;
        var shop=new InfrastructurePlan.Facility(prefix+ordinal,old.site(),FacilityKind.SHOP,old.footprint(),old.groundY(),old.facing(),
                InfrastructurePlan.EXTENSION_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,old.footprint(),old.groundY()));
        return new InfrastructurePlan.GrowthReservation(shop,surveyed.supplier(),surveyed.anchor(),surveyed.frontage(),surveyed.roadFingerprint());
    }
}
