package com.example.gibsi;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

public class SettingsActivity extends AppCompatActivity {
    private TextView tokenStatusText;
    private TextView tokenValueText;
    private Button clearTokenButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        
        // Initialize views
        tokenStatusText = findViewById(R.id.token_status_text);
        tokenValueText = findViewById(R.id.token_value_text);
        clearTokenButton = findViewById(R.id.clear_token_button);
        
        // Update UI with current token status
        updateTokenDisplay();
        
        // Set up clear token button
        clearTokenButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AuthTokenManager.clearAuthToken(SettingsActivity.this);
                updateTokenDisplay();
            }
        });
    }
    
    private void updateTokenDisplay() {
        String authToken = AuthTokenManager.getAuthToken(this);
        
        if (authToken != null && !authToken.isEmpty()) {
            tokenStatusText.setText("Status: ✅ Stored");
            tokenStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark, null));
            tokenValueText.setText("Token: " + authToken.substring(0, Math.min(20, authToken.length())) + "...");
            tokenValueText.setVisibility(View.VISIBLE);
        } else {
            tokenStatusText.setText("No token stored");
            tokenStatusText.setTextColor(getResources().getColor(android.R.color.holo_red_dark, null));
            tokenValueText.setVisibility(View.GONE);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        updateTokenDisplay();
    }
}

