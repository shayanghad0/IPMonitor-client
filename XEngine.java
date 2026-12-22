package dev.mint.ipmonitor.release;
import android.content.Context;
import libv2ray.*;
import java.net.*;
import java.io.*;
import org.json.*;
final class XEngine {
 private static boolean initialized;
 private CoreController controller;
 private int local;
 static synchronized void init(Context c){
  if(initialized)return;
  go.Seq.setContext(c.getApplicationContext());
  Libv2ray.initCoreEnv(c.getFilesDir().getAbsolutePath(),"");initialized=true;
 }
 void start(Context c,ProxyProfile profile,int fd)throws Exception{
  init(c);
  try(ServerSocket s=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){local=s.getLocalPort();}
  controller=Libv2ray.newCoreController(new CoreCallbackHandler(){
   public long startup(){return 0;}
   public long shutdown(){return 0;}
   public long onEmitStatus(long status,String ignored){return 0;}
  });
  controller.startLoop(profile.config(local,fd>=0),Math.max(fd,0));
  if(!controller.getIsRunning())throw new IOException();
 }
 JSONObject check(ProbeGate gate)throws Exception{
  if(controller==null||!controller.getIsRunning())throw new IOException();
  return ExitProbe.read(local,gate);
 }
 void stop(){
  if(controller!=null)try{controller.stopLoop();}catch(Exception ignored){}
  controller=null;
 }
}
