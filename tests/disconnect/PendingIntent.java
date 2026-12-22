package android.app;
import android.content.*;
public class PendingIntent{
 public static final int FLAG_IMMUTABLE=0x04000000;
 public Intent intent;public boolean service;public int flags;
 private PendingIntent(Intent i,boolean s,int f){intent=i;service=s;flags=f;}
 public static PendingIntent getService(Context c,int id,Intent i,int f){return new PendingIntent(i,true,f);}
 public static PendingIntent getActivity(Context c,int id,Intent i,int f){return new PendingIntent(i,false,f);}
}
