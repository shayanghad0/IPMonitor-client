package android.net;
public class VpnService extends android.content.Context{
 public int stops,foregroundRemoved;
 public void stopSelf(){stops++;}
 public void stopForeground(int x){foregroundRemoved++;}
 public void onDestroy(){}
}
