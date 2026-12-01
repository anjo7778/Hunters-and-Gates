package com.huntersandgates.client.settings;

/** Native screen keeps its original dimensions; one uniform transform serves draw and input. */
public record NativeHubViewport(int width,int height,double x,double y,double scale) {
    public static final int TOP=24, BOTTOM=24, SIDE=9;
    public static NativeHubViewport fit(int width,int height){
        if(width<320||height<240)return new NativeHubViewport(width,height,0,0,1);
        double scale=Math.min((width-2d*SIDE)/width,(height-TOP-BOTTOM)/(double)height);
        double x=(width-width*scale)/2d;
        double y=TOP+(height-TOP-BOTTOM-height*scale)/2d;
        return new NativeHubViewport(width,height,x,y,scale);
    }
    public boolean framed(){return scale<1;}
    public double right(){return x+width*scale;}
    public double bottom(){return y+height*scale;}
    public double nativeX(double actual){return (actual-x)/scale;}
    public double nativeY(double actual){return (actual-y)/scale;}
    public double actualX(double nativeX){return x+nativeX*scale;}
    public double actualY(double nativeY){return y+nativeY*scale;}
    public boolean contains(double px,double py){return px>=x&&px<right()&&py>=y&&py<bottom();}
    public int homeX(){return SIDE;}
    public int homeY(){return height-21;}
    public int homeWidth(){return Math.min(112,(width-3*SIDE)/3);}
    public int controlHeight(){return 17;}
    public int fullX(){return width-SIDE-homeWidth();}
    public boolean homeHit(double px,double py){return framed()&&px>=homeX()&&px<homeX()+homeWidth()&&py>=homeY()&&py<homeY()+controlHeight();}
    public boolean fullHit(double px,double py){return framed()&&px>=fullX()&&px<fullX()+homeWidth()&&py>=homeY()&&py<homeY()+controlHeight();}
}
