package com.roamroots.app.map;

import android.content.Context;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;

import java.io.File;

/** Cấu hình osmdroid. PHẢI gọi trước khi tạo MapView đầu tiên (RoamApp.onCreate). */
public final class OsmConfig {
    private OsmConfig() { }

    public static void init(Context context) {
        IConfigurationProvider config = Configuration.getInstance();
        config.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE));
        config.setUserAgentValue(context.getPackageName());
        File base = new File(context.getCacheDir(), "osmdroid");
        config.setOsmdroidBasePath(base);
        config.setOsmdroidTileCache(new File(base, "tiles"));
    }
}
