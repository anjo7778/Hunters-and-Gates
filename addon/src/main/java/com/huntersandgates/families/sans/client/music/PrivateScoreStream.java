package com.huntersandgates.families.sans.client.music;

import java.io.IOException;
import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.Util;
import net.minecraft.client.sounds.AudioStream;

/** Identifies only our owned native stream. Native decoder, buffers, source,
 * looping and position remain owned by Minecraft. No audio is copied/cached. */
public final class PrivateScoreStream implements AudioStream,PendingPrivateStreams.Pending {
    private static final int PENDING=0,ATTACHED=1,CLOSED=2;
    private final AudioStream original;
    private final JudgmentScoreSound owner;
    private final AtomicInteger state=new AtomicInteger(PENDING);
    private final AtomicBoolean decoderClosed=new AtomicBoolean();
    PrivateScoreStream(AudioStream original,JudgmentScoreSound owner){this.original=original;this.owner=owner;}
    public boolean pauseRequested(){return owner.nativePauseRequested();}
    public boolean playbackAllowed(){return state.get()==ATTACHED&&!owner.playbackClosed();}
    /** Invoked only by the owned-stream native Channel attachment hook. */
    public boolean attachToNativeChannel(){
        if(!owner.beginAttach(this)||!state.compareAndSet(PENDING,ATTACHED)||owner.playbackClosed()){
            closeOnAudioThread();return false;
        }
        return true;
    }
    @Override public void abandonBeforeAttach(){
        if(!state.compareAndSet(PENDING,CLOSED))return;
        owner.released(this);
        // Native ChannelHandle may already have disappeared when a decoder
        // future completes. Such a stream never receives native Channel.close.
        // Mark it closed immediately, then release IO off the client thread.
        try{Util.ioPool().execute(this::closeDecoderQuietly);}
        catch(RejectedExecutionException shutdown){closeDecoderQuietly();}
    }
    public void closeOnAudioThread(){
        try{close();}catch(IOException failure){logClose(failure);}
    }
    private void logClose(IOException failure){
        System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,"Private decoder cleanup failed",failure);
    }
    private void closeDecoderQuietly(){try{closeDecoder();}catch(IOException failure){logClose(failure);}}
    private void closeDecoder()throws IOException{
        if(!decoderClosed.compareAndSet(false,true))return;
        try{original.close();}catch(RuntimeException failure){throw new IOException("Private decoder close failed",failure);}
    }
    @Override public AudioFormat getFormat(){
        try{return original.getFormat();}catch(RuntimeException failure){owner.streamFailed();throw failure;}
    }
    @Override public ByteBuffer read(int bytes)throws IOException{
        if(state.get()!=ATTACHED)return null;
        try{return original.read(bytes);}
        catch(IOException failure){owner.streamFailed();throw failure;}
        catch(RuntimeException failure){owner.streamFailed();throw new IOException("Private native decoder failed",failure);}
    }
    @Override public void close()throws IOException{state.set(CLOSED);owner.released(this);closeDecoder();}
}
