package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.LocalSkinFile;
import com.huntersandgates.appearance.BodyShape;
import com.huntersandgates.appearance.FaceAnimation;
import com.huntersandgates.appearance.AppearanceProject;
import com.huntersandgates.appearance.SkinPngRules;
import com.huntersandgates.appearance.SkinShellEdges;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import org.lwjgl.opengl.GL11;
import java.io.*;
import java.nio.file.*;
import org.slf4j.Logger;

/**
 * The original SAO local-skin path adapted to Hunters & Gates without its world,
 * profile network, combat, or UI dependencies. Only the local integrated-world
 * player's texture is overridden. No remote fetch or account change occurs.
 * One retained texture, bounded candidate, no decoding or I/O in getSkin().
 */
public final class LocalAvatarSkins {
    private static final Logger LOG = LogUtils.getLogger();
    private static Path activePath;
    private static ResourceLocation texture;
    private static PlayerSkin.Model model = PlayerSkin.Model.WIDE;
    private static int size;
    private static BodyShape shape=BodyShape.DEFAULT;
    private static byte[] current;
    private static FaceAnimation faceData;
    private static PaintedAvatarFace faceRenderer;
    private static DynamicTexture dynamicTexture;
    private static SkinShellEdges.Mask edgeMask;
    private static long serial;
    static {
        PaintedEyeBridge.install((player,left)->{
            var mc=Minecraft.getInstance();
            if(player!=mc.player||!allowed(mc)||faceRenderer==null||texture==null||!path(mc).equals(activePath)||!faceRenderer.hasEyeMasks())
                return new PaintedEyeBridge.Result(false,null);
            return new PaintedEyeBridge.Result(true,faceRenderer.eyeMask(mc,texture,left));
        });
    }
    private LocalAvatarSkins() {}

    public static boolean allowed(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.getSingleplayerServer() != null;
    }

    private static Path path(Minecraft mc) {
        return mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                .resolve("huntersgates-appearance").resolve(mc.player.getUUID() + ".avatar");
    }

    public static int size() { return size; }
    public static boolean animatedFace(){return faceRenderer!=null;}
    public static void speak(Minecraft mc,int length){if(allowed(mc)&&faceRenderer!=null&&path(mc).equals(activePath))faceRenderer.speak(length);}
    public static void animateFace(Minecraft mc){
        if(allowed(mc)&&faceRenderer!=null&&dynamicTexture!=null&&path(mc).equals(activePath)&&!mc.isPaused())faceRenderer.render(dynamicTexture);
    }
    public static BodyShape shape(){return shape;}
    public static SkinShellEdges.Mask edgeMask(){return edgeMask;}
    public static PlayerSkin.Model model() { return model; }
    public static ResourceLocation texture() { return texture; }

    public static PlayerSkin override(AbstractClientPlayer actor, PlayerSkin original) {
        var mc = Minecraft.getInstance();
        if (actor != mc.player || !allowed(mc) || texture == null || !path(mc).equals(activePath)) return original;
        return new PlayerSkin(texture, null, original.capeTexture(), original.elytraTexture(), model, false);
    }

    public static void sync(Minecraft mc) {
        RenderSystem.assertOnRenderThread();
        if (!allowed(mc)) {
            if (activePath != null || texture != null) release(mc);
            activePath = null;
            return;
        }
        Path next = path(mc);
        if (next.equals(activePath)) return;
        release(mc);
        activePath = next;
        if (!Files.isRegularFile(next)) return;
        try {
            var saved = LocalSkinFile.read(next);
            install(mc, saved.png(), saved.slim() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, saved.shape(),saved.face(),false);
        } catch (IOException | RuntimeException ex) {
            LOG.warn("Invalid local Hunters & Gates appearance; retaining account skin", ex);
        }
    }

    public static void importSkin(Minecraft mc, Path source, PlayerSkin.Model selected) throws IOException {
        if (!allowed(mc)) throw new IOException("Open a local singleplayer world first");
        sync(mc);
        install(mc, LocalSkinFile.readPng(source), selected, BodyShape.DEFAULT,null,true);
    }

