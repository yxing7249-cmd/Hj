package com.nexus.tvmouse.tv;
import android.app.Activity; import android.os.Bundle; import android.content.Intent; import android.provider.Settings; import android.view.Gravity; import android.widget.*; import android.graphics.Color;
public class MainActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this); l.setPadding(24,24,24,24); l.setOrientation(1); l.setGravity(Gravity.CENTER); l.setBackgroundColor(0xff18202b);
 TextView t=new TextView(this); t.setText("NEXUS TV MOUSE\n\n电视接收端"); t.setTextColor(Color.WHITE); t.setTextSize(24); t.setGravity(Gravity.CENTER); l.addView(t);
 Button start=new Button(this); start.setText("启动接收服务"); start.setOnClickListener(v->{if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(new Intent(this,MouseServerService.class)); else startService(new Intent(this,MouseServerService.class)); Toast.makeText(this,"接收服务已启动，端口 43821",Toast.LENGTH_LONG).show();}); l.addView(start);
 Button a=new Button(this); a.setText("开启无障碍鼠标控制"); a.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); l.addView(a);
 TextView note=new TextView(this); note.setText("手机与电视连接同一 Wi-Fi。\n在无障碍设置中启用 NEXUS TV MOUSE。"); note.setTextColor(0xffdddddd); note.setGravity(Gravity.CENTER); l.addView(note); setContentView(l);}
}
