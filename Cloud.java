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
    private static final String DEMO="https://hf-audio-whisper-large-v3.hf.space/gradio_api/";
    private static HttpsURLConnection connection(String path) throws IOException {
        HttpsURLConnection c=(HttpsURLConnection)new URL(DEMO+path).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(15000);
        c.setReadTimeout(120000);
        return c;
    }
    private static String response(HttpsURLConnection c)throws Exception{
        if(c.getResponseCode()!=200)throw new Failure("La demo de Hugging Face no está disponible ahora.");
        try(InputStream in=c.getInputStream()){
            return new String(in.readNBytes(65536),StandardCharsets.UTF_8);
        }
    }
    private static String result(String uploaded,String filename)throws Exception{
        String path=new org.json.JSONArray(uploaded).getString(0);
        JSONObject audio=new JSONObject().put("path",path).put("orig_name",filename)
            .put("meta",new JSONObject().put("_type","gradio.FileData"));
        byte[] payload=new JSONObject().put("data",new org.json.JSONArray().put(audio).put("transcribe"))
            .toString().getBytes(StandardCharsets.UTF_8);
        HttpsURLConnection submit=connection("call/transcribe_1");
        String id;
        try{
            submit.setDoOutput(true);
            submit.setRequestProperty("Content-Type","application/json");
            try(OutputStream out=submit.getOutputStream()){out.write(payload);}
            id=new JSONObject(response(submit)).getString("event_id");
            if(!id.matches("[a-fA-F0-9]{32}"))throw new IOException();
        }finally{submit.disconnect();}
        HttpsURLConnection stream=connection("call/transcribe_1/"+id);
        long until=android.os.SystemClock.elapsedRealtime()+150000;
        try{
            if(stream.getResponseCode()!=200)throw new IOException();
            try(BufferedReader lines=new BufferedReader(new InputStreamReader(stream.getInputStream(),StandardCharsets.UTF_8))){
                String line;
                boolean complete=false;
                while(android.os.SystemClock.elapsedRealtime()<until && (line=lines.readLine())!=null){
                    if(line.startsWith("event: error"))break;
                    if(line.startsWith("event:"))complete=line.trim().equals("event: complete");
                    if(complete && line.startsWith("data:")){
                        Object value=new org.json.JSONArray(line.substring(5).trim()).get(0);
                        if(value instanceof String)return ((String)value).trim();
                        break;
                    }
                }
            }
        }finally{stream.disconnect();}
        throw new Failure("La demo no devolvió texto. Puede estar saturada. Probá el modo local.");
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
        boolean demo=key==null;
        HttpsURLConnection conn=demo?connection("upload"):(HttpsURLConnection)new URL("https://api.groq.com/openai/v1/audio/transcriptions").openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(15000);conn.setReadTimeout(90000);
        conn.setRequestMethod("POST"); conn.setDoOutput(true);
        if(!demo)conn.setRequestProperty("Authorization","Bearer "+key);
        conn.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);

        try{
            int limit=24000000;
            try(android.content.res.AssetFileDescriptor fd=context.getContentResolver().openAssetFileDescriptor(uri,"r")){
                if(fd==null || fd.getLength()<1 || fd.getLength()>limit)
                    throw new Failure("Se necesita un archivo con tamaño conocido de hasta 24 MB.");
                try(InputStream in=fd.createInputStream();DataOutputStream out=new DataOutputStream(conn.getOutputStream())){
                    String field="--"+boundary+"\r\nContent-Disposition: form-data; name=\"";
                    if(!demo)out.writeBytes(field+"model\"\r\n\r\nwhisper-large-v3\r\n"+field+"language\"\r\n\r\nes\r\n");
                    out.writeBytes(field+(demo?"files":"file")+"\"; filename=\"audio."+ext+"\"\r\nContent-Type: "+mime+"\r\n\r\n");
                    byte[] buffer=new byte[65536];
                    int size;
                    while((size=in.read(buffer))!=-1){
                        if((limit-=size)<0) throw new Failure("El audio supera los 24 MB.");
                        out.write(buffer,0,size);
                    }
                    out.writeBytes("\r\n--"+boundary+"--\r\n");
                }
            }
            if(demo)return result(response(conn),"audio."+ext);
            int status=conn.getResponseCode();
            if(status==403)throw new Failure("Groq denegó el acceso. Puede ser la red o la cuenta. Probá Turbo local.");
            if(status==401)throw new Failure("Revisá la clave y los permisos de Groq.");
            if(status==429)throw new Failure("Se alcanzó el límite de Groq. Probá más tarde.");
            if(status!=200)throw new Failure("Groq rechazó el pedido ("+status+").");
            try(InputStream input=conn.getInputStream()){
                return new JSONObject(new String(input.readNBytes(1000000),StandardCharsets.UTF_8)).getString("text").trim();
            }
        }finally{conn.disconnect();}
    }
}
