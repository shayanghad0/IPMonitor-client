package dev.mint.ipmonitor.release;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import java.util.concurrent.*;
import java.net.*;
import java.io.*;
import org.json.*;
import com.wireguard.config.*;
import com.wireguard.android.backend.GoBackend;

public final class Wire extends VpnService {
 static volatile Config config;
 static volatile ProxyProfile proxy;
 static boolean loaded(){return config!=null||proxy!=null;}
 static String kind(){ProxyProfile active=proxy;return active==null?(config==null?"VPN":"WireGuard"):active.protocol.toUpperCase(java.util.Locale.ROOT);}
 private XEngine xray;
 private boolean forwarding;
 private ProxyProfile selectedProxy;
 private Catalog.Entry activeEntry;
 static volatile String status="idle";
 static final String DISCONNECT="dev.mint.ipmonitor.release.DISCONNECT";
 static volatile boolean running,stopping;
 private static volatile Wire owner;
 private final Handler main=new Handler(Looper.getMainLooper());
 private volatile ProbeGate gate=new ProbeGate();
 private volatile boolean destroyed;
 private boolean cleaning;
 private volatile boolean revoked;
 static volatile String location="";
 private static volatile long connectedAt;
 static long sessionSeconds(){
  long start=connectedAt;
  return start!=0 && "up".equals(status)?Math.max(0,(SystemClock.elapsedRealtime()-start)/1000):0;
 }
 private final ScheduledThreadPoolExecutor loop=new ScheduledThreadPoolExecutor(1);
 private final ConnectivityManager.NetworkCallback links=new ConnectivityManager.NetworkCallback(){
  public void onLost(Network n){
   final int token=generation;
   try{loop.execute(()->{
    if(!closed&&token==generation&&(handle>=0||xray!=null)){
     generation++;
     block("failure",tr("Network lost · reconnect manually","شبکه قطع شد · دوباره متصل شوید"));
    }
   });}catch(RejectedExecutionException ignored){}
  }
 };
 private boolean watching;
 private volatile boolean closed;
 private volatile int generation;
 private int handle=-1;
 private volatile ParcelFileDescriptor tun;
 private SharedPreferences p;
 private NotificationManager nm;
 private String tr(String en,String fa){return p.getBoolean("fa",false)?fa:en;}
 public void onCreate(){
  owner=this;stopping=false;
  p=getSharedPreferences("ip",0);nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("wire","VPN",2));
  nm.createNotificationChannel(new NotificationChannel("wire_alert","VPN alerts",4));
 }
 Notification message(String text,boolean alert){
  Notification.Builder notice=new Notification.Builder(this,alert?"wire_alert":"wire").setSmallIcon(R.drawable.radar)
   .setContentTitle("IP Monitor • "+kind()).setContentText(text)
   .setStyle(new Notification.BigTextStyle().bigText(text))
   .setOngoing(!alert).setAutoCancel(alert).setContentIntent(PendingIntent.getActivity(this,24,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE));
  // Only the ongoing service can offer a stop action. Alert history must
  // never disconnect a later session. The action does not launch Main.
  if(!alert){
   PendingIntent stop=PendingIntent.getService(this,25,
     new Intent(this,Wire.class).setAction(DISCONNECT),PendingIntent.FLAG_IMMUTABLE);
   notice.addAction(R.drawable.power,tr("Disconnect","قطع اتصال"),stop);
   notice.setOnlyAlertOnce(true);
   if(Build.VERSION.SDK_INT>=31)notice.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
  }
  return notice.build();
 }
 static void refreshLanguage(){
  Wire service=owner;
  if(service==null)return;
  service.main.post(()->{
   if(service==owner&&running&&!stopping&&!service.closed&&"up".equals(status))
    service.nm.notify(21,service.message(location,false));
  });
 }
 public int onStartCommand(Intent intent,int flags,int id){
  if(intent!=null&&DISCONNECT.equals(intent.getAction())){
   shutdown(false);return START_NOT_STICKY;
  }
  if(cleaning||destroyed)return START_NOT_STICKY;
  if(closed){closed=false;revoked=false;gate=new ProbeGate();}
  if(!p.getBoolean("integrated",false)||p.getString("targets","").isEmpty()){stopSelf();return START_NOT_STICKY;}
  stopping=false;running=true;status="starting";connectedAt=0;location="";
  startForeground(21,message(tr("Setting up routes…","راه‌اندازی مسیرها…"),false));
  if(!watching){
   try{
    getSystemService(ConnectivityManager.class).registerNetworkCallback(new NetworkRequest.Builder()
     .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),links);
    watching=true;
   }catch(RuntimeException ignored){}
  }
  int token=++generation;
  // Cut over to an unread TUN before waiting for a previous probe to finish.
  // Never call stopSelf or release the active route during a server switch.
  if(tun!=null)try{establish(null);}catch(Exception failed){
   loop.execute(()->{if(token==generation)block("failure",tr("Route switch failed","خطای تعویض مسیر"));});
   return START_STICKY;
  }
  loop.execute(()->connect(token));
  return START_STICKY;
 }
 private void halt(){
  forwarding=false;
  if(xray!=null){xray.stop();xray=null;}
  if(handle>=0){GoBackend.wgTurnOff(handle);handle=-1;}
 }
 private void block(String why,String text){
  if(closed)return;
  if(xray!=null&&tun!=null)try{establish(null);}catch(Exception ignored){}
  boolean wasXray=xray!=null;
  halt();
  // Replace the route with a fresh non-forwarding interface to discard queued traffic.
  if(!wasXray&&tun!=null&&!closed)try{establish(null);}catch(Exception ignored){}
  if(closed)return;
  connectedAt=0;status=tun==null?"failed":why;
  String detail=(tun==null?tr("No protection · ","محافظت برقرار نشد · "):tr("Traffic paused · ","ترافیک متوقف شد · "))+text;
  nm.notify(21,message(detail,false));nm.notify(22,message(detail,true));
 }
 private synchronized void establish(Config cfg)throws Exception{
  if(closed)throw new InterruptedIOException();
  String ids=p.getString("targets","");
  if(ids.isEmpty())throw new IOException();
  Builder b=new Builder().setSession("IP Monitor • "+kind()).setBlocking(selectedProxy==null);
  if(selectedProxy==null)b.addAllowedApplication(getPackageName());
  for(String id:ids.split(","))b.addAllowedApplication(id);
  b.addRoute("0.0.0.0",0).addRoute("::",0);
  if(selectedProxy!=null){
   b.addAddress("172.29.231.1",30).addAddress("fd78:3b17:215::1",126)
    .addDnsServer("1.1.1.1").addDnsServer("9.9.9.9").setMtu(1400);
  }else if(cfg==null)b.addAddress("192.0.2.1",32);
  else{
   com.wireguard.config.Interface inf=cfg.getInterface();
   for(InetNetwork addr:inf.getAddresses())b.addAddress(addr.getAddress(),addr.getMask());
   for(InetAddress dns:inf.getDnsServers())b.addDnsServer(dns);
   b.setMtu(inf.getMtu().orElse(1280));
  }
  if(Build.VERSION.SDK_INT>=29)b.setMetered(false);
  ParcelFileDescriptor next=b.establish();
  if(next==null)throw new IOException();
  ParcelFileDescriptor old=tun;tun=next;
  if(old!=null)old.close();
 }
 private void connect(int token){
  if(closed||token!=generation)return;
  try{
   halt();
   Catalog catalogue=Servers.current;
   activeEntry=catalogue.items.get(catalogue.selected);
   selectedProxy=proxy;
   if(activeEntry!=null&&(activeEntry.proxy!=selectedProxy||activeEntry.wg!=config))activeEntry=null;
   if(selectedProxy!=null){
    establish(null);
    if(closed)return;
    // Leave the selected app routes unread while verifying the proxy exit.
    xray=new XEngine();xray.start(this,selectedProxy,-1);
    status="checking";loop.schedule(()->probe(token),300,TimeUnit.MILLISECONDS);return;
   }
   Config cfg=config;
   if(cfg==null){establish(null);block("missing",tr("Import profile","فایل را وارد کنید"));return;}
   String userspace=cfg.toWgUserspaceString();
   establish(cfg);
   if(closed)return;
   // Keep the original descriptor open even after the forwarding engine stops.
   int fd=ParcelFileDescriptor.dup(tun.getFileDescriptor()).detachFd();
   handle=GoBackend.wgTurnOn("ipmon",fd,userspace);
   if(handle<0)throw new IOException();
   int v4=GoBackend.wgGetSocketV4(handle),v6=GoBackend.wgGetSocketV6(handle);
   if((v4<0&&v6<0)||(v4>=0&&!protect(v4))||(v6>=0&&!protect(v6)))throw new IOException();
   status="checking";loop.schedule(()->probe(token),1500,TimeUnit.MILLISECONDS);
  }catch(Exception|LinkageError err){block("failure",tr("Tunnel unavailable","تونل در دسترس نیست"));}
 }
 private void probe(int token){
  if(closed||token!=generation||(handle<0&&xray==null))return;
  HttpURLConnection c=null;Closeable cancel=null;ProbeGate current=gate;
  try{
   JSONObject o;
   if(xray!=null)o=xray.check(current);else{
   ConnectivityManager cm=getSystemService(ConnectivityManager.class);
   Network n=cm.getActiveNetwork();
   NetworkCapabilities caps=cm.getNetworkCapabilities(n);
   if(n==null||caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))throw new IOException();
   c=(HttpURLConnection)n.openConnection(new URL("https://ipwho.is/"));
   cancel=c::disconnect;current.attach(cancel);
   c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
   c.setRequestProperty("Cache-Control","no-cache");
   StringBuilder buf=new StringBuilder();
   try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
    String line;while((line=in.readLine())!=null){buf.append(line);if(buf.length()>65536)throw new IOException();}
   }
   if(closed||token!=generation)return;
   o=new JSONObject(buf.toString());
   }
   if(closed||token!=generation)return;
   String code=o.getString("country_code"),ip=o.getString("ip");
   if(!o.optBoolean("success")||!code.matches("[A-Z]{2}")||!ip.matches("[A-Fa-f0-9:.]{3,45}"))throw new IOException();
   location=ip+" • "+code;
   if(activeEntry!=null)activeEntry.verifiedCountry=code;
   boolean forbidden=Policy.selected(p.getString("blocked",""),code);
   if(forbidden)block("restricted",tr("Restricted country · ","کشور غیرمجاز · ")+location);
   JSONObject row=new JSONObject().put("ip",ip).put("city",o.optString("city")).put("country",o.optString("country")).put("code",code).put("time",System.currentTimeMillis()).put("lat",o.optString("latitude")).put("lon",o.optString("longitude"));
   String old=p.getString("ip","");
   row.put("changed",!old.isEmpty()&&!old.equals(ip));
   SharedPreferences.Editor e=p.edit().putString("ip",ip).putString("current",row.toString()).remove("error");
   if(!ip.equals(old)){
    JSONArray a=new JSONArray().put(row),log=new JSONArray(p.getString("history","[]"));
    for(int i=0;i<Math.min(99,log.length());i++)a.put(log.get(i));
    e.putString("history",a.toString());
    if(!forbidden&&!old.isEmpty()&&p.getBoolean("alerts",true))nm.notify(23,message(old+" → "+location,true));
   }
   e.apply();
   if(forbidden)return;
   if(closed||token!=generation)return;
   if(xray!=null&&!forwarding){
    xray.stop();
    // Discard packets queued during validation; Android swaps TUN routes on establish.
    establish(null);
    if(closed||token!=generation)return;
    xray.start(this,selectedProxy,tun.getFd());
    forwarding=true;
    loop.schedule(()->probe(token),600,TimeUnit.MILLISECONDS);
    return;
   }
   if(connectedAt==0)connectedAt=SystemClock.elapsedRealtime();
   status="up";nm.cancel(22);nm.notify(21,message(location,false));
   loop.schedule(()->probe(token),p.getInt("seconds",60),TimeUnit.SECONDS);
  }catch(Exception|LinkageError err){
   if(!closed&&token==generation)block("failure",tr("VPN or country check failed","بررسی VPN یا کشور ناموفق بود"));
  }finally{if(cancel!=null)current.detach(cancel);if(c!=null)c.disconnect();}
 }
 @Override public void onRevoke(){
  main.post(()->shutdown(true));
 }
 private void shutdown(boolean lostPermission){
  if(cleaning||closed)return;
  cleaning=true;closed=true;revoked=lostPermission;generation++;
  if(owner==this){stopping=true;status="stopping";location="";}
  if(watching){
   try{getSystemService(ConnectivityManager.class).unregisterNetworkCallback(links);}
   catch(RuntimeException ignored){}
   watching=false;
  }
  loop.getQueue().clear();
  // Do not wait for onDestroy: Android can keep VpnService bound while TUN exists.
  ProbeGate pending=gate;
  new Thread(pending::cancel,"cancel-vpn-check").start();
  loop.execute(()->{
   try{halt();}
   finally{
    ParcelFileDescriptor fd=tun;tun=null;
    if(fd!=null)try{fd.close();}catch(IOException ignored){}
    main.post(this::finished);
   }
  });
 }
 private void finished(){
  cleaning=false;
  if(owner!=this)return;
  if(!destroyed)stopForeground(STOP_FOREGROUND_REMOVE);
  nm.cancel(21);nm.cancel(22);nm.cancel(23);
  connectedAt=0;location="";status=revoked?"revoked":"idle";running=false;stopping=false;
  if(revoked)nm.notify(22,message(tr("VPN revoked. Routes no longer protected.","مجوز VPN لغو شد. حفاظت مسیر متوقف شد."),true));
  if(!destroyed)stopSelf();else owner=null;
 }
 @Override public void onDestroy(){
  destroyed=true;
  if(closed&&!cleaning&&owner==this)owner=null;
  shutdown(false);
  loop.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
  loop.shutdown();
  super.onDestroy();
 }
}
