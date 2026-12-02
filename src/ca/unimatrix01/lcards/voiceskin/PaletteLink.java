// SPDX-License-Identifier: Apache-2.0
package ca.unimatrix01.lcards.voiceskin;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import me.jxl.kiosk.plugins.PluginHost;

/**
 * The dashboard's colours, from LCARdS. The dashboard on this kiosk writes its
 * resolved palette (theme, token overrides, the alert mode on screen) into its
 * LCARdS device record; this reads it with lcards/palette/get by the LCARdS
 * device name and reads it again when an lcards_event palette_changed names
 * that device (through lcards/subscribe, which any signed-in user may open).
 *
 * The device name is the "LCARdS device name" setting, or Kiosk Satellite's own
 * device name when that is empty. Without the LCARdS integration, a name or a
 * stored palette the skin draws LCARdS's defaults.
 *
 * Active only while the skin is picked, so the plugin holds no Home Assistant
 * subscription while another skin draws the turn. Plugin worker thread; the
 * view reads SkinState.palette.
 *
 * Failures are retried while active (RETRY_MS, the last step repeating): the
 * plugin can start before Kiosk Satellite reaches Home Assistant (an app
 * restart during a network outage), and a subscription that never opened gets
 * no "resubscribed" event. A failed read keeps the colours it has; only an
 * answer without a stored palette means the defaults, and is not retried.
 */
final class PaletteLink {
    static final String KEY = "lcards";
    static final String[] ROLES = {"structure", "structure2", "dark", "emphasis", "data", "data2", "text", "alert"};

    private final SkinState state;
    private PluginHost host;
    private int generation;
    private boolean active;
    private boolean subscribed;
    /** The "LCARdS device name" setting; empty: the kiosk's own name. */
    private String setting = "";
    /** The name the palette is read by, once known. */
    private String name;
    /** Delays between retries after a failure; the last one repeats. Tests shorten it. */
    static long[] RETRY_MS = {5_000, 15_000, 30_000, 60_000};
    private int failures;
    private ScheduledFuture<?> retry;
    private ScheduledExecutorService timer;

    PaletteLink(SkinState state) {
        this.state = state;
    }

    synchronized void attach(PluginHost host) {
        this.host = host;
        generation++;
    }

    /** The setting changed: read again by the new name. */
    synchronized void configure(String deviceName) {
        String next = deviceName == null ? "" : deviceName.trim();
        if (next.equals(setting)) return;
        setting = next;
        name = null;
        if (active) resolveName();
    }

    /** Follow the palette while the skin is picked. */
    synchronized void setActive(boolean on) {
        if (host == null || on == active) return;
        active = on;
        if (on) {
            subscribe();
            resolveName();
        } else {
            subscribed = false;
            cancelRetry();
            try {
                host.haUnsubscribe(KEY);
            } catch (UnsupportedOperationException olderHost) {
                // Nothing was subscribed.
            }
        }
    }

    /** Events for this link; returns whether it was one. */
    synchronized boolean onEvent(String event, Map<String, Object> payload) {
        if (!("ks.ha.subscription." + KEY).equals(event)) return false;
        if (host == null || !active) return true;
        Object type = payload.get("type");
        if ("event".equals(type)) {
            Object data = payload.get("event");
            if (data instanceof Map && "palette_changed".equals(((Map<?, ?>) data).get("action")) && sameName(((Map<?, ?>) data).get("device_name"))) fetch();
        } else if ("resubscribed".equals(type)) {
            fetch(); // events may have been missed while the connection was down
        } else if ("ended".equals(type)) {
            subscribed = false;
            subscribe();
            fetch();
        }
        return true;
    }

    /** No host calls: the host is revoked before stop(). */
    synchronized void stop() {
        host = null;
        generation++;
        active = subscribed = false;
        name = null;
        cancelRetry();
        if (timer != null) timer.shutdownNow();
        timer = null;
    }

