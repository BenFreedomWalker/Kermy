package com.benfreedomwalker.kermy;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FaviconFetcher {
    private static final String AGENT = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36";

    private static final class Candidate {
        final String url;
        final int declaredSize;
        Candidate(String url, int size) { this.url = url; this.declaredSize = size; }
    }

    private FaviconFetcher() {}

    public static Bitmap fetch(String pageAddress) {
        try {
            URL page = new URL(pageAddress);
            if (!"http".equalsIgnoreCase(page.getProtocol()) && !"https".equalsIgnoreCase(page.getProtocol())) return null;
            ArrayList<Candidate> candidates = new ArrayList<Candidate>();
            HttpURLConnection pageConnection = null;
            try {
                pageConnection = (HttpURLConnection) page.openConnection();
                pageConnection.setConnectTimeout(10000);
                pageConnection.setReadTimeout(10000);
                pageConnection.setInstanceFollowRedirects(true);
                pageConnection.setRequestProperty("User-Agent", AGENT);
                pageConnection.setRequestProperty("Accept", "text/html,application/xhtml+xml");
                InputStream in = pageConnection.getInputStream();
                ByteArrayOutputStream html = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count, total = 0;
                while ((count = in.read(buffer)) != -1 && total < 1024 * 1024) {
                    int take = Math.min(count, 1024 * 1024 - total);
                    html.write(buffer, 0, take);
                    total += take;
                }
                in.close();
                String source = new String(html.toByteArray(), "UTF-8");
                Matcher tags = Pattern.compile("(?is)<link\\b[^>]*>").matcher(source);
                while (tags.find()) {
                    String tag = tags.group();
                    String rel = attribute(tag, "rel").toLowerCase(java.util.Locale.US);
                    String href = attribute(tag, "href");
                    if (href.isEmpty() || !(rel.contains("icon"))) continue;
                    String sizes = attribute(tag, "sizes");
                    int size = 0;
                    Matcher dimension = Pattern.compile("(\\d+)x(\\d+)", Pattern.CASE_INSENSITIVE).matcher(sizes);
                    while (dimension.find()) {
                        try {
                            int w = Integer.parseInt(dimension.group(1));
                            int h = Integer.parseInt(dimension.group(2));
                            size = Math.max(size, Math.max(w, h));
                        } catch (Exception ignored) {}
                    }
                    add(candidates, new URL(page, decodeHtml(href)).toString(), size);
                }
            } catch (Exception ignored) {
            } finally {
                if (pageConnection != null) pageConnection.disconnect();
            }

            URL base = new URL(page.getProtocol(), page.getHost(), page.getPort(), "/");
            add(candidates, new URL(base, "apple-touch-icon.png").toString(), 180);
            add(candidates, new URL(base, "apple-touch-icon-precomposed.png").toString(), 180);
            add(candidates, new URL(base, "favicon.ico").toString(), 0);
            add(candidates, "https://www.google.com/s2/favicons?domain_url=" +
                java.net.URLEncoder.encode(page.toString(), "UTF-8") + "&sz=256", 256);

            Collections.sort(candidates, new Comparator<Candidate>() {
                @Override public int compare(Candidate a, Candidate b) {
                    return b.declaredSize - a.declaredSize;
                }
            });

            Bitmap best = null;
            long bestPixels = 0;
            for (Candidate candidate : candidates) {
                Bitmap bitmap = download(candidate.url);
                if (bitmap == null) continue;
                long pixels = (long) bitmap.getWidth() * (long) bitmap.getHeight();
                if (pixels > bestPixels) {
                    if (best != null && !best.isRecycled()) best.recycle();
                    best = bitmap;
                    bestPixels = pixels;
                    if (pixels >= 512L * 512L) break;
                } else {
                    bitmap.recycle();
                }
            }
            return best;
        } catch (Exception e) {
            return null;
        }
    }

    private static void add(ArrayList<Candidate> list, String url, int size) {
        if (url == null || url.trim().isEmpty()) return;
        for (Candidate item : list) if (item.url.equals(url)) return;
        list.add(new Candidate(url, size));
    }

    private static String attribute(String tag, String name) {
        Matcher matcher = Pattern.compile("(?is)\\b" + name + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").matcher(tag);
        if (!matcher.find()) return "";
        for (int i = 1; i <= 3; i++) if (matcher.group(i) != null) return matcher.group(i);
        return "";
    }

    private static String decodeHtml(String value) {
        return value.replace("&amp;", "&").replace("&#38;", "&").replace("&quot;", "\"").replace("&#39;", "'");
    }

    private static Bitmap download(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(9000);
            connection.setReadTimeout(9000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", AGENT);
            connection.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/svg+xml,image/*,*/*;q=0.8");
            InputStream in = connection.getInputStream();
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            in.close();
            return bitmap;
        } catch (Exception e) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
