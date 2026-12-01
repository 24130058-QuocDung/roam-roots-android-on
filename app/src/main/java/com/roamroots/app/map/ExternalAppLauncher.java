package com.roamroots.app.map;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Dẫn đường: mở Google Maps bằng Intent (không tự vẽ tuyến, không dùng Directions API). */
public final class ExternalAppLauncher {
    private static final String MAPS_PACKAGE = "com.google.android.apps.maps";

    private ExternalAppLauncher() { }

    public static void navigateTo(Context context, double lat, double lng) {
        Uri nav = Uri.parse("google.navigation:q=" + lat + "," + lng);
        Intent intent = new Intent(Intent.ACTION_VIEW, nav).setPackage(MAPS_PACKAGE);
        if (intent.resolveActivity(context.getPackageManager()) != null) {
            context.startActivity(intent);
            return;
        }
        // Máy không có Google Maps: mở đường dẫn web.
        Uri web = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + lat + "," + lng);
        Intent webIntent = new Intent(Intent.ACTION_VIEW, web);
        if (webIntent.resolveActivity(context.getPackageManager()) != null) {
            context.startActivity(webIntent);
        }
    }
}
