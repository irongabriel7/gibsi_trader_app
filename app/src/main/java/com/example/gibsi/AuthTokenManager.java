package com.example.gibsi;

import android.content.Context;
import android.content.SharedPreferences;

public class AuthTokenManager {
    private static final String PREF_NAME = "GIBSI_PREFS";
    private static final String KEY_AUTH_TOKEN = "AUTH_TOKEN";
    
    private static SharedPreferences getSharedPreferences(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }
    
    public static void storeAuthToken(Context context, String token) {
        SharedPreferences.Editor editor = getSharedPreferences(context).edit();
        editor.putString(KEY_AUTH_TOKEN, token);
        editor.apply();
    }
    
    public static String getAuthToken(Context context) {
        return getSharedPreferences(context).getString(KEY_AUTH_TOKEN, null);
    }
    
    public static void clearAuthToken(Context context) {
        SharedPreferences.Editor editor = getSharedPreferences(context).edit();
        editor.remove(KEY_AUTH_TOKEN);
        editor.apply();
    }
    
    public static boolean hasAuthToken(Context context) {
        return getAuthToken(context) != null;
    }
}

