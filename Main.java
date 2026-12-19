package ar.noche.notas;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import static android.Manifest.permission.*;

public class Main extends Activity {
    private boolean night, continuous;
    private long last;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private int dp(int size){return Math.round(size*getResources().getDisplayMetrics().density);}
    private void label(LinearLayout box,String s,int size,int color){
        TextView t=new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0,dp(8),0,dp(12)); box.addView(t);
    }
    private void button(LinearLayout box,String s,boolean on){
        Button b=new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextColor(0xff181629);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(on?0xffccc6ed:0xffa4e4ce));
        b.setOnClickListener(v->{
            continuous=on;
            if(checkSelfPermission(RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED ||
               checkSelfPermission(POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{RECORD_AUDIO,POST_NOTIFICATIONS},1);
            else arm();
        });
        box.addView(b,-1,dp(64));
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] result){
        if(checkSelfPermission(RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) arm();
        else Toast.makeText(this,"Activá el permiso de micrófono para grabar.",Toast.LENGTH_LONG).show();
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,()->{
            if(night) exitNight(); else finish();
        });
        menu();
    }
    private void menu(){
        ScrollView pane=new ScrollView(this);
        pane.setBackgroundColor(0xff10101c);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(26),dp(72),dp(26),dp(56));
        pane.addView(box);
        label(box,"☾   Nocturna",34,0xffd1cbff);
        label(box,"Notas de voz   ·   Hasta 5 min por nota",16,0xffa4e4ce);
        label(box,"Dejá que la pantalla se apague. Despertala con el botón de encendido o el gesto del sistema y tocá para grabar o guardar.",16,Color.WHITE);
        button(box,"Bajo consumo",false);
        label(box,"Pantalla negra activa durante hasta 8 horas. Un toque para grabar y otro para guardar. Consume más y puede mantener el teléfono desbloqueado.",16,Color.WHITE);
        button(box,"Un toque",true);
        label(box,"1 vibración  ·  Empezá a hablar tras una pausa breve\n2 vibraciones  ·  Nota guardada\n3 vibraciones  ·  Error",15,0xffccc6ed);
        label(box,"Mantené pulsado para salir y guardar. Mientras esté activo, cualquiera puede iniciar una nota desde la pantalla bloqueada.\n\nArchivos  /  Recordings  /  Nocturna",15,0xffbbbacc);
        setContentView(pane);
    }
    private void arm(){
        night=true;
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
        if(Memo.active!=null || Memo.requested) stopService(new Intent(this,Memo.class));
        setShowWhenLocked(false);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        brightness(-1);
        getWindow().getInsetsController().show(WindowInsets.Type.systemBars());
        menu();
    }
    protected void onDestroy(){timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
