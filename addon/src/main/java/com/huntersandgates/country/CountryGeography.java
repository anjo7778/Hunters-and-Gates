package com.huntersandgates.country;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Pinned offline country/area polygons. Pure geometry only; no network, chunks or mutable world owner. */
public final class CountryGeography {
    public static final String CATALOGUE_SHA256="ab3398b47c889282ccce59f498f0a22f1930f2321f425225e5a2218f4cb763f7";
    private static final double METERS_PER_DEGREE=111319.49166666667;
    private static final double MAX_MERCATOR_LATITUDE=85.05112878;
    public record Point(double longitude,double latitude) {
        public Point {if(!Double.isFinite(longitude)||!Double.isFinite(latitude)||longitude< -180||longitude>180||latitude< -90||latitude>90)throw new IllegalArgumentException("Invalid geographic coordinate");}
    }
    public record Projection(String mode,double worldScale) {
        public Projection {if(!Set.of("legacy","mercator").contains(mode)||!Double.isFinite(worldScale)||worldScale<=0||worldScale>100_000)throw new IllegalArgumentException("Invalid native geographic projection");}
        public double x(double longitude){return longitude*METERS_PER_DEGREE/worldScale;}
        public double z(double latitude){
            if(mode.equals("legacy"))return -latitude*METERS_PER_DEGREE/worldScale;
            double clamped=Math.max(-MAX_MERCATOR_LATITUDE,Math.min(MAX_MERCATOR_LATITUDE,latitude));
            return -(METERS_PER_DEGREE*180/Math.PI)*Math.log(Math.tan(Math.PI*.25+Math.toRadians(clamped)*.5))/worldScale;
        }
        public double longitude(double x){return x*worldScale/METERS_PER_DEGREE;}
        public double latitude(double z){return mode.equals("legacy")?-z*worldScale/METERS_PER_DEGREE:Math.toDegrees(Math.atan(Math.sinh(-z*worldScale/(METERS_PER_DEGREE*180/Math.PI))));}
        public boolean supports(double x,double z){
            if(!Double.isFinite(x)||!Double.isFinite(z)||Math.abs(x)>2_000_000||Math.abs(z)>2_000_000)return false;
            double lon=longitude(x),lat=latitude(z),limit=mode.equals("legacy")?90:MAX_MERCATOR_LATITUDE;
            return lon>=-180&&lon<=180&&lat>=-limit&&lat<=limit;
        }
    }
    /** Saved reference includes the exact catalogue and projection; missing/changed data never means rectangular ownership. */
    public record Reference(String code,String catalogueSha256,Projection projection) {
        public Reference {if(!CATALOGUE_SHA256.equals(catalogueSha256)||projection==null||!catalogue().containsKey(code))throw new IllegalArgumentException("Unknown or changed geographic country");}
        public Region region(){return catalogue().get(code);}
        public boolean contains(double x,double z){return projection.supports(x,z)&&region().contains(projection.longitude(x),projection.latitude(z));}
        public CountryModel.Bounds bounds(){
            double minX=Double.POSITIVE_INFINITY,minZ=minX,maxX=Double.NEGATIVE_INFINITY,maxZ=maxX;
            for(var polygon:region().polygons())for(var point:polygon.getFirst()){
                double x=projection.x(point.longitude()),z=projection.z(point.latitude());
                minX=Math.min(minX,x);maxX=Math.max(maxX,x);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);
            }
            int west=(int)Math.max(-2_000_000,Math.floor(minX)),north=(int)Math.max(-2_000_000,Math.floor(minZ));
            int east=(int)Math.min(2_000_000,Math.ceil(maxX)+1),south=(int)Math.min(2_000_000,Math.ceil(maxZ)+1);
            return new CountryModel.Bounds(west,north,east,south);
        }
        public boolean containsRectangle(int minX,int minZ,int maxX,int maxZ){
            if(minX>maxX||minZ>maxZ||!projection.supports(minX,minZ)||!projection.supports(maxX,maxZ))return false;
            return region().containsRectangle(projection.longitude(minX),projection.latitude(maxZ),projection.longitude(maxX),projection.latitude(minZ));
        }
    }
    public static final class Region {
        private final String code,name;private final Point label;
        private final List<List<List<Point>>> polygons;
        private final List<List<Ring>> prepared;
        public Region(String code,String name,Point label,List<List<List<Point>>> supplied) {
            if(code==null||!code.matches("[A-Z0-9]{3}")||name==null||name.isBlank()||name.length()>48||label==null||supplied==null||supplied.isEmpty())throw new IllegalArgumentException("Invalid geographic region");
            this.code=code;this.name=name;this.label=label;
            polygons=supplied.stream().map(p->{if(p.isEmpty())throw new IllegalArgumentException("Empty polygon");return p.stream().map(r->{
                if(r.size()<4||!r.getFirst().equals(r.getLast()))throw new IllegalArgumentException("Open polygon ring");return List.copyOf(r);
            }).toList();}).toList();
            prepared=polygons.stream().map(p->p.stream().map(Ring::new).toList()).toList();
        }
        public String code(){return code;}
        public String name(){return name;}
        public Point label(){return label;}
        public List<List<List<Point>>> polygons(){return polygons;}
        public boolean contains(double longitude,double latitude){
            if(!Double.isFinite(longitude)||!Double.isFinite(latitude)||longitude< -180||longitude>180||latitude< -90||latitude>90)return false;
            for(var polygon:prepared)if(inRing(polygon.getFirst(),longitude,latitude)){
                boolean hole=false;for(int i=1;i<polygon.size();i++)if(inRing(polygon.get(i),longitude,latitude)){hole=true;break;}
                if(!hole)return true;
            }
            return false;
        }
        /** A disconnected island is a separate component; holes never become land. */
        public int componentContaining(double longitude,double latitude){
            if(!Double.isFinite(longitude)||!Double.isFinite(latitude))return -1;
            for(int index=0;index<prepared.size();index++){
                var polygon=prepared.get(index);if(!inRing(polygon.getFirst(),longitude,latitude))continue;
                boolean hole=false;for(int i=1;i<polygon.size();i++)if(inRing(polygon.get(i),longitude,latitude)){hole=true;break;}
                if(!hole)return index;
            }
            return -1;
        }
        /** Complete polygon/rectangle intersection, including a tiny land island between all sampled corners. */
        public boolean intersectsRectangle(double west,double south,double east,double north){
            if(!Double.isFinite(west)||!Double.isFinite(south)||!Double.isFinite(east)||!Double.isFinite(north)||west>east||south>north||west< -180||east>180||south< -90||north>90)
                throw new IllegalArgumentException("Invalid coastal geographic rectangle");
            if(contains(west,south)||contains(east,south)||contains(east,north)||contains(west,north))return true;
            for(var polygon:prepared)for(var ring:polygon)if(crossesBox(ring,west,south,east,north))return true;
            return false;
        }
        /** Bounded attachment to the same native-projected land component as its source city. */
        public boolean componentNearRectangle(int component,Projection projection,int minX,int minZ,int maxX,int maxZ,int maximumDistance){
            if(component<0||component>=prepared.size()||maximumDistance<0||maximumDistance>2048||minX>maxX||minZ>maxZ)return false;
            if(!projection.supports(minX,minZ)||!projection.supports(maxX,maxZ))return false;
            double anchor=projection.longitude(((double)minX+maxX)*.5);
            for(var ring:prepared.get(component))for(int i=1;i<ring.xs.length;i++){
                double shift=360*Math.rint((anchor-(ring.west+ring.east)*.5)/360);
                double ax=projection.x(ring.xs[i-1]+shift),az=projection.z(ring.ys[i-1]),bx=projection.x(ring.xs[i]+shift),bz=projection.z(ring.ys[i]);
                if(Math.max(ax,bx)<minX-maximumDistance||Math.min(ax,bx)>maxX+maximumDistance||Math.max(az,bz)<minZ-maximumDistance||Math.min(az,bz)>maxZ+maximumDistance)continue;
                if(segmentBox(ax,az,bx,bz,minX,minZ,maxX,maxZ))return true;
                double nearest=Math.min(pointBoxDistance(ax,az,minX,minZ,maxX,maxZ),pointBoxDistance(bx,bz,minX,minZ,maxX,maxZ));
                for(double x:new double[]{minX,maxX})for(double z:new double[]{minZ,maxZ})nearest=Math.min(nearest,pointSegmentDistance(x,z,ax,az,bx,bz));
                if(nearest<=maximumDistance)return true;
            }
            return false;
        }
        private static double pointBoxDistance(double x,double z,int minX,int minZ,int maxX,int maxZ){return Math.hypot(Math.max(0,Math.max(minX-x,x-maxX)),Math.max(0,Math.max(minZ-z,z-maxZ)));}
        private static double pointSegmentDistance(double x,double z,double ax,double az,double bx,double bz){
            double dx=bx-ax,dz=bz-az,length=dx*dx+dz*dz,t=length==0?0:Math.max(0,Math.min(1,((x-ax)*dx+(z-az)*dz)/length));
            return Math.hypot(x-ax-t*dx,z-az-t*dz);
        }
        /** Full closed rectangle, including interior holes and concave boundary intrusions. Corners alone are insufficient. */
        public boolean containsRectangle(double west,double south,double east,double north){
            if(!Double.isFinite(west)||!Double.isFinite(south)||!Double.isFinite(east)||!Double.isFinite(north)||west>east||south>north||west< -180||east>180||south< -90||north>90)return false;
            for(var polygon:prepared){
                var shell=polygon.getFirst();
                if(!inRing(shell,west,south)||!inRing(shell,east,south)||!inRing(shell,east,north)||!inRing(shell,west,north))continue;
                boolean unsafe=false;
                for(int i=0;i<polygon.size()&&!unsafe;i++){
                    var ring=polygon.get(i);
                    if(crossesBox(ring,west,south,east,north)){unsafe=true;break;}
                    if(i>0&&(inRing(ring,west,south)||inRing(ring,east,south)||inRing(ring,east,north)||inRing(ring,west,north)))unsafe=true;
                }
                if(!unsafe)return true;
            }
            return false;
        }
    }
    /** Select real nearby regions only when every requested city fits wholly in its land polygon. No fictional fallback. */
    public static List<CountryModel.Country> generate(long seed,CountryConfig config,Projection projection){
        var ordered=catalogue().values().stream().sorted(Comparator
                .comparingDouble((Region r)->Math.hypot(projection.x(r.label().longitude())-config.originX(),projection.z(r.label().latitude())-config.originZ()))
                .thenComparing(Region::code)).toList();
        var result=new ArrayList<CountryModel.Country>();
        for(var region:ordered){
            Reference reference=new Reference(region.code(),CATALOGUE_SHA256,projection);CountryModel.Bounds bounds;
            try{bounds=reference.bounds();}catch(IllegalArgumentException outside){continue;}
            var cities=new ArrayList<CountryModel.City>();
            int x=(int)Math.floor(projection.x(region.label().longitude())),z=(int)Math.floor(projection.z(region.label().latitude()));
            // A terrain search can shift the capital one whole radius in each
            // direction. Reserve all nine candidate footprints before placing
            // regional lots. Old multi-country plans retain their original grid.
            boolean reserveCapital=config.countryCount()==1 && config.regionalCities()==4
                    && config.settlementLayout().modern();
            int step=2*Math.max(config.cityRadius(true),config.cityRadius(false))+64;
            if(reserveCapital) step+=config.cityRadius(false);
            int rotation=(int)Math.floorMod(CountryModel.mixed(seed,region.code().hashCode()),4);
            for(int candidate=0;candidate<2048&&cities.size()<=config.regionalCities();candidate++){
                int[] offset=spiral(candidate);int dx=offset[0],dz=offset[1];
                for(int turn=0;turn<rotation;turn++){int next=-dz;dz=dx;dx=next;}
                long cx=(long)x+(long)dx*step,cz=(long)z+(long)dz*step;
                int radius=config.cityRadius(cities.isEmpty());
                if(cx-radius< -2_000_000||cx+radius>=2_000_000||cz-radius< -2_000_000||cz+radius>=2_000_000)continue;
                int px=(int)cx,pz=(int)cz;
                if(!bounds.containsFootprint(px,pz,radius)||!reference.containsRectangle(px-radius,pz-radius,px+radius,pz+radius))continue;
                boolean overlaps=cities.stream().anyMatch(c->Math.abs((long)c.x()-px)<=c.radius()+radius&&Math.abs((long)c.z()-pz)<=c.radius()+radius);
                if(overlaps)continue;
                int id=cities.size();cities.add(new CountryModel.City(id,id==0?"Capital site":"Regional site "+id,px,pz,radius,id==0));
            }
            if(cities.size()!=config.regionalCities()+1)continue;
            var country=new CountryModel.Country(result.size(),region.name(),"Civic Assembly",association(region.name()),bounds,cities,CountryModel.Policy.defaults(),reference);
            result.add(config.settlementLayout().modern()?com.huntersandgates.city.infrastructure.GeographicCoastalPlacement.propose(seed,country,reserveCapital):country);
            if(result.size()==config.countryCount())return List.copyOf(result);
        }
        throw new IllegalStateException("The requested 1-32 real countries and complete city footprints do not fit this native projection; no rectangular fallback was assigned");
    }
    public record BorderPoint(int firstX,int firstZ,int secondX,int secondZ){}
    /** Shared polygon vertices, then two genuinely owned sides. Bounding-box contact alone is never a national border. */
    public static List<BorderPoint> borderCandidates(CountryModel.Country first,CountryModel.Country second){
        if(first.geography()==null||second.geography()==null||!first.geography().projection().equals(second.geography().projection()))return List.of();
        var a=first.geography();var b=second.geography();var projection=a.projection();
        var vertices=new HashSet<Point>();for(var polygon:a.region().polygons())for(var ring:polygon)vertices.addAll(ring);
        var shared=new HashSet<Point>();for(var polygon:b.region().polygons())for(var ring:polygon)for(var point:ring)if(vertices.contains(point))shared.add(point);
        var capitalA=first.cities().getFirst();var capitalB=second.cities().getFirst();
        var ordered=shared.stream().sorted(Comparator.comparingDouble((Point point)->
                Math.hypot(projection.x(point.longitude())-capitalA.x(),projection.z(point.latitude())-capitalA.z())
                +Math.hypot(projection.x(point.longitude())-capitalB.x(),projection.z(point.latitude())-capitalB.z()))
                .thenComparingDouble(Point::longitude).thenComparingDouble(Point::latitude)).limit(128).toList();
        var result=new ArrayList<BorderPoint>();
        for(var point:ordered){
            double px=projection.x(point.longitude()),pz=projection.z(point.latitude());
            if(!projection.supports(px,pz)||Math.abs(px)>1_999_960||Math.abs(pz)>1_999_960)continue;
            int x=(int)Math.round(px),z=(int)Math.round(pz);
            for(int axis=0;axis<2;axis++)for(int distance:new int[]{8,16,32}){
                int x0=x-(axis==0?distance:0),z0=z-(axis==1?distance:0),x1=x+(axis==0?distance:0),z1=z+(axis==1?distance:0);
                if(first.contains(x0,z0)&&second.contains(x1,z1)&&unionSegment(first,second,x0,z0,x1,z1))result.add(new BorderPoint(x0,z0,x1,z1));
                else if(first.contains(x1,z1)&&second.contains(x0,z0)&&unionSegment(first,second,x0,z0,x1,z1))result.add(new BorderPoint(x1,z1,x0,z0));
            }
        }
        return List.copyOf(result);
    }
    private static boolean unionSegment(CountryModel.Country a,CountryModel.Country b,int x0,int z0,int x1,int z1){
        var projection=a.geography().projection();
        return regionsCoverSegment(a.geography().region(),b.geography().region(),projection.longitude(x0),projection.latitude(z0),projection.longitude(x1),projection.latitude(z1));
    }
    /** Test every interval cut by an actual polygon edge, including slivers narrower than one Minecraft block. */
    static boolean regionsCoverSegment(Region a,Region b,double x0,double y0,double x1,double y1){
        var cuts=new TreeSet<Double>();cuts.add(0.0);cuts.add(1.0);
        for(var region:List.of(a,b))for(var polygon:region.prepared)for(var ring:polygon)addCrossings(ring,x0,y0,x1,y1,cuts);
        double previous=0;
        for(double t:cuts){
            for(double sample:new double[]{t,(previous+t)*.5}){
                double x=x0+(x1-x0)*sample,y=y0+(y1-y0)*sample;
                if(!a.contains(x,y)&&!b.contains(x,y))return false;
            }
            previous=t;
        }
        return true;
    }
    private static void addCrossings(Ring ring,double x0,double y0,double x1,double y1,Set<Double> result){
        double shift=360*Math.rint(((x0+x1)*.5-(ring.west+ring.east)*.5)/360);
        double rx=x1-x0,ry=y1-y0;
        for(int i=1;i<ring.xs.length;i++){
            double ax=ring.xs[i-1]+shift,ay=ring.ys[i-1],sx=ring.xs[i]-ring.xs[i-1],sy=ring.ys[i]-ay;
            double determinant=rx*sy-ry*sx,qx=ax-x0,qy=ay-y0;
            if(Math.abs(determinant)<1e-15){
                if(Math.abs(qx*ry-qy*rx)>1e-12)continue;
                double t0=Math.abs(rx)>Math.abs(ry)?qx/rx:qy/ry;
                double t1=Math.abs(rx)>Math.abs(ry)?(ax+sx-x0)/rx:(ay+sy-y0)/ry;
                if(Double.isFinite(t0)&&t0>0&&t0<1)result.add(t0);
                if(Double.isFinite(t1)&&t1>0&&t1<1)result.add(t1);
            }else{
                double t=(qx*sy-qy*sx)/determinant,u=(qx*ry-qy*rx)/determinant;
                if(t>0&&t<1&&u>=0&&u<=1)result.add(t);
            }
        }
    }
    private static String association(String name){return (name.length()>55?name.substring(0,55):name)+" Hunter Association";}
    private static int[] spiral(int index){
        if(index==0)return new int[]{0,0};int radius=(int)Math.ceil((Math.sqrt(index+1)-1)/2),side=2*radius;
        int delta=(2*radius+1)*(2*radius+1)-1-index;
        if(delta<side)return new int[]{radius-delta,-radius};delta-=side;
        if(delta<side)return new int[]{-radius,-radius+delta};delta-=side;
        if(delta<side)return new int[]{-radius+delta,radius};delta-=side;
        return new int[]{radius,radius-delta};
    }
    private CountryGeography(){}
    private static final class Catalogue {
        private static final Map<String,Region> DATA=load();
    }
    public static Map<String,Region> catalogue(){return Catalogue.DATA;}
    private static Map<String,Region> load(){
        try(var stream=CountryGeography.class.getResourceAsStream("/data/huntersgates/geography/natural-earth-50m.json")){
            if(stream==null)throw new IllegalStateException("Pinned offline geographic catalogue is missing");
            byte[] bytes=stream.readNBytes(4*1024*1024);
            if(stream.read()!=-1||!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(CATALOGUE_SHA256))throw new IllegalStateException("Pinned geographic catalogue bytes changed");
            var root=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            if(root.get("schema").getAsInt()!=1||root.getAsJsonArray("countries").size()!=242)throw new IllegalStateException("Geographic catalogue schema/count changed");
            Map<String,Region> regions=new TreeMap<>();int vertices=0;
            for(var raw:root.getAsJsonArray("countries")){
                var entry=raw.getAsJsonObject();var label=entry.getAsJsonArray("label");
                var polygons=new ArrayList<List<List<Point>>>();
                for(var polygon:entry.getAsJsonArray("polygons")){
                    var rings=new ArrayList<List<Point>>();
                    for(var ring:polygon.getAsJsonArray()){
                        var points=new ArrayList<Point>();
                        for(var coordinate:ring.getAsJsonArray()){
                            var point=coordinate.getAsJsonArray();points.add(new Point(point.get(0).getAsDouble(),point.get(1).getAsDouble()));
                            if(++vertices>150_000)throw new IllegalStateException("Geographic vertex bound exceeded");
                        }
                        rings.add(points);
                    }
                    polygons.add(rings);
                }
                Region region=new Region(entry.get("code").getAsString(),entry.get("name").getAsString(),new Point(label.get(0).getAsDouble(),label.get(1).getAsDouble()),polygons);
                if(regions.put(region.code(),region)!=null)throw new IllegalStateException("Duplicate geographic country");
            }
            return Collections.unmodifiableMap(regions);
        }catch(Exception failure){throw new IllegalStateException("Unable to load pinned offline geographic data",failure);}
    }
    private static double unwrap(double longitude,double anchor){return longitude+360*Math.rint((anchor-longitude)/360);}
    /** Precompute once; country-at queries never allocate vertex arrays or query a world. */
    private static final class Ring {
        final double[] xs,ys;final double west,east,south,north;
        Ring(List<Point> points){
            xs=new double[points.size()];ys=new double[points.size()];
            double x=points.getFirst().longitude(),minX=x,maxX=x,minY=90,maxY=-90;
            for(int i=0;i<points.size();i++){
                var p=points.get(i);x=i==0?x:unwrap(p.longitude(),x);xs[i]=x;ys[i]=p.latitude();
                minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,ys[i]);maxY=Math.max(maxY,ys[i]);
            }
            west=minX;east=maxX;south=minY;north=maxY;
        }
    }
    private static boolean inRing(Ring ring,double longitude,double latitude){
        double x=unwrap(longitude,(ring.west+ring.east)*.5);
        if(x<ring.west||x>ring.east||latitude<ring.south||latitude>ring.north)return false;
        boolean inside=false;
        for(int i=0,j=ring.xs.length-1;i<ring.xs.length;j=i++){
            double ax=ring.xs[j],ay=ring.ys[j],bx=ring.xs[i],by=ring.ys[i];
            double cross=(x-ax)*(by-ay)-(latitude-ay)*(bx-ax);
            if(Math.abs(cross)<1e-10&&x>=Math.min(ax,bx)&&x<=Math.max(ax,bx)&&latitude>=Math.min(ay,by)&&latitude<=Math.max(ay,by))return true;
            if((ay>latitude)!=(by>latitude)&&x<(bx-ax)*(latitude-ay)/(by-ay)+ax)inside=!inside;
        }
        return inside;
    }
    private static boolean crossesBox(Ring ring,double west,double south,double east,double north){
        double shift=360*Math.rint(((west+east)*.5-(ring.west+ring.east)*.5)/360);
        if(ring.east+shift<west||ring.west+shift>east||ring.north<south||ring.south>north)return false;
        for(int i=1;i<ring.xs.length;i++)if(segmentBox(ring.xs[i-1]+shift,ring.ys[i-1],ring.xs[i]+shift,ring.ys[i],west,south,east,north))return true;
        return false;
    }
    private static boolean segmentBox(double ax,double ay,double bx,double by,double west,double south,double east,double north){
        double low=0,high=1;double[] p={ax-bx,bx-ax,ay-by,by-ay},q={ax-west,east-ax,ay-south,north-ay};
        for(int i=0;i<4;i++){
            if(p[i]==0){if(q[i]<0)return false;}else{
                double t=q[i]/p[i];if(p[i]<0)low=Math.max(low,t);else high=Math.min(high,t);if(low>high)return false;
            }
        }
        return true;
    }
}
