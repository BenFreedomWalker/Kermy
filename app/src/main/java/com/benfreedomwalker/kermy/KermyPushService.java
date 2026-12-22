package com.benfreedomwalker.kermy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.net.Uri;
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

        // Telegram Web Push contains an encrypted MTProto wake-up payload, not display text.
        // The WebView session decrypts and syncs it after the user opens Telegram.
        Context context = getApplicationContext();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Telegram notifications", NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(channel);
        }
        Intent openTelegram = new Intent(context, MainActivity.class);
        openTelegram.setAction(Intent.ACTION_VIEW);
        openTelegram.setData(Uri.parse("https://web.telegram.org/k/"));
        openTelegram.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent contentIntent = PendingIntent.getActivity(
            context, 7310, openTelegram, pendingFlags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, CHANNEL_ID)
            : new Notification.Builder(context);
        Notification notification = builder
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Telegram")
            .setContentText("New activity — open Kermy to sync your messages.")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build();
        manager.notify(7310, notification);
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
