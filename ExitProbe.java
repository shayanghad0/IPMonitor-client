package dev.mint.ipmonitor.release;
import javax.net.ssl.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.json.JSONObject;

// The local listener has one fixed upstream. TLS still terminates at the IP service.
final class ExitProbe {
 static JSONObject read(int port,ProbeGate gate)throws Exception{
  String name="ipwho.is";
  try(Socket local=new Socket()){
   gate.attach(local);
   try{
   local.connect(new InetSocketAddress("127.0.0.1",port),2500);
   local.setSoTimeout(9000);
   SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
   try(SSLSocket socket=(SSLSocket)factory.createSocket(local,name,443,true)){
    SSLParameters parameters=socket.getSSLParameters();
    parameters.setEndpointIdentificationAlgorithm("HTTPS");
    socket.setSSLParameters(parameters);socket.setSoTimeout(9000);socket.startHandshake();
    socket.getOutputStream().write(("GET / HTTP/1.1\r\nHost: "+name+"\r\nConnection: close\r\nCache-Control: no-cache\r\nAccept: application/json\r\nAccept-Encoding: identity\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
    return response(new BufferedInputStream(socket.getInputStream()));
   }
   }finally{gate.detach(local);}
  }
 }
 static String line(InputStream in)throws Exception{
  StringBuilder b=new StringBuilder();int c;
  while((c=in.read())!=-1&&b.length()<8192){if(c==10)return b.toString().trim();b.append((char)c);}
  throw new IOException();
 }
 static JSONObject response(InputStream input)throws Exception{
  if(!line(input).matches("HTTP/1[.][01] 200( .*)?"))throw new IOException();
  boolean chunks=false;int length=-1;
  for(int i=0;;i++){
   if(i>100)throw new IOException();
   String h=line(input).toLowerCase(Locale.ROOT);
   if(h.isEmpty())break;
   if(h.startsWith("transfer-encoding:")&&h.contains("chunked"))chunks=true;
   if(h.startsWith("content-length:"))length=Integer.parseInt(h.substring(15).trim());
  }
  ByteArrayOutputStream data=new ByteArrayOutputStream();
  do{
   int count=chunks?Integer.parseInt(line(input).split(";",2)[0],16):length;
   if(count==0)break;
   if(count>65536-data.size()||count< -1||(chunks&&count<0))throw new IOException();
   while(count!=0){
    int c=input.read();if(c<0){if(count>0)throw new EOFException();break;}
    if(data.size()>=65536)throw new IOException();
    data.write(c);if(count>0)count--;
   }
   if(chunks&&!line(input).isEmpty())throw new IOException();
  }while(chunks);
  return new JSONObject(data.toString("UTF-8"));
 }
}
