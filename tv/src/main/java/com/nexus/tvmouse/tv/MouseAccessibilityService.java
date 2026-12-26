package com.nexus.tvmouse.tv;
import android.accessibilityservice.AccessibilityService; import android.accessibilityservice.GestureDescription; import android.graphics.Path; import android.view.accessibility.AccessibilityEvent; import android.os.Handler; import android.os.Looper;
public class MouseAccessibilityService extends AccessibilityService {
 public static volatile MouseAccessibilityService instance; float x=500,y=400; Handler h=new Handler(Looper.getMainLooper());
 @Override protected void onServiceConnected(){instance=this;} @Override public void onAccessibilityEvent(AccessibilityEvent e){} @Override public void onInterrupt(){}
 void gesture(float x1,float y1,float x2,float y2,long duration){Path p=new Path();p.moveTo(x1,y1);p.lineTo(x2,y2);GestureDescription.StrokeDescription s=new GestureDescription.StrokeDescription(p,0,duration);dispatchGesture(new GestureDescription.Builder().addStroke(s).build(),null,null);}
 public void command(String c){h.post(()->{try{String[] p=c.split(" ",3);switch(p[0]){
 case "MOVE": float nx=x+Float.parseFloat(p[1]),ny=y+Float.parseFloat(p[2]); gesture(x,y,nx,ny,80);x=nx;y=ny;break;
 case "CLICK": gesture(x,y,x+1,y+1,80);break;
 case "RIGHT": performGlobalAction(GLOBAL_ACTION_BACK);break;
 case "BACK": performGlobalAction(GLOBAL_ACTION_BACK);break;
 case "SCROLL": float yy=y+Float.parseFloat(p[1]);gesture(x,y,x,yy,180);y=yy;break;
 case "TEXT": if(p.length>1){android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("text",p[1]));}break;
 }}catch(Exception ignored){}});}
}
