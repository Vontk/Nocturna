package ar.noche.notas;

import java.io.*;
import java.net.URL;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Called only after confirmation. The payload contains mono samples and no MediaStore metadata. */
final class NoteTakers {
    static final class Failure extends IOException {
        Failure(String msg) {super(msg);}
    }
    static String send(float[] pcm,int count) throws Exception {
        String boundary="Noche"+UUID.randomUUID().toString().replace("-","");
        String part="--"+boundary+"\r\nContent-Disposition: form-data; name=\"";
        byte[] prefix=(part+"engine\"\r\n\r\nqwen3\r\n"+part+"language\"\r\n\r\nes\r\n"
            +part+"file\"; filename=\"audio.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.US_ASCII);
        byte[] end=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.US_ASCII);
        ByteBuffer header=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        header.putInt(0x46464952).putInt(36+count*2).putInt(0x45564157).putInt(0x20746d66);
        header.putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000);
        header.putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(count*2);
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://notetakers.vipresearch.ca/stt/v1/transcribe").openConnection();
        c.setRequestMethod("POST");c.setDoOutput(true);
        c.setConnectTimeout(15000);c.setReadTimeout(100000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);
        c.setFixedLengthStreamingMode(prefix.length+44+count*2+end.length);
        try {
            try(OutputStream out=c.getOutputStream()){
                out.write(prefix);out.write(header.array());
                ByteBuffer data=ByteBuffer.allocate(32768).order(ByteOrder.LITTLE_ENDIAN);
                for(int i=0;i<count;i++){
                    data.putShort((short)Math.round(32767*Math.max(-1f,Math.min(1f,pcm[i]))));
                    if(!data.hasRemaining()){out.write(data.array());data.clear();}
                }
                out.write(data.array(),0,data.position());out.write(end);
            }
            int status=c.getResponseCode();
            if(status==429)throw new Failure("Se agotó la cuota web. Elegí un modo local.");
            if(status!=200)throw new Failure("NoteTakers no está disponible. Elegí un modo local.");
            try(InputStream in=c.getInputStream()){
                JSONObject json=new JSONObject(new String(in.readNBytes(262144),StandardCharsets.UTF_8));
                String text=json.optString("text","").trim();
                if(!json.optBoolean("success")||text.isEmpty()||json.isNull("text"))
                    throw new Failure("La web no detectó voz. Probá Mayor precisión.");
                return text;
            }
        }finally{c.disconnect();}
    }
}
