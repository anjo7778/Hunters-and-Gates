package com.huntersandgates.city.infrastructure;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.util.*;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure saved-policy/geometry controls, not native tree or asset evidence. */
final class MunicipalForestryPolicyTest {
 private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,String policy){
  return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,
    new InfrastructurePlan.Footprint(x,0,x+kind.width()-1,kind.depth()-1),64,Direction.NORTH,policy,List.of());
 }
 private static InfrastructurePlan plan()throws Exception{
  var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
  var kinds=List.of(FacilityKind.WORKSHOP,FacilityKind.GOVERNMENT,FacilityKind.SHOP,FacilityKind.APARTMENT,FacilityKind.HOUSE,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
  var facilities=new ArrayList<InfrastructurePlan.Facility>();
  for(int i=0;i<kinds.size();i++)facilities.add(facility(kinds.get(i),i*128,kinds.get(i)==FacilityKind.WORKSHOP?InfrastructurePlan.COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY:InfrastructurePlan.COUNTRY_DISTRIBUTION_TEMPLATE_POLICY));
  return constructor.newInstance(9L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
 }
 @Test void oldSupplierPolicyAndReservationRemainExactlyIndependent(){
  var old=facility(FacilityKind.WORKSHOP,0,InfrastructurePlan.COUNTRY_DISTRIBUTION_SUPPLIER_TEMPLATE_POLICY);
  var fresh=facility(FacilityKind.WORKSHOP,0,MunicipalForestryYard.SUPPLIER_POLICY);
  assertFalse(old.municipalForestry());assertTrue(fresh.municipalForestry());assertEquals(old.id(),fresh.id());assertEquals(old.site(),fresh.site());assertEquals(old.footprint(),fresh.footprint());assertEquals(old.rooms(),fresh.rooms());
  assertEquals(77,old.maximumY());assertEquals(88,fresh.maximumY());assertEquals(69,old.usableBounds().maxY);assertEquals(88,fresh.usableBounds().maxY);
  assertTrue(MunicipalForestryYard.observedCells(old).isEmpty());
 }
 @Test void newSupplierInheritsTheOriginalCountryStockWaterAndRepairCapabilities(){
  var f=facility(FacilityKind.WORKSHOP,0,MunicipalForestryYard.SUPPLIER_POLICY);
  assertTrue(f.municipalCountryDistribution()&&f.municipalDistribution()&&f.municipalServices()&&f.municipalDistrictSupplier()
   &&f.municipalMaterialProcessing()&&f.municipalStorageRecovery()&&f.municipalWorkshopAutonomy()&&f.municipalOreSupplier()
   &&f.municipalWaterSupplier()&&f.municipalRainWaterSupplier()&&f.municipalStructuralRepairPilot());
 }
 @Test void onlyAnOriginalPrimaryWorkshopCanUseTheExplicitNewPolicy(){
  assertThrows(IllegalArgumentException.class,()->facility(FacilityKind.GOVERNMENT,0,MunicipalForestryYard.SUPPLIER_POLICY));
  assertThrows(IllegalArgumentException.class,()->new InfrastructurePlan.Facility("f/0/0/workshop/1",new SiteKey(0,0),FacilityKind.WORKSHOP,
   new InfrastructurePlan.Footprint(0,0,31,31),64,Direction.NORTH,MunicipalForestryYard.SUPPLIER_POLICY,List.of()));
 }
 @Test void originalTreeObservationVolumeStaysBoundedInsideItsRealSource(){
  var f=facility(FacilityKind.WORKSHOP,0,MunicipalForestryYard.SUPPLIER_POLICY);var cells=MunicipalForestryYard.observedCells(f);
  assertEquals(13*13*21,cells.size());assertEquals(cells.size(),new HashSet<>(cells).size());
  assertTrue(cells.contains(MunicipalForestryYard.bed(f)));assertTrue(cells.stream().allMatch(p->f.footprint().contains(p.getX(),p.getZ())&&p.getY()>=f.minimumY()&&p.getY()<=f.maximumY()&&f.usableBounds().contains(p.getCenter())));
 }
 @Test void selectingFreshResourcesCannotPromoteOrRewriteTheOriginalSavedPlan()throws Exception{
  var old=plan();String before=old.fingerprint();var fresh=old.withMunicipalResourceYards();
  assertEquals(before,old.fingerprint());assertTrue(old.facilities().stream().noneMatch(InfrastructurePlan.Facility::municipalForestry));assertNotEquals(before,fresh.fingerprint());
  for(var f:old.facilities()){
   var next=fresh.facility(f.id()).orElseThrow();assertEquals(f.footprint(),next.footprint());assertEquals(f.entrance(),next.entrance());assertEquals(f.rooms(),next.rooms());
   if(f.kind()!=FacilityKind.WORKSHOP)assertEquals(f,next);
  }
  assertEquals(fresh.fingerprint(),fresh.withMunicipalResourceYards().fingerprint());assertSame(fresh,fresh.withCountryMunicipalDistribution());
 }
}
