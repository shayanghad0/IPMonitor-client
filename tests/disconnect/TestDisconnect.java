package dev.mint.ipmonitor.release;
import android.content.Intent;
import java.lang.reflect.*;
import java.util.concurrent.*;
import com.wireguard.android.backend.GoBackend;
public class TestDisconnect{
 static Field f(String name)throws Exception{Field v=Wire.class.getDeclaredField(name);v.setAccessible(true);return v;}
 public static void main(String[] args)throws Exception{
  for(String scenario:new String[]{"up","checking","restricted","failure","wireguard"}){
   Wire w=new Wire(); Wire.running=true;Wire.status=scenario;
   f("owner").set(null,w);
   f("nm").set(w,new android.app.NotificationManager());
   android.os.ParcelFileDescriptor fd=new android.os.ParcelFileDescriptor();f("tun").set(w,fd);
   XEngine x=new XEngine();
   if(scenario.equals("wireguard"))f("handle").set(w,42);
   else if(!scenario.equals("restricted")&&!scenario.equals("failure"))f("xray").set(w,x);
   ScheduledThreadPoolExecutor loop=(ScheduledThreadPoolExecutor)f("loop").get(w);
   if(scenario.equals("checking")){
    CountDownLatch ready=new CountDownLatch(1),wait=new CountDownLatch(1);
    loop.execute(()->{try{((ProbeGate)f("gate").get(w)).attach(wait::countDown);ready.countDown();wait.await();}catch(Exception e){throw new RuntimeException(e);}});
    assert ready.await(1,TimeUnit.SECONDS);
   }
   Intent stop=new Intent(Wire.DISCONNECT);w.onStartCommand(stop,0,1);w.onStartCommand(stop,0,2);
   loop.submit(()->{}).get(2,TimeUnit.SECONDS);
   assert fd.count==1&&w.stops==1&&w.foregroundRemoved==1&&!Wire.running&&!Wire.stopping&&Wire.status.equals("idle");
   if(scenario.equals("wireguard"))assert GoBackend.count==1;
   if(scenario.equals("up")||scenario.equals("checking"))assert x.stops==1;
   w.onDestroy();assert fd.count==1;System.out.println(scenario+" PASS");
  }
 }
}
