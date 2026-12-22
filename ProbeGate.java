package dev.mint.ipmonitor.release;
import java.io.*;
import java.util.concurrent.atomic.AtomicReference;

// Cancels pending I/O independently of the single-threaded VPN engine.
final class ProbeGate {
 private static final Closeable STOPPED=()->{};
 private final AtomicReference<Closeable> open=new AtomicReference<>();
 void attach(Closeable io)throws IOException{
  if(!open.compareAndSet(null,io)){
   io.close();
   throw new InterruptedIOException("Probe cancelled");
  }
 }
 void detach(Closeable io){open.compareAndSet(io,null);}
 void cancel(){
  Closeable c=open.getAndSet(STOPPED);
  if(c!=null&&c!=STOPPED)try{c.close();}catch(Exception ignored){}
 }
}
