package com.huntersandgates.appearance;

/** Cosmetic parameters, in the same UV/model-pixel units as HD Skin Studio 3.1.
 * No hitbox, reach, player attributes, or animation ownership is changed.
 */
public record BodyShape(boolean enabled, boolean layers, boolean connectedLayers,
                        double chestProjection, double chestWidth, double chestHeight, double waistContour,
                        double hipWidth, double shoulderWidth, double limbTaper, double layerGap, double clothShell) {
    public static final BodyShape DEFAULT = new BodyShape(false,true,true,.85,1,7.8,.06,1.075,1.025,.12,.08,.14);
    public BodyShape {
        range(chestProjection,0,1.8,"chestProjection");
        range(chestWidth,.75,1.25,"chestWidth");
        range(chestHeight,6.75,8.75,"chestHeight");
        range(waistContour,0,.18,"waistContour");
        range(hipWidth,.85,1.35,"hipWidth");
        range(shoulderWidth,.85,1.35,"shoulderWidth");
        range(limbTaper,0,.35,"limbTaper");
        range(layerGap,.02,.35,"layerGap");
        range(clothShell,.02,.45,"clothShell");
    }
    private static void range(double v,double lo,double hi,String name) {
        if (!Double.isFinite(v)||v<lo||v>hi) throw new IllegalArgumentException("Invalid appearance value: "+name);
    }
    public BodyShape enabled(boolean value) {
        return new BodyShape(value,layers,connectedLayers,chestProjection,chestWidth,chestHeight,waistContour,hipWidth,shoulderWidth,limbTaper,layerGap,clothShell);
    }
    public BodyShape layers(boolean value) {
        return new BodyShape(enabled,value,connectedLayers,chestProjection,chestWidth,chestHeight,waistContour,hipWidth,shoulderWidth,limbTaper,layerGap,clothShell);
    }
    /** Hiding imported clothing layers is independent of body deformation. */
    public boolean requiresNativeMesh(){return enabled||!layers;}
    public BodyShape chest(double value) {
        return new BodyShape(enabled,layers,connectedLayers,Math.clamp(value,0,1.8),chestWidth,chestHeight,waistContour,hipWidth,shoulderWidth,limbTaper,layerGap,clothShell);
    }
    public enum Part { TORSO, ARM, LEG, HEAD }
    public record Point(double x,double y,double z) {
        Point minus(Point b){return new Point(x-b.x,y-b.y,z-b.z);}
        Point cross(Point b){return new Point(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        Point scale(double k){return new Point(x*k,y*k,z*k);}
        Point plus(Point b){return new Point(x+b.x,y+b.y,z+b.z);}
        Point unit(){double length=Math.sqrt(x*x+y*y+z*z);return length>1e-15?scale(1/length):this;}
    }
    private static double bump(double t){double a=Math.max(0,1-t*t);return a*a;}
    private static double smooth(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}

    /** HD Studio 3.1 fullBodyDeformer. Local coordinates: torso origin at hips,
     * arms at shoulder pivots, legs at hips; +Z forward, +Y upward. */
    public Point deform(Part part,Point p) {
        if (!enabled || part==Part.HEAD) return p;
        double x=p.x,y=p.y,z=p.z;
        return switch(part) {
            case TORSO -> {
                double taper=1-waistContour*bump((y-4.25)/2.5);
                double front=smooth((z+.3)/2.25);
                double lobes=bump((x-1.58)/(2.25*chestWidth))+bump((x+1.58)/(2.25*chestWidth));
                double edge=1-smooth((Math.abs(x)-3.45)/.55);
                double vertical=bump((y-chestHeight)/3);
                double shoulderBlend=smooth((y-7.5)/4.2),hipBlend=1-smooth((y-3.4)/4.8);
                double sx=1+(shoulderWidth-1)*.55*shoulderBlend+(hipWidth-1)*.65*hipBlend-waistContour*bump((y-5)/2.8)*.45;
                yield new Point(x*taper*sx,y,z+chestProjection*front*vertical*edge*Math.min(1.12,lobes)+Math.max(0,hipWidth-1)*.06*hipBlend*Math.max(0,1-Math.abs(x)/4));
            }
            case ARM -> {
                double top=smooth((y+10)/12),bot=1-top;
                yield new Point(x*(1+(shoulderWidth-1)*.28*top)*(1-limbTaper*.32*bot),y,z*(1+(shoulderWidth-1)*.10*top-limbTaper*.10*bot));
            }
            case LEG -> {
                double top=smooth((y+12)/12),bot=1-top;
                yield new Point(x*(1+(hipWidth-1)*.34*top)*(1-limbTaper*.22*bot),y,z*(1+(hipWidth-1)*.08*top));
            }
            case HEAD -> p;
        };
    }

    /** Finite-difference cofactor transform from the original Studio's shapedQuad.
     * Keeps surface normals consistent with the curved surface instead of old box normals. */
    public Point normal(Part part,Point p,Point n) {
        if(!enabled||part==Part.HEAD)return n;
        double e=.002;
        Point dx=deform(part,p.plus(new Point(e,0,0))).minus(deform(part,p.minus(new Point(e,0,0))));
        Point dy=deform(part,p.plus(new Point(0,e,0))).minus(deform(part,p.minus(new Point(0,e,0))));
        Point dz=deform(part,p.plus(new Point(0,0,e))).minus(deform(part,p.minus(new Point(0,0,e))));
        return dy.cross(dz).scale(n.x).plus(dz.cross(dx).scale(n.y)).plus(dx.cross(dy).scale(n.z)).unit();
    }
}
