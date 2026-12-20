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
    private static final String TEXT_READY="ar.noche.notas.TEXT_READY";
    private final BroadcastReceiver saved=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            if(!night && open==null)menu();
            else if(open!=null && TEXT_READY.equals(i.getAction()))showText(currentTranscript,open);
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
        IntentFilter events=new IntentFilter(Memo.CHANGED);events.addAction(TEXT_READY);
        registerReceiver(saved,events,RECEIVER_NOT_EXPORTED);
        // The previous optional download is now included in the APK.
        new java.io.File(getNoBackupFilesDir(),"turbo.part").delete();
        new java.io.File(getNoBackupFilesDir(),"large-v3-turbo-q5.bin").delete();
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
    private LinearLayout root;
    private ScrollView pane;
    private final Handler liveHandler=new Handler(Looper.getMainLooper());
    private android.graphics.drawable.Drawable glyph(int id,int color,int size){
        android.graphics.drawable.Drawable d=getDrawable(id).mutate();
        d.setTint(color); d.setBounds(0,0,dp(size),dp(size));return d;
    }
    private void centerLabel(TextView button){
        if(button.getWidth()==0)return;
        float label=button.getPaint().measureText(button.getText().toString());
        int pad=Math.max(dp(10),(int)((button.getWidth()-label-dp(32))/2));
        if(button.getPaddingLeft()!=pad)
            button.setPadding(pad,button.getPaddingTop(),pad,button.getPaddingBottom());
    }
    private void leading(TextView button,int id,int color){
        button.setCompoundDrawables(glyph(id,color,21),null,null,null);
        button.setCompoundDrawablePadding(dp(9));
        if(button.getTag()==null){
            button.setTag("withIcon");
            button.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->centerLabel(button));
        }
        centerLabel(button);
    }
    private ImageButton icon(LinearLayout b,int id,int color,String label,Runnable task){
        ImageButton v=new ImageButton(this);
        v.setImageDrawable(glyph(id,color,24));v.setContentDescription(label);
        v.setBackgroundResource(android.R.color.transparent);
        v.setOnClickListener(x->task.run());b.addView(v,dp(48),dp(48));
        return v;
    }
    private void space(LinearLayout b,int width,int height){b.addView(new Space(this),dp(width),dp(height));}
    private void screen(){
        release(); generation++;liveHandler.removeCallbacksAndMessages(null);
        root=box(null,false,bg,0);
        root.setBackgroundColor(bg);
        pane=new ScrollView(this);pane.setVerticalScrollBarEnabled(false);
        root.addView(pane,new LinearLayout.LayoutParams(-1,0,1));
        page=box(null,false,0,20);pane.addView(page);
        root.setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(i.left,i.top,i.right,i.bottom); return w;
        });
        setContentView(root);
        int bars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance(dark?0:bars,bars);
    }
    private void showLive(){
        LinearLayout live=box(page,false,surface,24);
        live.setGravity(Gravity.CENTER_HORIZONTAL);
        space(live,1,22);
        text(live,"Grabando",22,ink).setGravity(Gravity.CENTER);
        TextView elapsed=text(live,"0:00",52,ink);elapsed.setGravity(Gravity.CENTER);
        Wave meter=new Wave();meter.bars=new float[52];meter.fraction=1;
        live.addView(meter,-1,dp(145));
        text(live,"Guardado automático a los 5 minutos",14,sub).setGravity(Gravity.CENTER);
        space(live,1,22);
        Button stop=action(live,"Detener y guardar",true,()->Memo.toggle(this));
        leading(stop,R.drawable.ic_stop,Color.WHITE);
        round(stop,0xffb3261e,36);stop.setTextColor(Color.WHITE);stop.setMinimumHeight(dp(68));
        liveHandler.post(new Runnable(){
            public void run(){
                if(!isFinishing() && !isDestroyed() && !night){
                    Memo m=Memo.active;
                    if(m!=null){
                        elapsed.setText(time(m.elapsed()));
                        System.arraycopy(meter.bars,1,meter.bars,0,meter.bars.length-1);
                        meter.bars[meter.bars.length-1]=m.level();meter.invalidate();
                    }
                    liveHandler.postDelayed(this,120);
                }
            }
        });
    }
    private void menu(){
        currentTranscript=null;play=null;wave=null;progress=null;clock=null;
        open=null;screen();
        LinearLayout title=box(page,true,0,0);
        TextView heading=text(title,"Nocturna",32,ink);grow(heading);
        heading.setLetterSpacing(-.035f);
        if(Memo.active!=null || Memo.requested){showLive();return;}
        ImageButton add=icon(title,R.drawable.ic_importfile,accent,"Abrir audio",this::pick);
        round(add,tint,24);
        LinearLayout field=box(page,true,surface,2);
        round(field,surface,32);
        space(field,16,1);
        ImageView lens=new ImageView(this);lens.setImageDrawable(glyph(R.drawable.ic_search,sub,22));
        field.addView(lens,dp(22),dp(22));
        EditText search=new EditText(this);
        search.setSingleLine();search.setHint("Buscar grabaciones");search.setTextSize(16);
        search.setTextColor(ink);search.setHintTextColor(sub);search.setBackground(null);
        search.setPadding(dp(12),0,0,0);search.setText(query);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.addView(search,new LinearLayout.LayoutParams(0,dp(52),1));
        ImageButton clear=icon(field,R.drawable.ic_clear,sub,"Borrar búsqueda",()->search.setText(""));
        clear.setVisibility(query.isEmpty()?View.INVISIBLE:View.VISIBLE);
        page.setFocusableInTouchMode(true);page.requestFocus();
        LinearLayout list=box(page,false,0,0);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void afterTextChanged(android.text.Editable value){
                clear.setVisibility(value.length()==0?View.INVISIBLE:View.VISIBLE);
                query=value.toString().toLowerCase(Locale.ROOT);populate(list);
            }
            public void beforeTextChanged(CharSequence s,int i,int j,int k){}
            public void onTextChanged(CharSequence s,int i,int j,int k){}
        });
        LinearLayout dock=box(null,true,0,0);
        dock.setPadding(dp(20),dp(12),dp(20),dp(18));root.addView(dock,-1,-2);
        Button nightButton=action(dock,"Noche",false,this::nightOptions);
        leading(nightButton,R.drawable.ic_moon,ink);nightButton.setMinimumHeight(dp(66));grow(nightButton);
        space(dock,12,0);
        Button record=action(dock,"Grabar",true,()->{query="";direct=true;permissions();});
        record.setTextSize(18);record.setTextColor(Color.WHITE);leading(record,R.drawable.ic_record,Color.WHITE);
        record.setMinimumHeight(dp(66));round(record,0xffb82e3a,36);
        record.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1.35f));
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
    private boolean autoTitle(Note n){
        return n.date!=0 && n.name.matches("Nota [0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}-[0-9]{2}-[0-9]{2}.*") && !prefs.contains("title"+n.key);
    }
    private String title(Note n){
        if(autoTitle(n))return "Nota de las "+new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(n.date));
        return prefs.getString("title"+n.key,n.name.replaceFirst("(?i)\\.m4a$",""));
    }
    private String query="";
    private void populate(LinearLayout list){
        list.removeAllViews();
        String previous="";
        int shown=0;
        for(int pass=0;pass<2;pass++)for(Note n:notes){
            boolean star=prefs.getBoolean("star"+n.key,false);
            if(star!=(pass==0))continue;
            String body=prefs.getString(n.key,"");
            if(!(title(n)+" "+n.name+" "+body).toLowerCase(Locale.ROOT).contains(query))continue;
            String group=star?"Destacadas":n.date==0?"Vinculadas":
                android.text.format.DateUtils.isToday(n.date)?"Hoy":
                new SimpleDateFormat("d 'de' MMMM yyyy",new Locale("es","AR")).format(new Date(n.date));
            if(!group.equals(previous)){
                TextView section=text(list,group,16,accent);
                section.setPadding(dp(5),dp(13),0,dp(12));
                section.setTypeface(Typeface.create("sans-serif-medium",0));
            }
            previous=group;shown++;row(list,n);
        }
        if(shown==0){
            LinearLayout empty=box(list,false,0,16);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            space(empty,1,36);
            ImageView art=new ImageView(this);art.setImageResource(R.drawable.voice);
            round(art,0xff494076,55);
            empty.addView(art,dp(108),dp(108));
            space(empty,1,16);
            text(empty,query.isEmpty()?"Tu primera nota":"Sin coincidencias",24,ink);
            TextView hint=text(empty,query.isEmpty()?"Tocá Grabar para empezar o elegí Noche para grabar a oscuras.":"Probá con otro título o una palabra del texto.",16,sub);
            hint.setGravity(Gravity.CENTER);
            if(query.isEmpty()){space(empty,1,14);action(empty,"Abrir audio",false,this::pick);}
        }
    }
    private void more(LinearLayout b,Note n){
        ImageButton dots=icon(b,R.drawable.ic_overflow,sub,"Opciones de "+title(n),()->options(n));
        dots.setOnLongClickListener(v->{options(n);return true;});
    }
    private void row(LinearLayout list,Note n){
        LinearLayout row=box(list,true,surface,12);
        boolean star=prefs.getBoolean("star"+n.key,false);
        ImageView mark=new ImageView(this);
        mark.setImageDrawable(glyph(star?R.drawable.ic_starred:R.drawable.ic_audio,accent,24));
        mark.setPadding(dp(10),dp(10),dp(10),dp(10));
        round(mark,tint,star?16:24);row.addView(mark,dp(46),dp(46));
        LinearLayout info=box(null,false,0,0); row.addView(info); grow(info);
        info.setPadding(dp(12),0,0,0);
        TextView name=text(info,title(n),17,ink);name.setMaxLines(2);name.setTypeface(Typeface.create("sans-serif-medium",0));
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        String stamp=n.date==0?"Archivo vinculado":new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(n.date));
        String duration=n.duration>0?time(n.duration):"Audio";
        text(info,autoTitle(n)?duration+(prefs.contains(n.key)?"   ·   Transcrita":""):stamp+"   ·   "+duration,13,sub);
        if(prefs.contains(n.key)){
            TextView preview=text(info,prefs.getString(n.key,""),14,sub);
            preview.setSingleLine();preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        more(row,n);
        row.setOnClickListener(v->detail(n));
        row.setOnLongClickListener(v->{options(n);return true;});
    }
    private void refresh(Note n){if(open!=null)detail(n);else menu();}
    private class Sheet{
        final Dialog window=new Dialog(Main.this);
        final LinearLayout body=box(null,false,surface,20);
        Sheet(String heading){
            window.requestWindowFeature(Window.FEATURE_NO_TITLE);
            View handle=new View(Main.this);round(handle,tint,4);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(5));
            lp.gravity=Gravity.CENTER_HORIZONTAL;lp.bottomMargin=dp(12);body.addView(handle,lp);
            TextView h=text(body,heading,23,ink);h.setMaxLines(2);
            h.setEllipsize(android.text.TextUtils.TruncateAt.END);
            space(body,1,12);
        }
        void item(int id,String title,String detail,boolean danger,Runnable task){
            LinearLayout row=box(body,true,bg,12);
            round(row,bg,18);
            int col=danger?(dark?0xffffb4ab:0xffae1e2f):accent;
            ImageView icon=new ImageView(Main.this);
            icon.setImageDrawable(glyph(id,col,24));row.addView(icon,dp(32),dp(32));
            space(row,12,1);
            LinearLayout info=box(null,false,0,0);row.addView(info);grow(info);
            text(info,title,17,danger?col:ink).setTypeface(Typeface.create("sans-serif-medium",0));
            if(detail!=null)text(info,detail,14,sub);
            row.setOnClickListener(v->{window.dismiss();task.run();});
        }
        void show(){
            action(body,"Cancelar",false,window::dismiss);
            ScrollView scroll=new ScrollView(Main.this);scroll.addView(body);
            window.setContentView(scroll);
            Window w=window.getWindow();w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);window.show();w.setLayout(-1,-2);
        }
    }
    private void nightOptions(){
        Sheet sheet=new Sheet("Modo noche");
        text(sheet.body,"Tocá para empezar o guardar. Mantené pulsado para salir.",15,sub);
        space(sheet.body,1,14);
        sheet.item(R.drawable.ic_moon,"Bajo consumo","Dejá que la pantalla se apague. Despertala antes de cada toque.",false,()->startNight(false));
        sheet.item(R.drawable.ic_record,"Un toque","Pantalla negra activa hasta 8 h. Consume más y puede impedir el bloqueo.",false,()->startNight(true));
        sheet.show();
    }
    private void options(Note n){
        pause();Sheet sheet=new Sheet(title(n));
        boolean star=prefs.getBoolean("star"+n.key,false);
        sheet.item(R.drawable.ic_edit,"Cambiar nombre",null,false,()->rename(n));
        sheet.item(star?R.drawable.ic_starred:R.drawable.ic_star,star?"Quitar de destacadas":"Destacar",null,false,()->{
            prefs.edit().putBoolean("star"+n.key,!star).apply();refresh(n);
        });
        sheet.item(R.drawable.ic_share,"Compartir audio",null,false,()->share(n));
        sheet.item(R.drawable.ic_trash,n.date==0?"Quitar de la biblioteca":"Eliminar grabación",null,true,()->remove(n));
        sheet.show();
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
            paint.setStrokeWidth(step*.69f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for(int i=0;i<bars.length;i++){
                float x=(i+.5f)*step;
                float h=Math.max(1,(mid-step)*bars[i]);
                paint.setColor(accent);
                if(i>=fraction*bars.length)paint.setAlpha(125);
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
        if(play!=null){play.setText("Reproducir");leading(play,R.drawable.ic_play,onAccent);round(play,accent,36);}
    }
    private void toggle(){
        if(!ready)return;
        if(player.isPlaying()){pause();return;}
        player.start(); play.setText("Pausa");leading(play,R.drawable.ic_pause,onAccent);round(play,accent,18); update.run();
    }
    private void detail(Note n){
        open=n; screen();
        LinearLayout nav=box(page,true,0,0);
        icon(nav,R.drawable.ic_back,ink,"Volver a grabaciones",this::menu);
        Space space=new Space(this);nav.addView(space);grow(space);
        icon(nav,R.drawable.ic_share,ink,"Compartir audio",()->share(n));
        more(nav,n);
        TextView name=text(page,title(n),28,ink);
        name.setLetterSpacing(-.025f);name.setOnLongClickListener(v->{options(n);return true;});
        String date=n.date==0?"Archivo vinculado":new SimpleDateFormat("EEEE d 'de' MMMM · HH:mm",new Locale("es","AR")).format(new Date(n.date));
        if(autoTitle(n))date=date.split(" · ")[0];
        text(page,date,15,sub);space(page,1,20);
        LinearLayout panel=box(page,false,surface,18);
        wave=new Wave();
        panel.addView(wave,-1,dp(136));
        wave.setVisibility(View.GONE);
        int version=generation;
        if(n.duration<=302000)disk.execute(()->{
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
        clock=text(panel,"Preparando audio…",16,sub);clock.setGravity(Gravity.CENTER);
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
        play=action(controls,"Reproducir",true,this::toggle);
        leading(play,R.drawable.ic_play,onAccent);
        play.setEnabled(false);play.setMinimumHeight(dp(70));grow(play);
        controls.addView(new Space(this),dp(6),1);
        Button next=action(controls,"+5 s",false,()->jump(5000)); next.setMinWidth(0);next.setMinimumWidth(0);
        player=new MediaPlayer();
        player.setOnPreparedListener(p->{
            if(p!=player)return;
            ready=true;progress.setMax(p.getDuration());update.run();
            play.setEnabled(true);
        });
        player.setOnCompletionListener(p->{if(p==player){pause();p.seekTo(0);}});
        player.setOnSeekCompleteListener(p->{if(p==player){ui.removeCallbacks(update);update.run();}});
        player.setOnErrorListener((p,w,x)->{if(p==player)failed();return true;});
        try{player.setDataSource(this,n.uri);player.prepareAsync();}catch(Exception e){failed();}
        LinearLayout transcript=box(page,false,0,0);
        showText(transcript,n);
    }
    private void jump(int delta){
        if(ready)player.seekTo(Math.max(0,Math.min(player.getDuration(),player.getCurrentPosition()+delta)));
    }
    private void failed(){release();clock.setText("Audio inaccesible. Volvé a vincularlo con Abrir audio.");}
    enum Method {TINY, TURBO, WEB}
    private static volatile String mode;
    private LinearLayout currentTranscript;
    private void choose(Note n,LinearLayout panel){
        pause();
        Sheet sheet=new Sheet("¿Cómo querés transcribir?");
        text(sheet.body,"Español · Hasta 5 minutos",14,sub);
        if(prefs.contains(n.key))text(sheet.body,"El nuevo texto reemplazará el actual cuando termine.",14,sub);
        space(sheet.body,1,12);
        sheet.item(R.drawable.ic_focus,"Mayor precisión","Turbo · En el teléfono. Tarda más y usa más batería.",false,()->transcribe(n,panel,Method.TURBO));
        sheet.item(R.drawable.ic_bolt,"Rápida","Tiny · En el teléfono. Para notas breves y voz clara.",false,()->transcribe(n,panel,Method.TINY));
        sheet.item(R.drawable.ic_cloud,"En la web","NoteTakers · Sin clave. Envía el audio y tiene un límite diario.",false,()->{
            dialog().setTitle("¿Enviar audio a NoteTakers?")
                .setMessage("Se enviará una copia de «"+title(n)+"» por HTTPS a notetakers.vipresearch.ca, sin el título ni los metadatos del archivo. El servicio externo procesa tu voz. Para notas sensibles, elegí una opción local.\n\nHasta 10 pedidos diarios por IP. Si falla, se conserva el texto anterior.")
                .setNegativeButton("Cancelar",null)
                .setNeutralButton("Privacidad",(d,w)->{
                    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://notetakers.vipresearch.ca/privacy_policy.html")));}
                    catch(ActivityNotFoundException e){toast("Visitá notetakers.vipresearch.ca/privacy_policy.html");}
                })
                .setPositiveButton("Enviar audio",(d,w)->transcribe(n,panel,Method.WEB)).show();
        });
        sheet.show();
    }
    private void showText(LinearLayout panel,Note n){
        currentTranscript=panel;panel.removeAllViews();
        String saved=prefs.getString(n.key,null);
        if(working!=null){
            LinearLayout state=box(panel,true,tint,14);
            state.addView(new ProgressBar(this),dp(30),dp(30));space(state,12,1);
            text(state,working.equals(n.key)?"Transcribiendo · "+mode:"Transcribiendo otra nota…",16,ink);
        }else{
            Button transcribe=action(panel,"Transcribir",true,()->choose(n,panel));
            transcribe.setMinimumHeight(dp(58));
            leading(transcribe,R.drawable.ic_textnote,onAccent);
        }
        if(saved!=null){
            space(panel,1,16);
            LinearLayout card=box(panel,false,surface,18);
            LinearLayout row=box(card,true,0,0);
            grow(text(row,"Transcripción",20,ink));
            icon(row,R.drawable.ic_copytext,accent,"Copiar texto",()->getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("Nota",saved)));
            TextView content=text(card,saved,17,ink);content.setLineSpacing(dp(4),1);content.setTextIsSelectable(true);
        }
    }
    private void transcribe(Note n,LinearLayout panel,Method method){
        if(working!=null)return;
        if(ready && player.getDuration()>302000){toast("Elegí un audio de hasta cinco minutos.");return;}
        mode=method==Method.WEB?"NoteTakers":method==Method.TURBO?"Turbo":"Tiny";working=n.key;showText(panel,n);
        Context app=getApplicationContext();
        new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            String error=null;
            try{
                String result=Voice.transcribe(app,n.uri,method);
                if(result.isEmpty())error="No se detectó voz.";
                else prefs.edit().putString(n.key,result).apply();
            }catch(Exception | LinkageError | OutOfMemoryError e){
                error=e instanceof NoteTakers.Failure?e.getMessage():
                    method==Method.WEB?"No se pudo usar la web. Revisá el permiso de red o elegí un modo local.":
                    "No se pudo transcribir. Revisá la duración y el acceso al audio.";
            }
            String message=error;
            ui.post(()->{
                working=null;
                if(message!=null)Toast.makeText(app,message,Toast.LENGTH_LONG).show();
                app.sendBroadcast(new Intent(TEXT_READY).setPackage(app.getPackageName()));
            });
        },"Whisper").start();
    }
    private void startNight(boolean on){
        query="";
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
    protected void onPause(){pause();liveHandler.removeCallbacksAndMessages(null);super.onPause();}
    protected void onResume(){
        super.onResume();
        if(!night && open==null && Memo.active!=null)menu();
    }
    protected void onDestroy(){liveHandler.removeCallbacksAndMessages(null);unregisterReceiver(saved);release();timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
