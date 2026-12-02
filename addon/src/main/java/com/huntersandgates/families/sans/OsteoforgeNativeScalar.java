package com.huntersandgates.families.sans;

/** Native WoM keys can use different boxed numeric types. Only exact integral values are accepted. */
public final class OsteoforgeNativeScalar {
    private OsteoforgeNativeScalar(){}
    public static int integer(Object value){
        if(!(value instanceof Number n))throw new IllegalArgumentException("Expected numeric native value");
        double d=n.doubleValue();
        if(!Double.isFinite(d)||d<0||d>Integer.MAX_VALUE||d!=Math.rint(d))throw new IllegalArgumentException("Expected bounded integral native value");
        return (int)d;
    }
    public static Object like(Object type,int value){
        if(value<0)throw new IllegalArgumentException("Negative native value");
        if(type instanceof Integer)return value;
        if(type instanceof Long)return (long)value;
        if(type instanceof Float&&(double)(float)value==value)return (float)value;
        if(type instanceof Double)return (double)value;
        if(type instanceof Short&&value<=Short.MAX_VALUE)return (short)value;
        if(type instanceof Byte&&value<=Byte.MAX_VALUE)return (byte)value;
        throw new IllegalArgumentException("Unrepresentable native value");
    }
    public static boolean flag(Object value){
        if(value instanceof Boolean b)return b;
        int i=integer(value);if(i>1)throw new IllegalArgumentException("Invalid native stance");return i==1;
    }
    public static Object flagLike(Object type,boolean value){return type instanceof Boolean?value:like(type,value?1:0);}
}
