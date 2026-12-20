package ink.wrist.page;

/** Service-owned logic. All entry points run on the main looper. */
final class Relay {
    interface Port {
        boolean ready();
        boolean send(boolean forward);
        String unavailable();
        void onEvent(String text);
        void playbackChanged();
    }
    private final Port port;
    Relay(Port port){ this.port=port; }
    boolean media, paused, centerForward=true;
    int previous, middle, next, requests;
    private long centerReadyAt, lastTime;

    private String lastSource="";
    void startMedia(){
        if(media)return;
        media=true;paused=false;
        previous=middle=next=requests=0;
        lastTime=centerReadyAt=0;lastSource="";
    }
    void stopMedia(){media=false;paused=false;}
    void mode(boolean forward){
        centerForward=forward;centerReadyAt=0;
        if(media && forward && paused){paused=false;port.playbackChanged();}
    }
    void center(boolean pauseRequest,long now){
        if(!media)return;
        if(!centerForward){
            paused=pauseRequest;
            port.playbackChanged();
            port.onEvent(paused?"已暂停":"已恢复");
            return;
        }
        if(now<centerReadyAt)return;
        centerReadyAt=now+280;
        paused=false;
        turn(true,"中键",now);
        port.playbackChanged();
    }
    void skip(boolean forward,long now){
        if(!media)return;
        paused=false;turn(forward,"音乐",now);
        port.playbackChanged();
    }
    void turn(boolean forward,String source,long now){
        if(!lastSource.isEmpty()&&now-lastTime<220)return;
        lastSource=source;lastTime=now;
        if(source.equals("中键"))middle++;
        if(source.equals("音乐")){
            if(forward)next++;else previous++;
            source=forward?"下一首":"上一首";
        }
        String report=port.unavailable();
        if(port.ready()){
            try{
                if(port.send(forward)){requests++;report=forward?"请求下一页":"请求上一页";}
                else report="发送忙，已忽略";
            }
            catch(RuntimeException e){report="发送失败";}
        }
        port.onEvent(source+" · "+report);
    }
}
