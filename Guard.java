package dev.mint.ipmonitor.release;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;
import java.util.*;
import org.json.*;

final class Guard {
 static final ExecutorService queue=Executors.newSingleThreadExecutor();
 static volatile boolean busy;
 static boolean access(Context c){
  return c.getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;
 }
 static String apps(Context c){
  JSONArray items=new JSONArray();
  android.content.pm.PackageManager pm=c.getPackageManager();
  Set<String> seen=new HashSet<>();
  for(android.content.pm.ResolveInfo a:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   String id=a.activityInfo.packageName;
   if(id.equals(c.getPackageName())||!seen.add(id))continue;
   try{items.put(new JSONObject().put("id",id).put("name",a.loadLabel(pm).toString()));}catch(Exception ignored){}
  }
  return items.toString();
 }
 static boolean shell(String command){
  java.lang.Process proc=null;
  try{
   proc=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
   return proc.waitFor(25,TimeUnit.SECONDS)&&proc.exitValue()==0;
  }catch(Exception e){return false;}finally{if(proc!=null&&proc.isAlive())proc.destroyForcibly();}
 }
 static synchronized void test(SharedPreferences p){
  if(busy)return;
  busy=true;
  queue.execute(()->{
   boolean ok=shell("[ \"$(id -u)\" = 0 ] && iptables -w 2 -S OUTPUT >/dev/null && ip6tables -w 2 -S OUTPUT >/dev/null");
   p.edit().putString("rootState",ok?"ready":"failed").apply();busy=false;
  });
 }
 static synchronized void unlock(SharedPreferences p){
  if(busy)return;
  busy=true;
  queue.execute(()->{
   for(String k:p.getAll().keySet())if(k.startsWith("lock_")){
    int uid=Integer.parseInt(k.substring(5));
    if(shell(Policy.firewall(uid,false)))p.edit().remove(k).apply();
    else p.edit().putString(k,"error").apply();
   }
   busy=false;
  });
 }
 static synchronized void lock(Monitor m,String pkg){
  SharedPreferences p=m.p;
  try{
   android.content.pm.PackageManager pm=m.getPackageManager();
   int uid=pm.getApplicationInfo(pkg,0).uid;
   String[] owners=pm.getPackagesForUid(uid);
   if(uid<10000||uid>19999||owners==null||owners.length!=1||uid==android.os.Process.myUid())throw new Exception();
   String k="lock_"+uid;
   if(p.contains(k))return;
   if(!p.edit().putString(k,"pending").commit())throw new Exception();
   queue.execute(()->{
    boolean ok=shell(Policy.firewall(uid,true));
    p.edit().putString(k,ok?pkg:"error").apply();
    m.warning(10+uid,m.tr(ok?"Firewall rules installed":"Block not verified",ok?"قوانین فایروال اعمال شد":"قطع اینترنت تأیید نشد"),pkg+" • "+m.tr("Use Restore access in IP Monitor","برای رفع محدودیت به دیدبان IP برگردید"));
   });
  }catch(Exception e){m.warning(8,m.tr("Cannot block this app","امکان مسدود کردن این برنامه نیست"),pkg);}
 }
 Monitor m;
 final SharedPreferences p;
 long cursor;
 String foreground="",previous="",last="",code="";
 Guard(Monitor service){m=service;p=m.p;}
 String current(){
  if(!access(m)||!m.getSystemService(PowerManager.class).isInteractive()||m.getSystemService(KeyguardManager.class).isKeyguardLocked())return "";
  long now=System.currentTimeMillis();
  try{
   UsageEvents events=m.getSystemService(UsageStatsManager.class).queryEvents(cursor==0?now-3600000:Math.min(cursor,now-2000),now+1);
   if(events==null)return "";
   UsageEvents.Event e=new UsageEvents.Event();
   while(events.hasNextEvent()){
    events.getNextEvent(e);
    if(e.getEventType()==1)foreground=e.getPackageName();
    if(e.getEventType()==2&&foreground.equals(e.getPackageName()))foreground="";
   }
   cursor=now;
   return foreground;
  }catch(Exception e){return "";}
 }
 final Runnable poll=new Runnable(){public void run(){
  if(!m.alive)return;
  evaluate();
  m.handler.postDelayed(this,900);
 }};
 void ipChanged(String old,String ip,String country){
  if(!m.alive||p.getString("targets","").isEmpty()||!Policy.selected(p.getString("targets",""),current()))return;
  if(Monitor.vpn(m)&&!old.isEmpty()&&!old.equals(ip)&&p.getBoolean("alerts",true))
   m.nm.notify(2,m.notice(true,old+" → "+ip+" • "+country));
 }
 void evaluate(){
  if(!m.alive)return;
  String list=p.getString("targets","");
  if(list.isEmpty()){previous=last="";return;}
  String pkg=current();
  if(!Policy.selected(list,pkg)){previous=last="";return;}
  if(!pkg.equals(previous)){previous=pkg;last="";code="";m.schedule(0);}
  boolean connected=Monitor.vpn(m);
  String why=Policy.reason(connected,p.getString("blocked",""),code);
  if(why.isEmpty()){last="";return;}
  boolean vpn=why.equals("vpn"),kill=p.getBoolean("kill",false);
  if(vpn&&!kill&&!p.getBoolean("vpnAlert",true)&&Policy.selected(p.getString("blocked",""),code))vpn=false;
  String key=pkg+why+(vpn?"":code+p.getString("ip",""))+kill;
  if(key.equals(last))return;
  last=key;
  if(!vpn||kill||p.getBoolean("vpnAlert",true))m.warning(vpn?3:4,
    vpn?m.tr("VPN not detected","VPN شناسایی نشد"):m.tr("Restricted country","کشور غیرمجاز"),
    pkg+" • "+(vpn?m.tr("Check VPN","اتصال VPN را بررسی کنید"):code+" • "+p.getString("ip","")));
  if(kill)lock(m,pkg);
 }
}
