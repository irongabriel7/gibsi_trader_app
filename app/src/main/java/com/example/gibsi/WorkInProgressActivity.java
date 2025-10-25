package com.example.gibsi;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Animation;
import android.view.animation.RotateAnimation;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class WorkInProgressActivity extends AppCompatActivity {

    private ImageView constructionIcon;
    private ImageView hammerIcon;
    private ImageView wrenchIcon;
    private ProgressBar progressBar;
    private TextView statusText;

    private Handler animationHandler;
    private Runnable animationRunnable;
    private Handler backendCheckHandler;
    private Runnable backendCheckRunnable;
    private final String backendBaseUrl = "https://trade.gibsi.online/";
    private final String mainAppUrl = "https://trade.gibsi.online/";
    private boolean isCheckingBackend = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_work_in_progress);

        // Initialize views
        constructionIcon = findViewById(R.id.constructionIcon);
        hammerIcon = findViewById(R.id.hammerIcon);
        wrenchIcon = findViewById(R.id.wrenchIcon);
        progressBar = findViewById(R.id.progressBar);
        statusText = findViewById(R.id.statusText);
        
        backendCheckHandler = new Handler(Looper.getMainLooper());
        backendCheckRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isCheckingBackend) {
                    checkBackendAvailability();
                }
                backendCheckHandler.postDelayed(this, 5000); // poll every 5 seconds
            }
        };
        backendCheckHandler.postDelayed(backendCheckRunnable, 2000); // start after 2 seconds

        // Debug info
        TextView debugInfo = findViewById(R.id.debugInfo);
        if (debugInfo != null) {
            StringBuilder debugText = new StringBuilder("Debug: ");
            debugText.append("Construction: ").append(constructionIcon != null ? "OK" : "NULL");
            debugText.append(", Hammer: ").append(hammerIcon != null ? "OK" : "NULL");
            debugText.append(", Wrench: ").append(wrenchIcon != null ? "OK" : "NULL");
            debugInfo.setText(debugText.toString());
        }

        // Start animations
        startAnimations();

        // Setup animation handler for continuous animations
        animationHandler = new Handler(Looper.getMainLooper());
        animationRunnable = new Runnable() {
            @Override
            public void run() {
                animateConstructionElements();
                animationHandler.postDelayed(this, 3000); // Repeat every 3 seconds
            }
        };
        animationHandler.post(animationRunnable);
    }

    private void checkBackendAvailability() {
        if (isCheckingBackend) return;
        isCheckingBackend = true;
        
        new Thread(() -> {
            try {
                // First check the main app URL (crack-akita-brief.ngrok-free.app)
                java.net.URL mainUrl = new java.net.URL(mainAppUrl);
                java.net.HttpURLConnection mainConn = (java.net.HttpURLConnection) mainUrl.openConnection();
                mainConn.setConnectTimeout(5000);
                mainConn.setReadTimeout(5000);
                mainConn.setRequestMethod("GET");
                mainConn.setRequestProperty("User-Agent", "GIBSI-Android-App");
                
                int mainCode = mainConn.getResponseCode();
                Log.d("WorkInProgress", "Main app check - Response code: " + mainCode);
                
                if (mainCode >= 200 && mainCode < 400) {
                    // Main app is back online, switch back to MainActivity
                    Log.d("WorkInProgress", "Main app is back online, returning to MainActivity");
                    runOnUiThread(() -> {
                        if (backendCheckHandler != null) {
                            backendCheckHandler.removeCallbacks(backendCheckRunnable);
                        }
                        Intent intent = new Intent(WorkInProgressActivity.this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        finish();
                    });
                    return;
                }
                
                // Also check the notification backend
                java.net.URL backendUrl = new java.net.URL(backendBaseUrl + "/");
                java.net.HttpURLConnection backendConn = (java.net.HttpURLConnection) backendUrl.openConnection();
                backendConn.setConnectTimeout(3000);
                backendConn.setReadTimeout(3000);
                backendConn.setRequestMethod("GET");
                backendConn.setRequestProperty("User-Agent", "GIBSI-Android-App");
                
                int backendCode = backendConn.getResponseCode();
                Log.d("WorkInProgress", "Backend check - Response code: " + backendCode);
                
                // Update status text based on what's available
                runOnUiThread(() -> {
                    if (statusText != null) {
                        if (mainCode >= 200 && mainCode < 400) {
                            statusText.setText("Main app is back online! Returning...");
                        } else if (backendCode >= 200 && backendCode < 400) {
                            statusText.setText("Notification service available, waiting for main app...");
                        } else {
                            statusText.setText("Checking for service restoration...");
                        }
                    }
                });
                
            } catch (Exception e) {
                Log.d("WorkInProgress", "Backend check failed: " + e.getMessage());
                runOnUiThread(() -> {
                    if (statusText != null) {
                        statusText.setText("Checking for service restoration...");
                    }
                });
            } finally {
                isCheckingBackend = false;
            }
        }).start();
    }

    private void startAnimations() {
        try {
            // Animate construction icon entrance
            if (constructionIcon != null) {
                ObjectAnimator scaleX = ObjectAnimator.ofFloat(constructionIcon, "scaleX", 0f, 1.2f, 1f);
                ObjectAnimator scaleY = ObjectAnimator.ofFloat(constructionIcon, "scaleY", 0f, 1.2f, 1f);
                ObjectAnimator alpha = ObjectAnimator.ofFloat(constructionIcon, "alpha", 0f, 1f);

                AnimatorSet entranceAnim = new AnimatorSet();
                entranceAnim.playTogether(scaleX, scaleY, alpha);
                entranceAnim.setDuration(1000);
                entranceAnim.setInterpolator(new AccelerateDecelerateInterpolator());
                entranceAnim.start();
            }

            // Animate progress bar
            animateProgressBar();

            // Animate text elements
            animateTextElements();

            // Start continuous construction animations
            animateConstructionElements();
        } catch (Exception e) {
            Log.e("WorkInProgress", "Error starting animations: " + e.getMessage());
        }
    }

    private void animateProgressBar() {
        try {
            if (progressBar != null) {
                ValueAnimator progressAnimator = ValueAnimator.ofInt(0, 100);
                progressAnimator.setDuration(3000);
                progressAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
                progressAnimator.addUpdateListener(animation -> {
                    try {
                        int progress = (int) animation.getAnimatedValue();
                        if (progressBar != null) {
                            progressBar.setProgress(progress);
                        }
                    } catch (Exception e) {
                        Log.e("WorkInProgress", "Error updating progress: " + e.getMessage());
                    }
                });
                progressAnimator.start();
            }
        } catch (Exception e) {
            Log.e("WorkInProgress", "Error animating progress bar: " + e.getMessage());
        }
    }

    private void animateTextElements() {
        // Animate main title
        ObjectAnimator titleAlpha = ObjectAnimator.ofFloat(findViewById(R.id.mainTitle), "alpha", 0f, 1f);
        ObjectAnimator titleTranslation = ObjectAnimator.ofFloat(findViewById(R.id.mainTitle), "translationY", 50f, 0f);

        AnimatorSet titleAnim = new AnimatorSet();
        titleAnim.playTogether(titleAlpha, titleTranslation);
        titleAnim.setDuration(800);
        titleAnim.setStartDelay(500);
        titleAnim.start();

        // Animate subtitle
        ObjectAnimator subtitleAlpha = ObjectAnimator.ofFloat(findViewById(R.id.subtitle), "alpha", 0f, 1f);
        ObjectAnimator subtitleTranslation = ObjectAnimator.ofFloat(findViewById(R.id.subtitle), "translationY", 30f, 0f);

        AnimatorSet subtitleAnim = new AnimatorSet();
        subtitleAnim.playTogether(subtitleAlpha, subtitleTranslation);
        subtitleAnim.setDuration(800);
        subtitleAnim.setStartDelay(700);
        subtitleAnim.start();

        // Animate status text
        ObjectAnimator statusAlpha = ObjectAnimator.ofFloat(statusText, "alpha", 0f, 1f);
        statusAlpha.setDuration(800);
        statusAlpha.setStartDelay(1200);
        statusAlpha.start();
        
        // Set initial status text
        if (statusText != null) {
            statusText.setText("Checking for service restoration...");
        }
    }

    private void animateConstructionElements() {
        try {
            // Hammer animation - swinging motion
            if (hammerIcon != null) {
                RotateAnimation hammerSwing = new RotateAnimation(
                        -15f, 15f,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, 0.5f
                );
                hammerSwing.setDuration(800);
                hammerSwing.setRepeatCount(1);
                hammerSwing.setRepeatMode(Animation.REVERSE);
                hammerSwing.setInterpolator(new AccelerateDecelerateInterpolator());
                hammerIcon.startAnimation(hammerSwing);
            }

            // Wrench animation - rotating motion
            if (wrenchIcon != null) {
                RotateAnimation wrenchRotate = new RotateAnimation(
                        0f, 360f,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, 0.5f
                );
                wrenchRotate.setDuration(1200);
                wrenchRotate.setInterpolator(new AccelerateDecelerateInterpolator());
                wrenchIcon.startAnimation(wrenchRotate);
            }

            // Construction icon pulse
            if (constructionIcon != null) {
                ObjectAnimator pulseScaleX = ObjectAnimator.ofFloat(constructionIcon, "scaleX", 1f, 1.1f, 1f);
                ObjectAnimator pulseScaleY = ObjectAnimator.ofFloat(constructionIcon, "scaleY", 1f, 1.1f, 1f);

                AnimatorSet pulseAnim = new AnimatorSet();
                pulseAnim.playTogether(pulseScaleX, pulseScaleY);
                pulseAnim.setDuration(600);
                pulseAnim.start();
            }
        } catch (Exception e) {
            Log.e("WorkInProgress", "Error animating construction elements: " + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (animationHandler != null && animationRunnable != null) {
            animationHandler.removeCallbacks(animationRunnable);
        }
        if (backendCheckHandler != null && backendCheckRunnable != null) {
            backendCheckHandler.removeCallbacks(backendCheckRunnable);
        }
    }
    
    @Override
    @SuppressWarnings("MissingSuperCall")
    public void onBackPressed() {
        // Prevent manual back navigation - only allow automatic return when service is restored
        android.widget.Toast.makeText(this, "Please wait for service restoration", android.widget.Toast.LENGTH_SHORT).show();
        // Intentionally not calling super to prevent back navigation
    }
}
