package ar.noche.notas;

import android.content.pm.PackageManager;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.text.SimpleDateFormat;
import static android.Manifest.permission.*;

public class Main extends Activity {
    private boolean night, continuous, dark, direct;
    private final BroadcastReceiver saved=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            if(!night && open==null)menu();
        }
    };
    private long last;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService disk=Executors.newSingleThreadExecutor();
    private static volatile String working;
    private SharedPreferences prefs;
    private int bg, surface, accent, ink, sub, tint, onAccent, generation;
    private MediaPlayer player;
    private Note open;
    private LinearLayout page;
    private final ArrayList<Note> notes=new ArrayList<>();

    private static class Note {
        final Uri uri;
        final String name, key;
        final long date, duration;
        Note(Uri u,String n,long d,long ms) {
            uri=u; name=n; date=d; duration=ms;
            key=u.toString()+"#"+n;
        }
    }

    public void onCreate(Bundle state) {
        super.onCreate(state);
        registerReceiver(saved,new IntentFilter(Memo.CHANGED),RECEIVER_NOT_EXPORTED);
        prefs=getSharedPreferences("notes",MODE_PRIVATE);
        dark=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        bg=getColor(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_50);
        surface=getColor(dark?android.R.color.system_neutral1_800:android.R.color.system_neutral1_0);
        ink=getColor(dark?android.R.color.system_neutral1_50:android.R.color.system_neutral1_900);
        sub=getColor(dark?android.R.color.system_neutral2_200:android.R.color.system_neutral2_700);
        accent=getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_700);
        tint=getColor(dark?android.R.color.system_accent2_700:android.R.color.system_accent2_100);
        onAccent=dark?Color.BLACK:Color.WHITE;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,()->{
            if(night) exitNight(); else if(open!=null) menu(); else finish();
        });
        menu();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private void round(View v,int color,int radius){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(radius)); v.setBackground(shape);
    }
    private LinearLayout box(LinearLayout parent,boolean row,int color,int padding){
        LinearLayout b=new LinearLayout(this);
        b.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row)b.setGravity(Gravity.CENTER_VERTICAL);
        if(color!=0)round(b,color,26);
        b.setPadding(dp(padding),dp(padding),dp(padding),dp(padding));
        if(parent!=null){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.bottomMargin=dp(10); parent.addView(b,lp);
        }
        return b;
    }
    private TextView text(LinearLayout b,String s,int size,int color){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0,dp(4),0,dp(5)); b.addView(t); return t;
    }
    private void grow(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    private Button action(LinearLayout b,String s,boolean primary,Runnable fn){
        Button v=new Button(this); v.setAllCaps(false); v.setText(s);
        v.setTextSize(15); v.setTextColor(primary?onAccent:ink);
        v.setMinHeight(dp(50)); v.setMinimumHeight(dp(50));
        v.setPadding(dp(14),dp(10),dp(14),dp(10));
        round(v,primary?accent:tint,36);
        v.setOnClickListener(x->fn.run()); b.addView(v,b.getOrientation()==LinearLayout.VERTICAL?-1:-2,-2);
        return v;
    }
    private void screen(){
        release(); generation++;
        ScrollView pane=new ScrollView(this); pane.setBackgroundColor(bg);
        page=box(null,false,0,18); pane.addView(page);
        pane.setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom); return w;
        });
        setContentView(pane);
        int bars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance(dark?0:bars,bars);
    }
    private void menu(){
        currentTranscript=null; play=null; wave=null; progress=null; clock=null;
        open=null; screen();
        LinearLayout title=box(page,true,0,2);
        grow(text(title,"Nocturna",34,ink));
        if(Memo.active==null && !Memo.requested) action(title,"Abrir audio",false,this::pick);
        if(Memo.active!=null || Memo.requested){
            LinearLayout live=box(page,false,surface,20);
            text(live,"Grabando nota",25,ink);
            text(live,"Se guardará al llegar a cinco minutos.",15,sub);
            Button stop=action(live,"■   Detener y guardar",true,()->Memo.toggle(this));
            round(stop,0xffb3261e,34); stop.setTextColor(Color.WHITE);
            return;
        }
        LinearLayout card=box(page,false,surface,17);
        LinearLayout modes=box(card,true,0,0);
        grow(action(modes,"Bajo consumo",true,()->startNight(false)));
        modes.addView(new Space(this),dp(8),1);
        grow(action(modes,"Un toque",false,()->startNight(true)));
        text(card,"Un toque mantiene la pantalla negra y activa hasta 8 h. Puede impedir el bloqueo.",14,sub);
        text(card,"Mantené pulsado para salir del modo nocturno.",15,ink);
        LinearLayout heading=box(page,true,0,0);
        grow(text(heading,"Grabaciones",24,ink));
        Button record=action(heading,"●   Grabar",true,()->{direct=true;permissions();});
        round(record,dark?0xffffb4ab:0xffb3261e,32);
        record.setTextColor(dark?0xff690005:Color.WHITE);
        LinearLayout list=box(page,false,0,0);
        EditText search=new EditText(this);
        search.setSingleLine();search.setHint("Buscar en títulos y transcripciones");search.setTextSize(15);
        search.setTextColor(ink);search.setHintTextColor(sub);round(search,tint,30);
        search.setPadding(dp(18),0,dp(12),0);search.setText(query);
        page.addView(search,page.indexOfChild(list),new LinearLayout.LayoutParams(-1,dp(50)));
        page.setFocusableInTouchMode(true);page.requestFocus();
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void afterTextChanged(android.text.Editable value){
                query=value.toString().toLowerCase(Locale.ROOT);populate(list);
            }
            public void beforeTextChanged(CharSequence s,int i,int j,int k){}
            public void onTextChanged(CharSequence s,int i,int j,int k){}
        });
        text(list,"Buscando notas…",15,sub);
        int version=generation;
        disk.execute(()->{
            ArrayList<Note> result=new ArrayList<>();
            Uri base=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            boolean failed=false;
            try(Cursor c=getContentResolver().query(base,new String[]{"_id","_display_name","date_added","duration"},
                    "relative_path IN (?,?) AND is_pending=0",new String[]{"Recordings/Nocturna/","Recordings/Nocturna"},"date_added DESC")){
                if(c==null) throw new IllegalStateException();
                while(c.moveToNext()) result.add(new Note(ContentUris.withAppendedId(base,c.getLong(0)),
                    c.getString(1),c.getLong(2)*1000,c.getLong(3)));
            }catch(Exception e){failed=true;}
            for(UriPermission p:getContentResolver().getPersistedUriPermissions()){
                if(!p.isReadPermission()) continue;
                try(Cursor c=getContentResolver().query(p.getUri(),new String[]{"_display_name"},null,null,null)){
                    if(c!=null && c.moveToFirst())result.add(new Note(p.getUri(),c.getString(0),0,0));
                }catch(Exception ignored){}
            }
            boolean problem=failed;
            ui.post(()->{
                if(version!=generation || isDestroyed())return;
                notes.clear(); notes.addAll(result); list.removeAllViews();
                if(problem)text(list,"No se pudo leer la biblioteca.",16,ink);
                if(!problem)populate(list);
            });
        });
    }
    private String time(long ms){return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60);}
    private String title(Note n){return prefs.getString("title"+n.key,n.name.replaceFirst("(?i)\\.m4a$",""));}
    private String query="";
    private void populate(LinearLayout list){
        list.removeAllViews();
        String previous="";
        int shown=0;
        for(int pass=0;pass<2;pass++)for(Note n:notes){
            boolean star=prefs.getBoolean("star"+n.key,false);
            if(star!=(pass==0))continue;
            String body=prefs.getString(n.key,"");
            if(!(title(n)+" "+body).toLowerCase(Locale.ROOT).contains(query))continue;
            String group=star?"Destacadas":n.date==0?"Vinculadas":
                android.text.format.DateUtils.isToday(n.date)?"Hoy":
                new SimpleDateFormat("d 'de' MMMM yyyy",new Locale("es","AR")).format(new Date(n.date));
            if(!group.equals(previous))text(list,group,14,accent);
            previous=group;shown++;row(list,n);
        }
        if(shown==0)text(list,query.isEmpty()?"Grabá tu primera nota o tocá Abrir audio para vincular archivos de Recordings/Nocturna.":"No hay coincidencias.",16,sub);
    }
    private void more(LinearLayout b,Note n){
        TextView dots=text(b,"⋮",28,ink);dots.setGravity(Gravity.CENTER);
        dots.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(52)));
        dots.setContentDescription("Opciones de "+title(n));
        dots.setOnClickListener(v->options(n));
        dots.setOnLongClickListener(v->{options(n);return true;});
    }
    private void row(LinearLayout list,Note n){
        LinearLayout row=box(list,true,surface,12);
        TextView triangle=text(row,"▶",16,accent);
        triangle.setGravity(Gravity.CENTER);round(triangle,tint,22);
        triangle.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout info=box(null,false,0,0); row.addView(info); grow(info);
        info.setPadding(dp(12),0,0,0);
        TextView name=text(info,title(n),17,ink);name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        String stamp=n.date==0?"Archivo vinculado":new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(n.date));
        text(info,stamp+(n.duration>0?"   ·   "+time(n.duration):""),13,sub);
        if(prefs.contains(n.key)){
            TextView preview=text(info,prefs.getString(n.key,""),14,sub);
            preview.setSingleLine();preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        more(row,n);
        row.setOnClickListener(v->detail(n,true));
        row.setOnLongClickListener(v->{options(n);return true;});
    }
    private void refresh(Note n){if(open!=null)detail(n,false);else menu();}
    private void options(Note n){
        pause();
        Dialog sheet=new Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout body=box(null,false,surface,22);
        TextView heading=text(body,title(n),22,ink);heading.setMaxLines(2);
        boolean star=prefs.getBoolean("star"+n.key,false);
        String[] labels={"Cambiar nombre",star?"Quitar de destacadas":"Destacar","Compartir audio",
            n.date==0?"Quitar de la biblioteca":"Eliminar grabación"};
        for(int i=0;i<labels.length;i++){
            int index=i;
            TextView opt=text(body,labels[i],17,i==3?(dark?0xffffb4ab:0xffab211b):ink);
            opt.setGravity(Gravity.CENTER_VERTICAL);opt.setMinHeight(dp(55));
            opt.setOnClickListener(v->{
                sheet.dismiss();
                switch(index){
                    case 0: rename(n);break;
                    case 1:prefs.edit().putBoolean("star"+n.key,!star).apply();refresh(n);break;
                    case 2:share(n);break;
                    case 3:remove(n);break;
                }
            });
        }
        action(body,"Cerrar",false,sheet::dismiss);
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        sheet.setContentView(scroll);
        Window w=sheet.getWindow();w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);sheet.show();
        w.setLayout(-1,-2);
    }
    private void share(Note n){
        Intent send=new Intent(Intent.ACTION_SEND).setType("audio/*").putExtra(Intent.EXTRA_STREAM,n.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send,"Compartir audio"));
    }
    private AlertDialog.Builder dialog(){
        return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    private void rename(Note n){
        AlertDialog.Builder builder=dialog();
        EditText input=new EditText(builder.getContext());
        input.setText(title(n));input.setSingleLine();input.selectAll();
        builder.setTitle("Nombre en Nocturna").setView(input)
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{
                String name=input.getText().toString().trim();
                if(!name.isEmpty()){
                    prefs.edit().putString("title"+n.key,name).apply();
                    query="";refresh(n);
                }
            }).show();
    }
    private void remove(Note n){
        boolean linked=n.date==0;
        dialog().setTitle(linked?"¿Quitar de la biblioteca?":"¿Eliminar grabación?")
            .setMessage("«"+title(n)+"»\n\n"+(linked?"Se quitarán el vínculo y el texto guardado. El archivo original se conserva.":
                "Se borrarán definitivamente el audio y su transcripción del teléfono. Esta acción no se puede deshacer."))
            .setNegativeButton("Cancelar",null).setPositiveButton(linked?"Quitar":"Eliminar",(d,w)->{
                if(n.key.equals(working)){toast("Esperá a que termine la transcripción.");return;}
                if(open!=null)release();
                try{
                    if(linked)getContentResolver().releasePersistableUriPermission(n.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    else if(getContentResolver().delete(n.uri,null,null)!=1)throw new IllegalStateException();
                    prefs.edit().remove(n.key).remove("title"+n.key).remove("star"+n.key).apply();
                    toast(linked?"Vínculo quitado":"Grabación eliminada");
                }catch(Exception e){toast("No se pudo quitar la nota. Revisá el acceso al archivo.");}
                menu();
            }).show();
    }
    private void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        startActivityForResult(i,8);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=8 || result!=RESULT_OK || data==null)return;
        ClipData clips=data.getClipData();
        for(int i=0;i<(clips==null?1:clips.getItemCount());i++){
            Uri uri=clips==null?data.getData():clips.getItemAt(i).getUri();
            try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(Exception e){toast("No se pudo conservar el acceso a ese audio.");}
        }
        menu();
    }
    private class Wave extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float[] bars;
        private float fraction;
        Wave(){super(Main.this);}
        protected void onDraw(Canvas canvas){
            if(bars==null)return;
            float step=getWidth()/(float)bars.length, mid=getHeight()/2f;
            paint.setStrokeWidth(step*.62f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for(int i=0;i<bars.length;i++){
                float x=(i+.5f)*step;
                float h=Math.max(1,(mid-step)*bars[i]);
                paint.setColor(i<fraction*bars.length?accent:sub);
                if(i>=fraction*bars.length)paint.setAlpha(135);
                canvas.drawLine(x,mid-h,x,mid+h,paint);
            }
        }
    }
    private Wave wave;
    private Button play;
    private boolean ready;
    private final Runnable update=new Runnable(){
        public void run(){
            if(!ready || player==null)return;
            int pos=player.getCurrentPosition();
            progress.setProgress(pos);
            wave.fraction=pos/(float)Math.max(1,player.getDuration());
            wave.invalidate();
            clock.setText(time(pos)+"   /   "+time(player.getDuration()));
            if(player.isPlaying())ui.postDelayed(this,250);
        }
    };
    private SeekBar progress;
    private TextView clock;
    private void release(){
        ui.removeCallbacks(update); ready=false;
        if(player!=null){player.release();player=null;}
    }
    private void pause(){
        if(ready && player.isPlaying())player.pause();
        ui.removeCallbacks(update);
        if(play!=null)play.setText("Reproducir");
    }
    private void toggle(){
        if(!ready)return;
        if(player.isPlaying()){pause();return;}
        player.start(); play.setText("Pausa"); update.run();
    }
    private void detail(Note n,boolean autoplay){
        open=n; screen();
        LinearLayout nav=box(page,true,0,0);
        action(nav,"‹  Notas",false,this::menu);
        Space space=new Space(this);nav.addView(space);grow(space);
        more(nav,n);
        LinearLayout panel=box(page,false,surface,20);
        text(panel,title(n),23,ink).setOnLongClickListener(v->{options(n);return true;});
        wave=new Wave();
        panel.addView(wave,-1,dp(82));
        wave.setVisibility(View.GONE);
        int version=generation;
        if(n.date!=0 && n.duration<=302000)disk.execute(()->{
            try{
                float[] bars=Voice.peaks(getApplicationContext(),n.uri);
                ui.post(()->{
                    if(version==generation && !isDestroyed()){
                        wave.bars=bars;
                        wave.setVisibility(View.VISIBLE);
                        wave.invalidate();
                    }
                });
            }catch(Exception ignored){}
        });
        clock=text(panel,"Preparando audio…",16,sub);
        progress=new SeekBar(this);progress.setContentDescription("Posición del audio");
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        progress.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        panel.addView(progress,-1,dp(56));
        progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){if(user && ready) player.seekTo(value);}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        LinearLayout controls=box(panel,true,0,0);
        Button back=action(controls,"−5 s",false,()->jump(-5000)); back.setMinWidth(0);back.setMinimumWidth(0);
        controls.addView(new Space(this),dp(6),1);
        play=action(controls,"Reproducir",true,this::toggle);grow(play);
        controls.addView(new Space(this),dp(6),1);
        Button next=action(controls,"+5 s",false,()->jump(5000)); next.setMinWidth(0);next.setMinimumWidth(0);
        player=new MediaPlayer();
        player.setOnPreparedListener(p->{
            if(p!=player)return;
            ready=true;progress.setMax(p.getDuration());update.run();
            if(autoplay && hasWindowFocus())toggle();
        });
        player.setOnCompletionListener(p->{if(p==player){pause();p.seekTo(0);}});
        player.setOnSeekCompleteListener(p->{if(p==player){ui.removeCallbacks(update);update.run();}});
        player.setOnErrorListener((p,w,x)->{if(p==player)failed();return true;});
        try{player.setDataSource(this,n.uri);player.prepareAsync();}catch(Exception e){failed();}
        LinearLayout transcript=box(page,false,surface,20);
        showText(transcript,n);
    }
    private void jump(int delta){
        if(ready)player.seekTo(Math.max(0,Math.min(player.getDuration(),player.getCurrentPosition()+delta)));
    }
    private void failed(){release();clock.setText("Audio inaccesible. Volvé a vincularlo con Abrir audio.");}
    private String sessionKey="";

    private void web(Note n,LinearLayout panel){
        AlertDialog.Builder builder=dialog();
        EditText key=new EditText(builder.getContext());
        key.setHint("Clave de API de Groq");key.setSingleLine();
        key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setSaveEnabled(false);key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        key.setText(sessionKey);
        AlertDialog confirm=builder.setTitle("Whisper Large V3 · Groq")
            .setMessage("Se enviará el audio completo de «"+title(n)+"» a Groq para transcribirlo en español. El resultado reemplazará el texto actual solo si funciona.\n\nUsá una clave del plan gratuito con cupos. Un plan de pago puede generar cargos. La clave queda en memoria hasta salir con Atrás o tocar Olvidar clave.")
            .setView(key)
            .setNeutralButton("Obtener clave",(d,w)->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://console.groq.com/keys")));}
                catch(Exception e){toast("Visitá console.groq.com/keys");}
            }).setNegativeButton("Cancelar",null)
            .setPositiveButton("Enviar",(d,w)->{
                String token=key.getText().toString().trim();
                if(!token.matches("[A-Za-z0-9_-]{12,256}")){toast("Ingresá una clave de Groq válida.");return;}
                sessionKey=token;transcribe(n,panel,Mode.GROQ,token);
            }).create();
        confirm.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        confirm.show();
    }
    private enum Mode { TINY, TURBO, DEMO, GROQ }
    private static volatile String progressLabel;
    private static volatile Thread download;
    private void demo(Note n,LinearLayout panel){
        dialog().setTitle("Whisper Large V3 · Sin clave")
            .setMessage("Se enviará el archivo completo de «"+title(n)+"» a la demo pública hf-audio de Hugging Face. No envíes notas privadas. Nocturna no controla la conservación de los archivos en ese servicio.\n\nLa demo puede quedarse sin GPU o cuota. Si funciona, el nuevo texto reemplazará el anterior.")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Enviar audio",(d,w)->transcribe(n,panel,Mode.DEMO,null)).show();
    }
    private void install(Note n,LinearLayout panel){
        dialog().setTitle("Descargar Turbo · 574 MB")
            .setMessage("Descargá Whisper Large V3 Turbo desde Hugging Face una sola vez. Tu audio queda en el teléfono. Usa más memoria, tiempo y batería que Tiny. Usá Wi-Fi y mantené abierta Nocturna. Después de descargarlo, tocá Usar Turbo para transcribir.")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Descargar",(d,w)->{
                if(working!=null)return;
                working=n.key;
                progressLabel="Descargando Turbo…";
                Context app=getApplicationContext();
                download=new Thread(()->{
                    String msg="Turbo está disponible sin conexión.";
                    try{
                        Turbo.download(app,pct->{
                            progressLabel="Descargando Turbo · "+pct+" %";
                            ui.post(()->{
                                if(open==n && !isDestroyed() && download!=null)showText(panel,n);
                            });
                        });
                    }catch(InterruptedException e){msg="Descarga cancelada.";}
                    catch(Exception e){msg="space".equals(e.getMessage())?"Liberá al menos 640 MB.":"No se completó la descarga. Revisá la conexión y el espacio.";
                    }
                    String message=msg;
                    ui.post(()->{download=null;complete(app,message);});
                },"Descargar Turbo");
                showText(panel,n);
                download.start();
            }).show();
    }
    private void complete(Context app,String message){
        working=null;
        if(message!=null)Toast.makeText(app,message,Toast.LENGTH_LONG).show();
        if(!isDestroyed() && open!=null)showText(currentTranscript,open);
        else if(!isDestroyed() && !night)menu();
    }
    private void showText(LinearLayout panel,Note n){
        currentTranscript=panel;
        panel.removeAllViews();
        text(panel,"Transcripción",22,ink);
        String saved=prefs.getString(n.key,null);
        if(saved!=null){
            text(panel,saved,17,ink).setTextIsSelectable(true);
            action(panel,"Copiar texto",false,()->getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("Nota",saved)));
        }
        if(working!=null){
            text(panel,working.equals(n.key)?progressLabel:"Procesando otra nota…",16,sub);
            if(download!=null)action(panel,"Cancelar descarga",false,()->{
                Thread task=download;if(task!=null)task.interrupt();
            });
            else panel.addView(new ProgressBar(this));
            return;
        }
        text(panel,"En el teléfono  ·  Español",15,accent);
        if(saved==null)action(panel,"Transcribir con Tiny",false,()->transcribe(n,panel,Mode.TINY,null));
        text(panel,"Large V3 Turbo prioriza precisión. Requiere más batería y puede tardar.",14,sub);
        if(Turbo.ready(this)){
            action(panel,"Usar Turbo",true,()->{
                if(saved==null)transcribe(n,panel,Mode.TURBO,null);
                else dialog().setTitle("¿Reemplazar el texto con Turbo?").setNegativeButton("Cancelar",null)
                    .setPositiveButton("Transcribir",(d,w)->transcribe(n,panel,Mode.TURBO,null)).show();
            });
            text(panel,"Quitar modelo · 574 MB",15,accent).setOnClickListener(v->dialog()
                .setTitle("¿Quitar Turbo del teléfono?").setMessage("Se conservarán tus audios y textos.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Quitar",(d,w)->{
                    if(working==null && Turbo.file(this).delete())showText(panel,n);
                }).show());
        }else action(panel,"Descargar Turbo · 574 MB",false,()->install(n,panel));
        text(panel,"En la web  ·  Se envía el audio",15,accent);
        text(panel,"La demo de Hugging Face es gratuita y puede estar saturada.",14,sub);
        action(panel,"Probar sin clave",false,()->demo(n,panel));
        panel.addView(new Space(this),1,dp(8));
        action(panel,"Groq con clave",false,()->web(n,panel));
        if(!sessionKey.isEmpty())text(panel,"Olvidar clave de Groq",15,accent).setOnClickListener(v->{sessionKey="";showText(panel,n);});
    }
    private void transcribe(Note n,LinearLayout panel,Mode mode,String token){
        if(working!=null)return;
        boolean cloud=mode==Mode.DEMO || mode==Mode.GROQ;
        if(!cloud && ready && player.getDuration()>302000){toast("Elegí un audio de hasta cinco minutos.");return;}
        progressLabel=cloud?(mode==Mode.DEMO?"Esperando a Hugging Face…":"Transcribiendo con Groq…"):
            (mode==Mode.TURBO?"Transcribiendo con Turbo…":"Transcribiendo con Tiny…");
        pause();working=n.key;showText(panel,n);
        Context app=getApplicationContext();
        new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            String error=null;
            try{
                String result=cloud?Cloud.transcribe(app,n.uri,token):Voice.transcribe(app,n.uri,mode==Mode.TURBO);
                if(result.isEmpty())error="No se detectó voz.";
                else prefs.edit().putString(n.key,result).apply();
            }catch(Exception | LinkageError | OutOfMemoryError e){
                error=e instanceof Cloud.Failure?e.getMessage():cloud?"El servicio no respondió. Revisá el permiso de red.":"Revisá el formato, la duración y la memoria disponible.";
            }
            String message=error;
            ui.post(()->complete(app,message));
        },"Whisper").start();
    }
    private LinearLayout currentTranscript;
    private void startNight(boolean on){
        continuous=on; direct=false; permissions();
    }
    private void permissions(){
        if(checkSelfPermission(RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED ||
           checkSelfPermission(POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{RECORD_AUDIO,POST_NOTIFICATIONS},1);
        else begin();
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] result){
        if(checkSelfPermission(RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) begin();
        else toast("Activá el permiso de micrófono para grabar.");
    }
    private void begin(){
        if(direct){
            Memo.toggle(this);
            menu();
        }else arm();
    }
    private void arm(){
        night=true;
        generation++;
        setShowWhenLocked(true);
        Window w=getWindow();
        if(continuous) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        brightness(0.01f);
        View pad=new View(this);
        pad.setBackgroundColor(Color.BLACK);
        pad.setContentDescription("Tocar para grabar o guardar. Mantener pulsado para salir.");
        pad.setOnLongClickListener(v->{exitNight();return true;});
        pad.setOnClickListener(v->{
            long now=SystemClock.elapsedRealtime();
            if(night && now-last>650){last=now; Memo.toggle(this);}
        });
        setContentView(pad);
        w.getInsetsController().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        w.getInsetsController().hide(WindowInsets.Type.systemBars());
        if(continuous) timer.postDelayed(this::exitNight,8*3600000L);
    }
    private void brightness(float value){
        WindowManager.LayoutParams p=getWindow().getAttributes();
        p.screenBrightness=value; getWindow().setAttributes(p);
    }
    private void exitNight(){
        night=false;
        timer.removeCallbacksAndMessages(null);
        if(Memo.active!=null) Memo.toggle(this);
        else if(Memo.requested) stopService(new Intent(this,Memo.class));
        setShowWhenLocked(false);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        brightness(-1);
        getWindow().getInsetsController().show(WindowInsets.Type.systemBars());
        menu();
    }
    protected void onPause(){pause();super.onPause();}
    protected void onDestroy(){unregisterReceiver(saved);release();timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
