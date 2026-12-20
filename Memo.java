package ar.noche.notas;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.widget.Toast;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Memo extends Service {
    static final String CHANGED="ar.noche.notas.SAVED";
    static Memo active;
    static boolean requested;
    private MediaRecorder recorder;
    private ParcelFileDescriptor file;
    private Uri uri;
    private boolean started, closing, limitReached;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private long began;
    long elapsed(){return started?SystemClock.elapsedRealtime()-began:0;}
    float level(){
        if(!started || recorder==null)return 0;
        try{return (float)Math.sqrt(recorder.getMaxAmplitude()/32768f);}
        catch(IllegalStateException e){return 0;}
    }
    static void buzz(Context c, long... times) {
        c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(times,-1));
    }
    static void error(Context c) {
        buzz(c,0,100,90,100,90,100);
        Toast.makeText(c,"No se guardó la nota. Revisá micrófono, duración y espacio.",Toast.LENGTH_LONG).show();
    }
    static void toggle(Activity a) {
        if(active!=null) { active.finishNote(true); return; }
        if(requested) return;
        requested=true;
        try { a.startForegroundService(new Intent(a,Memo.class)); }
        catch(RuntimeException e) { requested=false; error(a); }
    }
    public IBinder onBind(Intent i) { return null; }
    public int onStartCommand(Intent i,int flags,int id) {
        requested=false;
        if("stop".equals(i.getAction())) {
            if(active!=null) finishNote(true);
            else stopSelf();
            return START_NOT_STICKY;
        }
        if(active!=null) return START_NOT_STICKY;
        active=this;
        closing=false; limitReached=false;
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("voice","Notas de voz",NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Memo.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
            startForeground(1,new Notification.Builder(this,"voice").setSmallIcon(R.drawable.luna)
                .setContentTitle("Grabando nota de voz").setContentText("Límite de 5 minutos")
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .setOngoing(true).addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"Guardar",stop).build()).build());
            if(getSystemService(AudioManager.class).isMicrophoneMute()) throw new IllegalStateException();
            ContentValues v=new ContentValues();
            v.put("_display_name","Nota "+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"))+".m4a");
            v.put("mime_type","audio/mp4");
            v.put("relative_path","Recordings/Nocturna");
            v.put("is_pending",1);
            uri=getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,v);
            file=getContentResolver().openFileDescriptor(uri,"rw");
            recorder=new MediaRecorder(this);
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioChannels(1);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(64000);
            recorder.setOutputFile(file.getFileDescriptor());
            recorder.setOnErrorListener((r,w,x)->{if(r==recorder) finishNote(false);});
            recorder.setMaxDuration(300000);
            recorder.setOnInfoListener((r,w,x)->{
                if(r==recorder && w==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    limitReached=true; started=false; // MediaRecorder stops automatically at this limit.
                    finishNote(true);
                }
            });
            recorder.prepare();
            buzz(this,0,85);
            handler.postDelayed(()->{
                try {
                    recorder.start();
                    began=SystemClock.elapsedRealtime();
                    started=true;
                } catch(RuntimeException e) { finishNote(false); }
            },160);
        } catch(Exception e) { finishNote(false); }
        return START_NOT_STICKY;
    }
    private void finishNote(boolean save) {
        if(closing) return;
        closing=true;
        handler.removeCallbacksAndMessages(null);
        boolean ok=save && !started && limitReached;
        try { if(started) { recorder.stop(); ok=save; } }
        catch(RuntimeException ignored) {}
        started=false;
        try { if(recorder!=null) recorder.release(); } catch(Exception ignored) {}
        recorder=null;
        try { if(file!=null) file.close(); } catch(Exception e) { ok=false; }
        file=null;
        if(ok) {
            ContentValues values=new ContentValues();
            values.put("is_pending",0);
            try { ok=getContentResolver().update(uri,values,null,null)==1; }
            catch(Exception e) { ok=false; }
        }
        if(!ok && uri!=null) try { getContentResolver().delete(uri,null,null); } catch(Exception ignored) {}
        uri=null;
        active=null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        sendBroadcast(new Intent(CHANGED).setPackage(getPackageName()));
        if(ok) buzz(this,0,70,110,70); else error(this);
    }
    public void onDestroy() { if(active==this) finishNote(true); super.onDestroy(); }
}
