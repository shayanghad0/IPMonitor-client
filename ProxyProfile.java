package dev.mint.ipmonitor.release;
import java.net.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import java.io.IOException;

// Import only one outbound. Never execute imported routing, listeners, logs or plugins.
final class ProxyProfile {
 final String protocol;
 final JSONObject outbound;
 private ProxyProfile(String proto,JSONObject out){protocol=proto;outbound=out;}
 static JSONObject obj(Object... fields)throws Exception{
  JSONObject o=new JSONObject();
  for(int i=0;i<fields.length;i+=2)o.put((String)fields[i],fields[i+1]);
  return o;
 }
 static JSONArray arr(Object o){return new JSONArray().put(o);}
 static String decode(String s)throws Exception{return URLDecoder.decode(s.replace("+","%2B"),"UTF-8");}
 static String val(JSONObject o,String key,String fallback){
  String v=o.optString(key,"");return v.isEmpty()?fallback:v;
 }
 static void require(boolean b)throws IOException{if(!b)throw new IOException("Unsupported or incomplete profile");}
 static ProxyProfile parse(String raw)throws Exception{
  require(raw.length()<=65536);
  String proto,host,credential;int port;
  JSONObject q=new JSONObject();
  if(raw.startsWith("{")){
   JSONObject input=new JSONObject(raw);
   if(input.has("outbounds")||input.has("protocol"))return fromOutbound(input);
   raw="vmess://"+Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }
  if(raw.startsWith("vmess://")){
   proto="vmess";
   String enc=raw.substring(8).split("#",2)[0].replace('-','+').replace('_','/');
   JSONObject v=new JSONObject(new String(Base64.getDecoder().decode(enc),StandardCharsets.UTF_8));
   host=v.getString("add");port=v.getInt("port");credential=v.getString("id");
   require(v.optInt("aid",0)==0);
   q=obj("type",val(v,"net","tcp"),"security",val(v,"tls","none"),"scy",val(v,"scy","auto"));
   for(String k:new String[]{"sni","fp","alpn","path","host","serviceName","allowInsecure"})q.put(k,v.optString(k,""));
   if("grpc".equals(q.getString("type")))q.put("serviceName",val(q,"serviceName",v.optString("path","")));
  }else{
   URI u=new URI(raw.split("#",2)[0]);
   proto=u.getScheme();host=u.getHost();port=u.getPort();
   require("vless".equals(proto)||"trojan".equals(proto));
   credential=decode(u.getRawUserInfo());
   if(u.getRawQuery()!=null)for(String pair:u.getRawQuery().split("&")){
    String[] p=pair.split("=",2);if(p.length==2)q.put(decode(p[0]),decode(p[1]));
   }
  }
  return build(proto,host,port,credential,q);
 }
 static ProxyProfile fromOutbound(JSONObject root)throws Exception{
  JSONObject out=root;
  if(root.has("outbounds")){
   JSONArray list=root.getJSONArray("outbounds");out=null;
   for(int i=0;i<list.length();i++){
    JSONObject a=list.getJSONObject(i);
    if(a.optString("protocol").matches("vless|vmess|trojan")){require(out==null);out=a;}
   }
  }
  require(out!=null);
  String proto=out.getString("protocol");require(proto.matches("vless|vmess|trojan"));
  JSONObject settings=out.getJSONObject("settings"),server=settings,user=settings;
  if(settings.has("servers")||settings.has("vnext")){
   JSONArray servers=settings.getJSONArray(proto.equals("trojan")?"servers":"vnext");require(servers.length()==1);
   server=servers.getJSONObject(0);user=server;
   if(!proto.equals("trojan")){require(server.getJSONArray("users").length()==1);user=server.getJSONArray("users").getJSONObject(0);}
  }
  require(user.optInt("alterId",0)==0);
  JSONObject st=out.optJSONObject("streamSettings");if(st==null)st=new JSONObject();
  String sec=val(st,"security","none"),net=val(st,"network","tcp");
  JSONObject q=obj("security",sec,"type",net,"flow",user.optString("flow"),"scy",user.optString("security"),"encryption",user.optString("encryption"));
  JSONObject tls=st.optJSONObject(sec+"Settings");
  if(tls!=null){
   require(!tls.optBoolean("allowInsecure",false));
   q.put("sni",tls.optString("serverName")).put("fp",tls.optString("fingerprint")).put("pbk",val(tls,"publicKey",tls.optString("password"))).put("sid",tls.optString("shortId")).put("spx",tls.optString("spiderX"));
   if(tls.has("alpn"))q.put("alpn",tls.getJSONArray("alpn").join(",").replace("\"",""));
  }
  JSONObject tr=st.optJSONObject(net+"Settings");
  if(tr!=null){
   for(String k:new String[]{"path","host","serviceName","authority","mode"})q.put(k,tr.optString(k));
   if(tr.optJSONObject("headers")!=null)q.put("host",tr.getJSONObject("headers").optString("Host"));
   if(tr.optBoolean("multiMode",false))q.put("mode","multi");
  }
  return build(proto,server.getString("address"),server.getInt("port"),user.getString(proto.equals("trojan")?"password":"id"),q);
 }
 static ProxyProfile build(String proto,String host,int port,String credential,JSONObject q)throws Exception{
  require(host!=null&&!host.isEmpty()&&port>0&&port<65536&&!credential.isEmpty());
  if(host.startsWith("[")&&host.endsWith("]"))host=host.substring(1,host.length()-1);
  require(host.matches("[a-zA-Z0-9._:-]+"));
  String net=val(q,"type","tcp"),security=val(q,"security",proto.equals("trojan")?"tls":"none");
  if(net.equals("raw"))net="tcp";
  require(net.matches("tcp|ws|grpc|xhttp|httpupgrade")&&security.matches("none|tls|reality"));
  require(!q.optString("allowInsecure").matches("(?i)true|1")&&!q.optString("insecure").matches("(?i)true|1"));
  require(val(q,"headerType","none").equals("none"));
  JSONObject stream=obj("network",net,"security",security);
  String path=val(q,"path","/"),h=q.optString("host",""),sni=val(q,"sni",h.isEmpty()?host:h);
  if(net.equals("grpc"))stream.put("grpcSettings",obj("serviceName",q.optString("serviceName",""),"authority",q.optString("authority",""),"multiMode","multi".equals(q.optString("mode"))));
  if(net.equals("ws")||net.equals("httpupgrade")||net.equals("xhttp")){
   JSONObject transport=obj("path",path,"host",h);
   if(net.equals("xhttp")){require(q.optString("extra","").isEmpty());transport.put("mode",val(q,"mode","auto"));}
   stream.put(net+"Settings",transport);
  }
  if(security.equals("tls")){
   JSONObject tls=obj("serverName",sni);
   if(!q.optString("fp","").isEmpty())tls.put("fingerprint",q.getString("fp"));
   if(!q.optString("alpn","").isEmpty()){
    JSONArray alpn=new JSONArray();for(String a:q.getString("alpn").split(","))alpn.put(a.trim());tls.put("alpn",alpn);
   }
   stream.put("tlsSettings",tls);
  }else if(security.equals("reality")){
   require(net.matches("tcp|grpc|xhttp")&&q.getString("pbk").matches("[a-zA-Z0-9_-]{43}"));
   stream.put("realitySettings",obj("serverName",sni,"fingerprint",val(q,"fp","chrome"),"publicKey",q.getString("pbk"),"shortId",q.optString("sid",""),"spiderX",val(q,"spx","/")));
  }
  JSONObject server=obj("address",host,"port",port),settings;
  if(proto.equals("trojan")){
   require(!security.equals("none"));server.put("password",credential);settings=obj("servers",arr(server));
  }else{
   require(UUID.fromString(credential).toString().equalsIgnoreCase(credential));
   JSONObject user=obj("id",credential);
   if(proto.equals("vless")){
    require(val(q,"encryption","none").equals("none"));
    user.put("encryption","none").put("flow",q.optString("flow",""));
   }else{
    String scy=val(q,"scy","auto");require(scy.matches("auto|aes-128-gcm|chacha20-poly1305|none|zero"));user.put("security",scy).put("alterId",0);
   }
   server.put("users",arr(user));settings=obj("vnext",arr(server));
  }
  return new ProxyProfile(proto,obj("tag","proxy","protocol",proto,"settings",settings,"streamSettings",stream));
 }
 String config(int port,boolean tun)throws Exception{
  JSONArray in=arr(obj("tag","check","listen","127.0.0.1","port",port,"protocol","dokodemo-door",
   "settings",obj("address","ipwho.is","port",443,"network","tcp")));
  if(tun)in.put(obj("tag","tun","protocol","tun","settings",obj("name","xray0","MTU",1400)));
  return obj("log",obj("loglevel","none"),"inbounds",in,"outbounds",arr(outbound)).toString();
 }
}
