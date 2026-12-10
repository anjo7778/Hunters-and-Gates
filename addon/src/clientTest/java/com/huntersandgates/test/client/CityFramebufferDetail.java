package com.huntersandgates.test.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import java.util.HashSet;

/** Native framebuffer detail checks; a multicolor fog gradient is not a rendered scene. */
final class CityFramebufferDetail {
    private CityFramebufferDetail() {}

    static boolean hasWorldDetail(NativeImage image) {
        int sampledRows=0,structuredRows=0;
        for(int y=0;y<image.getHeight();y+=11){
            int previous=0;boolean seen=false,edge=false;sampledRows++;
            for(int x=0;x<image.getWidth();x+=11){
                int pixel=image.getPixelRGBA(x,y);
                if(seen)for(int channel=0;channel<3;channel++)
                    edge|=Math.abs(((pixel>>>(channel*8))&255)-((previous>>>(channel*8))&255))>=16;
                previous=pixel;seen=true;
            }
            // Local edges distinguish geometry from a smooth two-axis fog gradient.
            if(edge)structuredRows++;
        }
        return structuredRows>=Math.max(2,(sampledRows+11)/12);
    }

    static boolean hasDashboardDetail(NativeImage image) {
        int[] minimum = new int[48], maximum = new int[48];
        Arrays.fill(minimum, 255);
        var colors = new HashSet<Integer>();
        int width = image.getWidth(), height = image.getHeight();
        for (int y = 0; y < height; y += 2) for (int x = 0; x < width; x += 2) {
            int pixel = image.getPixelRGBA(x, y);
            if (colors.size() < 5) colors.add(pixel & 0xffffff);
            int luma = (299 * (pixel & 255) + 587 * ((pixel >>> 8) & 255)
                    + 114 * ((pixel >>> 16) & 255)) / 1000;
            int cell = Math.min(5, y * 6 / height) * 8 + Math.min(7, x * 8 / width);
            minimum[cell] = Math.min(minimum[cell], luma);
            maximum[cell] = Math.max(maximum[cell], luma);
        }
        int cells = 0, rows = 0, columns = 0;
        for (int i = 0; i < 48; i++) if (maximum[i] - minimum[i] >= 48) {
            cells++;
            rows |= 1 << (i / 8);
            columns |= 1 << (i % 8);
        }
        return colors.size() >= 5 && cells >= 6
                && Integer.bitCount(rows) >= 2 && Integer.bitCount(columns) >= 2;
    }
}
