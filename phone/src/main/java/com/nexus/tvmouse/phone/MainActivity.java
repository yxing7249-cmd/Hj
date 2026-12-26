package com.nexus.tvmouse.phone;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.*;
import android.text.InputType;
import com.tananaev.adblib.AdbBase64;
import com.tananaev.adblib.AdbConnection;
import com.tananaev.adblib.AdbCrypto;
import com.tananaev.adblib.AdbStream;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private EditText ip, port, text;
    private TextView status;
    private AdbConnection adb;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private int screenW = 1920, screenH = 1080;
    private float cursorX = 960, cursorY = 540;
    private boolean connected = false;
    private boolean padDown = false, padMoved = false, dragging = false;
    private float startX, startY, lastX, lastY, dragStartX, dragStartY, dragEndX, dragEndY;
    private long downAt;

    private AdbCrypto loadCrypto() throws Exception {
        File privateKey = new File(getFilesDir(), "adbkey");
        File publicKey = new File(getFilesDir(), "adbkey.pub");
        AdbBase64 encoder = data -> android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
        if (privateKey.exists() && publicKey.exists()) {
            return AdbCrypto.loadAdbKeyPair(encoder, privateKey, publicKey);
        }
        AdbCrypto crypto = AdbCrypto.generateAdbKeyPair(encoder);
        crypto.saveAdbKeyPair(privateKey, publicKey);
        return crypto;
    }

    private void connectAdb() {
        final String host = ip.getText().toString().trim();
        final int adbPort;
        try { adbPort = Integer.parseInt(port.getText().toString().trim()); }
        catch (Exception e) { status.setText("端口无效"); return; }
        status.setText("正在连接 ADB：" + host + ":" + adbPort);
        worker.execute(() -> {
            try {
                if (adb != null) { try { adb.close(); } catch (Exception ignored) {} adb = null; }
                Socket socket = new Socket();
                socket.connect(new InetSocketAddress(host, adbPort), 5000);
                AdbConnection connection = AdbConnection.create(socket, loadCrypto());
                boolean ok = connection.connect(20, TimeUnit.SECONDS, false);
                if (!ok) { try { connection.close(); } catch (Exception ignored) {} throw new IOException("ADB 握手超时：请在电视上确认 RSA 授权"); }
                adb = connection;
                connected = true;
                String size = shell("wm size");
                Matcher matcher = Pattern.compile("(\\d+)x(\\d+)").matcher(size);
                while (matcher.find()) {
                    screenW = Integer.parseInt(matcher.group(1));
                    screenH = Integer.parseInt(matcher.group(2));
                }
                cursorX = screenW / 2f; cursorY = screenH / 2f;
                handler.post(() -> status.setText("ADB 已连接：" + host + " · " + screenW + "×" + screenH));
            } catch (Exception e) {
                connected = false;
                handler.post(() -> status.setText("连接失败：" + (e.getMessage() == null ? "请检查电视 ADB 授权" : e.getMessage())));
            }
        });
    }

    private String shell(String command) throws Exception {
        if (adb == null || !connected) throw new IOException("ADB 未连接");
        AdbStream stream = adb.open("shell:" + command);
        StringBuilder result = new StringBuilder();
        try {
            while (true) {
                byte[] chunk = stream.read();
                if (chunk == null) break;
                result.append(new String(chunk, StandardCharsets.UTF_8));
            }
        } catch (IOException end) {
            // adbd closes the shell stream after the command exits.
        } finally {
            try { stream.close(); } catch (Exception ignored) {}
        }
        return result.toString();
    }

    private void runShell(String command) {
        worker.execute(() -> {
            try { shell(command); }
            catch (Exception e) {
                connected = false;
                handler.post(() -> status.setText("ADB 命令失败，连接可能已断开"));
            }
        });
    }

    private void tap(float x, float y) {
        runShell("input tap " + Math.round(x) + " " + Math.round(y));
    }

    private void swipe(float x1, float y1, float x2, float y2, long duration) {
        runShell("input swipe " + Math.round(x1) + " " + Math.round(y1) + " " +
                Math.round(x2) + " " + Math.round(y2) + " " + Math.max(80, Math.min(1500, duration)));
    }

    private void addButton(LinearLayout row, String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(v -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(0, 58, 1));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 16, 16, 16);
        root.setBackgroundColor(Color.rgb(18, 22, 30));

        TextView title = new TextView(this);
        title.setText("NEXUS TV MOUSE · ADB");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, 54));

        LinearLayout address = new LinearLayout(this);
        ip = new EditText(this);
        ip.setSingleLine(true); ip.setText("10.10.10.232");
        ip.setHint("电视 IP"); ip.setTextColor(Color.WHITE); ip.setHintTextColor(0xffaaaaaa);
        address.addView(ip, new LinearLayout.LayoutParams(0, 54, 1));
        port = new EditText(this);
        port.setSingleLine(true); port.setInputType(InputType.TYPE_CLASS_NUMBER); port.setText("5555");
        port.setTextColor(Color.WHITE);
        address.addView(port, new LinearLayout.LayoutParams(110, 54));
        root.addView(address);

        Button connect = new Button(this);
        connect.setText("连接电视（无线 ADB）");
        connect.setOnClickListener(v -> connectAdb());
        root.addView(connect, new LinearLayout.LayoutParams(-1, 54));

        status = new TextView(this);
        status.setText("目标：10.10.10.232:5555 · 首次连接请在电视上允许 RSA 调试授权");
        status.setTextColor(0xff80cbc4);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new LinearLayout.LayoutParams(-1, 52));

        FrameLayout pad = new FrameLayout(this);
        pad.setBackgroundColor(0xff263445);
        TextView hint = new TextView(this);
        hint.setText("触 控 板\n滑动移动 · 单击点击 · 长按后拖动\nADB 使用触控模拟，不是硬件鼠标指针");
        hint.setTextColor(Color.WHITE); hint.setGravity(Gravity.CENTER);
        pad.addView(hint, new FrameLayout.LayoutParams(-1, -1));
        root.addView(pad, new LinearLayout.LayoutParams(-1, 0, 1));

        pad.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    padDown = true; padMoved = false; dragging = false;
                    startX = lastX = e.getX(); startY = lastY = e.getY();
                    dragStartX = dragEndX = cursorX; dragStartY = dragEndY = cursorY; downAt = System.currentTimeMillis();
                    handler.postDelayed(() -> {
                        if (padDown && !padMoved) dragging = true;
                    }, 500);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!padDown || e.getPointerCount() > 1) return true;
                    float dx = e.getX() - lastX, dy = e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY();
                    if (Math.abs(e.getX() - startX) + Math.abs(e.getY() - startY) > 8) padMoved = true;
                    if (padMoved) {
                        float scaleX = screenW / Math.max(260f, pad.getWidth()) * 1.15f;
                        float scaleY = screenH / Math.max(180f, pad.getHeight()) * 1.15f;
                        float nx = Math.max(0, Math.min(screenW - 1, cursorX + dx * scaleX));
                        float ny = Math.max(0, Math.min(screenH - 1, cursorY + dy * scaleY));
                        if (dragging) { dragEndX = nx; dragEndY = ny; }
                        else { swipe(cursorX, cursorY, nx, ny, 90); }
                        cursorX = nx; cursorY = ny;
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacksAndMessages(null);
                    if (dragging && padMoved) {
                        long duration = Math.max(250, Math.min(1200, System.currentTimeMillis() - downAt));
                        swipe(dragStartX, dragStartY, dragEndX, dragEndY, duration);
                    } else if (!padMoved && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        tap(cursorX, cursorY);
                    }
                    padDown = false; dragging = false;
                    return true;
            }
            return true;
        });

        LinearLayout buttons = new LinearLayout(this);
        addButton(buttons, "左键", () -> tap(cursorX, cursorY));
        addButton(buttons, "右键（长按）", () -> swipe(cursorX, cursorY, cursorX, cursorY, 700));
        addButton(buttons, "返回", () -> runShell("input keyevent 4"));
        addButton(buttons, "主页", () -> runShell("input keyevent 3"));
        root.addView(buttons);

        LinearLayout typing = new LinearLayout(this);
        text = new EditText(this); text.setSingleLine(true); text.setHint("输入英文/数字文字");
        typing.addView(text, new LinearLayout.LayoutParams(0, 54, 1));
        Button send = new Button(this); send.setText("发送");
        send.setOnClickListener(v -> {
            String value = text.getText().toString();
            String escaped = value.replace("%", "%25").replace(" ", "%s")
                    .replace("&", "\\&").replace(";", "\\;").replace("|", "\\|")
                    .replace("<", "\\<").replace(">", "\\>").replace("'", "\\'");
            if (!escaped.isEmpty()) runShell("input text '" + escaped + "'");
            text.setText("");
        });
        typing.addView(send);
        root.addView(typing);
        setContentView(root);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        worker.execute(() -> { if (adb != null) try { adb.close(); } catch (Exception ignored) {} });
        worker.shutdown();
    }
}
