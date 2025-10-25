package com.example.gibsi.push;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class GibsiTokenUploader {
    private static final String TAG = "GIBSI-FCM";
    private GibsiTokenUploader() {}

    public static void upload(Context context, String token, String backendBaseUrl) {
        if (token == null || token.isEmpty()) {
            Log.e(TAG, "FCM token is null or empty");
            return;
        }
        
        Log.d(TAG, "Starting FCM token upload to: " + backendBaseUrl + "/api/register");
        Log.d(TAG, "Token: " + token.substring(0, Math.min(20, token.length())) + "...");
        
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(backendBaseUrl + "/api/register");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setDoInput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                
                JSONObject json = new JSONObject();
                json.put("token", token);
                String jsonString = json.toString();
                
                Log.d(TAG, "Sending JSON payload: " + jsonString);
                
                byte[] body = jsonString.getBytes(StandardCharsets.UTF_8);
                conn.setRequestProperty("Content-Length", String.valueOf(body.length));
                
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body);
                    os.flush();
                }
                
                int responseCode = conn.getResponseCode();
                Log.d(TAG, "Token upload response code: " + responseCode);
                
                // Read response body
                StringBuilder response = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(
                                responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream(),
                                StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        response.append(line);
                    }
                }
                
                Log.d(TAG, "Response body: " + response.toString());
                
                if (responseCode == 200 || responseCode == 201) {
                    Log.d(TAG, "FCM token uploaded successfully");
                } else {
                    Log.e(TAG, "Failed to upload FCM token. Response code: " + responseCode + ", Response: " + response.toString());
                }
                
            } catch (Exception e) {
                Log.e(TAG, "Exception during FCM token upload", e);
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }
}



