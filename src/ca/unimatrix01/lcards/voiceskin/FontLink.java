// SPDX-License-Identifier: Apache-2.0
// The download into plugin storage (a .partial file, a size cap, then a rename) follows StorageDemo in
// jxlarrea/kiosk-satellite-plugins (Apache-2.0).
package ca.unimatrix01.lcards.voiceskin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import me.jxl.kiosk.plugins.PluginHost;

/**
 * The skin's font, from LCARdS. The Font setting is a picker this fills with the fonts
 * LCARdS has for native apps (lcards/fonts/native: the user's own fonts, the
 * bring-your-own fonts they set up, and the fonts LCARdS ships, TTF or OTF only), with
 * Antonio, built in, first. The chosen font's files download from Home Assistant into
 * the plugin's storage (kept by file and modification time, so a font loads offline
 * once it has been there) and become the regular and medium typefaces. Its size from
 * the LCARdS Fonts tab scales the text. Anything that fails keeps Antonio.
 *
 * Like the palette link it talks to Home Assistant only while the skin is picked: the
 * list is read then, when LCARdS says the fonts changed (lcards_event fonts_changed,
 * through the palette link's subscription), and on Refresh in the settings (any time:
 * the person asked). Kiosk Satellite keeps the last list for the settings page.
 * Plugin worker thread; downloads on a thread of their own.
 */
final class FontLink {
    static final String SETTING = "font";
    static final String ANTONIO = "antonio";
    /** Larger font files are refused (as LCARdS's upload). */
    static final long MAX_BYTES = 10L * 1024 * 1024;

    interface Fetcher { InputStream open(String url) throws IOException; }

    /** A font file to a typeface (an android.graphics.Typeface; Object so the tests run on a plain JVM). */
    interface Loader { Object load(File file); }

    /** Where the chosen typefaces go: the regular one, the medium one, the text scale. */
    interface Sink { void apply(Object regular, Object medium, float scale); }

    private final SkinState state;
    Fetcher fetcher = FontLink::httpGet;
    Loader loader;
    Sink sink;
    private PluginHost host;
    private int generation;
    private String chosen = "";
    /** The last lcards/fonts/native list; null until it arrives. */
    private List<Map<?, ?>> fonts;
    /** What the sink holds now: a font key, or ANTONIO. */
    private String applied = ANTONIO;
    private ExecutorService worker;
    private boolean active;

    FontLink(SkinState state) {
        this.state = state;
    }

