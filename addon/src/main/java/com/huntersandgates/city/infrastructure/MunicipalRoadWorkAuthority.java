package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/** Exact authority for one original buried road cell. A permit does not grant
 * excavation, materials, worker attendance, payment or a native block write.
 * Those obligations remain with the original reconstruction and road owners. */
public final class MunicipalRoadWorkAuthority {
    public record Permit(String infrastructure,String roads,String geometry,int country,
                         int fragment,String source,BlockPos position,MunicipalConduitGeometry.Channel channel){
        public Permit{
            if(!digest(infrastructure)||!digest(roads)||!digest(geometry)||country<0||country>=32
                    ||fragment<0||fragment>=MunicipalConduitCountryNetwork.ID_SLOTS
                    ||MunicipalConduitCountryNetwork.countryOf(fragment)!=country
                    ||source==null||source.isEmpty()||source.length()>128)
                throw new IllegalArgumentException("Invalid original road maintenance authority");
            position=Objects.requireNonNull(position).immutable();Objects.requireNonNull(channel);
        }
    }
    private MunicipalRoadWorkAuthority(){}
    private static boolean digest(String value){return value!=null&&value.matches("[a-f0-9]{64}");}

    public static Optional<Permit> admit(InfrastructurePlan infrastructure,RoadConstructionPlan roads,
            MunicipalConduitCountryNetwork.Entry country,MunicipalConduitNetworkLayout.Fragment fragment,
            MunicipalConduitNetworkLayout.Sample cell){
        Objects.requireNonNull(infrastructure);Objects.requireNonNull(roads);Objects.requireNonNull(country);
        Objects.requireNonNull(fragment);Objects.requireNonNull(cell);
        int global=country.globalId(fragment); // Refuse a copied or foreign fragment instance.
        var source=infrastructure.facility(country.layout().source(fragment.facility()).orElse(fragment.facility())).orElse(null);
        if(source==null||source.kind()!=FacilityKind.GOVERNMENT||!source.municipalCountryDistribution()||source.countryId()!=country.country()
                ||!country.layout().infrastructure().equals(infrastructure.fingerprint())
                ||!country.layout().roads().equals(roads.fingerprint())
                ||!fragment.cells().contains(cell)||cell.authority()!=MunicipalConduitNetworkLayout.ROAD
                ||infrastructure.at(cell.position().getX(),cell.position().getY(),cell.position().getZ()).isPresent())return Optional.empty();
        var column=roads.surface(cell.position().getX(),cell.position().getZ()).orElse(null);
        if(column==null||cell.position().getY()!=column.floorY()-cell.channel().depth()
                ||!roads.reserved(cell.position().getX(),cell.position().getY(),cell.position().getZ()))return Optional.empty();
        return Optional.of(new Permit(infrastructure.fingerprint(),roads.fingerprint(),country.layout().fingerprint(),
                country.country(),global,source.id(),cell.position(),cell.channel()));
    }

    /** Reload may rederive an evicted country, but may never relabel a saved
     * worksite after a geometry, source, road or construction authority change. */
    public static boolean matches(Permit permit,InfrastructurePlan infrastructure,RoadConstructionPlan roads,
            MunicipalConduitCountryNetwork.Entry country){
        if(permit==null||infrastructure==null||roads==null||country==null
                ||permit.country()!=country.country()||!permit.infrastructure().equals(infrastructure.fingerprint())
                ||!permit.roads().equals(roads.fingerprint())||!permit.geometry().equals(country.layout().fingerprint()))return false;
        int local=MunicipalConduitCountryNetwork.localOf(permit.fragment());
        if(local>=country.layout().fragments().size())return false;
        var fragment=country.layout().fragments().get(local);
        if(!country.layout().source(fragment.facility()).orElse(fragment.facility()).equals(permit.source()))return false;
        return fragment.cells().stream().filter(c->c.position().equals(permit.position())&&c.channel()==permit.channel())
                .anyMatch(c->admit(infrastructure,roads,country,fragment,c).filter(permit::equals).isPresent());
    }
}
