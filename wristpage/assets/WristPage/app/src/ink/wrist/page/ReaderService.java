package ink.wrist.page;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.view.KeyEvent;
import java.text.SimpleDateFormat;
import java.util.*;
import ink.wrist.page.lab.R;
import jp.kshoji.blehid.KindleClickPeripheral;

public final class ReaderService extends Service implements Relay.Port {
    static final String START="ink.wrist.page.lab.START", STOP="ink.wrist.page.lab.STOP";
    static final String[] BLE={"android.permission.BLUETOOTH_CONNECT",
        "android.permission.BLUETOOTH_ADVERTISE","android.permission.BLUETOOTH_SCAN"};
    static boolean permitted(Context c){
        if(Build.VERSION.SDK_INT>=31)for(String p:BLE)
            if(c.checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)return false;
        return true;
    }
    static final String CHANNEL="wrist_reading";
    private static final int NOTICE=27;
    final class Local extends Binder { ReaderService get(){return ReaderService.this;} }
    private final Local local=new Local();
    private final Handler main=new Handler(Looper.getMainLooper());
    final Relay relay=new Relay(this);
    private SharedPreferences prefs;
    private NotificationManager notices;
    private PowerManager power;
    private PowerManager.WakeLock pulse;
    private MediaSession media;
    private AudioTrack quiet;
    private KindleClickPeripheral remote;
    private Runnable listener;
    private String lastNotice="",lastState="";
    boolean running, silent, subscribed;
    String title="尚未开启",detail="请先退出旧版腕上翻页和其他 Kindle 遥控器。";
    String lastEvent="未收到按键",history="";
    private boolean registered;
    boolean recoverScreen=true;
    private PowerManager.WakeLock transition;
    // A cached subscription is eligible only for that bonded peer. "subscribed"
    // means we actually saw a fresh input CCCD write on this particular link.
    private BluetoothDevice host;
    private enum Phase { IDLE, PENDING, WAIT, SETTLE }
    private Phase phase=Phase.IDLE;
    private boolean sawDrop,repair,postponed;
    private long nextRepair,recoveryStart;
    private void cancelRecovery(){
        main.removeCallbacks(attempt);
        main.removeCallbacks(timeout);
        main.removeCallbacks(settled);
        phase=Phase.IDLE;sawDrop=repair=postponed=false;
        if(transition!=null&&transition.isHeld())transition.release();
    }
    void setRecovery(boolean value){
        recoverScreen=value;
        prefs.edit().putBoolean("recovery",value).apply();
        if(!value&&phase==Phase.PENDING&&!repair)cancelRecovery();
        refresh();
    }
    private boolean linked(){
        return running&&remote!=null&&host!=null&&permitted(this)
            &&remote.isConnected(host.getAddress())&&valid(remote.getGattHandles());
    }
    private void wakeForChange(){
        if(!power.isInteractive()&&!transition.isHeld())transition.acquire(11500);
    }
    private void screen(boolean on){
        if(!running||remote==null||on!=power.isInteractive())return;
        if(phase==Phase.WAIT||phase==Phase.SETTLE||repair){
            wakeForChange();record("屏幕切换 · 正在恢复，不重复断开");changed();return;
        }
        if(!recoverScreen)return;
        cancelRecovery();
        if(!linked()){record("屏幕切换 · 等待已识别的 Kindle");changed();return;}
        recoveryStart=now();
        phase=Phase.PENDING;
        wakeForChange();
        if(on){
            record("亮屏 · 2 秒后恢复");
            main.postDelayed(attempt,2000);
            refresh();
        }else{
            // Run in this broadcast. An in-flight report still gets time for key-up.
            record("熄屏后立即尝试恢复");
            attempt.run();
        }
    }
    private void repairFailure(){
        if(!linked()||phase!=Phase.IDLE||now()<nextRepair)return;
        recoveryStart=now();phase=Phase.PENDING;repair=true;nextRepair=recoveryStart+15000;
        wakeForChange();main.postDelayed(attempt,300);refresh();
    }
    private final Runnable attempt=new Runnable(){
        public void run(){
            if(phase!=Phase.PENDING)return;
            if(!linked()||(!repair&&!recoverScreen)){cancelRecovery();refresh();return;}
            if(remote.busy()&&!postponed){postponed=true;main.postDelayed(this,450);return;}
            if(remote.busy()||!remote.releaseHostLink(host)){
                cancelRecovery();record("未断开 · 保留原连接");refresh();return;
            }
            phase=Phase.WAIT;
            record("已请求断开 · 等待 Kindle 回连");
            main.postDelayed(timeout,8000);refresh();
        }
    };
    private final Runnable timeout=()->{
        if(phase!=Phase.WAIT)return;
        String reason=sawDrop?"未收到 Kindle 回连":"未确认断开";
        cancelRecovery();record(reason+" · 可在 Kindle 端重连");refresh();
    };
    private final Runnable settled=()->{
        if(phase!=Phase.SETTLE)return;
        long elapsed=now()-recoveryStart;
        cancelRecovery();
        record(linked()?"恢复结束 · 手机用时 "+elapsed+" 毫秒":"连接已断开");
        refresh();
    };
    private boolean known(BluetoothDevice d){
        try{return d.getBondState()==BluetoothDevice.BOND_BONDED
                &&d.getAddress().equals(prefs.getString("lastSubscribed",""));}
        catch(SecurityException e){return false;}
    }
    private void connected(BluetoothDevice d,boolean fresh){
        if(!running||!permitted(this)||!remote.isConnected(d.getAddress()))return;
        if(!fresh&&!known(d))return;
        if(host!=null&&!host.equals(d)&&linked())return;
        if(fresh)prefs.edit().putString("lastSubscribed",d.getAddress()).apply();
        if(d.equals(host)&&!fresh&&phase!=Phase.WAIT)return;
        boolean returning=phase==Phase.WAIT&&sawDrop;
        if(phase==Phase.WAIT&&!sawDrop&&!fresh)return;
        host=d;remote.selectHost(d);
        subscribed=fresh;
        if(returning||phase==Phase.PENDING||phase==Phase.SETTLE||phase==Phase.WAIT){
            main.removeCallbacks(attempt);main.removeCallbacks(timeout);main.removeCallbacks(settled);
            phase=Phase.SETTLE;
            main.postDelayed(settled,fresh?1100:2200);
        }
        record(fresh?"已订阅翻页按键":"同一 Kindle 已回连 · 沿用上次订阅记录");
        refresh();
    }
    private void disconnected(BluetoothDevice d,int status){
        if(!d.equals(host))return;
        remote.selectHost(null);subscribed=false;
        if(pulse.isHeld())pulse.release();
        if(phase==Phase.WAIT){
            if(sawDrop)return;
            sawDrop=true;
        }else{cancelRecovery();host=null;}
        record("蓝牙断开 · 状态 "+status);refresh();
    }
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c, Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){screen(false);return;}
            if(Intent.ACTION_SCREEN_ON.equals(i.getAction())){screen(true);return;}
            if(!BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction()))return;
            int s=i.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1);
            if(running && (s==BluetoothAdapter.STATE_TURNING_OFF||s==BluetoothAdapter.STATE_OFF))
                end("蓝牙已关闭，请打开后重新开始");
        }
    };
    @Override public void onCreate(){
        super.onCreate();
        prefs=getSharedPreferences("reader",MODE_PRIVATE);
        history=prefs.getString("history","");
        if(prefs.getBoolean("active",false)){
            title="上次运行中断";detail="请重新开始。若锁屏后反复中断，请检查后台活动设置。";
            record("上次未正常停止");
            prefs.edit().putBoolean("active",false).apply();
        }
        relay.mode(prefs.getBoolean("center",true));
        notices=getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"后台翻页",NotificationManager.IMPORTANCE_LOW);
        ch.setSound(null,null);ch.enableVibration(false);ch.setShowBadge(false);
        notices.createNotificationChannel(ch);
        power=getSystemService(PowerManager.class);
        pulse=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"WristPage:KeyTap");
        pulse.setReferenceCounted(false);
        recoverScreen=prefs.getBoolean("recovery",true);
        transition=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"WristPage:ScreenChange");
        transition.setReferenceCounted(false);
    }
    @Override public IBinder onBind(Intent intent){return local;}
    void observe(Runnable who){listener=who;refresh();}
    void detach(Runnable who){if(listener==who)listener=null;}
    private void changed(){if(listener!=null)listener.run();}
    private Notification notification(){
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        Intent launch=new Intent(this,ReaderActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open=PendingIntent.getActivity(this,0,launch,flags);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,ReaderService.class).setAction(STOP),flags);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.status)
            .setContentTitle("腕上翻页 · "+title)
            .setContentText(relay.media?"手环控制已开启 · 点此返回":"仅蓝牙遥控 · 点此返回")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"停止翻页",stop).build())
            .build();
    }
    private void updateNotice(){
        String key=title+relay.media;
        if(running&&!key.equals(lastNotice)){
            lastNotice=key;
            try{notices.notify(NOTICE,notification());}catch(RuntimeException ignored){}
        }
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||!START.equals(intent.getAction())){
            end("已停止");return START_NOT_STICKY;
        }
        if(running){refresh();return START_NOT_STICKY;}
        if(!permitted(this)){end("请先允许附近设备权限");return START_NOT_STICKY;}
        title="正在启动";detail="正在准备蓝牙遥控。";
        try{
            Notification n=notification();
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else startForeground(NOTICE,n);
            running=true;
            prefs.edit().putBoolean("active",true).apply();
            IntentFilter f=new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
            f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
            if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,Context.RECEIVER_EXPORTED);
            else registerReceiver(receiver,f);
            registered=true;
            record("开启后台翻页");
            if(media==null)startMedia();
            else restoreQuiet();
            openBle();
        }catch(RuntimeException e){
            end("启动失败，请检查蓝牙和附近设备权限");
            record("启动失败 · "+e.getClass().getSimpleName());changed();
        }
        return START_NOT_STICKY;
    }
    private void openBle(){
        final KindleClickPeripheral r=new KindleClickPeripheral(getApplicationContext());
        remote=r;subscribed=false;lastState="";
        r.setFailureCallback(()->{if(remote==r)end("蓝牙广播失败，请检查附近设备权限并重开蓝牙");});
        r.setDeviceName("Kindle Click");
        r.setConnectionStateCallback(c->main.post(()->{
            if(remote!=r)return;
            if(c.newState==BluetoothProfile.STATE_DISCONNECTED)disconnected(c.device,c.status);
            else if(c.newState==BluetoothProfile.STATE_CONNECTED)connected(c.device,false);
            refresh();
        }));
        r.setSubscriptionCallback(d->main.post(()->{if(remote==r)connected(d,true);}));
        r.setUnsubscribeCallback(d->main.post(()->{
            if(remote!=r||!d.equals(host))return;
            prefs.edit().remove("lastSubscribed").apply();
            cancelRecovery();r.selectHost(null);host=null;subscribed=false;
            record("Kindle 已取消订阅");refresh();
        }));
        r.setResultCallback((ok,msg)->{
            if(remote!=r)return;
            if(pulse.isHeld())pulse.release();
            onEvent((ok?"蓝牙发送完成 · ":"发送失败 · ")+msg);
            if(!ok&&r.blocked())repairFailure();
            refresh();
        });
        int battery=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        if(battery>=0&&battery<=100)r.setBatteryLevel(battery);
        r.startAdvertising();
        main.postDelayed(()->{if(remote==r&&r.getGattHandles()==null)end("蓝牙初始化超时，请重开蓝牙再试");},15000);
        refresh();
    }
    private final Runnable probe=()->refresh();
    private void refresh(){
        main.removeCallbacks(probe);
        if(remote!=null){
            if(!permitted(this)){end("附近设备权限已关闭");return;}
            int[] h=remote.getGattHandles();
            if(h==null){
                title="正在准备";detail="正在初始化蓝牙…";main.postDelayed(probe,400);
            }else if(h[0]>255||h[1]>255){
                end("蓝牙编号超出范围，请退出其他遥控器并重开手机蓝牙");return;
            }else if(phase!=Phase.IDLE){
                title="正在恢复连接";detail="请稍候，恢复期间的按键不会补发。";
            }else if(!remote.isConnected()){
                boolean stale=remote.hasStaleLink();
                title=stale?"连接已失效":"等待 Kindle";
                detail=stale?"请在 Kindle 端断开再连接。":"在 Kindle 蓝牙设置中选择 Kindle Click，核对配对码。";
            }else if(!linked()){
                title="等待按键订阅";detail="若长时间未就绪，请在 Kindle 端断开 Kindle Click 再连接。";
            }else if(remote.blocked()){
                title="发送异常";detail="请在 Kindle 端断开再连，避免重复翻页。";
            }else{
                title="蓝牙已连接";
                detail=subscribed?"按键已订阅。试翻一页后可按电源键锁屏。":"已识别上次的 Kindle。请试翻一页。";
            }
            if(!lastState.equals(title)){
                lastState=title;record(title);
            }
        }
        updateNotice();changed();
    }
    @Override public boolean ready(){
        return phase==Phase.IDLE&&linked()&&!remote.blocked();
    }
    private boolean valid(int[] h){return h!=null&&h[0]<=255&&h[1]<=255;}
    @Override public String unavailable(){return phase==Phase.IDLE?"未就绪":"恢复中，已忽略";}
    @Override public boolean send(boolean forward){
        // Keep CPU briefly for the two HID reports. Never turn on the display.
        if(!power.isInteractive())pulse.acquire(3200);
        return forward?remote.pageNext():remote.pagePrevious();
    }
    @Override public void onEvent(String text){
        lastEvent=text;record(text);changed();
    }
    private void record(String message){
        String time=new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date());
        String line=time+(power!=null&&!power.isInteractive()?"  熄屏  ":"  ")+message;
        String[] old=history.split("\n");
        StringBuilder all=new StringBuilder(line);
        for(int i=0;i<Math.min(old.length,23);i++)if(!old[i].isEmpty())all.append('\n').append(old[i]);
        history=all.toString();
        prefs.edit().putString("history",history).apply();
    }
    void clearHistory(){history="";prefs.edit().remove("history").apply();changed();}
    void mode(boolean forward){prefs.edit().putBoolean("center",forward).apply();relay.mode(forward);changed();}
    private long now(){return SystemClock.elapsedRealtime();}
    void toggleMedia(){
        if(media==null){
            try{startMedia();}catch(RuntimeException e){stopMedia();onEvent("暂时无法开启手环控制");}
        }else stopMedia();
    }
    private void startMedia(){
        if(media!=null)return;
        final MediaSession current=new MediaSession(this,"WristPage Lab");
        media=current;
        relay.startMedia();
        current.setCallback(new MediaSession.Callback(){
            @Override public boolean onMediaButtonEvent(Intent i){
                KeyEvent e=i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                if(media!=current)return true;
                if(e!=null&&handleKey(e))return true;
                return super.onMediaButtonEvent(i);
            }
            @Override public void onSkipToPrevious(){if(media==current)relay.skip(false,now());}
            @Override public void onSkipToNext(){if(media==current)relay.skip(true,now());}
            @Override public void onPause(){if(media==current)relay.center(true,now());}
            @Override public void onPlay(){if(media==current)relay.center(false,now());}
            @Override public void onStop(){if(media==current)end("已从媒体控制停止");}
            @Override public void onSkipToQueueItem(long id){if(media==current&&(id==1||id==3))relay.skip(id==3,now());}
        },main);
        current.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        current.setPlaybackToLocal(attributes());
        current.setQueue(Arrays.asList(item(1,"上一页"),item(2,"腕上翻页"),item(3,"下一页")));
        current.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"腕上翻页")
          .putString(MediaMetadata.METADATA_KEY_ARTIST,"上一首  ·  下一首").putString(MediaMetadata.METADATA_KEY_MEDIA_ID,"2")
          .putLong(MediaMetadata.METADATA_KEY_DURATION,3600000L).build());
        playbackChanged();current.setActive(true);lastEvent="等待手环按键";
        record("手环控制已开启");restoreQuiet();updateNotice();changed();
    }
    private MediaSession.QueueItem item(long id,String title){
        return new MediaSession.QueueItem(new MediaDescription.Builder().setTitle(title).setMediaId(Long.toString(id)).build(),id);
    }
    private AudioAttributes attributes(){return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();}
    @Override public void playbackChanged(){
        if(media==null)return;
        if(quiet!=null){
            try{
                if(relay.paused)quiet.pause();
                else if(quiet.getPlayState()!=AudioTrack.PLAYSTATE_PLAYING)quiet.play();
            }catch(RuntimeException e){stopQuiet();}
        }
        long actions=PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM;
        media.setPlaybackState(new PlaybackState.Builder().setActions(actions).setActiveQueueItemId(2)
            .setState(relay.paused?PlaybackState.STATE_PAUSED:PlaybackState.STATE_PLAYING,0,relay.paused?0f:1f).build());
    }
    private boolean recent(KeyEvent e){
        if(SystemClock.uptimeMillis()-e.getEventTime()<=1000)return true;
        onEvent("过期媒体键 · 已忽略");return false;
    }
    boolean handleKey(KeyEvent e){
        if(!relay.media)return false;
        int k=e.getKeyCode();
        boolean down=e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0;
        switch(k){
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                if(down&&recent(e))relay.skip(k==KeyEvent.KEYCODE_MEDIA_NEXT,now());return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                if(down&&recent(e))relay.center(k==KeyEvent.KEYCODE_MEDIA_PAUSE||
                    (k!=KeyEvent.KEYCODE_MEDIA_PLAY&&!relay.paused),now());
                return true;
            default:return false;
        }
    }
    private void stopQuiet(){
        if(quiet!=null){try{quiet.release();}catch(RuntimeException ignored){}quiet=null;}
        silent=false;
    }
    private void restoreQuiet(){
        if(running&&!silent&&prefs.getBoolean("quiet",true))startQuiet();
    }
    void toggleQuiet(){
        if(silent){prefs.edit().putBoolean("quiet",false).apply();stopQuiet();onEvent("静音音轨已关闭");return;}
        startQuiet();
        if(silent)prefs.edit().putBoolean("quiet",true).apply();
    }
    private void startQuiet(){
        if(media==null)return;
        try{
            int frames=16000;
            quiet=new AudioTrack.Builder().setAudioAttributes(attributes()).setAudioFormat(new AudioFormat.Builder().setSampleRate(16000)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(frames*2).build();
            if(quiet.write(new short[frames],0,frames)!=frames||quiet.setLoopPoints(0,frames,-1)!=AudioTrack.SUCCESS)throw new IllegalStateException();
            quiet.play();silent=true;relay.paused=false;playbackChanged();onEvent("已启用静音音轨");
        }catch(RuntimeException e){stopQuiet();onEvent("静音音轨不可用");}
    }
    private void stopMedia(){
        if(media==null)return;
        MediaSession old=media;media=null;
        relay.stopMedia();stopQuiet();
        try{old.setCallback(null);old.setActive(false);}finally{old.release();}
        lastEvent="手环控制已停止";record(lastEvent);updateNotice();changed();
    }
    void end(String reason){
        release(reason);stopSelf();
    }
    private void release(String reason){
        boolean wasRunning=running;
        running=false;cancelRecovery();host=null;subscribed=false;nextRepair=0;
        main.removeCallbacksAndMessages(null);
        if(registered){unregisterReceiver(receiver);registered=false;}
        KindleClickPeripheral previous=remote;
        remote=null;
        if(previous!=null){
            previous.setConnectionStateCallback(null);previous.setSubscriptionCallback(null);
            previous.setUnsubscribeCallback(null);previous.setResultCallback(null);previous.stopAdvertising();
        }
        stopMedia();
        if(pulse.isHeld())pulse.release();
        if(wasRunning){
            stopForeground(STOP_FOREGROUND_REMOVE);
            notices.cancel(NOTICE);
        }
        prefs.edit().putBoolean("active",false).apply();
        title="已停止";detail=reason.equals(title)?"需要翻页时可重新开启。":reason;
        lastNotice="";
        record(reason);changed();
    }
    @Override public void onDestroy(){
        listener=null;
        if(running||media!=null||remote!=null)release("服务结束");
        super.onDestroy();
    }
}
