package com.nexus.tvmouse.phone;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.*;
import android.text.InputType;
import com.tananaev.adblib.AdbBase64;
import com.tananaev.adblib.AdbConnection;
import com.tananaev.adblib.AdbCrypto;
import com.tananaev.adblib.AdbStream;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    private EditText ip, port, text;
    private TextView status;
    private AdbConnection adb;
    private Socket mouseSocket;
    private OutputStream mouseOut;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private String authToken;
    private boolean connected = false, padDown = false, padMoved = false, dragging = false;
    private float lastX, lastY;
    private long downAt;
    private float sensitivity = 2.4f;

    private AdbCrypto loadCrypto() throws Exception {
        File priv = new File(getFilesDir(), "adbkey"), pub = new File(getFilesDir(), "adbkey.pub");
        AdbBase64 encoder = data -> android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
        if (priv.exists() && pub.exists()) return AdbCrypto.loadAdbKeyPair(encoder, priv, pub);
        AdbCrypto crypto = AdbCrypto.generateAdbKeyPair(encoder);
        crypto.saveAdbKeyPair(priv, pub);
        return crypto;
    }

    private String shell(String command) throws Exception {
        if (adb == null) throw new IOException("ADB 未连接");
        AdbStream stream = adb.open("shell:" + command);
        StringBuilder out = new StringBuilder();
        try { while (true) { byte[] b = stream.read(); if (b == null) break; out.append(new String(b, StandardCharsets.UTF_8)); } }
        catch (IOException ignored) { }
        finally { try { stream.close(); } catch (Exception ignored) { } }
        return out.toString();
    }

    private String makeToken() {
        byte[] b = new byte[24]; new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x & 255));
        return s.toString();
    }

    private void startVirtualMouse(String host) throws Exception {
        authToken = makeToken();
        InputStream asset = getAssets().open("nexus_uinput_mouse");
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = asset.read(buf)) != -1) data.write(buf, 0, n);
        asset.close();

        AdbStream upload = adb.open("shell:su -c 'cat > /data/local/tmp/nexus_uinput_mouse'");
        upload.write(data.toByteArray());
        upload.close();
        shell("su -c 'chmod 755 /data/local/tmp/nexus_uinput_mouse'");
        shell("su -c 'pkill -f nexus_uinput_mouse 2>/dev/null; /data/local/tmp/nexus_uinput_mouse " +
                authToken + " >/data/local/tmp/nexus_uinput_mouse.log 2>&1 </dev/null &'");

        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, 43822), 7000);
        s.setTcpNoDelay(true);
        s.setKeepAlive(true);
        OutputStream out = s.getOutputStream();
        out.write(("AUTH " + authToken + "\n").getBytes(StandardCharsets.UTF_8)); out.flush();
        BufferedReader reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        String response = reader.readLine();
        if (!"OK".equals(response)) { s.close(); throw new IOException("虚拟鼠标认证失败：" + response); }
        mouseSocket = s; mouseOut = out;
    }

    private synchronized void sendMouse(String command) {
        if (!connected || mouseOut == null) return;
        try { mouseOut.write((command + "\n").getBytes(StandardCharsets.UTF_8)); mouseOut.flush(); }
        catch (Exception e) { connected = false; runOnUiThread(() -> status.setText("鼠标连接断开，请重新连接")); }
    }

    private void clickLeft() { sendMouse("B 1 1"); sendMouse("B 1 0"); }
    private void clickRight() { sendMouse("B 2 1"); sendMouse("B 2 0"); }
    private void connectAdb() {
        String host = ip.getText().toString().trim();
        int p;
        try { p = Integer.parseInt(port.getText().toString().trim()); }
        catch (Exception e) { status.setText("端口无效"); return; }
        status.setText("正在连接无线 ADB…");
        worker.execute(() -> {
            try {
                if (mouseSocket != null) try { mouseSocket.close(); } catch (Exception ignored) {}
                if (adb != null) try { adb.close(); } catch (Exception ignored) {}
                Socket socket = new Socket(); socket.connect(new InetSocketAddress(host, p), 5000);
                AdbConnection c = AdbConnection.create(socket, loadCrypto());
                if (!c.connect(20, TimeUnit.SECONDS, false)) { c.close(); throw new IOException("ADB 握手超时，请在电视上允许 RSA 授权"); }
                adb = c;
                String root = shell("su -c id");
                if (!root.contains("uid=0")) throw new IOException("未获得 Root 权限，请在电视 Magisk 中允许本应用的 ADB shell");
                startVirtualMouse(host);
                connected = true;
                runOnUiThread(() -> status.setText("真实鼠标已连接 · " + host + ":43822"));
            } catch (Exception e) {
                connected = false;
                runOnUiThread(() -> status.setText("连接失败：" + (e.getMessage() == null ? "请检查 Root / ADB 授权" : e.getMessage())));
            }
        });
    }

    private void addButton(LinearLayout row, String label, Runnable action) {
        Button b = new Button(this); b.setText(label);
        b.setOnClickListener(v -> action.run());
        row.addView(b, new LinearLayout.LayoutParams(0, 56, 1));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(14, 14, 14, 14); root.setBackgroundColor(Color.rgb(18, 22, 30));
        TextView title = new TextView(this); title.setText("NEXUS TV MOUSE"); title.setTextColor(Color.WHITE);
        title.setTextSize(22); title.setGravity(Gravity.CENTER); root.addView(title, new LinearLayout.LayoutParams(-1, 50));

        LinearLayout address = new LinearLayout(this);
        ip = new EditText(this); ip.setSingleLine(true); ip.setText("10.10.10.232"); ip.setHint("电视 IP"); ip.setTextColor(-1);
        address.addView(ip, new LinearLayout.LayoutParams(0, 52, 1));
        port = new EditText(this); port.setSingleLine(true); port.setInputType(InputType.TYPE_CLASS_NUMBER); port.setText("5555"); port.setTextColor(-1);
        address.addView(port, new LinearLayout.LayoutParams(100, 52)); root.addView(address);

        Button connect = new Button(this); connect.setText("连接电视（无线 ADB + Root）"); connect.setOnClickListener(v -> connectAdb());
        root.addView(connect, new LinearLayout.LayoutParams(-1, 52));
        status = new TextView(this); status.setText("连接后创建系统级虚拟鼠标"); status.setTextColor(0xff80cbc4);
        status.setGravity(Gravity.CENTER); root.addView(status, new LinearLayout.LayoutParams(-1, 44));

        FrameLayout pad = new FrameLayout(this); pad.setBackgroundColor(0xff263445);
        TextView hint = new TextView(this); hint.setText("无线鼠标触控区\n滑动：移动系统鼠标指针\n轻点：左键 · 长按并移动：按住拖动");
        hint.setTextColor(Color.WHITE); hint.setGravity(Gravity.CENTER); pad.addView(hint, new FrameLayout.LayoutParams(-1, -1));
        root.addView(pad, new LinearLayout.LayoutParams(-1, 0, 1));

        pad.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    padDown = true; padMoved = false; dragging = false; lastX = e.getX(); lastY = e.getY(); downAt = System.currentTimeMillis();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!padDown || e.getPointerCount() > 1) return true;
                    float dx = e.getX() - lastX, dy = e.getY() - lastY; lastX = e.getX(); lastY = e.getY();
                    if (Math.abs(dx) + Math.abs(dy) > 1.5f) padMoved = true;
                    if (padMoved) sendMouse("M " + Math.round(dx * sensitivity) + " " + Math.round(dy * sensitivity));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) sendMouse("B 1 0");
                    else if (!padMoved && e.getActionMasked() == MotionEvent.ACTION_UP) clickLeft();
                    padDown = false; dragging = false;
                    return true;
            }
            return true;
        });
        pad.setOnLongClickListener(v -> false);
        pad.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    padDown = true; padMoved = false; dragging = false; lastX = e.getX(); lastY = e.getY(); downAt = System.currentTimeMillis();
                    v.postDelayed(() -> { if (padDown && !padMoved && connected) { dragging = true; sendMouse("B 1 1"); } }, 450);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!padDown || e.getPointerCount() > 1) return true;
                    float dx = e.getX() - lastX, dy = e.getY() - lastY; lastX = e.getX(); lastY = e.getY();
                    if (Math.abs(e.getX() - (lastX - dx)) + Math.abs(e.getY() - (lastY - dy)) > 8) padMoved = true;
                    if (Math.abs(dx) + Math.abs(dy) > 0.5f) sendMouse("M " + Math.round(dx * sensitivity) + " " + Math.round(dy * sensitivity));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) sendMouse("B 1 0");
                    else if (!padMoved && e.getActionMasked() == MotionEvent.ACTION_UP) clickLeft();
                    padDown = false; dragging = false; v.removeCallbacks(null);
                    return true;
            }
            return true;
        });

        LinearLayout buttons = new LinearLayout(this);
        addButton(buttons, "左键", this::clickLeft); addButton(buttons, "右键", this::clickRight);
        addButton(buttons, "滚轮↑", () -> sendMouse("W 1")); addButton(buttons, "滚轮↓", () -> sendMouse("W -1"));
        root.addView(buttons);
        LinearLayout nav = new LinearLayout(this);
        addButton(nav, "返回", () -> worker.execute(() -> { try { shell("input keyevent 4"); } catch (Exception ignored) {} }));
        addButton(nav, "主页", () -> worker.execute(() -> { try { shell("input keyevent 3"); } catch (Exception ignored) {} }));
        root.addView(nav);
        setContentView(root);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        connected = false;
        try { if (mouseSocket != null) mouseSocket.close(); } catch (Exception ignored) {}
        worker.execute(() -> { if (adb != null) try { adb.close(); } catch (Exception ignored) {} });
        worker.shutdown();
    }
}