    synchronized void attach(PluginHost host) {
        this.host = host;
        generation++;
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor((Runnable r) -> {
                Thread t = new Thread(r, "lcards-font");
                t.setDaemon(true);
                return t;
            });
        }
    }

    /** Follow the fonts while the skin is picked. */
    synchronized void setActive(boolean on) {
        if (host == null || on == active) return;
        active = on;
        if (on) refresh(null);
    }

    /** The Font setting: a font key, or empty / "antonio" for the built-in Antonio. */
    synchronized void configure(String font) {
        String next = font == null ? "" : font.trim();
        if (next.equals(chosen)) return;
        chosen = next;
        apply();
    }

    /** An lcards_event (or a resubscribe) from the palette link's subscription. */
    synchronized void onLcardsEvent(Map<String, Object> payload) {
        if (host == null || !active) return;
        Object type = payload.get("type");
        Object data = payload.get("event");
        boolean changed = "event".equals(type) && data instanceof Map && "fonts_changed".equals(((Map<?, ?>) data).get("action"));
        if (changed || "resubscribed".equals(type)) refresh(null);
    }

    /** Refresh pressed on the Font setting; returns whether the event was that. */
    synchronized boolean onEvent(String event, Map<String, Object> payload) {
        if (!"settings.choices".equals(event) || !SETTING.equals(payload.get("key"))) return false;
        Object run = payload.get("run");
        refresh(run instanceof String ? (String) run : null);
        return true;
    }

    /** No host calls: the host is revoked before stop(). */
    synchronized void stop() {
        host = null;
        generation++;
        active = false;
        fonts = null;
        applied = ANTONIO;
        if (worker != null) worker.shutdownNow();
        worker = null;
    }

    /** Read the font list, publish it as the setting's choices, then load the chosen font. */
    private void refresh(String run) {
        if (host == null) return;
        int current = generation;
        Map<String, Object> message = Collections.<String, Object>singletonMap("type", "lcards/fonts/native");
        try {
            host.haCall(message, (ok, data, error) -> {
                synchronized (FontLink.this) {
                    if (current != generation || host == null) return;
                    if (!ok) {
                        log("LCARdS fonts not read (" + error + ")");
                        report(run, "error", String.valueOf(error).startsWith("unknown_command")
                            ? "This needs LCARdS 2026.12 or later in Home Assistant."
                            : "LCARdS fonts could not be read: " + error);
                        if (fonts == null) publish(Collections.<Map<?, ?>>emptyList());
                        return;
                    }
                    fonts = list(data);
                    publish(fonts);
                    report(run, "success", fonts.isEmpty() ? "LCARdS has no fonts for apps yet: add a TTF or OTF in LCARdS Config > Fonts." : "Found " + fonts.size() + " fonts.");
                    applied = null; // a font's files may have changed
                    apply();
                }
            });
        } catch (UnsupportedOperationException noHomeAssistant) {
            publish(Collections.<Map<?, ?>>emptyList());
            report(run, "error", "Home Assistant access is unavailable on this Kiosk Satellite.");
        }
    }

    /** The fonts in an lcards/fonts/native result. */
    static List<Map<?, ?>> list(Object data) {
        List<Map<?, ?>> out = new ArrayList<>();
        Object fonts = data instanceof Map ? ((Map<?, ?>) data).get("fonts") : null;
        if (fonts instanceof List) for (Object f : (List<?>) fonts) if (f instanceof Map && ((Map<?, ?>) f).get("key") instanceof String) out.add((Map<?, ?>) f);
        return out;
    }

    /** The setting's choices: Antonio first, then each font under its group. */
    static List<Map<String, Object>> choices(List<Map<?, ?>> fonts) {
        List<Map<String, Object>> out = new ArrayList<>();
        out.add(choice(ANTONIO, "Antonio", "Built in"));
        for (Map<?, ?> f : fonts) {
            String key = (String) f.get("key");
            Object name = f.get("name");
            Object group = f.get("group");
            out.add(choice(key, name instanceof String ? (String) name : key, group instanceof String ? (String) group : "LCARdS"));
        }
        return out;
    }

    private static Map<String, Object> choice(String id, String label, String group) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("id", id);
        c.put("label", label.length() > 80 ? label.substring(0, 80) : label);
        c.put("group", group);
        return c;
    }

    private void publish(List<Map<?, ?>> list) {
        try {
            host.setSettingChoices(SETTING, choices(list));
        } catch (UnsupportedOperationException olderHost) {
            // The setting stays a plain field on Kiosk Satellite releases without choices.
        }
    }

    private void report(String run, String result, String message) {
        if (run == null || host == null) return;
        try {
            host.setupResult(run, result, message);
        } catch (UnsupportedOperationException olderHost) {
            // No runs without choices.
        }
    }

    /** Draw with the chosen font, once the list says where its files are. */
    private void apply() {
        if (host == null || !active) return;
        String want = chosen.isEmpty() || ANTONIO.equalsIgnoreCase(chosen) ? ANTONIO : chosen;
        if (want.equals(applied)) return;
        if (ANTONIO.equals(want)) {
            useAntonio();
            return;
        }
        if (fonts == null) return; // the list is on its way; apply() runs again when it arrives
        Map<?, ?> font = null;
        for (Map<?, ?> f : fonts) if (want.equals(f.get("key"))) font = f;
        if (font == null) {
            log("Font " + want + " is not in LCARdS (or has no TTF or OTF file): Antonio");
            useAntonio();
            return;
        }
        Map<?, ?> picked = font;
        int current = generation;
        try {
            host.executeCommand("getDashboardState", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
                synchronized (FontLink.this) {
                    if (current != generation || host == null) return;
                    Object base = ok && data instanceof Map ? ((Map<?, ?>) data).get("homeAssistantUrl") : null;
                    if (!(base instanceof String) || ((String) base).isEmpty()) {
                        log("Home Assistant's address unknown (" + error + "): Antonio");
                        useAntonio();
                        return;
                    }
                    File dir = folder();
                    if (dir == null || worker == null) {
                        useAntonio();
                        return;
                    }
                    String root = ((String) base).replaceAll("/+$", "");
                    worker.execute(() -> load(picked, root, dir, current));
                }
            });
        } catch (UnsupportedOperationException olderHost) {
            log("Kiosk Satellite can't say Home Assistant's address: Antonio");
            useAntonio();
        }
    }

    private File folder() {
        try {
            File dir = new File(host.dataDirectory(), "fonts");
            if (!dir.isDirectory() && !dir.mkdirs()) {
                log("Font folder not made: Antonio");
                return null;
            }
            return dir;
        } catch (UnsupportedOperationException olderHost) {
            log("Plugin storage is unavailable: Antonio");
            return null;
        }
    }

    /** Download (or reuse) the font's files and load its typefaces. Font thread. */
    private void load(Map<?, ?> font, String root, File dir, int current) {
        String key = (String) font.get("key");
        Map<?, ?> regular = face(font, 400, false);
        Map<?, ?> medium = face(font, 500, true);
        Set<String> keep = new HashSet<>();
        try {
            File regularFile = fetch(root, dir, key, regular, keep);
            File mediumFile = medium == regular ? regularFile : fetch(root, dir, key, medium, keep);
            Object r = loader.load(regularFile);
            Object m = mediumFile == regularFile ? r : loader.load(mediumFile);
            if (r == null) throw new IOException("Android could not read " + regularFile.getName());
            Object size = font.get("size_adjust");
            float scale = size instanceof Number && ((Number) size).floatValue() > 0 ? ((Number) size).floatValue() / 100f : 1f;
            synchronized (this) {
                if (current != generation || !key.equals(chosen)) return;
                if (sink != null) sink.apply(r, m != null ? m : r, scale);
                applied = key;
                state.changed();
                log("Font " + key + " loaded" + (mediumFile == regularFile ? "" : " with its bold face"));
            }
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) if (!keep.contains(f.getName())) f.delete();
        } catch (Throwable error) {
            // Throwable, not just IOException and RuntimeException: an Error (an
            // OutOfMemoryError from Typeface.createFromFile on a large font) would end this
            // thread uncaught and take Kiosk Satellite down with it. Antonio instead, as the
            // draw path does. (The Kiosk Satellite maintainer's review, 2026-12-04.)
            synchronized (this) {
                if (current != generation) return;
                log("Font " + key + " not loaded (" + error + "): Antonio");
                useAntonio();
            }
        }
    }

    /**
     * The normal face nearest the weight: for medium, at least 500 when the font has one,
     * else the regular face.
     */
    static Map<?, ?> face(Map<?, ?> font, int weight, boolean medium) {
        Object faces = font.get("faces");
        Map<?, ?> best = null;
        int bestScore = Integer.MAX_VALUE;
        if (faces instanceof List) for (Object o : (List<?>) faces) {
            if (!(o instanceof Map) || !(((Map<?, ?>) o).get("url") instanceof String)) continue;
            Map<?, ?> f = (Map<?, ?>) o;
            int w = f.get("weight") instanceof Number ? ((Number) f.get("weight")).intValue() : 400;
            boolean italic = "italic".equals(f.get("style"));
            if (medium && w < 500) continue;
            int score = Math.abs(w - weight) + (italic ? 1000 : 0);
            if (score < bestScore) { best = f; bestScore = score; }
        }
        return best == null && medium ? face(font, 400, false) : best;
    }

    /** The local copy of one face, downloaded once per file and modification time. */
    private File fetch(String root, File dir, String key, Map<?, ?> face, Set<String> keep) throws IOException {
        if (face == null) throw new IOException("no TTF or OTF file");
        String url = (String) face.get("url");
        File target = new File(dir, localName(key, url));
        keep.add(target.getName());
        if (target.isFile() && target.length() > 0) return target;
        File partial = new File(dir, target.getName() + ".partial");
        long total = 0;
        try (InputStream in = fetcher.open(url.startsWith("http") ? url : root + url); OutputStream out = new FileOutputStream(partial)) {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = in.read(buffer)) >= 0) {
                total += count;
                if (total > MAX_BYTES) throw new IOException("larger than 10 MB");
                out.write(buffer, 0, count);
            }
        } catch (IOException error) {
            partial.delete();
            throw error;
        }
        if (total == 0 || !partial.renameTo(target)) {
            partial.delete();
            throw new IOException(total == 0 ? "empty file" : "could not save it");
        }
        return target;
    }

    /** A safe local file name for a face: the key and a hash of its URL (which carries the file's mtime). */
    static String localName(String key, String url) {
        String path = url.split("\\?")[0];
        String ext = path.toLowerCase(Locale.ROOT).endsWith(".otf") ? ".otf" : ".ttf";
        return key.replaceAll("[^A-Za-z0-9_]", "_") + "-" + Integer.toHexString(url.hashCode()) + ext;
    }

    private void useAntonio() {
        applied = ANTONIO;
        if (sink != null) sink.apply(null, null, 1f);
        state.changed();
    }

    private static InputStream httpGet(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(30_000);
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw new IOException("HTTP " + code);
        }
        return c.getInputStream();
    }

    private void log(String message) {
        if (host != null) host.log(message);
    }
}
