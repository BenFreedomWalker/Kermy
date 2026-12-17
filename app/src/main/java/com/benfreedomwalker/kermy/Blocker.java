package com.benfreedomwalker.kermy;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class Blocker {
    private static volatile Set<String> domains = Collections.emptySet();
    private Blocker() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("kermy_apps", Context.MODE_PRIVATE); }

    private static void load(Context c) {
        String raw = prefs(c).getString("blocked_domains", "");
        HashSet<String> set = new HashSet<String>();
        String[] lines = raw.split("\\n");
        for (String line : lines) if (!line.isEmpty()) set.add(line);
        domains = set;
    }

    public static boolean isBlocked(Context c, String host) {
        if (host == null || host.length() == 0) return false;
        if (domains.isEmpty()) load(c.getApplicationContext());
        String h = host.toLowerCase(Locale.US);
        while (h.length() > 0) {
            if (domains.contains(h)) return true;
            int dot = h.indexOf('.');
            if (dot < 0) break;
            h = h.substring(dot + 1);
        }
        return false;
    }

    public static void update(final Context context, final Runnable done) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                HashSet<String> result = new HashSet<String>();
                String[] sources = new String[] {
                    "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                    "https://raw.githubusercontent.com/AdAway/adaway.github.io/master/hosts.txt"
                };
                for (String source : sources) {
                    HttpURLConnection connection = null;
                    try {
                        connection = (HttpURLConnection)new URL(source).openConnection();
                        connection.setConnectTimeout(15000);
                        connection.setReadTimeout(20000);
                        connection.setRequestProperty("User-Agent", "Kermy/1.0");
                        InputStream stream = connection.getInputStream();
                        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
                        String line;
                        while ((line = reader.readLine()) != null) {
                            line = line.trim();
                            if (line.length() == 0 || line.startsWith("#")) continue;
                            int comment = line.indexOf('#');
                            if (comment >= 0) line = line.substring(0, comment).trim();
                            String[] parts = line.split("\\s+");
                            String candidate = parts.length > 1 ? parts[parts.length - 1] : parts[0];
                            candidate = candidate.toLowerCase(Locale.US);
                            if (candidate.equals("localhost") || candidate.indexOf('.') < 0 ||
                                candidate.indexOf(':') >= 0 || candidate.equals("0.0.0.0") ||
                                candidate.matches("[0-9.]+")) continue;
                            if (candidate.matches("[a-z0-9.-]+") && !candidate.startsWith(".") && !candidate.endsWith(".")) result.add(candidate);
                        }
                        reader.close();
                    } catch (Exception ignored) {
                    } finally {
                        if (connection != null) connection.disconnect();
                    }
                }
                if (!result.isEmpty()) {
                    StringBuilder data = new StringBuilder();
                    for (String domain : result) data.append(domain).append('\n');
                    prefs(app).edit().putString("blocked_domains", data.toString()).apply();
                    domains = result;
                }
                if (done != null) new Handler(Looper.getMainLooper()).post(done);
            }
        }, "Kermy-Blocklist").start();
    }
}
