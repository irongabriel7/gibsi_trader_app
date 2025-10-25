package com.example.gibsi;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class LoginActivity extends AppCompatActivity {
    private static final String TAG = "GIBSI-LOGIN";
    private EditText loginIdInput;
    private EditText passwordInput;
    private Button loginButton;
    private ProgressBar progressBar;
    private TextView statusText;
    private TextView registerLink;
    private String fcmToken;
    private String backendBaseUrl = "https://trade.gibsi.online/";
    private String registrationUrl = "https://trade.gibsi.online/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Hide action bar for full-screen experience
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        // Get FCM token from intent
        fcmToken = getIntent().getStringExtra("fcm_token");
        if (fcmToken == null || fcmToken.isEmpty()) {
            Toast.makeText(this, "FCM token not available", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Initialize views
        loginIdInput = findViewById(R.id.login_id_input);
        passwordInput = findViewById(R.id.password_input);
        loginButton = findViewById(R.id.loginButton);
        progressBar = findViewById(R.id.login_progress);
        statusText = findViewById(R.id.status_text);
        registerLink = findViewById(R.id.register_link);

        // Set up login button
        loginButton.setOnClickListener(v -> performLogin());

        // Set up registration link
        registerLink.setOnClickListener(v -> openRegistrationPage());

        // Set focus to login ID input
        loginIdInput.requestFocus();
        
        // Attempt auto-login on app start
        attemptAutoLogin();
    }

    private void openRegistrationPage() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(registrationUrl));
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Error opening registration page", e);
            Toast.makeText(this, "Unable to open registration page", Toast.LENGTH_SHORT).show();
        }
    }

    private void performLogin() {
        String loginId = loginIdInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();

        if (loginId.isEmpty()) {
            loginIdInput.setError("Please enter GID, Username, or Email");
            return;
        }

        if (password.isEmpty()) {
            passwordInput.setError("Please enter password");
            return;
        }

        // Show progress
        setLoadingState(true);
        statusText.setText("Authenticating...");

        // Perform precheck first, then login
        new Thread(() -> {
            try {
                // Step 1: Perform precheck
                JSONObject precheckResult = performPrecheck(loginId, password);
                
                if (precheckResult != null) {
                    // Step 2: Register device token
                    boolean tokenRegistered = registerDeviceToken(precheckResult);
                    
                    if (tokenRegistered) {
                        // Step 3: Perform app login with device token
                        JSONObject loginResult = performAppLogin();
                        
                        runOnUiThread(() -> {
                            if (loginResult != null) {
                                // Login successful, save user data
                                saveUserDataAndNavigate(loginResult);
                            } else {
                                setLoadingState(false);
                                statusText.setText("Login failed. Please try again.");
                            }
                        });
                    } else {
                        runOnUiThread(() -> {
                            setLoadingState(false);
                            statusText.setText("Token registration failed. Please try again.");
                        });
                    }
                } else {
                    runOnUiThread(() -> {
                        setLoadingState(false);
                        statusText.setText("Authentication failed. Please check your credentials.");
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Login error", e);
                runOnUiThread(() -> {
                    setLoadingState(false);
                    statusText.setText("Network error. Please try again.");
                });
            }
        }).start();
    }

    private JSONObject performPrecheck(String loginId, String password) {
        HttpURLConnection conn = null;
        try {
            String fullUrl = backendBaseUrl + "/api/precheck";
            Log.d(TAG, "Precheck URL: " + fullUrl);
            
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
            json.put("email", loginId); // Backend handles GID/username/email
            json.put("password", password);
            String jsonString = json.toString();

            Log.d(TAG, "Sending precheck request payload: " + jsonString);

            byte[] body = jsonString.getBytes(StandardCharsets.UTF_8);
            conn.setRequestProperty("Content-Length", String.valueOf(body.length));

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
                os.flush();
            }

            int responseCode = conn.getResponseCode();
            Log.d(TAG, "Precheck response code: " + responseCode);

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

            Log.d(TAG, "Precheck response body: " + response.toString());

            if (responseCode == 200) {
                Log.d(TAG, "Precheck successful!");
                return new JSONObject(response.toString());
            } else {
                Log.e(TAG, "Precheck failed. Response code: " + responseCode + ", Response: " + response.toString());
                return null;
            }

        } catch (Exception e) {
            Log.e(TAG, "Exception during precheck", e);
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private boolean registerDeviceToken(JSONObject precheckResult) {
        HttpURLConnection conn = null;
        try {
            // Extract and validate access token first
            String accessToken;
            try {
                accessToken = precheckResult.getString("access_token");
                if (accessToken == null || accessToken.isEmpty()) {
                    Log.e(TAG, "Access token is null or empty in precheck result");
                    return false;
                }
                Log.d(TAG, "Extracted access token: " + accessToken.substring(0, Math.min(20, accessToken.length())) + "...");
            } catch (Exception e) {
                Log.e(TAG, "Failed to extract access token from precheck result", e);
                return false;
            }

            String fullUrl = backendBaseUrl + "/api/register";
            Log.d(TAG, "Token registration URL: " + fullUrl);
            
            URL url = new URL(fullUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json");
            
            // Include the JWT token from precheck response
            conn.setRequestProperty("Authorization", "Bearer " + accessToken);
            
            // Log the Authorization header for debugging
            Log.d(TAG, "=== TOKEN REGISTRATION HEADERS ===");
            Log.d(TAG, "Authorization: Bearer " + accessToken.substring(0, Math.min(20, accessToken.length())) + "...");
            Log.d(TAG, "Content-Type: " + conn.getRequestProperty("Content-Type"));
            Log.d(TAG, "Accept: " + conn.getRequestProperty("Accept"));
            Log.d(TAG, "==================================");
            
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            JSONObject json = new JSONObject();
            json.put("token", fcmToken);
            json.put("gid", precheckResult.getString("gid"));
            String jsonString = json.toString();

            Log.d(TAG, "Sending token registration payload: " + jsonString);

            byte[] body = jsonString.getBytes(StandardCharsets.UTF_8);
            conn.setRequestProperty("Content-Length", String.valueOf(body.length));

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
                os.flush();
            }

            int responseCode = conn.getResponseCode();
            Log.d(TAG, "Token registration response code: " + responseCode);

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

            Log.d(TAG, "Token registration response body: " + response.toString());

            if (responseCode == 200 || responseCode == 201) {
                Log.d(TAG, "Token registration successful!");
                // Store device token for future use
                PreferenceManager.setDeviceToken(this, fcmToken);
                return true;
            } else {
                Log.e(TAG, "Token registration failed with response code: " + responseCode);
                return false;
            }

        } catch (Exception e) {
            Log.e(TAG, "Exception during token registration", e);
            return false;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private JSONObject performAppLogin() {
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
            json.put("device_token", fcmToken);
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
            PreferenceManager.setDeviceToken(this, fcmToken);

            Log.d(TAG, "User data saved successfully. GID: " + gid + ", Username: " + username);

            // Navigate to main activity
            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            
        } catch (Exception e) {
            Log.e(TAG, "Error processing login result", e);
            setLoadingState(false);
            statusText.setText("Error processing login. Please try again.");
        }
    }

    private void setLoadingState(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        loginIdInput.setEnabled(!loading);
        passwordInput.setEnabled(!loading);
    }
    
    private void attemptAutoLogin() {
        Log.d(TAG, "=== ATTEMPTING AUTO-LOGIN ===");
        
        // Check if user has a stored device token
        String storedDeviceToken = PreferenceManager.getDeviceToken(this);
        Log.d(TAG, "Stored device token: " + (storedDeviceToken != null ? storedDeviceToken.substring(0, Math.min(20, storedDeviceToken.length())) + "..." : "NULL"));
        
        if (storedDeviceToken != null && !storedDeviceToken.isEmpty()) {
            Log.d(TAG, "Device token found, attempting auto-login...");
            statusText.setText("Auto-login in progress...");
            setLoadingState(true);
            
            // Try to login with stored device token
            new Thread(() -> {
                try {
                    Log.d(TAG, "Starting auto-login thread...");
                    JSONObject loginResult = performAppLoginWithToken(storedDeviceToken);
                    Log.d(TAG, "Auto-login result: " + (loginResult != null ? "SUCCESS" : "FAILED"));
                    
                    if (loginResult != null) {
                        // Auto-login successful, now verify session with profile API
                        Log.d(TAG, "Auto-login successful, verifying session with profile API...");
                        statusText.setText("Verifying session...");
                        
                        // Wait 2-3 seconds before calling profile API
                        Log.d(TAG, "Waiting 2.5 seconds before profile verification...");
                        Thread.sleep(2500);
                        Log.d(TAG, "Delay completed, calling profile API...");
                        
                        boolean profileVerified = verifyProfileWithToken(loginResult.getString("access_token"));
                        Log.d(TAG, "Profile verification result: " + (profileVerified ? "SUCCESS" : "FAILED"));
                        
                        if (profileVerified) {
                            runOnUiThread(() -> {
                                Log.d(TAG, "Profile verified, navigating to main app...");
                                // Session verified, save user data and navigate
                                saveUserDataAndNavigate(loginResult);
                            });
                        } else {
                            runOnUiThread(() -> {
                                Log.d(TAG, "Profile verification failed, showing login form...");
                                // Profile verification failed, show login form
                                setLoadingState(false);
                                statusText.setText("Session expired. Please login again.");
                            });
                        }
                    } else {
                        runOnUiThread(() -> {
                            Log.d(TAG, "Auto-login failed, showing login form...");
                            // Auto-login failed, show login form
                            setLoadingState(false);
                            statusText.setText("Please login to continue");
                        });
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Auto-login error", e);
                    runOnUiThread(() -> {
                        setLoadingState(false);
                        statusText.setText("Please login to continue");
                    });
                }
            }).start();
        } else {
            Log.d(TAG, "No stored device token found, showing login form");
        }
        
        Log.d(TAG, "=== AUTO-LOGIN ATTEMPT COMPLETED ===");
    }
    
    private JSONObject performAppLoginWithToken(String deviceToken) {
        HttpURLConnection conn = null;
        try {
            String fullUrl = backendBaseUrl + "/api/app_login";
            Log.d(TAG, "Auto-login URL: " + fullUrl);
            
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

            Log.d(TAG, "Sending auto-login request payload: " + jsonString);

            byte[] body = jsonString.getBytes(StandardCharsets.UTF_8);
            conn.setRequestProperty("Content-Length", String.valueOf(body.length));

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
                os.flush();
            }

            int responseCode = conn.getResponseCode();
            Log.d(TAG, "Auto-login response code: " + responseCode);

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

            Log.d(TAG, "Auto-login response body: " + response.toString());

            if (responseCode == 200) {
                Log.d(TAG, "Auto-login successful!");
                return new JSONObject(response.toString());
            } else {
                Log.e(TAG, "Auto-login failed. Response code: " + responseCode + ", Response: " + response.toString());
                return null;
            }

        } catch (Exception e) {
            Log.e(TAG, "Exception during auto-login", e);
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private boolean verifyProfileWithToken(String accessToken) {
        HttpURLConnection conn = null;
        try {
            String fullUrl = backendBaseUrl + "/api/profile";
            Log.d(TAG, "Profile verification URL: " + fullUrl);
            
            URL url = new URL(fullUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setDoInput(true);
            conn.setRequestProperty("Accept", "application/json");
            
            // Include the JWT token from auto-login response
            conn.setRequestProperty("Authorization", "Bearer " + accessToken);
            
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            Log.d(TAG, "Verifying profile with access token: " + accessToken.substring(0, Math.min(20, accessToken.length())) + "...");

            int responseCode = conn.getResponseCode();
            Log.d(TAG, "Profile verification response code: " + responseCode);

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

            Log.d(TAG, "Profile verification response body: " + response.toString());

            if (responseCode == 200) {
                Log.d(TAG, "Profile verification successful!");
                JSONObject profileData = new JSONObject(response.toString());
                Log.d(TAG, "User profile: GID=" + profileData.getString("gid") + 
                           ", Username=" + profileData.getString("username") + 
                           ", Logged in=" + profileData.getBoolean("logged_in"));
                return true;
            } else {
                Log.e(TAG, "Profile verification failed. Response code: " + responseCode + ", Response: " + response.toString());
                return false;
            }

        } catch (Exception e) {
            Log.e(TAG, "Exception during profile verification", e);
            return false;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
