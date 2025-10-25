package com.example.gibsi.push;

import android.util.Log;

import androidx.annotation.NonNull;

import com.example.gibsi.NotificationHelper;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class GibsiMessagingService extends FirebaseMessagingService {

    private static final String TAG = "GIBSI-FCM";

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        Log.d(TAG, "FCM token: " + token);
        // TODO: send token to your backend for registration
        // GibsiTokenUploader.upload(getApplicationContext(), token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        String title = null;
        String body = null;

        if (remoteMessage.getNotification() != null) {
            title = remoteMessage.getNotification().getTitle();
            body = remoteMessage.getNotification().getBody();
        }
        if (title == null) title = remoteMessage.getData().get("title");
        if (body == null) body = remoteMessage.getData().get("message");

        if (title == null) title = "GIBSI Alert";
        if (body == null) body = "";

        NotificationHelper.notifyAlert(getApplicationContext(), title, body);
    }
}



