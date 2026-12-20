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
import jp.kshoji.blehid.KindleClickPeripheral;

public final class ReaderActivity extends Activity {
    private static final int PAPER=0xfff0f6f2, MUTE=0xffadbfbb, MINT=0xffa4efcf, NIGHT=0xff0e1717, PANEL=0xff1a2928, EDGE=0xff304340;
    private static final String[] PERMS={"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_ADVERTISE","android.permission.BLUETOOTH_SCAN"};
    private final Handler ui=new Handler(Looper.getMainLooper());
    private FrameLayout root;
    private View shade;
    private TextView mediaButton, eventText, hint, link, bleButton, stats, silentButton, prev, next;
    private int backCount, nextCount, centerCount;
    private boolean centerForward;
    private long centerReadyAt;
    private long lastTime;
    private boolean lastForward, paused, silent, receiverRegistered;
    private String lastSource="";
    private MediaSession media;
    private AudioTrack quiet;
    private KindleClickPeripheral remote;
    private final Runnable ticker=new Runnable(){ public void run(){ if(remote!=null){status(); if(remote!=null)ui.postDelayed(this,2000);} } };
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        public void onReceive(Context ctx,Intent i){
            int state=i.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1);
            if(remote!=null && (state==BluetoothAdapter.STATE_TURNING_OFF || state==BluetoothAdapter.STATE_OFF)){
                stopBle(); link.setText("手机蓝牙已关闭，开启后请重新连接。");
            }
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
        LinearLayout page=stack(null,0,false);page.setPadding(px(20),px(20),px(20),px(32));
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        label(page,"WRIST  /  PAGE     01",12,MINT,0,true).setLetterSpacing(.15f);
        label(page,"腕上翻页",31,PAPER,6,true);
        label(page,"上一首回翻，下一首往下读。",15,MUTE,6,false);
        LinearLayout m=stack(page,20,true);
        label(m,"01   手环音乐键",14,MINT,0,true);
        eventText=label(m,"等待开启",23,PAPER,10,true);
        stats=label(m,"上键  0      中键  0      下键  0",15,MUTE,8,false);
        hint=label(m,"先暂停其他音乐。测试按键时无需连接 Kindle。",14,MUTE,10,false);
        centerForward=getPreferences(MODE_PRIVATE).getBoolean("centerForward",true);
        CheckBox option=new CheckBox(this);
        option.setText("中间播放键翻下一页");option.setTextSize(15);option.setTextColor(PAPER);
        option.setButtonTintList(android.content.res.ColorStateList.valueOf(MINT));
        option.setChecked(centerForward);option.setMinHeight(px(48));
        option.setOnCheckedChangeListener((box,checked)->{
            centerForward=checked;centerReadyAt=0;
            getPreferences(MODE_PRIVATE).edit().putBoolean("centerForward",checked).apply();
            if(checked && paused && media!=null)pause(false);
            if(media!=null)hint.setText(checked?"按中键或下一首向前翻，上一首往回翻。":"中键控制播放和暂停，上下键仍可翻页。");
        });
        m.addView(option,lp(6));
        mediaButton=button(m,"开启手环控制",14,true,v->{ if(media==null)startMedia();else stopMedia(); });
        silentButton=button(m,"收不到按键？试用静音音轨",9,false,v->toggleQuiet());
        silentButton.setTextSize(14); silentButton.setVisibility(View.GONE);
        LinearLayout c=stack(page,14,true);
        label(c,"02   Kindle 蓝牙",14,MINT,0,true);
        link=label(c,"仅测试按键。连接前，请先退出原版遥控器。",15,PAPER,10,false);
        bleButton=button(c,"连接 Kindle",14,false,v->{if(remote==null)connect();else stopBle();});
        LinearLayout row=stack(c,10,false);row.setOrientation(LinearLayout.HORIZONTAL);
        prev=button(row,"‹   上一页",0,false,v->turn(false,"屏幕"));
        next=button(row,"下一页   ›",0,false,v->turn(true,"屏幕"));
        prev.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.leftMargin=px(10);next.setLayoutParams(right);
        togglePageButtons(false);
        button(page,"黑屏阅读    ·    双击退出",16,true,v->{
            if(media==null && remote==null){toast("先开启手环控制或连接 Kindle");return;}
            new AlertDialog.Builder(this).setTitle("黑屏阅读").setMessage("屏幕将保持点亮，手机仍处于解锁状态。请勿按电源键。双击黑色画面可返回。")
              .setPositiveButton("进入",(d,w)->black(true)).setNegativeButton("取消",null).show();
        });
        label(page,"开启控制后请保持本页在前台。点下方按钮可停止媒体会话和蓝牙遥控。",13,MUTE,12,false);
        button(page,"停止并退出",12,false,v->{stopMedia();stopBle();finishAndRemoveTask();});
        TextView about=label(page,"腕上翻页  1.0.0     ·     开源说明",13,MUTE,16,false);
        about.setGravity(Gravity.CENTER);about.setMinHeight(px(44));about.setOnClickListener(v->about());
        shade=new View(this);shade.setBackgroundColor(Color.BLACK);shade.setVisibility(View.GONE);shade.setContentDescription("双击退出黑屏阅读");
        GestureDetector gesture=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onDoubleTap(MotionEvent e){black(false);return true;}
        });
        shade.setOnTouchListener((v,e)->{gesture.onTouchEvent(e);return true;});
        root.addView(shade,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
        getWindow().setStatusBarColor(NIGHT);getWindow().setNavigationBarColor(NIGHT);
        IntentFilter filter=new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(receiver,filter);
        receiverRegistered=true;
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
    private void keep(){root.setKeepScreenOn(media!=null||remote!=null||shade.getVisibility()==View.VISIBLE);}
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
    @Override public void onBackPressed(){if(shade.getVisibility()==View.VISIBLE)black(false);else {stopMedia();stopBle();finish();}}
    @Override protected void onStop(){
        super.onStop();
        if(shade.getVisibility()==View.VISIBLE)black(false);
        if(media!=null)stopMedia();
        if(remote!=null)stopBle();
    }
    @Override protected void onDestroy(){
        if(receiverRegistered)unregisterReceiver(receiver);
        stopMedia();stopBle();super.onDestroy();
    }
    private void startMedia(){
        if(media!=null)return;
        final MediaSession current=new MediaSession(this,"WristPage");
        media=current;
        media.setCallback(new MediaSession.Callback(){
            @Override public void onSkipToPrevious(){if(media==current)music(false);}
            @Override public void onSkipToNext(){if(media==current)music(true);}
            @Override public void onPause(){if(media==current)center(true);}
            @Override public void onPlay(){if(media==current)center(false);}
            @Override public void onStop(){if(media==current)stopMedia();}
            @Override public void onSkipToQueueItem(long id){if(media==current && (id==1||id==3))music(id==3);}
        },ui);
        media.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        media.setPlaybackToLocal(attributes());
        media.setQueue(Arrays.asList(item(1,"上一页"),item(2,"腕上翻页"),item(3,"下一页")));
        paused=false;backCount=nextCount=centerCount=0;centerReadyAt=0;lastTime=0;lastSource="";
        media.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"腕上翻页")
          .putString(MediaMetadata.METADATA_KEY_ARTIST,"上一首  ·  下一首").putString(MediaMetadata.METADATA_KEY_MEDIA_ID,"2")
          .putLong(MediaMetadata.METADATA_KEY_DURATION,3600000L).build());
        playback();media.setActive(true);eventText.setText("等待按键");stats.setText("上键  0      中键  0      下键  0");
        hint.setText("打开手环的「音乐」，按键后在上方查看计数。");
        mediaButton.setText("停止手环控制");silentButton.setVisibility(View.VISIBLE);keep();
    }
    private MediaSession.QueueItem item(long id,String title){
        return new MediaSession.QueueItem(new MediaDescription.Builder().setTitle(title).setMediaId(Long.toString(id)).build(),id);
    }
    private AudioAttributes attributes(){return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();}
    private void playback(){
        if(media==null)return;
        long actions=PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM;
        media.setPlaybackState(new PlaybackState.Builder().setActions(actions).setActiveQueueItemId(2)
            .setState(paused?PlaybackState.STATE_PAUSED:PlaybackState.STATE_PLAYING,0,paused?0f:1f).build());
    }
    private void pause(boolean on){
        if(media==null)return;
        paused=on;if(quiet!=null){if(on)quiet.pause();else quiet.play();}playback();
        eventText.setText(on?"已暂停":"等待按键");
        hint.setText(on?"按手环播放键恢复，或直接切歌。":"按上一首或下一首测试翻页。");
    }
    // The band may send play or pause. Keep one stable media session and
    // ignore paired callbacks arriving within the same physical tap.
    private void center(boolean pauseRequest){
        if(media==null)return;
        if(!centerForward){pause(pauseRequest);return;}
        long now=SystemClock.elapsedRealtime();
        if(now<centerReadyAt)return;
        centerReadyAt=now+280;
        if(paused)pause(false);
        turn(true,"中键");
        playback();
    }
    private void music(boolean forward){
        if(media==null)return;
        if(paused)pause(false);
        turn(forward,"音乐");playback();
    }
    private void stopQuiet(){
        if(quiet!=null){quiet.release();quiet=null;}
        silent=false;silentButton.setText("收不到按键？试用静音音轨");
    }
    private void toggleQuiet(){
        if(silent){stopQuiet();hint.setText("静音音轨已关闭。");return;}
        if(media==null)return;
        try{
            int frames=16000;
            quiet=new AudioTrack.Builder().setAudioAttributes(attributes()).setAudioFormat(new AudioFormat.Builder().setSampleRate(16000)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(frames*2).build();
            if(quiet.write(new short[frames],0,frames)!=frames||quiet.setLoopPoints(0,frames,-1)!=AudioTrack.SUCCESS)throw new IllegalStateException();
            quiet.play();silent=true;paused=false;playback();silentButton.setText("关闭静音音轨");
            hint.setText("正在循环播放零音量的空白音轨。重新进入手环的「音乐」再试。");
        }catch(RuntimeException e){stopQuiet();hint.setText("当前手机无法启用静音音轨。");}
    }
    private void stopMedia(){
        if(media==null)return;
        stopQuiet();media.setActive(false);media.release();media=null;
        mediaButton.setText("开启手环控制");silentButton.setVisibility(View.GONE);
        eventText.setText("手环控制已停止");hint.setText("点「开启手环控制」重新测试。");keep();
    }
    private void turn(boolean forward,String source){
        long now=SystemClock.elapsedRealtime();
        if(source.equals(lastSource)&&lastForward==forward&&now-lastTime<150)return;
        lastTime=now;lastForward=forward;lastSource=source;
        if(source.equals("音乐") || source.equals("中键")){
            if(source.equals("中键"))centerCount++;
            else if(forward)nextCount++;else backCount++;
            stats.setText("上键  "+backCount+"      中键  "+centerCount+"      下键  "+nextCount);
        }
        String label=forward?"下一页":"上一页";
        eventText.setText(source.equals("音乐")?(forward?"下一首  →  下一页":"上一首  →  上一页"):source+"  ·  "+label);
        if(remote!=null&&ready()){
            if(forward)remote.pageNext();else remote.pagePrevious();
            hint.setText("已请求翻到"+label+"，请以 Kindle 显示为准。");
        }else hint.setText("收到了按键。未连接 Kindle，仅在本机计数。");
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();
        if(remote!=null && (key==KeyEvent.KEYCODE_VOLUME_DOWN || key==KeyEvent.KEYCODE_VOLUME_UP)
            && ((AudioManager)getSystemService(AUDIO_SERVICE)).getMode()==AudioManager.MODE_NORMAL && ready()){
            if(e.getAction()==KeyEvent.ACTION_DOWN && e.getRepeatCount()==0)turn(key==KeyEvent.KEYCODE_VOLUME_DOWN,"音量键");
            return true;
        }
        if(media!=null && centerForward && (key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || key==KeyEvent.KEYCODE_MEDIA_PLAY || key==KeyEvent.KEYCODE_MEDIA_PAUSE)){
            if(e.getAction()==KeyEvent.ACTION_DOWN && e.getRepeatCount()==0)center(key!=KeyEvent.KEYCODE_MEDIA_PLAY);
            return true;
        }
        if(media!=null && (key==KeyEvent.KEYCODE_MEDIA_NEXT||key==KeyEvent.KEYCODE_MEDIA_PREVIOUS)){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)music(key==KeyEvent.KEYCODE_MEDIA_NEXT);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private boolean allowed(){
        if(Build.VERSION.SDK_INT>=31)for(String p:PERMS)if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)return false;
        return true;
    }
    private void connect(){
        if(!allowed()){requestPermissions(PERMS,70);return;}
        if(remote!=null)return;
        try{
            final KindleClickPeripheral r=new KindleClickPeripheral(this);
            remote=r;
            r.setDeviceName("Kindle Click");
            r.setConnectionStateCallback(connection->ui.post(()->{if(remote==r)status();}));
            r.setSubscriptionCallback(device->ui.post(()->{
                if(remote!=r)return;
                int[] actual=r.getGattHandles();
                if(actual!=null)getPreferences(MODE_PRIVATE).edit().putString("sub",Arrays.toString(actual)).apply();
                status();
            }));
            int battery=((BatteryManager)getSystemService(BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if(battery>=0&&battery<=100)r.setBatteryLevel(battery);
            r.startAdvertising();bleButton.setText("停止蓝牙遥控");keep();ui.post(ticker);
        }catch(RuntimeException e){stopBle();link.setText("无法启动，请确认手机蓝牙已打开，并允许附近设备权限。");}
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results){
        super.onRequestPermissionsResult(code,perms,results);
        if(code==70){if(allowed())connect();else link.setText("未授予附近设备权限，仍可测试手环按键。");}
    }
    private boolean ready(){
        try{
            if(remote==null || !allowed())return false;
            int[] handles=remote.getGattHandles();
            return handles!=null && handles[0]<=255 && handles[1]<=255 && remote.isConnected();
        }catch(RuntimeException e){return false;}
    }
    private void togglePageButtons(boolean enabled){
        for(TextView t:new TextView[]{prev,next}){t.setEnabled(enabled);t.setAlpha(enabled?1f:.46f);}
    }
    private void status(){
        if(remote==null)return;
        if(!allowed()){stopBle();return;}
        int[] h=remote.getGattHandles();boolean ok=ready();
        togglePageButtons(ok);
        if(h==null)link.setText("正在准备蓝牙遥控…");
        else if(h[0]>255||h[1]>255)link.setText("蓝牙编号超出范围。停止遥控，关闭其他遥控应用，再重开手机蓝牙。");
        else if(!ok)link.setText(remote.hasStaleLink()?"连接已失效。请在 Kindle 端断开再连接。":"等待连接。请在 Kindle 蓝牙设置中选择本机，核对配对码。");
        else if(!getPreferences(MODE_PRIVATE).getString("sub","").equals(Arrays.toString(h)))
            link.setText("蓝牙已连接，尚未确认按键订阅。若翻页无效，请在 Kindle 端重新连接。");
        else link.setText("已连接   ·   可用手环切歌或下方按钮翻页");
    }
    private void stopBle(){
        ui.removeCallbacks(ticker);
        KindleClickPeripheral r=remote;remote=null;
        if(r!=null){
            r.setConnectionStateCallback(null);r.setSubscriptionCallback(null);
            try{r.stopAdvertising();}catch(RuntimeException ignored){}
            togglePageButtons(false);link.setText("已停止蓝牙遥控。");bleButton.setText("连接 Kindle");keep();
        }
    }
}
