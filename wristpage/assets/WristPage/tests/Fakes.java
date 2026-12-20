package ink.wrist.page;
import java.util.*;
class ReaderActivity {}
class R {static class drawable {static int status=7;}}
class Looper {static Looper getMainLooper(){return null;}}
class Handler {
    Handler(Looper l){}
    void post(Runnable r){r.run();}
    static Map<Runnable,Integer> tasks=new LinkedHashMap<>();
    void postDelayed(Runnable r,int ms){tasks.put(r,ms);}
    static int count(int ms){return Collections.frequency(tasks.values(),ms);}
    static void fire(int ms){for(Runnable r:new ArrayList<>(tasks.keySet()))if(Integer.valueOf(ms).equals(tasks.get(r))){tasks.remove(r);r.run();}}
    void removeCallbacks(Runnable r){tasks.remove(r);}
    void removeCallbacksAndMessages(Object o){tasks.clear();}
}
interface IBinder {}
class Binder implements IBinder {}
class Build {static class VERSION {static int SDK_INT=35;}}
class Context {
    static final int RECEIVER_EXPORTED=2, MODE_PRIVATE=0;
    boolean denied;
    int checkSelfPermission(String s){return denied?-1:0;}
}
class SharedPreferences {
    Map<String,Object> vals=new HashMap<>();
    boolean getBoolean(String k,boolean b){return (Boolean)vals.getOrDefault(k,b);}
    String getString(String k,String b){return (String)vals.getOrDefault(k,b);}
    SharedPreferences edit(){return this;}
    SharedPreferences putBoolean(String k,boolean b){vals.put(k,b);return this;}
    SharedPreferences putString(String k,String b){vals.put(k,b);return this;}
    SharedPreferences remove(String k){vals.remove(k);return this;}
    void apply(){}
}
class Service extends Context {
    static int START_NOT_STICKY=2,STOP_FOREGROUND_REMOVE=1;
    boolean foreground,ended;
    SharedPreferences storage=new SharedPreferences();
    PowerManager pm=new PowerManager(); BroadcastReceiver rx;
    void onCreate(){} void onDestroy(){}
    IBinder onBind(Intent i){return null;}
    int onStartCommand(Intent i,int flags,int id){return 0;}
    Context getApplicationContext(){return this;}
    SharedPreferences getSharedPreferences(String s,int mode){return storage;}
    <T>T getSystemService(Class<T> t){
        if(t==PowerManager.class)return t.cast(pm);
        if(t==NotificationManager.class)return t.cast(new NotificationManager());
        return t.cast(new BatteryManager());
    }
    void registerReceiver(BroadcastReceiver r,IntentFilter f,int... flags){rx=r;}
    void unregisterReceiver(BroadcastReceiver r){assert r==rx;rx=null;}
    void startForeground(int id,Notification n,int... type){assert n!=null;foreground=true;ended=false;}
    void stopForeground(int mode){foreground=false;}
    void stopSelf(){ended=true;}
}
class Intent { static final String ACTION_SCREEN_ON="on",ACTION_SCREEN_OFF="off";
    static String EXTRA_KEY_EVENT="android.intent.extra.KEY_EVENT";
    static int FLAG_ACTIVITY_CLEAR_TOP=1,FLAG_ACTIVITY_SINGLE_TOP=2;
    String action; KeyEvent key;
    Intent(Context c,Class<?> cls){}
    Intent setAction(String text){action=text;return this;}
    String getAction(){return action;}
    Intent addFlags(int f){return this;}
    int getIntExtra(String s,int d){return BluetoothAdapter.STATE_OFF;}
    KeyEvent getParcelableExtra(String s){return key;}
}
class IntentFilter { IntentFilter(String t){} void addAction(String action){} }
abstract class BroadcastReceiver { abstract public void onReceive(Context c,Intent i); }
class ServiceInfo { static int FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE=16; }
class PackageManager {static int PERMISSION_GRANTED=0;}
class PowerManager {
    static int PARTIAL_WAKE_LOCK=1;boolean interactive=true;
    boolean isInteractive(){return interactive;}
    static class WakeLock {boolean held; void setReferenceCounted(boolean v){}void acquire(long ms){assert ms==3200||ms==11500;held=true;}boolean isHeld(){return held;}void release(){held=false;}}
    WakeLock lock=new WakeLock();
    WakeLock newWakeLock(int k,String s){return s.endsWith("ScreenChange")?new WakeLock():lock;}
}
class NotificationManager {static int IMPORTANCE_LOW=2;void createNotificationChannel(NotificationChannel c){}void notify(int n,Notification a){}void cancel(int n){}}
class NotificationChannel {NotificationChannel(String s,String t,int i){}void setSound(Object a,Object b){}void enableVibration(boolean b){}void setShowBadge(boolean b){}}
class PendingIntent {
    static Intent stop;
    static int FLAG_UPDATE_CURRENT=2,FLAG_IMMUTABLE=1;
    static PendingIntent getService(Context c,int id,Intent i,int f){stop=i;return new PendingIntent();}
    static PendingIntent getActivity(Context c,int id,Intent i,int f){return new PendingIntent();}
}
class Notification {
    static String CATEGORY_SERVICE="service";
    static class Builder {
        Builder(Context c,String s){} Builder setSmallIcon(int n){return this;}
        Builder setContentTitle(String s){return this;}Builder setContentText(String s){return this;}
        Builder setContentIntent(PendingIntent i){return this;} Builder setOngoing(boolean b){return this;}
        Builder setOnlyAlertOnce(boolean b){return this;}Builder setShowWhen(boolean b){return this;}
        Builder setCategory(String s){return this;}Builder addAction(Action a){return this;}Notification build(){return new Notification();}
    }
    static class Action {static class Builder {Builder(int i,String s,PendingIntent p){}Action build(){return new Action();}}}
}
class SystemClock {static long now=1000;static long uptimeMillis(){return now;}static long elapsedRealtime(){return now;}}
class BatteryManager {static int BATTERY_PROPERTY_BATTERY_CAPACITY,BATTERY_PROPERTY_CAPACITY;int getIntProperty(int i){return 56;}}
class BluetoothAdapter {static String EXTRA_STATE="",ACTION_STATE_CHANGED="";static int STATE_TURNING_OFF=13,STATE_OFF=10;}
class BluetoothProfile {static int STATE_DISCONNECTED=0,STATE_CONNECTED=2;}
class BluetoothDevice {
    static final int BOND_BONDED=12;
    String address="test";int bond=BOND_BONDED;
    public String getAddress(){return address;}
    public int getBondState(){return bond;}
}
class KindleClickPeripheral {
    final BluetoothDevice host=new BluetoothDevice(); int drops;
    boolean releaseHostLink(BluetoothDevice d){assert d==host&&d==selected;drops++;return true;}
    static KindleClickPeripheral last;static int made;
    KindleClickPeripheral(Context c){made++;last=this;}
    boolean advertising,connected;int f,b;int[] handles={5,11};
    interface State {void cb(Event event);}
    interface Sub {void cb(BluetoothDevice d);}
    static class Event {BluetoothDevice device=last.host;int newState,status;}
    State state;Sub sub,unsub;Runnable fail;BluetoothDevice selected;
    interface Sent {void done(boolean ok,String msg);}
    Sent sent;boolean blocked,busy;
    boolean blocked(){return blocked;}boolean busy(){return busy;}
    void setResultCallback(Sent cb){sent=cb;}
    void setUnsubscribeCallback(Sub s){unsub=s;}
    void selectHost(BluetoothDevice d){selected=d;if(d==null)blocked=false;}
    boolean isConnected(String addr){return connected&&host.address.equals(addr);}
    void connection(boolean value){
        connected=value;Event ev=new Event();ev.newState=value?2:0;state.cb(ev);
    }
    void setConnectionStateCallback(State s){state=s;}void setSubscriptionCallback(Sub s){sub=s;}
    void setFailureCallback(Runnable r){fail=r;}
    void setDeviceName(String s){}void setBatteryLevel(int l){}
    void startAdvertising(){advertising=true;}void stopAdvertising(){advertising=false;}
    boolean pageNext(){assert advertising&&connected&&selected==host;f++;return true;}
    boolean pagePrevious(){assert advertising&&connected&&selected==host;b++;return true;}
    int[] getGattHandles(){return handles;}boolean isConnected(){return connected;}boolean hasStaleLink(){return false;}
}
class KeyEvent {
    static final int ACTION_DOWN=0,KEYCODE_MEDIA_NEXT=1,KEYCODE_MEDIA_PREVIOUS=2,KEYCODE_MEDIA_PAUSE=3,
      KEYCODE_MEDIA_PLAY=4,KEYCODE_MEDIA_PLAY_PAUSE=5,KEYCODE_HEADSETHOOK=6;
    int key,act,repeat;KeyEvent(int k){key=k;}
    long time=SystemClock.now;long getEventTime(){return time;}
    int getKeyCode(){return key;}int getAction(){return act;}int getRepeatCount(){return repeat;}
}
class MediaSession {
    static MediaSession last;
    static int FLAG_HANDLES_MEDIA_BUTTONS=1,FLAG_HANDLES_TRANSPORT_CONTROLS=2;
    boolean active,released;Callback cb;
    MediaSession(Context c,String s){last=this;}
    static class Callback{
        public boolean onMediaButtonEvent(Intent i){return false;}
        public void onSkipToPrevious(){}public void onSkipToNext(){}public void onPause(){}public void onPlay(){}public void onStop(){}public void onSkipToQueueItem(long id){}
    }
    void setCallback(Callback c,Handler... h){cb=c;}
    void setFlags(int f){}void setPlaybackToLocal(AudioAttributes a){}void setQueue(Object o){}
    void setMetadata(MediaMetadata m){}void setActive(boolean a){active=a;}void release(){released=true;}
    void setPlaybackState(PlaybackState s){}
    static class QueueItem {QueueItem(MediaDescription d,long id){}}
}
class MediaMetadata {
    static String METADATA_KEY_TITLE="",METADATA_KEY_ARTIST="",METADATA_KEY_MEDIA_ID="",METADATA_KEY_DURATION="";
    static class Builder {
        Builder putString(String k,String v){return this;}Builder putLong(String k,long l){return this;}
        MediaMetadata build(){return new MediaMetadata();}
    }
}
class MediaDescription {static class Builder {
    Builder setTitle(String s){return this;}Builder setMediaId(String s){return this;}
    MediaDescription build(){return new MediaDescription();}
}}
class AudioAttributes {static int USAGE_MEDIA=1,CONTENT_TYPE_MUSIC=2;static class Builder {
    Builder setUsage(int i){return this;}Builder setContentType(int i){return this;}AudioAttributes build(){return new AudioAttributes();}
}}
class PlaybackState {
    static int ACTION_SKIP_TO_NEXT,ACTION_SKIP_TO_PREVIOUS,ACTION_PLAY,ACTION_PAUSE,ACTION_PLAY_PAUSE,ACTION_STOP,ACTION_SKIP_TO_QUEUE_ITEM,STATE_PAUSED,STATE_PLAYING;
    static class Builder {Builder setActions(long l){return this;}Builder setActiveQueueItemId(long id){return this;}
        Builder setState(int s,long p,float speed){return this;}PlaybackState build(){return new PlaybackState();}}
}
class AudioFormat {static int CHANNEL_OUT_MONO,ENCODING_PCM_16BIT;static class Builder {
    Builder setChannelMask(int i){return this;}Builder setSampleRate(int i){return this;}Builder setEncoding(int i){return this;}AudioFormat build(){return new AudioFormat();}
}}
class AudioTrack {
    static int PLAYSTATE_PLAYING=1,MODE_STATIC,SUCCESS;static AudioTrack last;
    int playing;boolean released;
    static class Builder {
        Builder setAudioAttributes(AudioAttributes a){return this;}Builder setAudioFormat(AudioFormat f){return this;}
        Builder setTransferMode(int i){return this;}Builder setBufferSizeInBytes(int i){return this;}
        AudioTrack build(){return last=new AudioTrack();}
    }
    void pause(){playing=0;}void play(){playing=1;}void release(){released=true;}
    int getPlayState(){return playing;}int write(short[] v,int pos,int len){return len;}
    int setLoopPoints(int x,int y,int z){return 0;}
}
