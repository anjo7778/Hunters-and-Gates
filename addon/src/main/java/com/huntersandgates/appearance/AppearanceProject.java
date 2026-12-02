package com.huntersandgates.appearance;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Base64;

/** Imports only local UV pixels and supported body/model fields from the v2 Studio project.
 * Camera, browser lighting, material maps and accessories stay browser-only.
 * A data URI is decoded locally; never dereference remote URLs.
 */
public final class AppearanceProject {
    public static final int MAX_PROJECT_BYTES=100*1024*1024;
    private static final String PNG="data:image/png;base64,";
    private AppearanceProject(){}
    public static LocalSkinFile.Selection read(Path path) throws IOException {
        if(!Files.isRegularFile(path)||!path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json"))
            throw new IOException("Select a local HD Skin Studio JSON project");
        try(var in=Files.newInputStream(path)){
            byte[] raw=in.readNBytes(MAX_PROJECT_BYTES+1);
            if(raw.length>MAX_PROJECT_BYTES)throw new IOException("Appearance project exceeds 100 MiB");
            return parse(new String(raw,StandardCharsets.UTF_8));
        }
    }
    public static LocalSkinFile.Selection parse(String json) {
        if(json==null||json.length()>MAX_PROJECT_BYTES)throw new IllegalArgumentException("Invalid appearance project size");
        var root=JsonParser.parseString(json).getAsJsonObject();
        if(!"hd-skin-studio".equals(string(root,"schema",""))||!"2".equals(string(root,"version","")))
            throw new IllegalArgumentException("Expected HD Skin Studio v2 project");
        String data=string(root,"sourcePNG","");
        if(!data.startsWith(PNG)||data.length()-PNG.length()>4L*((SkinPngRules.MAX_BYTES+2L)/3L))
            throw new IllegalArgumentException("Missing or oversized embedded PNG");
        byte[] png=Base64.getDecoder().decode(data.substring(PNG.length()));
        int size=SkinPngRules.dimension(png);
        var s=root.getAsJsonObject("settings");
        if(s==null)throw new IllegalArgumentException("Missing appearance settings");
        String model=string(s,"body","classic");
        if(!model.equals("classic")&&!model.equals("slim"))throw new IllegalArgumentException("Unknown arm model");
        var d=BodyShape.DEFAULT;
        // In the original Studio's Cinematic mode, body deformation is active
        // even if Shaped torso was unchecked (unless artwork-first was selected).
        boolean enabled=bool(s,"bodyContour",false)||("cinematic".equals(string(root,"mode",""))&&!bool(s,"artworkFirst",false));
        var shape=new BodyShape(enabled,bool(s,"layers",d.layers()),bool(s,"connectedLayers",d.connectedLayers()),
                number(s,"chestProjection",d.chestProjection()),number(s,"chestWidth",d.chestWidth()),
                number(s,"chestHeight",d.chestHeight()),number(s,"waistContour",d.waistContour()),
                number(s,"hipWidth",d.hipWidth()),number(s,"shoulderWidth",d.shoulderWidth()),
                number(s,"limbTaper",d.limbTaper()),number(s,"layerGap",d.layerGap()),number(s,"clothShell",d.clothShell()));
        return new LocalSkinFile.Selection(png,model.equals("slim"),shape,FaceAnimation.parse(root,size));
    }
    private static String string(JsonObject o,String name,String fallback) {
        if(!o.has(name))return fallback;
        JsonElement e=o.get(name);
        if(!e.isJsonPrimitive()||e.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException("Invalid "+name);
        return e.getAsString();
    }
    private static double number(JsonObject o,String name,double fallback) {
        return Double.parseDouble(string(o,name,Double.toString(fallback)));
    }
    private static boolean bool(JsonObject o,String name,boolean fallback){
        if(!o.has(name))return fallback;
        var e=o.get(name);
        if(!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException("Invalid "+name);
        return e.getAsBoolean();
    }
}