    /** Try again later what failed: the subscription, the name, the palette. */
    private void scheduleRetry() {
        if (host == null || !active || (retry != null && !retry.isDone())) return;
        if (timer == null) {
            timer = Executors.newSingleThreadScheduledExecutor((Runnable r) -> {
                Thread t = new Thread(r, "lcards-palette-retry");
                t.setDaemon(true);
                return t;
            });
        }
        long delay = RETRY_MS[Math.min(failures, RETRY_MS.length - 1)];
        failures++;
        int current = generation;
        retry = timer.schedule(() -> {
            synchronized (PaletteLink.this) {
                retry = null;
                if (current != generation || host == null || !active) return;
                subscribe();
                if (name == null && setting.isEmpty()) resolveName();
                else fetch();
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private void cancelRetry() {
        if (retry != null) retry.cancel(false);
        retry = null;
        failures = 0;
    }

    synchronized String name() { return name; }

    private boolean sameName(Object other) {
        return name != null && other instanceof String && ((String) other).trim().toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT));
    }

    private void subscribe() {
        if (subscribed) return;
        int current = generation;
        try {
            host.haSubscribe(KEY, Collections.<String, Object>singletonMap("type", "lcards/subscribe"), (ok, data, error) -> {
                synchronized (PaletteLink.this) {
                    if (current != generation) return;
                    if (!ok) {
                        subscribed = false;
                        log("LCARdS events unavailable (" + error + "): trying again");
                        scheduleRetry();
                    }
                }
            });
            subscribed = true;
        } catch (UnsupportedOperationException | IllegalArgumentException noHomeAssistant) {
            log("Home Assistant access unavailable: LCARdS default colours");
        }
    }

    private void resolveName() {
        if (!setting.isEmpty()) {
            name = setting;
            fetch();
            return;
        }
        int current = generation;
        try {
            host.executeCommand("getDeviceInfo", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
                synchronized (PaletteLink.this) {
                    if (current != generation || !active || !setting.isEmpty()) return;
                    if (!ok) {
                        log("Kiosk name not read (" + error + "): trying again");
                        scheduleRetry();
                        return;
                    }
                    Object kiosk = data instanceof Map ? ((Map<?, ?>) data).get("name") : null;
                    name = kiosk instanceof String && !((String) kiosk).trim().isEmpty() ? ((String) kiosk).trim() : null;
                    fetch();
                }
            });
        } catch (UnsupportedOperationException olderHost) {
            name = null;
            fetch();
        }
    }

    private void fetch() {
        if (name == null) {
            apply(null);
            return;
        }
        int current = generation;
        String asked = name;
        Map<String, Object> message = new HashMap<>();
        message.put("type", "lcards/palette/get");
        message.put("device_name", asked);
        try {
            host.haCall(message, (ok, data, error) -> {
                synchronized (PaletteLink.this) {
                    if (current != generation || !asked.equals(name)) return;
                    if (!ok) {
                        // Keep the colours drawn now; Home Assistant may be out of reach for a while.
                        log("LCARdS palette not read (" + error + "): trying again");
                        scheduleRetry();
                        return;
                    }
                    failures = 0;
                    apply(parse(data));
                }
            });
        } catch (UnsupportedOperationException noHomeAssistant) {
            apply(null);
        }
    }

    private void apply(Palette palette) {
        Palette next = palette != null ? palette : Palette.DEFAULT;
        if (next.equals(state.palette)) return;
        state.palette = next;
        state.changed();
    }

    private void log(String message) {
        if (host != null) host.log(message);
    }

    /** The palette in an lcards/palette/get result; null without one. Missing roles take the defaults. */
    static Palette parse(Object result) {
        if (!(result instanceof Map)) return null;
        Object palette = ((Map<?, ?>) result).get("palette");
        Object colors = palette instanceof Map ? ((Map<?, ?>) palette).get("colors") : null;
        if (!(colors instanceof Map)) return null;
        Palette d = Palette.DEFAULT;
        int[] base = {d.structure, d.structure2, d.dark, d.emphasis, d.data, d.data2, d.text, d.alert};
        int[] out = base.clone();
        boolean any = false;
        for (int i = 0; i < ROLES.length; i++) {
            Integer c = hex(((Map<?, ?>) colors).get(ROLES[i]));
            if (c != null) {
                out[i] = c;
                any = true;
            }
        }
        return any ? new Palette(out[0], out[1], out[2], out[3], out[4], out[5], out[6], out[7]) : null;
    }

    /** #rrggbb to an opaque colour int, or null. */
    static Integer hex(Object value) {
        if (!(value instanceof String)) return null;
        String s = ((String) value).trim();
        if (s.length() != 7 || s.charAt(0) != '#') return null;
        try {
            return (int) (Long.parseLong(s.substring(1), 16) | 0xFF000000L);
        } catch (NumberFormatException notHex) {
            return null;
        }
    }
}
