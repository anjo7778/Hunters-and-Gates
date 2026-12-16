package com.huntersandgates.city.ui;
import java.util.Set;
public final class ImportedDeskVisitsCheck {
    static int count;
    static void ok(boolean b){ if(!b)throw new AssertionError("case "+(count+1));count++; }
    static void refuses(Runnable r){try {r.run();}catch(IllegalStateException expected){count++;return;}throw new AssertionError();}
    public static void main(String[] args){
        var v=new ImportedDeskVisits<String,Object,Integer>(Set.of("office","guild"));
        String p=new String("account"), clone=new String("account");
        Object a=new Object(), b=new Object(), c=new Object();
        ok(v.reserved("office") && !v.reserved("ordinary"));
        refuses(()->v.activate("ordinary",a));
        ok(!v.observe(p,"office",1,10,x->true));
        v.activate("office",a);
        refuses(()->v.activate("office",b));
        refuses(()->v.activate("guild",a));
        ok(v.take(p,"office",11,true)==null);
        ok(!v.observe(p,"office",1,11,x->false));
        ok(v.observe(p,"office",2,11,x->x==a));
        ok(v.take(clone,"office",12,true)==null);
        var observed=v.take(p,"office",12,true);
        ok(observed.desk()==a && observed.position()==2);
        ok(v.take(p,"office",13,false)==observed);
        ok(v.take(p,"office",14,false)==null);
        ok(v.observe(p,"office",2,14,x->true));
        ok(v.take(p,"guild",15,true)==null && v.take(p,"office",16,true)==null);
        ok(v.observe(p,"office",2,16,x->true));
        ok(v.take(p,"office",1215,true)!=null && v.take(p,"office",1216,true)==null);
        ok(v.observe(p,"office",2,1200,x->true));
        ok(v.take(p,"office",1199,true)==null);
        ok(v.observe(p,"office",2,1200,x->true));
        v.close("office",a);
        ok(v.reserved("office") && v.take(p,"office",1201,true)==null);
        refuses(()->v.activate("office",a));
        v.activate("office",b);
        v.close("office",a);
        ok(v.observe(p,"office",3,1202,x->x==b));
        ok(!v.observe(p,"office",4,1203,x->false) && v.take(p,"office",1204,true)==null);
        ok(!v.observe(p,"office",5,1205,x->{v.close("office",b);return true;}));
        v.activate("guild",c);
        ok(v.observe(p,"guild",6,1206,x->true));
        v.forget(p);
        ok(v.take(p,"guild",1207,true)==null);
        ok(v.active("guild",c) && !v.active("office",c));
        ok(!v.active("office",null) && !v.active("ordinary",null));
        ok(v.observe(p,"guild",7,1211,x->true));
        v.close("guild",b);
        ok(v.active("guild",c));
        ok(v.take(p,"guild",1212,true).position()==7);
        v.close("guild",c);
        ok(!v.active("guild",c) && v.reserved("guild"));
        ok(v.take(p,"guild",1213,false)==null);
        System.out.println("PASS "+count+" isolated click checks");
    }
}
