package dev.mint.ipmonitor.release;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import java.util.concurrent.*;
import org.json.*;
import java.io.*;
import java.net.*;
public class Monitor extends Service {
 static volatile boolean active,sampled;
 volatile boolean alive;
 SharedPreferences p;
 NotificationManager nm;
 ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
 ScheduledFuture<?> next;
 ConnectivityManager cm;
 Guard guard;
 final Rules rules=new Rules();
 final Handler handler=new Handler(Looper.getMainLooper());
 final Runnable sample=()->{
  if(!alive)return;
  boolean connected=vpn(this);boolean lost=rules.lostVpn(connected,p.getBoolean("vpnAlert",true));
  guard.evaluate();
  if(lost&&p.getString("targets","").isEmpty()){
   p.edit().putBoolean("lost",true).apply();
   warning(3,tr("VPN disconnected","اتصال VPN قطع شد"),tr("VPN is no longer detected for IP Monitor. Check your connection.","برنامه دیگر VPN را تشخیص نمی‌دهد. اتصال خود را بررسی کنید."));
  }else if(connected&&p.getBoolean("lost",false))p.edit().remove("lost").apply();
 };
 void networkChanged(){
  sampled=false;
  handler.post(()->guard.code="");
  handler.removeCallbacks(sample);
  handler.postDelayed(sample,300);
  schedule(1);
 }
 ConnectivityManager.NetworkCallback callback=new ConnectivityManager.NetworkCallback(){
  public void onAvailable(Network n){networkChanged();}
  public void onCapabilitiesChanged(Network n,NetworkCapabilities caps){handler.post(sample);}
  public void onLost(Network n){networkChanged();}
 };
 static boolean vpn(Context ctx){
  ConnectivityManager c=ctx.getSystemService(ConnectivityManager.class);
  Network network=c==null?null:c.getActiveNetwork();
  if(network==null)return false;
  NetworkCapabilities cap=c.getNetworkCapabilities(network);
  return cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
 }
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){
  p=getSharedPreferences("ip",0);nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("running",tr("Monitoring","پایش"),2));
  nm.createNotificationChannel(new NotificationChannel("changes",tr("IP changes","تغییرات IP"),4));
  nm.createNotificationChannel(new NotificationChannel("warnings",tr("VPN and country alerts","هشدارهای VPN و کشور"),NotificationManager.IMPORTANCE_HIGH));
  guard=new Guard(this);
  cm=getSystemService(ConnectivityManager.class);
 }
 void warning(int id,String title,String body){
  nm.notify(id,new Notification.Builder(this,"warnings").setSmallIcon(R.drawable.radar)
   .setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
   .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
   .setAutoCancel(true).build());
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
  if(!alive){sampled=false;alive=active=true;p.edit().remove("lost").apply();guard.poll.run();sample.run();cm.registerDefaultNetworkCallback(callback);}
  schedule(0);return START_STICKY;
 }
 synchronized void schedule(int delay){
  if(!alive)return;
  if(next!=null)next.cancel(false);
  int token=++generation;
  next=worker.schedule(()->check(token),delay,TimeUnit.SECONDS);
 }
 volatile int generation;
 void check(int token){
  handler.post(sample);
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
    if(!alive||token!=generation)return;
    SharedPreferences.Editor e=p.edit().putString("ip",ip).putString("current",row.toString()).remove("error");
    String code=o.optString("country_code","").toUpperCase(java.util.Locale.ROOT);
    boolean risk=rules.warnCountry(p.getString("blocked",""),code,ip);
    if(risk&&p.getString("targets","").isEmpty()){
     java.util.Locale locale=new java.util.Locale(tr("en","fa"));
     String name=new java.util.Locale("",code).getDisplayCountry(locale);
     warning(4,tr("IP in a restricted country","IP در کشور غیرمجاز"),name+" ("+code+") • "+ip);
    }
    if(!old.equals(ip)){
     row.put("changed",!old.isEmpty());
     JSONArray log=new JSONArray(p.getString("history","[]")),items=new JSONArray().put(row);
     for(int k=0;k<Math.min(99,log.length());k++)items.put(log.get(k));
     e.putString("history",items.toString());
     if(!risk&&p.getString("targets","").isEmpty()&&!old.isEmpty()&&p.getBoolean("alerts",true))nm.notify(2,notice(true,"\u2066"+old+" → "+ip+"\u2069 • "+country));
    }
    e.apply();sampled=true;handler.post(()->{if(token==generation){guard.code=code;guard.evaluate();if(!Policy.selected(p.getString("blocked",""),code))guard.ipChanged(old,ip,country);}});nm.notify(1,notice(false,ip+" • "+country));
   }
  }catch(Exception ex){
   if(alive&&token==generation){p.edit().putBoolean("error",true).apply();nm.notify(1,notice(false,tr("Lookup failed • Retrying","بررسی ناموفق بود • تلاش مجدد")));}
  }
  synchronized(this){if(alive&&token==generation)schedule(p.getInt("seconds",60));}
 }
 public synchronized void onDestroy(){
  if(alive)cm.unregisterNetworkCallback(callback);
  sampled=false;alive=active=false;handler.removeCallbacks(guard.poll);handler.removeCallbacks(sample);worker.shutdownNow();super.onDestroy();
 }
}
