package com.nexus.tvmouse.tv;
import android.app.Service; import android.content.Intent; import android.os.IBinder; import android.os.Build; import android.app.Notification; import android.app.NotificationChannel; import android.app.NotificationManager;
import java.net.ServerSocket; import java.net.DatagramSocket; import java.net.DatagramPacket; import java.net.InetAddress; import java.net.Socket; import java.io.BufferedReader; import java.io.InputStreamReader;
public class MouseServerService extends Service {
 volatile boolean running; ServerSocket server;
 @Override public int onStartCommand(Intent i,int f,int id){ if(!running){running=true; if(Build.VERSION.SDK_INT>=26){NotificationManager nm=getSystemService(NotificationManager.class); nm.createNotificationChannel(new NotificationChannel("nexus_mouse","NEXUS Mouse",NotificationManager.IMPORTANCE_LOW)); startForeground(43821,new Notification.Builder(this,"nexus_mouse").setContentTitle("NEXUS TV MOUSE").setContentText("正在等待手机连接").setSmallIcon(android.R.drawable.ic_menu_compass).build());} new Thread(this::listen).start(); new Thread(this::discover).start();} return START_STICKY;}
 void listen(){try{server=new ServerSocket(43821); while(running){Socket s=server.accept(); new Thread(()->handle(s)).start();}}catch(Exception ignored){}}
 void discover(){try(DatagramSocket ds=new DatagramSocket(43820,InetAddress.getByName("0.0.0.0"))){ds.setBroadcast(true);byte[] buf=new byte[256];while(running){DatagramPacket p=new DatagramPacket(buf,buf.length);ds.receive(p);String msg=new String(p.getData(),0,p.getLength(),"UTF-8");if("NEXUS_DISCOVER".equals(msg)){byte[] reply="NEXUS_TV_MOUSE".getBytes("UTF-8");ds.send(new DatagramPacket(reply,reply.length,p.getAddress(),p.getPort()));}}}catch(Exception ignored){}}
 void handle(Socket s){try(BufferedReader r=new BufferedReader(new InputStreamReader(s.getInputStream()))){String line; while((line=r.readLine())!=null){MouseAccessibilityService a=MouseAccessibilityService.instance; if(a!=null)a.command(line);}}catch(Exception ignored){}}
 @Override public void onDestroy(){running=false;try{if(server!=null)server.close();}catch(Exception ignored){} super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
