package ar.noche.notas;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.json.JSONObject;

final class Cloud {
    static class Failure extends IOException {
        Failure(String msg){super(msg);}
    }
    static String transcribe(Context context,Uri uri,String key) throws Exception {
        String mime=context.getContentResolver().getType(uri);
        String ext;
        switch(mime==null?"":mime){
            case "audio/mp4": case "audio/x-m4a": case "audio/m4a": ext="m4a";break;
            case "audio/mpeg":ext="mp3";break;
            case "audio/wav":case "audio/x-wav": ext="wav";break;
            case "audio/ogg":ext="ogg";break;
            case "audio/flac":ext="flac";break;
            case "audio/webm":ext="webm";break;
            default:throw new Failure("Formato no compatible con la transcripción web.");
        }
        String boundary=UUID.randomUUID().toString();
        HttpsURLConnection conn=(HttpsURLConnection)new URL("https://api.groq.com/openai/v1/audio/transcriptions").openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(15000);conn.setReadTimeout(90000);
        conn.setRequestMethod("POST"); conn.setDoOutput(true);
        conn.setRequestProperty("Authorization","Bearer "+key);
        conn.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);
        conn.setChunkedStreamingMode(65536);
        try{
            int limit=24000000;
            try(android.content.res.AssetFileDescriptor fd=context.getContentResolver().openAssetFileDescriptor(uri,"r")){
                if(fd==null || fd.getLength()<1 || fd.getLength()>limit)
                    throw new Failure("Se necesita un archivo con tamaño conocido de hasta 24 MB.");
                try(InputStream in=fd.createInputStream();DataOutputStream out=new DataOutputStream(conn.getOutputStream())){
                    String field="--"+boundary+"\r\nContent-Disposition: form-data; name=\"";
                    out.writeBytes(field+"model\"\r\n\r\nwhisper-large-v3\r\n"+field+"language\"\r\n\r\nes\r\n");
                    out.writeBytes(field+"file\"; filename=\"audio."+ext+"\"\r\nContent-Type: "+mime+"\r\n\r\n");
                    byte[] buffer=new byte[65536];
                    int size;
                    while((size=in.read(buffer))!=-1){
                        if((limit-=size)<0) throw new Failure("El audio supera los 24 MB.");
                        out.write(buffer,0,size);
                    }
                    out.writeBytes("\r\n--"+boundary+"--\r\n");
                }
            }
            int status=conn.getResponseCode();
            if(status==401||status==403)throw new Failure("Revisá la clave y los permisos de Groq.");
            if(status==429)throw new Failure("Se alcanzó el límite de Groq. Probá más tarde.");
            if(status!=200)throw new Failure("Groq rechazó el pedido ("+status+").");
            try(InputStream input=conn.getInputStream()){
                return new JSONObject(new String(input.readNBytes(1000000),StandardCharsets.UTF_8)).getString("text").trim();
            }
        }finally{conn.disconnect();}
    }
}
