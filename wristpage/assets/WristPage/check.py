from pathlib import Path
src=Path('app/src/ink/wrist/page/ReaderActivity.java').read_text()
m=src[src.index('    private void center('):src.index('    private void stopQuiet(')]
t=src[src.index('    private void turn('):src.index('    @Override public boolean dispatchKeyEvent')]
cb=src[src.index('            @Override public void onSkipToPrevious'):src.index('            @Override public void onStop()')].replace('@Override','')
Path("Test.java").write_text("""
public class Test {
 static class SystemClock {static long time=500; static long elapsedRealtime(){return time;}}
 class Box {void setText(String s){}}
 class Fake {int f,b;void pagePrevious(){b++;}void pageNext(){f++;}}
 Object current; int centerCount; boolean centerForward; long centerReadyAt; int nextCount,backCount; String lastSource=""; boolean lastForward,paused; long lastTime;
 Fake remote; Object media; Box stats=new Box(),eventText=new Box(),hint=new Box();
 boolean ready(){return true;}
 void pause(boolean x){paused=x;} void playback(){}
"""+m+t+cb+"""
 public static void main(String[] args) {
 Test app=new Test();app.onSkipToNext();assert app.nextCount==0;
 app.media=app.current=new Object();app.onSkipToNext();app.onSkipToPrevious();
 assert app.nextCount==1&&app.backCount==1;
 app.remote=app.new Fake();app.onSkipToNext();app.onSkipToNext();assert app.remote.f==1;
 SystemClock.time+=500;app.onSkipToNext();app.onSkipToPrevious();
 assert app.remote.f==2&&app.remote.b==1;
 app.turn(true,"屏幕");assert app.nextCount==3&&app.backCount==2;
 app.centerForward=true;
 app.onPause();assert !app.paused && app.remote.f==4 && app.centerCount==1;
 SystemClock.time+=100; app.onPlay();assert app.remote.f==4;
 SystemClock.time+=200;app.onPause();assert app.remote.f==5 && app.centerCount==2;
 SystemClock.time+=600;app.onPlay();assert app.remote.f==6 && app.centerCount==3;
 app.onSkipToPrevious();assert app.remote.b==2;
 app.centerForward=false;app.onPause();assert app.paused && app.remote.f==6;
 app.onPlay();assert !app.paused && app.centerCount==3;
 app.centerForward=true;app.media=null;SystemClock.time+=800;app.onPause();assert app.remote.f==6;
 System.out.println("PASS: middle button, repeats, previous/next, legacy toggle, inactive session");
 }
}""")
