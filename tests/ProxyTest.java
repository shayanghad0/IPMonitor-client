package dev.mint.ipmonitor.release;
import java.util.Base64;
import org.json.*;
import java.io.*;
public class ProxyTest {
 public static void main(String[] args)throws Exception{
  String id="f4937c11-2182-400d-9dab-7dea6b927a81";
  String v="vless://"+id+"@127.0.0.1:28443?security=tls&sni=localhost&encryption=none&type=tcp";
  String vm=ProxyProfile.obj("v","2","add","127.0.0.1","port","28444","id",id,"aid",0,"net","ws","path","/check","tls","tls","sni","localhost").toString();
  String[] links={v,"vmess://"+Base64.getEncoder().encodeToString(vm.getBytes("UTF-8")),"trojan://demo%2Bone@127.0.0.1:28445?security=tls&sni=localhost",v.replace("tcp","grpc&serviceName=test"),v.replace("tcp","xhttp&path=%2Fa"),v.replace("tls","reality&fp=chrome&pbk=2lLwD9p6Og19TkjWn0R2uxtYaMIaS3xejxFPH-KnI0E&sid=abcd")};
  int i=0;
  for(String link:links){
   ProxyProfile profile=ProxyProfile.parse(link);
   JSONObject input=new JSONObject(profile.config(27443,true));
   assert input.getJSONArray("inbounds").length()==2;
   assert input.getJSONArray("outbounds").length()==1;
   assert profile.protocol.equals(ProxyProfile.parse(input.toString()).protocol);
   if(i==2)assert input.toString().contains("demo+one");
   if(args.length>0)for(boolean active:new boolean[]{false,true}){
    try(PrintWriter w=new PrintWriter(new File(args[0],i+"-"+active+".json"))){w.print(profile.config(27443+i,active));}
   }
   i++;
  }
  for(String bad:new String[]{"vless://bad","ss://bad","vmess://bad","trojan://pw@127.0.0.1:99?security=none",v+"&allowInsecure=1",v.replace("tcp","kcp"),"{\"protocol\":\"freedom\"}"}){
   try{ProxyProfile.parse(bad);throw new AssertionError();}catch(Exception ok){}
  }
  String answer="{\"success\":true}";
  for(String a:new String[]{"Content-Length: 16\r\n\r\n"+answer,"Transfer-Encoding: chunked\r\n\r\n10\r\n"+answer+"\r\n0\r\n\r\n"}){
   assert ExitProbe.response(new ByteArrayInputStream(("HTTP/1.1 200 OK\r\n"+a).getBytes())).getBoolean("success");
  }
  System.out.println("PASS: profile, rejection and probe tests");
 }
}
