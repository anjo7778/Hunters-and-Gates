package com.huntersandgates.monarch.input.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Small local display preference only. No native character/world data. */
public record RangedHudLayout(boolean enabled,boolean autoHide,double x,double y,double scale,double opacity) {
    public static final RangedHudLayout DEFAULT=new RangedHudLayout(false,true,1,.4,1,.8);
    public RangedHudLayout {
        if(!Double.isFinite(x)||x<0||x>1||!Double.isFinite(y)||y<0||y>1
                ||!Double.isFinite(scale)||scale<.65||scale>1.5||!Double.isFinite(opacity)||opacity<.25||opacity>1)
            throw new IllegalArgumentException("Invalid finite Sans HUD layout");
    }
    public static RangedHudLayout decode(String text){
        if(text==null||text.length()>192)throw new IllegalArgumentException("Bounded layout required");
        var p=text.strip().split(":",-1);if(p.length!=7||!p[0].equals("1")||!p[1].matches("true|false")||!p[2].matches("true|false"))throw new IllegalArgumentException("Unknown layout format");
        return new RangedHudLayout(Boolean.parseBoolean(p[1]),Boolean.parseBoolean(p[2]),Double.parseDouble(p[3]),Double.parseDouble(p[4]),Double.parseDouble(p[5]),Double.parseDouble(p[6]));
    }
    public String encode(){return "1:"+enabled+":"+autoHide+":"+x+":"+y+":"+scale+":"+opacity+"\n";}
    public static RangedHudLayout load(Path file){
        try{if(Files.isSymbolicLink(file)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>192)return DEFAULT;
            return decode(Files.readString(file,StandardCharsets.UTF_8));}
        catch(IOException|IllegalArgumentException invalid){return DEFAULT;}
    }
    public void save(Path file)throws IOException {
        var path=file.toAbsolutePath().normalize();var parent=path.getParent();
        if(Files.isSymbolicLink(parent)||Files.isSymbolicLink(path))throw new IOException("Keep existing linked layout untouched");
        Files.createDirectories(parent);var temporary=Files.createTempFile(parent,"hg-sans-hud-",".tmp");
        try{Files.writeString(temporary,encode(),StandardCharsets.UTF_8);
            try{Files.move(temporary,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException unsupported){Files.move(temporary,path,StandardCopyOption.REPLACE_EXISTING);}}
        finally{Files.deleteIfExists(temporary);}
    }
}
