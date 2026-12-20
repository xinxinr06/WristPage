package jp.kshoji.blehid;
import java.util.*;
public class PipeTest implements ReportPipe.Port {
    long clock;
    boolean reject;
    int success, failure;
    Map<Runnable,Integer> tasks=new LinkedHashMap<>();
    List<Integer> writes=new ArrayList<>();
    public long now(){return clock;}
    public void later(Runnable r,int ms){tasks.put(r,ms);}
    public void cancel(Runnable r){tasks.remove(r);}
    public boolean write(boolean bat,byte[] bytes){writes.add(bat?-1:(int)bytes[2]);return !reject;}
    public void done(boolean ok,String detail){if(ok)success++;else failure++;}
    void fire(int ms){
        assert tasks.size()==1;
        Runnable r=tasks.keySet().iterator().next();
        assert tasks.remove(r)==ms;
        clock+=ms;r.run();
    }
    void test(){
        ReportPipe p=new ReportPipe(this,20);
        byte[] next={0,0,78},prev={0,0,75};
        assert p.tap(next)&&!p.tap(prev);p.battery((byte)30);
        assert writes.toString().equals("[78]")&&p.busy();
        p.complete(0);assert p.busy();fire(20);p.complete(0);
        assert !p.busy()&&success==1&&tasks.isEmpty();
        p.battery((byte)50);assert p.tap(prev)&&!p.tap(next);
        p.complete(0);fire(20);p.complete(0);fire(20);p.complete(0);
        assert writes.toString().equals("[78, 0, -1, 75, 0]")&&success==2;
        p.battery((byte)20);assert p.tap(next);clock+=600;p.complete(0);fire(20);
        assert !p.busy()&&!p.blocked()&&failure==1&&writes.size()==6;
        assert p.tap(next);fire(1250);assert p.blocked()&&!p.tap(next)&&failure==2;
        p.complete(0);assert tasks.isEmpty()&&writes.size()==7;
        p.clear();reject=true;assert p.tap(prev);reject=false;fire(20);p.complete(0);
        assert failure==3&&p.blocked()&&writes.get(8)==0;
        p.clear();assert p.tap(next);p.complete(0);p.clear();assert tasks.isEmpty();
        assert p.tap(prev);p.complete(0);fire(20);p.complete(5);
        assert p.blocked()&&failure==4&&success==2;
        p.clear();p.battery((byte)30);fire(1250);assert failure==5&&p.blocked();
        System.out.println("PASS: serialized HID + battery, no idle poll, stale keys, timeout, late callbacks, rejected send, disconnect, key-up failure.");
    }
    public static void main(String[] args){new PipeTest().test();}
}
