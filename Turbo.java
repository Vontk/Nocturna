package ar.noche.notas;

import android.content.Context;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.security.MessageDigest;
import java.util.function.IntConsumer;

final class Turbo {
    static final long SIZE=574041195;
    static final String HASH="394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2";
    static final String SOURCE="https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-large-v3-turbo-q5_0.bin";
    static File file(Context c){return new File(c.getNoBackupFilesDir(),"large-v3-turbo-q5.bin");}
    static boolean ready(Context c){return file(c).length()==SIZE;}

    static void download(Context c,IntConsumer progress) throws Exception {
        File target=file(c);
        File partial=new File(c.getNoBackupFilesDir(),"turbo.part");
        if(partial.exists()&&!partial.delete()) throw new IOException();
        if(c.getNoBackupFilesDir().getUsableSpace()<SIZE+64000000)throw new IOException("space");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        HttpsURLConnection conn=(HttpsURLConnection)new URL(SOURCE).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setRequestProperty("Accept-Encoding","identity");
        try {
            if(conn.getResponseCode()!=200)throw new IOException();
            long received=0;
            int last=-1;
            try(InputStream in=conn.getInputStream(); FileOutputStream out=new FileOutputStream(partial)){
                byte[] buf=new byte[131072];
                for(int len;(len=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                    received+=len;
                    if(received>SIZE)throw new IOException();
                    digest.update(buf,0,len);
                    out.write(buf,0,len);
                    int pct=(int)(received*100/SIZE);
                    if(pct!=last){last=pct;progress.accept(pct);}
                }
                out.getFD().sync();
            }
            StringBuilder sum=new StringBuilder();
            for(byte b:digest.digest())sum.append(String.format(java.util.Locale.ROOT,"%02x",b & 255));
            if(received!=SIZE || !HASH.equals(sum.toString()))throw new IOException();
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(!partial.renameTo(target))throw new IOException();
        } finally {
            conn.disconnect();
            partial.delete();
        }
    }
}
