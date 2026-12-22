package com.wireguard.android.backend;
public final class GoBackend {
 static { System.loadLibrary("wg-go"); }
 public static native int wgTurnOn(String name,int fd,String settings);
 public static native int wgGetSocketV4(int handle);
 public static native int wgGetSocketV6(int handle);
 public static native void wgTurnOff(int handle);
}
