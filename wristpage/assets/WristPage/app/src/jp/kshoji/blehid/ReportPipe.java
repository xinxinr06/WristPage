package jp.kshoji.blehid;

/** Main-thread BLE writer. A tap is atomic; never carry keys across links. */
final class ReportPipe {
    interface Port {
        boolean write(boolean battery, byte[] bytes);
        void later(Runnable r, int ms);
        void cancel(Runnable r);
        long now();
        void done(boolean ok, String detail);
    }
    private final Port port;
    private static final int TIMEOUT=1250;
    private final int gap;
    private boolean waiting, battery, blocked, failedDown;
    private byte[] up, afterBattery;
    private long queuedAt;
    private final Runnable timeout=this::expired;
    private final Runnable release=()->sendRelease();
    private final Runnable pending=()->sendPending();
    ReportPipe(Port port,int gap){this.port=port;this.gap=gap;}
    boolean busy(){return waiting||up!=null||afterBattery!=null;}
    boolean blocked(){return blocked;}
    void clear(){
        port.cancel(timeout);port.cancel(release);port.cancel(pending);
        waiting=battery=failedDown=blocked=false;
        up=afterBattery=null;
    }
    boolean tap(byte[] down){
        if(blocked||up!=null||afterBattery!=null)return false;
        if(waiting){
            if(!battery)return false;
            afterBattery=down;queuedAt=port.now();return true;
        }
        begin(down);
        return true;
    }
    private void begin(byte[] down){
        failedDown=false;
        up=new byte[down.length];
        start(false,down);
    }
    private void sendPending(){
        if(afterBattery==null)return;
        byte[] key=afterBattery;afterBattery=null;
        if(port.now()-queuedAt>480){port.done(false,"按键过期，未补发");return;}
        begin(key);
    }
    private void sendRelease(){
        if(up==null)return;
        byte[] bytes=up;up=null;
        start(false,bytes);
    }
    void battery(byte level){
        if(!busy()&&!blocked)start(true,new byte[]{level});
    }
    private void start(boolean isBattery, byte[] data){
        battery=isBattery;waiting=true;
        if(port.write(isBattery,data))port.later(timeout,TIMEOUT);
        else complete(-1);
    }
    void complete(int status){
        if(!waiting)return;
        waiting=false;port.cancel(timeout);
        if(battery){
            battery=false;
            if(afterBattery!=null)port.later(pending,gap);
        }else if(up!=null){
            // Even a failed press may have reached the peer. Always try key-up.
            failedDown=status!=0;
            port.later(release,gap);
        }else if(status!=0||failedDown){
            blocked=true;
            port.done(false,status!=0?"松键失败 "+status:"按下失败");
        }else port.done(true,"按下和松开均已发送");
    }
    private void expired(){
        if(!waiting)return;
        // A late callback has no report id: quarantine this link until it disconnects.
        boolean bat=battery;
        clear();blocked=true;
        port.done(false,bat?"电量通知超时":"按键发送超时");
    }
}
