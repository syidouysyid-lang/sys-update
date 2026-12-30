package com.sys.update;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ControlPanelActivity extends Activity {
    private static final String DB_URL = "https://syid-chat-default-rtdb.asia-southeast1.firebasedatabase.app";
    private static final String SID = "default";
    private static final String TAG = "SysPanel";

    private LinearLayout deviceListContainer;
    private LinearLayout controlContainer;
    private ImageView frontCamView;
    private ImageView backCamView;
    private TextView statTotal, statOnline, statOffline;
    private String selectedDeviceId = null;
    private String selectedModel = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pollRunning = false;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            fetchDevices();
            if (selectedDeviceId != null) fetchFrames();
            if (pollRunning) handler.postDelayed(this, 2500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUI();
        pollRunning = true;
        handler.post(pollRunnable);
    }

    @Override
    protected void onDestroy() {
        pollRunning = false;
        handler.removeCallbacks(pollRunnable);
        super.onDestroy();
    }

    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density); }

    private void buildUI() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFF2F4F8);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(20));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Devices");
        title.setTextSize(26);
        title.setTextColor(0xFF1B5E20);
        title.setPadding(0, dp(8), 0, dp(12));
        root.addView(title);

        LinearLayout statsCard = new LinearLayout(this);
        statsCard.setOrientation(LinearLayout.HORIZONTAL);
        statsCard.setBackgroundColor(Color.WHITE);
        statsCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        statsCard.setGravity(Gravity.CENTER);

        statTotal = new TextView(this);
        statTotal.setText("0\nTotal");
        statTotal.setTextSize(14);
        statTotal.setGravity(Gravity.CENTER);
        statTotal.setTextColor(0xFF212121);
        statTotal.setPadding(dp(24), 0, dp(24), 0);

        statOnline = new TextView(this);
        statOnline.setText("0\nOnline");
        statOnline.setTextSize(14);
        statOnline.setGravity(Gravity.CENTER);
        statOnline.setTextColor(0xFF00C853);
        statOnline.setPadding(dp(24), 0, dp(24), 0);

        statOffline = new TextView(this);
        statOffline.setText("0\nOffline");
        statOffline.setTextSize(14);
        statOffline.setGravity(Gravity.CENTER);
        statOffline.setTextColor(0xFF757575);
        statOffline.setPadding(dp(24), 0, dp(24), 0);

        statsCard.addView(statTotal);
        statsCard.addView(statOnline);
        statsCard.addView(statOffline);
        root.addView(statsCard);

        deviceListContainer = new LinearLayout(this);
        deviceListContainer.setOrientation(LinearLayout.VERTICAL);
        deviceListContainer.setPadding(0, dp(12), 0, dp(12));
        root.addView(deviceListContainer);

        controlContainer = new LinearLayout(this);
        controlContainer.setOrientation(LinearLayout.VERTICAL);
        controlContainer.setVisibility(View.GONE);
        root.addView(controlContainer);

        setContentView(scroll);
    }

    private void fetchDevices() {
        new Thread(() -> {
            try {
                URL url = new URL(DB_URL + "/rc/sessions/" + SID + ".json");
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setRequestMethod("GET");
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                final String json = sb.toString();
                handler.post(() -> parseAndRenderDevices(json));
            } catch (Exception e) { Log.e(TAG, "fetchDevices: " + e.getMessage()); }
        }).start();
    }

    private void parseAndRenderDevices(String json) {
        try {
            if (json == null || json.equals("null")) {
                deviceListContainer.removeAllViews();
                statTotal.setText("0\nTotal");
                statOnline.setText("0\nOnline");
                statOffline.setText("0\nOffline");
                return;
            }
            JSONObject root = new JSONObject(json);
            Iterator<String> keys = root.keys();
            List<String> ids = new ArrayList<>();
            while (keys.hasNext()) ids.add(keys.next());

            int total = ids.size();
            int online = 0, offline = 0;
            long now = System.currentTimeMillis();
            for (String id : ids) {
                JSONObject s = root.optJSONObject(id);
                if (s == null) continue;
                long ts = s.optLong("ts", 0);
                if (now - ts < 60000) online++;
                else offline++;
            }
            statTotal.setText(total + "\nTotal");
            statOnline.setText(online + "\nOnline");
            statOffline.setText(offline + "\nOffline");

            deviceListContainer.removeAllViews();
            if (total == 0) {
                TextView empty = new TextView(this);
                empty.setText("Belum ada device terhubung");
                empty.setTextColor(0xFF757575);
                empty.setPadding(dp(16), dp(16), dp(16), dp(16));
                deviceListContainer.addView(empty);
                return;
            }

            for (String id : ids) {
                JSONObject s = root.optJSONObject(id);
                if (s == null) continue;
                JSONObject dev = s.optJSONObject("device");
                String model = dev != null ? dev.optString("model", "Unknown") : "Unknown";
                String androidVer = dev != null ? dev.optString("android", "?") : "?";
                String ip = s.optString("ip", "—");
                String location = s.optString("location", "");
                long ts = s.optLong("ts", 0);
                boolean isOnline = (now - ts < 60000);

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackgroundColor(Color.WHITE);
                card.setPadding(dp(16), dp(14), dp(16), dp(14));
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardLp.setMargins(0, 0, 0, dp(10));
                card.setLayoutParams(cardLp);

                TextView tvModel = new TextView(this);
                tvModel.setText(model + "  ·  " + (isOnline ? "Online" : "Offline"));
                tvModel.setTextSize(15);
                tvModel.setTextColor(isOnline ? 0xFF1B5E20 : 0xFF757575);
                card.addView(tvModel);

                TextView tvInfo = new TextView(this);
                tvInfo.setText("Android " + androidVer + "  ·  IP: " + ip);
                tvInfo.setTextSize(12);
                tvInfo.setTextColor(0xFF616161);
                tvInfo.setPadding(0, dp(4), 0, dp(4));
                card.addView(tvInfo);

                if (location != null && !location.isEmpty()) {
                    TextView tvLoc = new TextView(this);
                    tvLoc.setText("Lokasi: " + location);
                    tvLoc.setTextSize(12);
                    tvLoc.setTextColor(0xFF00897B);
                    tvLoc.setPadding(0, 0, 0, dp(8));
                    card.addView(tvLoc);
                }

                Button openBtn = new Button(this);
                openBtn.setText("⚙ Open Control");
                openBtn.setAllCaps(false);
                openBtn.setBackgroundColor(0xFF00C853);
                openBtn.setTextColor(Color.WHITE);
                openBtn.setTextSize(14);
                final String finalId = id;
                final String finalModel = model;
                openBtn.setOnClickListener(v -> {
                    selectedDeviceId = finalId;
                    selectedModel = finalModel;
                    controlContainer.setVisibility(View.VISIBLE);
                    buildControlUI();
                });
                card.addView(openBtn);

                deviceListContainer.addView(card);
            }
        } catch (Exception e) { Log.e(TAG, "parseAndRender: " + e.getMessage()); }
    }

    private void buildControlUI() {
        controlContainer.removeAllViews();

        TextView devTitle = new TextView(this);
        devTitle.setText(selectedModel);
        devTitle.setTextSize(20);
        devTitle.setTextColor(0xFF212121);
        devTitle.setPadding(0, dp(16), 0, dp(8));
        controlContainer.addView(devTitle);

        frontCamView = new ImageView(this);
        frontCamView.setBackgroundColor(0xFF000000);
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(200));
        camLp.setMargins(0, dp(8), 0, dp(8));
        frontCamView.setLayoutParams(camLp);
        controlContainer.addView(frontCamView);

        backCamView = new ImageView(this);
        backCamView.setBackgroundColor(0xFF000000);
        LinearLayout.LayoutParams camLp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(200));
        camLp2.setMargins(0, 0, 0, dp(8));
        backCamView.setLayoutParams(camLp2);
        controlContainer.addView(backCamView);

        addButtonRow("📷 Kamera Depan ON", "front_on", 0xFF2E7D32);
        addButtonRow("🚫 Kamera Depan OFF", "front_off", 0xFFC62828);
        addButtonRow("📸 Snap Depan", "snap_front", 0xFF1565C0);
        addButtonRow("📷 Kamera Belakang ON", "back_on", 0xFF2E7D32);
        addButtonRow("🚫 Kamera Belakang OFF", "back_off", 0xFFC62828);
        addButtonRow("📸 Snap Belakang", "snap_back", 0xFF1565C0);
        addButtonRow("🔦 Senter Kedap-Kedip ON", "torch_on", 0xFF6A1B9A);
        addButtonRow("🔦 Senter OFF", "torch_off", 0xFFC62828);

        LinearLayout lockRow = new LinearLayout(this);
        lockRow.setOrientation(LinearLayout.HORIZONTAL);
        lockRow.setPadding(0, dp(6), 0, dp(6));
        final EditText pinInput = new EditText(this);
        pinInput.setHint("PIN 4-6 digit");
        pinInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        pinInput.setLayoutParams(pinLp);
        lockRow.addView(pinInput);

        Button lockBtn = new Button(this);
        lockBtn.setText("🔒 Kunci HP");
        lockBtn.setAllCaps(false);
        lockBtn.setBackgroundColor(0xFFC62828);
        lockBtn.setTextColor(Color.WHITE);
        lockBtn.setOnClickListener(v -> {
            String pin = pinInput.getText().toString().trim();
            if (!pin.matches("\\d{4,6}")) {
                Toast.makeText(this, "PIN 4-6 digit", Toast.LENGTH_SHORT).show();
                return;
            }
            JSONObject cmd = new JSONObject();
            try {
                cmd.put("type", "lock");
                cmd.put("pin", pin);
                cmd.put("ts", System.currentTimeMillis());
            } catch (Exception e) {}
            sendCommand(cmd);
            Toast.makeText(this, "Lock terkirim", Toast.LENGTH_SHORT).show();
        });
        lockRow.addView(lockBtn);
        controlContainer.addView(lockRow);

        addButtonRow("🔓 Buka Kunci", "unlock", 0xFF1565C0);
    }

    private void addButtonRow(String text, final String cmdType, int bgColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setBackgroundColor(bgColor);
        btn.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        btn.setLayoutParams(lp);
        btn.setOnClickListener(v -> {
            JSONObject cmd = new JSONObject();
            try {
                cmd.put("type", cmdType);
                cmd.put("ts", System.currentTimeMillis());
            } catch (Exception e) {}
            sendCommand(cmd);
            Toast.makeText(this, "Terkirim: " + cmdType, Toast.LENGTH_SHORT).show();
        });
        controlContainer.addView(btn);
    }

    private void sendCommand(JSONObject cmd) {
        new Thread(() -> {
            try {
                URL url = new URL(DB_URL + "/rc/commands/" + SID + ".json");
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.getOutputStream().write(cmd.toString().getBytes());
                c.getOutputStream().close();
                c.getResponseCode();
            } catch (Exception e) { Log.e(TAG, "sendCommand: " + e.getMessage()); }
        }).start();
    }

    private void fetchFrames() {
        new Thread(() -> {
            try {
                URL url = new URL(DB_URL + "/rc/frames/" + SID + "/front.json");
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setRequestMethod("GET");
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                String json = sb.toString();
                if (json != null && !json.equals("null") && json.contains("dataUrl")) {
                    final String dataUrl = new JSONObject(json).optString("dataUrl", "");
                    if (!dataUrl.isEmpty()) handler.post(() -> setImage(frontCamView, dataUrl));
                }
            } catch (Exception e) {}

            try {
                URL url = new URL(DB_URL + "/rc/frames/" + SID + "/back.json");
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setRequestMethod("GET");
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                String json = sb.toString();
                if (json != null && !json.equals("null") && json.contains("dataUrl")) {
                    final String dataUrl = new JSONObject(json).optString("dataUrl", "");
                    if (!dataUrl.isEmpty()) handler.post(() -> setImage(backCamView, dataUrl));
                }
            } catch (Exception e) {}
        }).start();
    }

    private void setImage(ImageView iv, String dataUrl) {
        try {
            int comma = dataUrl.indexOf(',');
            if (comma < 0) return;
            String b64 = dataUrl.substring(comma + 1);
            byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null) iv.setImageBitmap(bmp);
        } catch (Exception e) { Log.e(TAG, "setImage: " + e.getMessage()); }
    }
}
