package com.benfreedomwalker.kermy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.os.Build;
import android.util.Log;

import org.unifiedpush.android.connector.PushService;
import org.unifiedpush.android.connector.FailedReason;
import org.unifiedpush.android.connector.data.PushEndpoint;
import org.unifiedpush.android.connector.data.PushMessage;
import org.unifiedpush.android.connector.data.PublicKeySet;

import org.json.JSONObject;

public class KermyPushService extends PushService {
    private static final String TAG = "KermyPush";
    private static final String CHANNEL_ID = "website_push";

    @Override public void onMessage(PushMessage message, String instance) {
        if (message == null || !message.getDecrypted()) {
            Log.w(TAG, "Received an empty or undecrypted push message");
            return;
        }
        byte[] bytes = message.getContent();
        if (bytes == null || bytes.length == 0) return;

        String payload = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        String title = "Website notification";
        String body = payload;
        try {
            JSONObject json = new JSONObject(payload);
            title = json.optString("title", title);
            body = json.optString("body", json.optString("message", payload));
        } catch (Exception ignored) {}

        Context context = getApplicationContext();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Website notifications", NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, CHANNEL_ID)
            : new Notification.Builder(context);
        Notification notification = builder
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build();
        manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), notification);
    }

    @Override public void onNewEndpoint(PushEndpoint endpoint, String instance) {
        if (endpoint == null) return;
        android.content.SharedPreferences.Editor edit = getSharedPreferences("kermy_push", MODE_PRIVATE)
            .edit()
            .putString("endpoint", endpoint.getUrl())
            .putBoolean("temporary", endpoint.getTemporary())
            .putBoolean("registered", true)
            .remove("registration_error");
        PublicKeySet keys = endpoint.getPubKeySet();
        if (keys != null) {
            edit.putString("public_key", keys.getPubKey());
            edit.putString("auth_secret", keys.getAuth());
        } else {
            edit.remove("public_key").remove("auth_secret");
        }
        edit.apply();
        Log.i(TAG, "UnifiedPush endpoint registered");
    }

    @Override public void onRegistrationFailed(FailedReason reason, String instance) {
        Log.w(TAG, "UnifiedPush registration failed: " + reason);
        getSharedPreferences("kermy_push", MODE_PRIVATE).edit()
            .putString("registration_error", String.valueOf(reason)).apply();
    }

    @Override public void onUnregistered(String instance) {
        getSharedPreferences("kermy_push", MODE_PRIVATE).edit()
            .remove("endpoint").remove("public_key").remove("auth_secret")
            .putBoolean("registered", false).apply();
    }
}
