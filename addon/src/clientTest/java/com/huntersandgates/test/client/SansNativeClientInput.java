package com.huntersandgates.test.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWNativeX11;

/** CI-only native X11 input for the dedicated Sans graphical fixture.
 * Default Monarch physical-key polling reads GLFW, so KeyMapping.setDown
 * alone is not a real key press. Never registered or shipped in production.
 * No native network packet, actor position or gameplay state is fabricated. */
final class SansNativeClientInput implements AutoCloseable {
    private final Minecraft mc;
    private final String window;
    private final Set<String> held=new LinkedHashSet<>();
    private boolean mouseHeld;
    private final ArrayDeque<Map<String,Object>> timings=new ArrayDeque<>();
    List<Map<String,Object>> commandTimings(){return List.copyOf(timings);}
    SansNativeClientInput(Minecraft mc){
        if(!"true".equals(System.getenv("CI"))||!Boolean.getBoolean("huntersgates.sansRangedClient")
                ||!System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("linux")
                ||!Files.isRegularFile(mc.gameDirectory.toPath().resolve("sans-ranged-client.marker.json")))
            throw new IllegalStateException("Dedicated marked CI Sans client required for native input");
        this.mc=mc;
        long id=GLFWNativeX11.glfwGetX11Window(mc.getWindow().getWindow());
        if(id==0)throw new IllegalStateException("Actual Minecraft X11 window required");
        window=Long.toUnsignedString(id);
    }
    private static void key(String value){
        if(value==null||value.length()>32||!value.matches("[A-Za-z0-9_+]+"))throw new IllegalArgumentException("Bounded native key symbol required");
    }
    private void command(String... arguments){
        var args=new ArrayList<String>();args.add("xdotool");args.addAll(List.of(arguments));
        long started=System.nanoTime();boolean completed=false;
        try{
            var process=new ProcessBuilder(args).redirectErrorStream(true).start();
            if(!process.waitFor(3,TimeUnit.SECONDS)){process.destroyForcibly();throw new IllegalStateException("Native CI input exceeded its bounded wait");}
            byte[] output=process.getInputStream().readNBytes(65537);
            if(process.exitValue()!=0||output.length>65536)throw new IllegalStateException("Native CI input failed: "+new String(output,0,Math.min(output.length,1024),StandardCharsets.UTF_8));
            completed=true;
        }catch(java.io.IOException failure){throw new IllegalStateException("Native CI input tool unavailable",failure);}
        catch(InterruptedException failure){Thread.currentThread().interrupt();throw new IllegalStateException("Native CI input interrupted",failure);}
        finally{if(timings.size()==64)timings.removeFirst();timings.addLast(Map.of("native_operation",arguments[0],"actual_elapsed_nanos",System.nanoTime()-started,"completed",completed));}
    }
    void focus(){command("windowfocus","--sync",window);}
    void down(String value){key(value);if(held.add(value)){focus();command("keydown",value);}}
    void up(String value){key(value);if(held.contains(value)){command("keyup",value);held.remove(value);}}
    void move(double guiX,double guiY){
        double scale=mc.getWindow().getGuiScale();
        int x=(int)Math.round(guiX*scale),y=(int)Math.round(guiY*scale);
        if(!Double.isFinite(guiX)||!Double.isFinite(guiY)||x<0||y<0||x>=mc.getWindow().getWidth()||y>=mc.getWindow().getHeight())
            throw new IllegalArgumentException("Actual in-window native widget coordinates required");
        focus();command("mousemove","--window",window,Integer.toString(x),Integer.toString(y));
    }
    void click(double guiX,double guiY){if(mouseHeld)throw new IllegalStateException("Finish original drag before a click");move(guiX,guiY);command("click","1");}
    void mouseDown(){if(mouseHeld)throw new IllegalStateException("One bounded native drag only");focus();mouseHeld=true;command("mousedown","1");}
    void mouseUp(){if(mouseHeld){command("mouseup","1");mouseHeld=false;}}
    void number(String value){
        if(value==null||value.length()>32||!value.matches("-?[0-9]+(?:\\.[0-9]+)?"))throw new IllegalArgumentException("Bounded numeric native edit text required");
        focus();command("type","--clearmodifiers","--delay","1","--",value);
    }
    @Override public void close(){
        RuntimeException first=null;
        try{mouseUp();}catch(RuntimeException failure){first=failure;}
        for(var value:List.copyOf(held))try{up(value);}catch(RuntimeException failure){if(first==null)first=failure;else first.addSuppressed(failure);}
        if(first!=null)throw first;
    }
}