    public static void importProject(Minecraft mc,Path source)throws IOException{
        if(!allowed(mc))throw new IOException("Open a local singleplayer world first");
        sync(mc);
        var selection=AppearanceProject.read(source);
        install(mc,selection.png(),selection.slim()?PlayerSkin.Model.SLIM:PlayerSkin.Model.WIDE,selection.shape(),selection.face(),true);
    }
    public static void changeShape(Minecraft mc,BodyShape selected)throws IOException{
        if(!allowed(mc))throw new IOException("Open a local singleplayer world first");
        sync(mc);
        if(current==null)throw new IOException("Import a skin first");
        LocalSkinFile.write(path(mc),current,model==PlayerSkin.Model.SLIM,selected,faceData);
        shape=selected;
    }

    public static void changeModel(Minecraft mc, PlayerSkin.Model selected) throws IOException {
        if (!allowed(mc)) throw new IOException("Open a local singleplayer world first");
        sync(mc);
        if (current != null && selected != model) {
            LocalSkinFile.write(path(mc), current, selected == PlayerSkin.Model.SLIM,shape,faceData);
            model = selected;
        }
    }

    public static void reset(Minecraft mc) throws IOException {
        if (!allowed(mc)) throw new IOException("Open a local singleplayer world first");
        Files.deleteIfExists(path(mc));
        release(mc);
        activePath = path(mc);
    }

    private static void install(Minecraft mc, byte[] bytes, PlayerSkin.Model selected, BodyShape selectedShape,FaceAnimation selectedFace,boolean save) throws IOException {
        RenderSystem.assertOnRenderThread();
        int n = SkinPngRules.requireTextureLimit(bytes, RenderSystem.maxSupportedTextureSize());
        int previousBinding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        NativeImage image = NativeImage.read(NativeImage.Format.RGBA, new ByteArrayInputStream(bytes));
        DynamicTexture candidate = null;
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("huntersgates", "avatar/local/" + (++serial));
        boolean registered = false;
        try {
            if (image.getWidth() != n || image.getHeight() != n)
                throw new IOException("Decoded dimensions differ from the PNG header");
            int s = n / 64;
            if (!opaque(image, 8*s, 8*s, 16*s, 16*s) || !opaque(image, 20*s, 20*s, 28*s, 32*s))
                throw new IOException("Missing base face or torso; use a Minecraft UV skin");
            var candidateFace=selectedFace==null?null:new PaintedAvatarFace(image,selectedFace);
            final NativeImage decoded=image;
            var candidateMask=SkinShellEdges.capture(n,(x,y)->decoded.getPixelRGBA(x,y)>>>24);
            candidate = new DynamicTexture(image);
            image = null; // DynamicTexture owns the image.
            candidate.bind();
            // Check the actual GPU allocation, not only the decoded PNG dimensions.
            if (GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) != n
                    || GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) != n)
                throw new IOException("Graphics device did not allocate the full texture");
            mc.getTextureManager().register(id, candidate);
            registered = true;
            if (save) LocalSkinFile.write(path(mc), bytes, selected == PlayerSkin.Model.SLIM,selectedShape,selectedFace);
            release(mc);
            texture = id;
            model = selected;
            size = n;
            current = bytes;
            shape=selectedShape;
            edgeMask=candidateMask;
            faceData=selectedFace;
            faceRenderer=candidateFace;
            dynamicTexture=candidate;
            registered = false;
            candidate = null;
        } finally {
            if (registered) mc.getTextureManager().release(id);
            else if (candidate != null) candidate.close();
            if (image != null) image.close();
            // A successful replacement may have freed the previous texture.
            GlStateManager._bindTexture(previousBinding != 0 && GL11.glIsTexture(previousBinding) ? previousBinding : 0);
        }
    }

    private static boolean opaque(NativeImage image, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++)
            if ((image.getPixelRGBA(x, y) >>> 24) != 0) return true;
        return false;
    }

    private static void release(Minecraft mc) {
        if(net.neoforged.fml.ModList.get().isLoaded("epicfight"))NativeContourCache.clear();
        if(faceRenderer!=null)faceRenderer.close(mc);
        if (texture != null) mc.getTextureManager().release(texture);
        texture = null;
        current = null;
        faceData=null;
        faceRenderer=null;
        dynamicTexture=null;
        size = 0;
        model = PlayerSkin.Model.WIDE;
        shape=BodyShape.DEFAULT;
        edgeMask=null;
    }
    /** Keep optional native renderer classes out of the ordinary texture path. */
    private static final class NativeContourCache {
        static void clear(){EpicBodyContour.clearPreparedMeshes();}
    }
}
