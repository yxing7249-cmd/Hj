package com.nexus.tvmouse.phone;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    EditText ip, port, text;
    TextView status;
    Socket socket; OutputStream out;
    float lastX, lastY; boolean dragging=false;
    void send(String s) {
        new Thread(() -> { try { if(out!=null) { out.write((s+"\n").getBytes(StandardCharsets.UTF_8)); out.flush(); } } catch(Exception e) { runOnUiThread(() -> status.setText("连接已断开")); } }).start();
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(18,18,18,18); root.setBackgroundColor(Color.rgb(18,22,30));
        TextView title=new TextView(this); title.setText("NEXUS TV MOUSE"); title.setTextColor(Color.WHITE); title.setTextSize(22); title.setGravity(Gravity.CENTER); root.addView(title,new LinearLayout.LayoutParams(-1,60));
        LinearLayout row=new LinearLayout(this);
        ip=new EditText(this); ip.setSingleLine(); ip.setHint("电视 IP 地址"); ip.setTextColor(Color.WHITE); ip.setHintTextColor(0xffaaaaaa); ip.setText("192.168.1.100"); row.addView(ip,new LinearLayout.LayoutParams(0,55,1));
        port=new EditText(this); port.setSingleLine(); port.setInputType(2); port.setText("43821"); port.setTextColor(Color.WHITE); row.addView(port,new LinearLayout.LayoutParams(100,55)); root.addView(row);
        Button connect=new Button(this); connect.setText("连接电视"); root.addView(connect);
        status=new TextView(this); status.setText("请让手机和电视连接同一 Wi-Fi"); status.setTextColor(0xff80cbc4); status.setGravity(Gravity.CENTER); root.addView(status,new LinearLayout.LayoutParams(-1,42));
        FrameLayout pad=new FrameLayout(this); pad.setBackgroundColor(0xff263445); TextView hint=new TextView(this); hint.setText("触 控 板\n滑动移动鼠标 · 单击左键 · 双指滚动"); hint.setTextColor(Color.WHITE); hint.setGravity(Gravity.CENTER); pad.addView(hint,new FrameLayout.LayoutParams(-1,-1)); root.addView(pad,new LinearLayout.LayoutParams(-1,0,1));
        pad.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: lastX=e.getX(); lastY=e.getY(); dragging=false; return true;
                case MotionEvent.ACTION_MOVE:
                    float dx=e.getX()-lastX, dy=e.getY()-lastY; lastX=e.getX(); lastY=e.getY();
                    if(e.getPointerCount()==1) send("MOVE "+Math.round(dx*1.8f)+" "+Math.round(dy*1.8f));
                    else send("SCROLL "+Math.round(dy/8f));
                    return true;
                case MotionEvent.ACTION_UP: send("CLICK"); return true;
            } return true;
        });
        LinearLayout actions=new LinearLayout(this);
        Button left=new Button(this); left.setText("左键"); left.setOnClickListener(v->send("CLICK")); actions.addView(left,new LinearLayout.LayoutParams(0,55,1));
        Button right=new Button(this); right.setText("右键"); right.setOnClickListener(v->send("RIGHT")); actions.addView(right,new LinearLayout.LayoutParams(0,55,1));
        Button back=new Button(this); back.setText("返回"); back.setOnClickListener(v->send("BACK")); actions.addView(back,new LinearLayout.LayoutParams(0,55,1)); root.addView(actions);
        LinearLayout typing=new LinearLayout(this); text=new EditText(this); text.setSingleLine(); text.setHint("输入要发送到电视的文字"); typing.addView(text,new LinearLayout.LayoutParams(0,55,1));
        Button send=new Button(this); send.setText("发送"); send.setOnClickListener(v->{String s=text.getText().toString().replace("\\","\\\\").replace("\n"," "); send("TEXT "+s); text.setText("");}); typing.addView(send); root.addView(typing);
        connect.setOnClickListener(v->new Thread(()->{try { socket=new Socket(ip.getText().toString(),Integer.parseInt(port.getText().toString())); out=socket.getOutputStream(); runOnUiThread(()->status.setText("已连接电视")); } catch(Exception ex){runOnUiThread(()->status.setText("连接失败：请检查 IP 和电视接收服务"));}}).start());
        setContentView(root);
    }
    @Override protected void onDestroy(){super.onDestroy(); try{if(socket!=null)socket.close();}catch(Exception ignored){}}
}
