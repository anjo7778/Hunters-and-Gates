package com.huntersandgates.story.voice;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.lwjgl.system.MemoryUtil;

/** NeoForge's native stream hook plays validated local PCM without a pack reload or external mixer. */
public final class LocalSpeechSound extends SimpleSoundInstance {
    private final PcmWave wave;
    public LocalSpeechSound(LocalPiperSpeech.Clip clip, float volume) {
        super(ResourceLocation.fromNamespaceAndPath("huntersgates", "local_voice/" + clip.key()), SoundSource.VOICE,
                volume, 1, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        wave = clip.wave();
    }
    @Override public WeighedSoundEvents resolve(SoundManager manager) {
        sound = new Sound(location, ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, 16);
        var event = new WeighedSoundEvents(location, null); event.addSound(sound); return event;
    }
    @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound selected, boolean looping) {
        return CompletableFuture.completedFuture(new PcmStream(wave));
    }
    private static final class PcmStream implements AudioStream {
        private final PcmWave wave; private int position;
        PcmStream(PcmWave wave) { this.wave = wave; }
        @Override public AudioFormat getFormat() { return new AudioFormat(wave.sampleRate(), 16, 1, true, false); }
        @Override public ByteBuffer read(int requested) {
            int count = Math.min(Math.max(0, requested) & ~1, wave.bytes() - position);
            ByteBuffer buffer = MemoryUtil.memAlloc(count);
            wave.copyTo(buffer, position, count); position += count; return buffer.flip();
        }
        @Override public void close() { position = wave.bytes(); }
    }
}
