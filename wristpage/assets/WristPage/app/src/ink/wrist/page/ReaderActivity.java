package ink.wrist.page;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Arrays;


public final class ReaderActivity extends Activity {
    private static final int PAPER=0xfff0f6f2, MUTE=0xffadbfbb, MINT=0xff9edbff, NIGHT=0xff0c141f, PANEL=0xff162536, EDGE=0xff2a4057;

    private FrameLayout root;
    private View shade;
    private TextView primary, title, detail, last, stats, control, quiet, prev, next, log, notice, status, clear;
    private CheckBox option,recovery;
    private ReaderService service;
    private boolean bound, launching, waiting;
    private final Runnable render=this::renderScreen;
    private final ServiceConnection binding=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder binder){
            if(!bound)return;
            service=((ReaderService.Local)binder).get();
            service.observe(render);
        }
        @Override public void onServiceDisconnected(ComponentName name){
            service=null;launching=false;renderScreen();
        }
    };
    private int px(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(px(radius));return g;
    }
    private LinearLayout.LayoutParams lp(int top){
        LinearLayout.LayoutParams v=new LinearLayout.LayoutParams(-1,-2);v.topMargin=px(top);return v;
    }
    private LinearLayout stack(LinearLayout parent,int top,boolean card){
        LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
        if(card){ b.setPadding(px(18),px(16),px(18),px(18)); b.setBackground(shape(PANEL,22)); }
        if(parent!=null)parent.addView(b,lp(top)); return b;
    }
    private TextView label(LinearLayout p,String text,int size,int color,int top,boolean strong){
        TextView t=new TextView(this); t.setText(text);t.setTextColor(color);t.setTextSize(size);t.setIncludeFontPadding(false);
        t.setLineSpacing(px(3),1f); if(strong)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        p.addView(t,lp(top));return t;
    }
    private TextView button(LinearLayout p,String s,int top,boolean primary,View.OnClickListener action){
        TextView b=label(p,s,16,primary?NIGHT:PAPER,top,true);
        b.setGravity(Gravity.CENTER);b.setMinHeight(px(50));b.setPadding(px(9),px(11),px(9),px(11));
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x407ecebc),shape(primary?MINT:EDGE,15),null));
        b.setOnClickListener(action);b.setFocusable(true); return b;
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        root=new FrameLayout(this);root.setBackgroundColor(NIGHT);
        ScrollView scroll=new ScrollView(this);scroll.setClipToPadding(false);root.addView(scroll);
        root.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            return in;
        });
        LinearLayout page=stack(null,0,false);page.setPadding(px(18),px(16),px(18),px(32));
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));

        label(page,"WRISTPAGE    /    LAB     0.3.1",12,MINT,0,true).setLetterSpacing(.12f);
        label(page,"腕上翻页",29,PAPER,5,true);
        status=label(page,"正在准备…",14,MUTE,4,false);
        LinearLayout c=stack(page,16,true);
        label(c,"KINDLE    /    蓝牙遥控",13,MINT,0,true);
        title=label(c,"尚未开启",22,PAPER,9,true);
        detail=label(c,"",14,MUTE,6,false);
        primary=button(c,"开始后台翻页",14,true,v->{
            if(service==null)return;
            if(service.running)service.end("已停止");else requestStart();
        });
        LinearLayout row=stack(c,10,false);row.setOrientation(LinearLayout.HORIZONTAL);
        prev=button(row,"‹   上一页",0,false,v->page(false));
        next=button(row,"下一页   ›",0,false,v->page(true));
        prev.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);
        right.leftMargin=px(10);next.setLayoutParams(right);
        recovery=new CheckBox(this);
        recovery.setText("亮灭屏兼容模式 · 切换后重连一次");recovery.setTextSize(15);
        recovery.setTextColor(PAPER);recovery.setMinHeight(px(48));
        recovery.setButtonTintList(android.content.res.ColorStateList.valueOf(MINT));
        recovery.setOnCheckedChangeListener((box,checked)->{
            if(service!=null&&checked!=service.recoverScreen)service.setRecovery(checked);
        });
        c.addView(recovery,lp(5));
        notice=label(c,"",13,MUTE,10,false);

        LinearLayout m=stack(page,14,true);
        label(m,"手环音乐键    /    本次记录",13,MINT,0,true);
        last=label(m,"等待开启",19,PAPER,10,true);
        stats=label(m,"上键  0      中键  0      下键  0",15,MUTE,6,false);
        option=new CheckBox(this);
        option.setText("中间播放键翻下一页");option.setTextSize(15);option.setTextColor(PAPER);
        option.setButtonTintList(android.content.res.ColorStateList.valueOf(MINT));
        option.setChecked(true);option.setMinHeight(px(48));
        option.setOnCheckedChangeListener((box,checked)->{
            if(service!=null&&checked!=service.relay.centerForward)service.mode(checked);
        });
        m.addView(option,lp(5));
        control=button(m,"仅测试手环按键",6,false,v->{if(service!=null)service.toggleMedia();});
        quiet=button(m,"开启静音音轨",9,false,v->{if(service!=null)service.toggleQuiet();});
        quiet.setTextSize(14);
        label(m,"静音设置会保留。请先暂停其他播放器，耳机按键也可能触发翻页。",13,MUTE,11,false);
        button(page,"黑屏阅读   ·   双击返回",14,false,v->{
            if(service==null||(!service.running&&!service.relay.media)){toast("请先开始翻页");return;}
            new AlertDialog.Builder(this).setTitle("黑屏阅读")
                .setMessage("这个模式仅将画面调黑，手机仍解锁。要测试真正锁屏，请直接按电源键。")
                .setPositiveButton("进入",(d,w)->black(true)).setNegativeButton("取消",null).show();
        });
        button(page,"停止并退出",10,false,v->{
            if(service!=null)service.end("已停止");
            else stopService(new Intent(this,ReaderService.class));
            finishAndRemoveTask();
        });
        LinearLayout journal=stack(page,16,true);
        label(journal,"最近 24 条   ·   仅保存在手机上",14,MINT,0,true);
        log=label(journal,"暂无记录",13,PAPER,8,false);
        log.setLineSpacing(px(5),1f);
        label(journal,"“请求”表示收到按键。“发送完成”表示蓝牙已发送，实际翻页以 Kindle 为准。",13,MUTE,10,false);
        clear=button(journal,"清空记录",10,false,v->{if(service!=null)service.clearHistory();});
        clear.setTextSize(14);
        TextView about=label(page,"腕上翻页  0.3.1 实验版     ·     开源说明",13,MUTE,16,false);
        about.setGravity(Gravity.CENTER);about.setMinHeight(px(44));about.setOnClickListener(v->about());
        shade=new View(this);shade.setBackgroundColor(Color.BLACK);shade.setVisibility(View.GONE);shade.setContentDescription("双击退出黑屏阅读");
        GestureDetector gesture=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onDoubleTap(MotionEvent e){black(false);return true;}
        });
        shade.setOnTouchListener((v,e)->{gesture.onTouchEvent(e);return true;});
        root.addView(shade,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
        getWindow().setStatusBarColor(NIGHT);getWindow().setNavigationBarColor(NIGHT);

        renderScreen();
    }
    private void enable(TextView b,boolean on){b.setEnabled(on);b.setAlpha(on?1f:.46f);}
    private void renderScreen(){
        ReaderService s=service;
        if(s!=null&&s.running)launching=false;
        enable(primary,s!=null&&!launching&&!waiting);
        enable(recovery,s!=null);enable(option,s!=null);enable(control,s!=null);
        enable(prev,s!=null&&s.ready());enable(next,s!=null&&s.ready());
        quiet.setVisibility(s!=null&&s.relay.media?View.VISIBLE:View.GONE);
        clear.setVisibility(s!=null&&!s.history.isEmpty()?View.VISIBLE:View.GONE);
        if(s==null){
            status.setText("正在连接本机服务…");notice.setVisibility(View.GONE);return;
        }
        Relay r=s.relay;
        option.setChecked(r.centerForward);recovery.setChecked(s.recoverScreen);
        title.setText(s.title);detail.setText(s.detail);
        status.setText(s.running?"●  后台服务运行中  ·  可切换应用或锁屏":"开启后，手机将通过蓝牙为手环转发按键。");
        status.setTextColor(s.running?MINT:MUTE);
        primary.setText(s.running?"停止后台翻页":launching?"正在启动…":"开始后台翻页");
        last.setText(s.lastEvent);
        stats.setText("上键  "+r.previous+"      中键  "+r.middle+"      下键  "+r.next);
        control.setText(r.media?"停止手环控制":s.running?"开启手环控制":"仅测试手环按键");
        quiet.setText(s.silent?"关闭静音音轨":"开启静音音轨");
        notice.setVisibility(View.VISIBLE);
        if(!s.running)notice.setText(r.media?"仅测试按键时请停留在此页。要锁屏，请点「开始后台翻页」。":"自动开启手环控制和蓝牙。请允许附近设备与通知。");
        else if(!getSystemService(NotificationManager.class).areNotificationsEnabled())
            notice.setText("通知未开启，请回到本页停止翻页。");
        else notice.setText("关闭兼容模式可保留原连接。发送异常时仍会尝试恢复一次。");
        log.setText(s.history.isEmpty()?"暂无记录":s.history);
        if(!s.running&&!r.media&&shade.getVisibility()==View.VISIBLE)black(false);
    }
    private void page(boolean forward){
        if(service!=null&&service.ready())service.relay.turn(forward,"屏幕",SystemClock.elapsedRealtime());
    }
    @Override protected void onStart(){
        super.onStart();
        bound=bindService(new Intent(this,ReaderService.class),binding,BIND_AUTO_CREATE);
        if(!bound)toast("本机服务不可用，请重开应用");
    }
    @Override protected void onResume(){super.onResume();renderScreen();}
    @Override protected void onStop(){
        if(shade.getVisibility()==View.VISIBLE)black(false);
        if(service!=null)service.detach(render);
        if(bound)unbindService(binding);
        bound=false;service=null;launching=false;
        super.onStop();
    }
    @Override public void onBackPressed(){
        if(shade.getVisibility()==View.VISIBLE)black(false);else moveTaskToBack(true);
    }
    private void requestStart(){
        if(waiting||launching)return;
        if(!ReaderService.permitted(this)){
            waiting=true;requestPermissions(ReaderService.BLE,70);return;
        }
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED
            &&!getPreferences(MODE_PRIVATE).getBoolean("asked",false)){
            getPreferences(MODE_PRIVATE).edit().putBoolean("asked",true).apply();
            waiting=true;requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},71);return;
        }
        try{
            launching=true;renderScreen();
            startForegroundService(new Intent(this,ReaderService.class).setAction(ReaderService.START));
            root.postDelayed(()->{if(launching){launching=false;renderScreen();}},1800);
        }catch(RuntimeException e){launching=false;renderScreen();toast("无法启动，请在应用前台重试。");}
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results){
        super.onRequestPermissionsResult(code,perms,results);
        waiting=false;renderScreen();
        if(code==70&&!ReaderService.permitted(this)){
            toast("未授予附近设备权限。仍可单独测试手环。");return;
        }
        if(code==70||code==71)requestStart();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();
        if(service!=null){
            if((key==KeyEvent.KEYCODE_VOLUME_DOWN||key==KeyEvent.KEYCODE_VOLUME_UP)
                &&getSystemService(AudioManager.class).getMode()==AudioManager.MODE_NORMAL&&service.ready()){
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)
                    service.relay.turn(key==KeyEvent.KEYCODE_VOLUME_DOWN,"音量键",SystemClock.elapsedRealtime());
                return true;
            }
            if(service.handleKey(e))return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private void about(){
        StringBuilder text=new StringBuilder();
        for(String file:new String[]{"NOTICE.txt","LICENSE.txt"}){
            try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open(file),"UTF-8"))){
                String line;while((line=in.readLine())!=null)text.append(line).append('\n');
            }catch(Exception e){text.append("Apache License 2.0");}
        }
        new AlertDialog.Builder(this).setTitle("开源说明").setMessage(text.toString()).setPositiveButton("返回",null).show();
    }
    private void keep(){root.setKeepScreenOn(shade.getVisibility()==View.VISIBLE);}
    private void black(boolean on){
        root.setBackgroundColor(on?Color.BLACK:NIGHT);
        shade.setVisibility(on?View.VISIBLE:View.GONE);
        WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=on?.01f:WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;getWindow().setAttributes(a);
        getWindow().getDecorView().setSystemUiVisibility(on?(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN):View.SYSTEM_UI_FLAG_VISIBLE);
        if(Build.VERSION.SDK_INT>=30 && getWindow().getInsetsController()!=null){
            WindowInsetsController control=getWindow().getInsetsController();
            if(on){control.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);control.hide(WindowInsets.Type.systemBars());}
            else control.show(WindowInsets.Type.systemBars());
        }
        keep();
    }
}
