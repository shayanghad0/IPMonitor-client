package dev.mint.ipmonitor;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import java.util.concurrent.*;
import org.json.*;
import java.io.*;
import java.net.*;
public class Monitor extends Service {
 static volatile boolean active;
 volatile boolean alive;
 SharedPreferences p;
 NotificationManager nm;
 ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
 ScheduledFuture<?> next;
 ConnectivityManager cm;
 ConnectivityManager.NetworkCallback callback=new ConnectivityManager.NetworkCallback(){
  public void onAvailable(Network n){schedule(1);}
  public void onLost(Network n){schedule(1);}
 };
 static boolean vpn(Context ctx){
  ConnectivityManager c=ctx.getSystemService(ConnectivityManager.class);
  NetworkCapabilities cap=c.getNetworkCapabilities(c.getActiveNetwork());
  return cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
 }
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){
  p=getSharedPreferences("ip",0);nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("running",tr("Monitoring","پایش"),2));
  nm.createNotificationChannel(new NotificationChannel("changes",tr("IP changes","تغییرات IP"),4));
  cm=getSystemService(ConnectivityManager.class);
 }
 String tr(String en,String fa){return p.getBoolean("fa",false)?fa:en;}
 Notification notice(boolean change,String message){
  Notification.Builder n=new Notification.Builder(this,change?"changes":"running").setSmallIcon(R.drawable.radar).setContentTitle(change?tr("IP address changed","آدرس IP تغییر کرد"):tr("IP Monitor • Active","دیدبان IP • پایش فعال")).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(change).setOngoing(!change);
  if(!change)n.addAction(R.drawable.radar,tr("Stop","توقف"),PendingIntent.getService(this,1,new Intent(this,Monitor.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE));
  return n.build();
 }
 public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  startForeground(1,notice(false,tr("Checking public IP…","در حال بررسی IP عمومی…")));
  if(!alive){alive=active=true;cm.registerDefaultNetworkCallback(callback);}
  schedule(0);return START_STICKY;
 }
 synchronized void schedule(int delay){
  if(!alive)return;
  if(next!=null)next.cancel(false);
  next=worker.schedule(this::check,delay,TimeUnit.SECONDS);
 }
 void check(){
  try{
   HttpURLConnection c=(HttpURLConnection)new URL("https://ipwho.is/").openConnection();
   c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setUseCaches(false);
   c.setRequestProperty("Cache-Control","no-cache");
   StringBuilder text=new StringBuilder();
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    String line;while((line=r.readLine())!=null)text.append(line);
   }finally{c.disconnect();}
   JSONObject o=new JSONObject(text.toString());
   String ip=o.getString("ip");
   if(!o.optBoolean("success")||!ip.matches("[A-Fa-f0-9:.]{3,45}"))throw new IOException();
   String city=o.optString("city",""),country=o.optString("country",""),old=p.getString("ip","");
   long now=System.currentTimeMillis();
   JSONObject row=new JSONObject().put("ip",ip).put("city",city).put("country",country).put("code",o.optString("country_code")).put("time",now).put("lat",o.optString("latitude")).put("lon",o.optString("longitude"));
   synchronized(this){
    if(!alive)return;
    SharedPreferences.Editor e=p.edit().putString("ip",ip).putString("current",row.toString()).remove("error");
    if(!old.equals(ip)){
     JSONArray log=new JSONArray(p.getString("history","[]")),items=new JSONArray().put(row);
     for(int k=0;k<Math.min(99,log.length());k++)items.put(log.get(k));
     e.putString("history",items.toString());
     if(!old.isEmpty()&&p.getBoolean("alerts",true))nm.notify(2,notice(true,"\u2066"+old+" → "+ip+"\u2069 • "+country));
    }
    e.apply();nm.notify(1,notice(false,ip+" • "+country));
   }
  }catch(Exception ex){
   if(alive){p.edit().putBoolean("error",true).apply();nm.notify(1,notice(false,tr("Lookup failed • Retrying","بررسی ناموفق بود • تلاش مجدد")));}
  }
  synchronized(this){if(alive)schedule(p.getInt("seconds",60));}
 }
 public synchronized void onDestroy(){
  if(alive)cm.unregisterNetworkCallback(callback);
  alive=active=false;worker.shutdownNow();super.onDestroy();
 }
}
