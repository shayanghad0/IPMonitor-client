package android.content;
public class Intent{
 String action;public Class<?> target;
 public Intent(String a){action=a;}
 public Intent(Context sender,Class<?> to){target=to;}
 public Intent setAction(String a){action=a;return this;}
 public String getAction(){return action;}
}
