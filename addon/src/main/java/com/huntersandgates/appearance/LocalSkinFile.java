package com.huntersandgates.appearance;

import java.io.*;
import java.nio.file.*;

/** World-local, versioned texture/model storage. The file is never networked.
 * The client installs only a fully decoded texture; this class validates its envelope.
 */
public final class LocalSkinFile {
    private static final int MAGIC_V1 = 0x48474101;
    private static final int MAGIC_V2 = 0x48474102;
    private static final int MAGIC_V3 = 0x48474103; // painted face
    private static final int MAGIC = 0x48474104; // painted face + per-pose iris masks
    private LocalSkinFile() {}

    public record Selection(byte[] png, boolean slim, BodyShape shape, FaceAnimation face) {
        public Selection(byte[] png,boolean slim,BodyShape shape){this(png,slim,shape,null);}
        public Selection(byte[] png,boolean slim){this(png,slim,BodyShape.DEFAULT);}
    }

    public static byte[] readPng(Path path) throws IOException {
        if (!Files.isRegularFile(path) || !path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
            throw new IOException("Select a PNG skin file");
        try (var in = Files.newInputStream(path)) {
            byte[] bytes = in.readNBytes(SkinPngRules.MAX_BYTES + 1);
            SkinPngRules.dimension(bytes);
            return bytes;
        }
    }

    public static Selection read(Path path) throws IOException {
        try (var in = new DataInputStream(Files.newInputStream(path))) {
            int magic=in.readInt();
            if (magic != MAGIC && magic != MAGIC_V3 && magic != MAGIC_V2 && magic != MAGIC_V1) throw new IOException("Unknown appearance format");
            int model = in.readUnsignedByte();
            if (model != 0 && model != 1) throw new IOException("Unknown player model");
            int length = in.readInt();
            if (length < 33 || length > SkinPngRules.MAX_BYTES) throw new IOException("Invalid saved skin length");
            byte[] bytes = in.readNBytes(length);
            if (bytes.length != length) throw new IOException("Truncated skin data");
            int size=SkinPngRules.dimension(bytes);
            BodyShape shape=magic==MAGIC_V1?BodyShape.DEFAULT:readShape(in);
            FaceAnimation face=(magic==MAGIC||magic==MAGIC_V3)?FaceAnimation.read(in,size,magic==MAGIC):null;
            if(in.read()!=-1)throw new IOException("Trailing appearance data");
            return new Selection(bytes, model == 1,shape,face);
        }
    }

    public static void write(Path path, byte[] png, boolean slim) throws IOException {
        write(path,png,slim,BodyShape.DEFAULT);
    }

    public static void write(Path path, byte[] png, boolean slim, BodyShape shape) throws IOException {
        write(path,png,slim,shape,null);
    }

    public static void write(Path path, byte[] png, boolean slim, BodyShape shape, FaceAnimation face) throws IOException {
        int size=SkinPngRules.dimension(png);
        if(face!=null)face.requireSkinSize(size);
        java.util.Objects.requireNonNull(shape);
        Files.createDirectories(path.getParent());
        Path tmp = Files.createTempFile(path.getParent(), "avatar-", ".tmp");
        try {
            try (var out = new DataOutputStream(Files.newOutputStream(tmp))) {
                boolean withGlow=face!=null&&!face.eyeGlowMasks().isEmpty();
                out.writeInt(face==null?MAGIC_V2:withGlow?MAGIC:MAGIC_V3);
                out.writeByte(slim ? 1 : 0);
                out.writeInt(png.length);
                out.write(png);
                writeShape(out,shape);
                if(face!=null)face.write(out,withGlow);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                // Fail closed rather than discard the previous saved selection on a non-atomic filesystem.
                throw new IOException("Appearance folder does not support atomic replacement", ex);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
    private static boolean flag(DataInputStream in)throws IOException{
        int b=in.readUnsignedByte();if(b>1)throw new IOException("Invalid appearance flag");return b==1;
    }
    private static BodyShape readShape(DataInputStream in)throws IOException{
        try{return new BodyShape(flag(in),flag(in),flag(in),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),
                in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());}
        catch(IllegalArgumentException ex){throw new IOException("Invalid saved body settings",ex);}
    }
    private static void writeShape(DataOutputStream out,BodyShape s)throws IOException{
        out.writeBoolean(s.enabled());out.writeBoolean(s.layers());out.writeBoolean(s.connectedLayers());
        for(double d:new double[]{s.chestProjection(),s.chestWidth(),s.chestHeight(),s.waistContour(),s.hipWidth(),
                s.shoulderWidth(),s.limbTaper(),s.layerGap(),s.clothShell()})out.writeDouble(d);
    }
}
