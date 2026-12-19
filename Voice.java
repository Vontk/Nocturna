package ar.noche.notas;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.*;
import android.net.Uri;
import java.nio.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class Voice {
    static native byte[] recognize(AssetManager assets, float[] pcm, int count);
    static String transcribe(Context c, Uri uri) throws Exception {
        System.loadLibrary("noche");
        Voice voice = new Voice();
        voice.decode(c, uri);
        if (voice.count < 1600 || voice.peak < .001f) return "";
        byte[] result = recognize(c.getAssets(), voice.pcm, voice.count);
        if (result == null) throw new IOException();
        return new String(result, StandardCharsets.UTF_8).trim();
    }

    // Mix down and average input samples over each 16 kHz output interval.
    private final float[] pcm = new float[16000 * 302];
    private int count, phase, frames;
    private float sum, peak;
    private void append(ByteBuffer b, MediaFormat format) throws IOException {
        int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
        int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
        int enc = format.getInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT);
        boolean floats = enc == AudioFormat.ENCODING_PCM_FLOAT;
        if ((!floats && enc != AudioFormat.ENCODING_PCM_16BIT) || rate < 8000 ||
            rate > 192000 || channels < 1 || channels > 16) throw new IOException();
        b.order(ByteOrder.nativeOrder());
        while (b.remaining() >= channels * (floats ? 4 : 2)) {
            float sample = 0;
            for (int i=0; i<channels; ++i) sample += floats ? b.getFloat() : b.getShort()/32768f;
            sum += sample / channels;
            frames++;
            phase += 16000;
            if (phase >= rate) {
                float value = sum / frames;
                peak = Math.max(peak, Math.abs(value));
                do {
                    if (count == pcm.length) throw new IOException("Duración excesiva");
                    pcm[count++] = value;
                    phase -= rate;
                } while (phase >= rate);
                sum = 0;
                frames = 0;
            }
        }
    }

    private void decode(Context context, Uri uri) throws IOException {
        MediaExtractor source = new MediaExtractor();
        MediaCodec codec = null;
        try {
            source.setDataSource(context,uri,null);
            for (int i=0; i<source.getTrackCount(); i++) {
                MediaFormat f = source.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("audio/")) continue;
                source.selectTrack(i);
                codec = MediaCodec.createDecoderByType(mime);
                codec.configure(f,null,null,0);
                codec.start();
                break;
            }
            if (codec == null) throw new IOException();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean end = false;
            long deadline = android.os.SystemClock.elapsedRealtime()+90000;
            while (true) {
                if (android.os.SystemClock.elapsedRealtime()>deadline) throw new IOException();
                int in = end ? -1 : codec.dequeueInputBuffer(5000);
                if (in>=0) {
                    int n = source.readSampleData(codec.getInputBuffer(in),0);
                    end = n < 0;
                    codec.queueInputBuffer(in,0,Math.max(0,n),end ? 0 : source.getSampleTime(),
                        end ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    if (!end) source.advance();
                }
                int out = codec.dequeueOutputBuffer(info,5000);
                if (out<0) continue;
                if (info.size>0) append(codec.getOutputBuffer(out),codec.getOutputFormat(out));
                codec.releaseOutputBuffer(out,false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0) break;
            }
        } finally {
            source.release();
            if (codec != null) codec.release();
        }
    }
}
