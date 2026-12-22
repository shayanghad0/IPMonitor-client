package android.app;
import android.content.Context;
public class Notification{
 public PendingIntent action;public String label;public boolean ongoing;
 public static class Style{}
 public static class BigTextStyle extends Style{public BigTextStyle bigText(CharSequence s){return this;}}
 public static class Builder{
  final Notification n=new Notification();
  public Builder(Context c,String channel){}
  public Builder setSmallIcon(int i){return this;}
  public Builder setContentTitle(CharSequence v){return this;}
  public Builder setContentText(CharSequence v){return this;}
  public Builder setContentIntent(PendingIntent intent){return this;}
  public Builder setStyle(Style s){return this;}
  public Builder setAutoCancel(boolean b){return this;}
  public Builder setOngoing(boolean b){n.ongoing=b;return this;}
  public Builder addAction(int icon,CharSequence title,PendingIntent action){
   assert n.action==null;n.action=action;n.label=title.toString();return this;
  }
  public Builder setOnlyAlertOnce(boolean v){return this;}
  public Builder setForegroundServiceBehavior(int v){return this;}
  public Notification build(){return n;}
 }
}
