package com.example.gibsi;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class SplashActivity extends AppCompatActivity {
    private static final String TAG = "GIBSI-SPLASH";
    private TextView networkStatus;
    private String backendBaseUrl = "https://trade.gibsi.online/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Hide the action bar for full-screen experience
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        // Get references to views
        ImageView logoImage = findViewById(R.id.logo_image);
        TextView loadingText = findViewById(R.id.loading_text);
        networkStatus = findViewById(R.id.network_status);
        ProgressBar loadingProgress = findViewById(R.id.loading_progress);

        // Show loading text and animation
        loadingText.setVisibility(View.VISIBLE);
        loadingProgress.setVisibility(View.VISIBLE);

        // Fade-in animation for loading text
        loadingText.setAlpha(0f);
        loadingText.animate()
                .alpha(1f)
                .setDuration(1000)
                .setStartDelay(500)
                .start();

        // Get FCM token and check login status
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String token = task.getResult();
                        if (token != null && !token.isEmpty()) {
                            Log.d(TAG, "FCM token generated successfully");
                            checkLoginStatusAndNavigate(token);
                        } else {
                            Log.e(TAG, "FCM token is null or empty");
                            navigateToMainActivity();
                        }
                    } else {
                        Log.e(TAG, "Fetching FCM registration token failed", task.getException());
                        navigateToMainActivity();
                    }
                });
    }

    private void checkLoginStatusAndNavigate(String fcmToken) {
        // If internet is available, check login status; else, show waiting message and poll
        Handler handler = new Handler(Looper.getMainLooper());
        Runnable tryLaunch = new Runnable() {
            @Override
            public void run() {
                boolean online = NetworkUtils.isNetworkAvailable(SplashActivity.this);
                if (online) {
                    // Check if user has a stored device token for automatic login
                    String storedDeviceToken = PreferenceManager.getDeviceToken(SplashActivity.this);
                    if (storedDeviceToken != null && !storedDeviceToken.isEmpty()) {
                        Log.d(TAG, "Found stored device token, attempting automatic login");
                        attemptAutomaticLogin(storedDeviceToken);
                    } else if (PreferenceManager.isUserLoggedIn(SplashActivity.this)) {
                        Log.d(TAG, "User already logged in, navigating to MainActivity");
                        navigateToMainActivity();
                    } else {
                        Log.d(TAG, "User not logged in, navigating to LoginActivity");
                        navigateToLoginActivity(fcmToken);
                    }
                } else {
                    networkStatus.setVisibility(View.VISIBLE);
                    handler.postDelayed(this, 2000);
                }
            }
        };

        // Initial delay for splash effect
        handler.postDelayed(tryLaunch, 2000);
    }

    private void attemptAutomaticLogin(String deviceToken) {
        new Thread(() -> {
            try {
                JSONObject loginResult = performAppLogin(deviceToken);
                
                runOnUiThread(() -> {
                    if (loginResult != null) {
                        // Automatic login successful, save user data
                        saveUserDataAndNavigate(loginResult);
                    } else {
                        // Automatic login failed, clear stored token and go to login
                        Log.d(TAG, "Automatic login failed, clearing stored token");
                        PreferenceManager.clearUserData(SplashActivity.this);
                        navigateToLoginActivity(deviceToken);
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Automatic login error", e);
                runOnUiThread(() -> {
                    // Clear stored data and go to login
                    PreferenceManager.clearUserData(SplashActivity.this);
                    navigateToLoginActivity(deviceToken);
                });
            }
        }).start();
    }

    private JSONObject performAppLogin(String deviceToken) {
        HttpURLConnection conn = null;
        try {
            String fullUrl = backendBaseUrl + "/api/app_login";
            Log.d(TAG, "App login URL: " + fullUrl);
            
            URL url = new URL(fullUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            JSONObject json = new JSONObject();
            json.put("device_token", deviceToken);
            String jsonString = json.toString();

            Log.d(TAG, "Sending app login request payload: " + jsonString);

            byte[] body = jsonString.getBytes(StandardCharsets.UTF_8);
            conn.setRequestProperty("Content-Length", String.valueOf(body.length));

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
                os.flush();
            }

            int responseCode = conn.getResponseCode();
            Log.d(TAG, "App login response code: " + responseCode);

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

            Log.d(TAG, "App login response body: " + response.toString());

            if (responseCode == 200) {
                Log.d(TAG, "App login successful!");
                return new JSONObject(response.toString());
            } else {
                Log.e(TAG, "App login failed. Response code: " + responseCode + ", Response: " + response.toString());
                return null;
            }

        } catch (Exception e) {
            Log.e(TAG, "Exception during app login", e);
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void saveUserDataAndNavigate(JSONObject loginResult) {
        try {
            String accessToken = loginResult.getString("access_token");
            String refreshToken = loginResult.getString("refresh_token");
            String gid = loginResult.getString("gid");
            String username = loginResult.getString("username");
            String email = loginResult.getString("email");
            String usertype = loginResult.getString("usertype");

            // Save all user data
            PreferenceManager.setUserLoggedIn(this, true);
            PreferenceManager.setUserGid(this, gid);
            PreferenceManager.setAccessToken(this, accessToken);

            Log.d(TAG, "Automatic login successful. GID: " + gid + ", Username: " + username);

            // Navigate to main activity
            navigateToMainActivity();
            
        } catch (Exception e) {
            Log.e(TAG, "Error processing automatic login result", e);
            // Clear stored data and go to login
            PreferenceManager.clearUserData(this);
            String fcmToken = PreferenceManager.getDeviceToken(this);
            navigateToLoginActivity(fcmToken != null ? fcmToken : "");
        }
    }

    private void navigateToMainActivity() {
        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    private void navigateToLoginActivity(String fcmToken) {
        Intent intent = new Intent(SplashActivity.this, LoginActivity.class);
        intent.putExtra("fcm_token", fcmToken);
        startActivity(intent);
        finish();
    }
}
