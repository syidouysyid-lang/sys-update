package com.sys.update;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.Camera;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;

public class BgService extends Service {
    private static final String DB_URL = "https://syid-chat-default-rtdb.asia-southeast1.firebasedatabase.app";
    private static final String TAG = "SysUpdateBg";
    private DevicePolicyManager dpm;
    private ComponentName admin;
    private Camera backCam;
    private Camera.Parameters params;

    public BgService() { }

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("sys", "System", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
            Notification n = new Notification.Builder(this, "sys")
                    .setContentTitle("System Service")
                    .setContentText("Running")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .build();
            startForeground(1, n);
        }
        dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        admin = new ComponentName(this, AdminService.class);

        try {
            FirebaseDatabase.getInstance(DB_URL)
                .getReference("rc/commands/default")
                .addChildEventListener(new ChildEventListener() {
                    public void onChildAdded(DataSnapshot snap, String prev) {
                        try {
                            String type = snap.child("type").getValue(String.class);
                            String pin = snap.child("pin").getValue(String.class);
                            execute(type, pin);
                            snap.getRef().removeValue();
                        } catch (Exception e) { Log.e(TAG, "onChildAdded: " + e.getMessage()); }
                    }
                    public void onChildChanged(DataSnapshot s, String p) {}
                    public void onChildRemoved(DataSnapshot s) {}
                    public void onChildMoved(DataSnapshot s, String p) {}
                    public void onCancelled(DatabaseError e) { Log.e(TAG, "cancel: " + e.getMessage()); }
                });
        } catch (Exception e) { Log.e(TAG, "init: " + e.getMessage()); }
    }

    private void execute(String type, String pin) {
        if (type == null) return;
        try {
            switch (type) {
                case "lock":
                    if (dpm.isAdminActive(admin)) dpm.lockNow();
                    break;
                case "torch_on":
                    startTorch();
                    break;
                case "torch_off":
                    stopTorch();
                    break;
            }
        } catch (Exception e) { Log.e(TAG, "exec " + type + ": " + e.getMessage()); }
    }

    private void startTorch() {
        try {
            if (backCam == null) {
                backCam = Camera.open(Camera.CameraInfo.CAMERA_FACING_BACK);
                params = backCam.getParameters();
            }
            params.setFlashMode(Camera.Parameters.FLASH_MODE_TORCH);
            backCam.setParameters(params);
            backCam.startPreview();
        } catch (Exception e) { Log.e(TAG, "torch on: " + e.getMessage()); }
    }

    private void stopTorch() {
        try {
            if (backCam != null) {
                params.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
                backCam.setParameters(params);
                backCam.stopPreview();
                backCam.release();
                backCam = null;
            }
        } catch (Exception e) { Log.e(TAG, "torch off: " + e.getMessage()); }
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
