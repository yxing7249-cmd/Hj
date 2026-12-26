package com.nexus.tvmouse.phone;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.*;
import java.io.OutputStream;
import java.net.Socket;
import java.net.DatagramSocket;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    EditText ip, port, text;
    TextView status;
    Socket socket; OutputStream out;
    float lastX,lastY; boolean moved,holding;
    final Handler handler=new Handler(Looper.getMainLooper());
    Runnable longPress;

    void sendCommand(String command) {
        new Thread(() -> {
            try {
                OutputStream stream=out;
                if(stream!=null) { stream.write((command+"\n").getBytes(StandardCharsets.UTF_8)); stream.flush(); }
            } catch(Exception e) { runOnUiThread(() -> status.setText("连接已断开")); }
        }).start();
    }

    private void bindMouseButton(Button button, String clickCommand) {
        final boolean[] longPressed={false};
        final Runnable[] holdTask={null};
        button.setOnTouchListener((v,e)->{
            if(e.getAction()==MotionEvent.ACTION_DOWN) {
                longPressed[0]=false;
                holdTask[0]=()->{longPressed[0]=true;sendCommand("DOWN");};
                handler.postDelayed(holdTask[0],500);
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_UP || e.getAction()==MotionEvent.ACTION_CANCEL) {
                if(holdTask[0]!=null) handler.removeCallbacks(holdTask[0]);
                if(longPressed[0]) sendCommand("UP");
                else if(e.getAction()==MotionEvent.ACTION_UP) sendCommand(clickCommand);
                return true;
            }
            return true;
        });
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(18,18,18,18); root.setBackgroundColor(Color.rgb(18,22,30));
        TextView title=new TextView(this); title.setText("NEXUS TV MOUSE"); title.setTextColor(Color.WHITE); title.setTextSize(22); title.setGravity(Gravity.CENTER); root.addView(title,new LinearLayout.LayoutParams(-1,60));
        LinearLayout row=new LinearLayout(this);
        ip=new EditText(this); ip.setSingleLine(); ip.setHint("电视 IP 地址"); ip.setTextColor(Color.WHITE); ip.setHintTextColor(0xffaaaaaa); ip.setText("192.168.1.100"); row.addView(ip,new LinearLayout.LayoutParams(0,55,1));
        port=new EditText(this); port.setSingleLine(); port.setInputType(2); port.setText("43821"); port.setTextColor(Color.WHITE); row.addView(port,new LinearLayout.LayoutParams(100,55)); root.addView(row);
        LinearLayout connectRow=new LinearLayout(this);
        Button discover=new Button(this); discover.setText("搜索电视"); connectRow.addView(discover,new LinearLayout.LayoutParams(0,55,1));
        Button connect=new Button(this); connect.setText("连接电视"); connectRow.addView(connect,new LinearLayout.LayoutParams(0,55,1)); root.addView(connectRow);
        status=new TextView(this); status.setText("手机和电视需连接同一 Wi-Fi"); status.setTextColor(0xff80cbc4); status.setGravity(Gravity.CENTER); root.addView(status,new LinearLayout.LayoutParams(-1,42));
        FrameLayout pad=new FrameLayout(this); pad.setBackgroundColor(0xff263445); TextView hint=new TextView(this); hint.setText("触 控 板\n滑动移动指针 · 单击点击 · 双指滚动"); hint.setTextColor(Color.WHITE); hint.setGravity(Gravity.CENTER); pad.addView(hint,new FrameLayout.LayoutParams(-1,-1)); root.addView(pad,new LinearLayout.LayoutParams(-1,0,1));
        pad.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX=e.getX(); lastY=e.getY(); moved=false; holding=false;
                    longPress=()->{if(!moved){holding=true;sendCommand("DOWN");}};
                    handler.postDelayed(longPress,550); return true;
                case MotionEvent.ACTION_POINTER_DOWN: return true;
                case MotionEvent.ACTION_MOVE:
                    if(e.getPointerCount()>1) { sendCommand("SCROLL "+Math.round((e.getY(1)-lastY)/7f)); lastY=e.getY(1); return true; }
                    float dx=e.getX()-lastX,dy=e.getY()-lastY; lastX=e.getX();lastY=e.getY();
                    if(Math.abs(dx)+Math.abs(dy)>2) moved=true;
                    if(moved) { handler.removeCallbacks(longPress); sendCommand("MOVE "+Math.round(dx*1.8f)+" "+Math.round(dy*1.8f)); }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacks(longPress);
                    if(holding) sendCommand("UP");
                    else if(!moved && e.getActionMasked()==MotionEvent.ACTION_UP) sendCommand("CLICK");
                    return true;
            } return true;
        });
        LinearLayout actions=new LinearLayout(this);
        Button left=new Button(this); left.setText("左键\n长按拖动"); bindMouseButton(left,"CLICK"); actions.addView(left,new LinearLayout.LayoutParams(0,60,1));
        Button right=new Button(this); right.setText("右键\n长按"); right.setOnClickListener(v->sendCommand("RIGHT")); actions.addView(right,new LinearLayout.LayoutParams(0,60,1));
        Button back=new Button(this); back.setText("返回"); back.setOnClickListener(v->sendCommand("BACK")); actions.addView(back,new LinearLayout.LayoutParams(0,60,1)); root.addView(actions);
        LinearLayout typing=new LinearLayout(this); text=new EditText(this); text.setSingleLine(); text.setHint("输入要发送到电视的文字"); typing.addView(text,new LinearLayout.LayoutParams(0,55,1));
        Button sendBtn=new Button(this); sendBtn.setText("发送"); sendBtn.setOnClickListener(v->{String value=text.getText().toString().replace("\n"," "); sendCommand("TEXT "+value); text.setText("");}); typing.addView(sendBtn); root.addView(typing);
        discover.setOnClickListener(v->new Thread(()->{try{DatagramSocket ds=new DatagramSocket();ds.setBroadcast(true);ds.setSoTimeout(1800);byte[] q="NEXUS_DISCOVER".getBytes(StandardCharsets.UTF_8);DatagramPacket request=new DatagramPacket(q,q.length,InetAddress.getByName("255.255.255.255"),43820);ds.send(request);byte[] buf=new byte[256];DatagramPacket response=new DatagramPacket(buf,buf.length);ds.receive(response);String found=response.getAddress().getHostAddress();runOnUiThread(()->{ip.setText(found);status.setText("发现电视："+found);});ds.close();}catch(Exception ex){runOnUiThread(()->status.setText("未发现电视，请确认同一 Wi-Fi 且电视接收服务已启动"));}}).start());
        connect.setOnClickListener(v->new Thread(()->{try { Socket candidate=new Socket(ip.getText().toString(),Integer.parseInt(port.getText().toString())); out=candidate.getOutputStream(); socket=candidate; runOnUiThread(()->status.setText("已连接电视")); } catch(Exception ex){runOnUiThread(()->status.setText("连接失败：检查电视 IP 和接收服务"));}}).start());
        setContentView(root);
    }
    @Override protected void onDestroy(){super.onDestroy(); try{if(socket!=null)socket.close();}catch(Exception ignored){}}
}
