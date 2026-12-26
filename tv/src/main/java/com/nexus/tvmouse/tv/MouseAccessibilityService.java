package com.nexus.tvmouse.tv;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import android.graphics.Color;

public class MouseAccessibilityService extends AccessibilityService {
 public static volatile MouseAccessibilityService instance;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private WindowManager wm; private TextView cursor;
 private float x=500,y=300; private boolean dragging=false;
 @Override protected void onServiceConnected(){instance=this; wm=(WindowManager)getSystemService(WINDOW_SERVICE); cursor=new TextView(this); cursor.setText("●"); cursor.setTextColor(Color.CYAN); cursor.setTextSize(24); cursor.setShadowLayer(5,0,0,Color.BLACK); WindowManager.LayoutParams lp=new WindowManager.LayoutParams(32,32,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT); lp.gravity=Gravity.TOP|Gravity.LEFT; lp.x=(int)x;lp.y=(int)y; try{wm.addView(cursor,lp);}catch(Exception ignored){} }
 @Override public void onAccessibilityEvent(AccessibilityEvent e){}
 @Override public void onInterrupt(){}
 private void moveCursor(){if(cursor==null||wm==null)return; try{WindowManager.LayoutParams lp=(WindowManager.LayoutParams)cursor.getLayoutParams(); lp.x=(int)x;lp.y=(int)y;wm.updateViewLayout(cursor,lp);}catch(Exception ignored){}}
 private void tap(){Path p=new Path();p.moveTo(x,y);dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,80)).build(),null,null);}
 private void rightClick(){Path p=new Path();p.moveTo(x,y);dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,650)).build(),null,null);}
 private void swipe(float nx,float ny,long duration){Path p=new Path();p.moveTo(x,y);p.lineTo(nx,ny);dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,duration)).build(),null,null);x=nx;y=ny;moveCursor();}
 public void command(String c){handler.post(()->{try{String[] p=c.split(" ",3);switch(p[0]){
 case "MOVE": float nx=x+Float.parseFloat(p[1]),ny=y+Float.parseFloat(p[2]); if(dragging)swipe(nx,ny,100);else{x=nx;y=ny;moveCursor();} break;
 case "CLICK": tap();break;
 case "RIGHT": rightClick();break;
 case "BACK": performGlobalAction(GLOBAL_ACTION_BACK);break;
 case "SCROLL": float yy=y+Float.parseFloat(p[1]);swipe(x,yy,160);break;
 case "DOWN": dragging=true;break;
 case "UP": dragging=false;break;
 case "TEXT": if(p.length>1){android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("text",p[1]));AccessibilityNodeInfo root=getRootInActiveWindow();if(root!=null){AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);if(focused!=null)focused.performAction(AccessibilityNodeInfo.ACTION_PASTE);root.recycle();}}break;
 }}catch(Exception ignored){} });}
 @Override public void onDestroy(){instance=null;try{if(cursor!=null&&wm!=null)wm.removeView(cursor);}catch(Exception ignored){}super.onDestroy();}
}
