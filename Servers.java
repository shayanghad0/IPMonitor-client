package dev.mint.ipmonitor.release;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.util.concurrent.*;
import java.util.*;
import org.json.*;
import libv2ray.Libv2ray;

final class Servers {
 static final ExecutorService io=Executors.newSingleThreadExecutor();
 static final ExecutorService tests=Executors.newFixedThreadPool(3);
 static volatile Catalog current=new Catalog();
 static volatile boolean ready,working,storageError;
 static volatile int epoch;
 private static Vault vault;
 static synchronized void init(Context c){
  if(vault!=null)return;
  vault=new Vault(c.getApplicationContext());
  io.execute(()->{
   try{current=vault.read();activate(current);ready=true;}
   catch(Exception|LinkageError err){ready=false;storageError=true;}
  });
 }
 static void activate(Catalog c){
  Catalog.Entry entry=c.items.get(c.selected);
  if(entry==null){Wire.proxy=null;Wire.config=null;}else entry.activate();
 }
 static void save(Catalog c)throws Exception{
  vault.save(c);current=c;
 }
 static JSONObject state()throws Exception{
  return current.view().put("working",working).put("ready",ready).put("storageError",storageError);
 }
 interface Task{void run()throws Exception;}
 static synchronized void task(Main m,Task task){
  if(!ready||working){m.toast("Please wait for the server list","لطفاً منتظر آماده شدن فهرست بمانید");return;}
  working=true;
  io.execute(()->{
   try{task.run();}catch(Exception|LinkageError err){m.toast("Operation failed. Check the link, file or selected server.","عملیات ناموفق بود. لینک، فایل یا سرور منتخب را بررسی کنید.");}
   finally{working=false;}
  });
 }
 static void add(Main m,String entry,Uri uri,boolean subscription){
  task(m,()->{
   String text=entry,src="",link="";
   if(uri!=null)try(InputStream in=m.getContentResolver().openInputStream(uri)){text=Catalog.read(in);}
   if(subscription){
    link=current.feeds.containsKey(entry)?current.feeds.get(entry):entry.trim();
    src=Catalog.id();
    for(Map.Entry<String,String> feed:current.feeds.entrySet())if(link.equals(feed.getValue()))src=feed.getKey();
    text=Catalog.download(link);
   }
   Catalog.Batch batch=new Catalog.Batch(src,text);
   Catalog next=current.copy();
   int added=next.merge(src,link,batch);
   boolean initial=current.selected.isEmpty();
   save(next);if(initial)activate(next);
   m.toast("Added "+added+" · Unsupported "+batch.bad+" · Total "+next.items.size(),
     "افزوده شد "+added+" · ناسازگار "+batch.bad+" · مجموع "+next.items.size());
  });
 }
 static void choose(Main m,String id){
  task(m,()->{
   if(Wire.stopping||!current.items.containsKey(id)||"starting".equals(Wire.status)||"checking".equals(Wire.status))throw new IOException();
   Catalog next=current.copy();next.selected=id;save(next);activate(next);
   if(Wire.running)m.runOnUiThread(()->{
    if(Wire.running&&!Wire.stopping&&!m.isFinishing())m.prepareWire();
   });
  });
 }
 static void remove(Main m,String id){
  task(m,()->{
   Catalog next=current.copy();next.remove(id,Wire.running);save(next);activate(next);
  });
 }
 static synchronized void ping(Context ctx,String id){
  if(!ready)return;
  if(id.equals("cancel")){
   epoch++;for(Catalog.Entry e:current.items.values())if(e.latency==-2)e.latency=-1;
   return;
  }
  final int generation=epoch;
  final Context app=ctx.getApplicationContext();
  for(Catalog.Entry e:current.items.values()){
   if(e.proxy==null||e.latency==-2||(!id.isEmpty()&&!e.id.equals(id)))continue;
   e.latency=-2;
   tests.execute(()->{
    if(generation!=epoch||current.items.get(e.id)!=e)return;
    long ms=-3;
    try{
     XEngine.init(app);
     String config=ProxyProfile.obj("outbounds",ProxyProfile.arr(e.proxy.outbound),"log",ProxyProfile.obj("loglevel","none")).toString();
     long result=Libv2ray.measureOutboundDelay(config,"https://www.google.com/generate_204");
     if(result>=0)ms=result;
    }catch(Exception|LinkageError ignored){}
    synchronized(Servers.class){if(generation==epoch)e.latency=ms;}
   });
  }
 }
}
