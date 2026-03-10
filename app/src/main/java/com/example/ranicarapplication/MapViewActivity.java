package com.example.ranicarapplication;

import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Full-screen interactive route viewer using Leaflet.js on OpenStreetMap tiles.
 * Accepts extras:
 *   - "waypointsJson" : String — JSON array [[lat,lng],...] of GPS waypoints
 *   - "startAddress"  : String — human-readable start address (for popup)
 *   - "endAddress"    : String — human-readable end address (for popup)
 */
public class MapViewActivity extends AppCompatActivity {

    public static final String EXTRA_WAYPOINTS_JSON = "waypointsJson";
    public static final String EXTRA_START_ADDRESS  = "startAddress";
    public static final String EXTRA_END_ADDRESS    = "endAddress";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WebView webView = new WebView(this);
        setContentView(webView);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Route Map");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        webView.setWebViewClient(new WebViewClient());

        String waypointsJson = getIntent().getStringExtra(EXTRA_WAYPOINTS_JSON);
        String startAddress  = getIntent().getStringExtra(EXTRA_START_ADDRESS);
        String endAddress    = getIntent().getStringExtra(EXTRA_END_ADDRESS);

        if (startAddress == null) startAddress = "Start";
        if (endAddress   == null) endAddress   = "End";

        webView.loadDataWithBaseURL(null,
                buildHtml(waypointsJson, startAddress, endAddress),
                "text/html", "UTF-8", null);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    // ── HTML builder ──────────────────────────────────────────────────────────

    private String buildHtml(String waypointsJson, String startAddr, String endAddr) {
        // Escape for JS string literals
        String safeStart = escapeJs(startAddr);
        String safeEnd   = escapeJs(endAddr);
        String coords    = (waypointsJson != null && !waypointsJson.isEmpty())
                ? waypointsJson : "[]";

        return "<!DOCTYPE html><html><head>" +
                "<meta name='viewport' content='width=device-width, initial-scale=1.0'>" +
                "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>" +
                "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>" +
                "<style>html,body,#map{margin:0;padding:0;height:100%;width:100%;}</style>" +
                "</head><body>" +
                "<div id='map'></div>" +
                "<script>" +
                "var coords = " + coords + ";" +
                "var map = L.map('map');" +
                "L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {" +
                "  attribution: '&copy; OpenStreetMap contributors'," +
                "  maxZoom: 19" +
                "}).addTo(map);" +
                "if (coords.length >= 2) {" +
                "  var poly = L.polyline(coords, {color:'#0066CC', weight:5}).addTo(map);" +
                "  var start = coords[0];" +
                "  var end   = coords[coords.length - 1];" +
                "  L.marker(start).addTo(map).bindPopup('" + safeStart + "').openPopup();" +
                "  L.marker(end).addTo(map).bindPopup('" + safeEnd + "');" +
                "  map.fitBounds(poly.getBounds(), {padding:[20,20]});" +
                "} else if (coords.length === 1) {" +
                "  map.setView(coords[0], 15);" +
                "  L.marker(coords[0]).addTo(map).bindPopup('" + safeStart + "').openPopup();" +
                "} else {" +
                "  map.setView([0,0], 2);" +
                "}" +
                "</script></body></html>";
    }

    private static String escapeJs(String s) {
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "");
    }
}
