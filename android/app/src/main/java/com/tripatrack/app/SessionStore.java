package com.tripatrack.app;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionStore {
    private static final String PREFS = "tripatrack_session";

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void save(Context context, String token, String email) {
        prefs(context).edit().putString("token", token).putString("email", email).apply();
    }

    public static String token(Context context) {
        return prefs(context).getString("token", null);
    }

    public static void clear(Context context) {
        prefs(context).edit().clear().apply();
    }
}