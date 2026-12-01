package com.roamroots.app.catalog.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.google.gson.Gson;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class AssetCatalogSourceTest {

    static class FakeAssetCatalogSource extends AssetCatalogSource {
        private final Map<String, String> fakeAssets = new HashMap<>();

        public FakeAssetCatalogSource(String assetName, Gson gson) {
            super(null, assetName, gson);
        }

        public void addAsset(String path, String content) {
            fakeAssets.put(path, content);
        }

        @Override
        protected InputStream openAssetStream(String path) throws IOException {
            String content = fakeAssets.get(path);
            if (content != null) {
                return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
            }
            throw new FileNotFoundException("Asset not found: " + path);
        }
    }

    @Test
    public void load_successWithNormalPath() throws IOException {
        Gson gson = new Gson();
        FakeAssetCatalogSource source = new FakeAssetCatalogSource("catalog/places_hcm.json", gson);
        source.addAsset("catalog/places_hcm.json", "{\"version\": 1, \"interests\": [], \"places\": []}");

        CatalogSnapshot snapshot = source.load();
        assertNotNull(snapshot);
        assertEquals(1, snapshot.version);
    }

    @Test
    public void load_stripsLeadingSlash() throws IOException {
        Gson gson = new Gson();
        FakeAssetCatalogSource source = new FakeAssetCatalogSource("/catalog/places_hcm.json", gson);
        source.addAsset("catalog/places_hcm.json", "{\"version\": 1, \"interests\": [], \"places\": []}");

        CatalogSnapshot snapshot = source.load();
        assertNotNull(snapshot);
        assertEquals(1, snapshot.version);
    }

    @Test
    public void load_fallbackToFileNameOnly() throws IOException {
        Gson gson = new Gson();
        FakeAssetCatalogSource source = new FakeAssetCatalogSource("catalog/places_hcm.json", gson);
        source.addAsset("places_hcm.json", "{\"version\": 2, \"interests\": [], \"places\": []}");

        CatalogSnapshot snapshot = source.load();
        assertNotNull(snapshot);
        assertEquals(2, snapshot.version);
    }

    @Test(expected = IOException.class)
    public void load_throwsIOExceptionWhenNotFound() throws IOException {
        Gson gson = new Gson();
        FakeAssetCatalogSource source = new FakeAssetCatalogSource("non_existent.json", gson);
        source.load();
    }
}
