package app.sobrio.launcher;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.StatFs;
import android.provider.CalendarContract.Instances;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.text.format.Time;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reúne los datos de las tarjetas. No tiene servicios ni alarmas: solo trabaja mientras la pantalla
 * de inicio está a la vista y solo para las tarjetas que el usuario tiene puestas.
 */
final class CardFeed {
    interface Listener { void onCardChanged(String type); }

    static final class Place {
        final String label, saved;
        Place(String label, String saved) { this.label = label; this.saved = saved; }
    }
    interface PlacesCallback { void onPlaces(List<Place> places); }

    private static final long MINUTE = 60_000L;
    private static final int DAYS = 7;
    private static CardFeed instance;

    private final Context context;
    private final Config config;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Set<String> active = new HashSet<>();
    private Listener listener;
    private boolean torchRegistered;
    private String torchId;
    private boolean torchSearched;
    private long agendaAt, usageAt, storageAt, weatherTriedAt, weatherShownAt;
    private String weatherCity = "";
    private Locale textLocale = Locale.getDefault();
    private boolean glass;

    final CardData data = new CardData();

    static synchronized CardFeed get(Context context) {
        if (instance == null) instance = new CardFeed(context.getApplicationContext());
        return instance;
    }

    private CardFeed(Context context) {
        this.context = context;
        config = Config.get(context);
    }

    private String str(int id) { return context.getString(id); }
    private String caps(int id) { return caps(str(id)); }

    /** Mayúsculas en el estilo de puntos; solo la inicial en el de cristal. */
    private String caps(String s) {
        if (!glass) return s.toUpperCase(textLocale);
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(textLocale) + s.substring(1);
    }

    // ---- Ciclo ----

    void start(Listener listener, List<Logic.Card> cards, boolean glass) {
        if (glass != this.glass) { // Los textos cambian de forma con el estilo.
            this.glass = glass;
            usageAt = storageAt = weatherShownAt = 0;
            data.battery = -1;
        }
        this.listener = listener;
        active.clear();
        for (Logic.Card card : cards) active.add(card.type);
        labels();
        minute();
        toggles();
        if (active.contains("toggles")) registerTorch();
    }

    void stop() {
        listener = null;
        if (torchRegistered) {
            cameras().unregisterTorchCallback(torchCallback);
            torchRegistered = false;
        }
    }

    /** Una vez por minuto, con el aviso de hora del sistema. */
    void minute() {
        clock();
        music();
        long now = System.currentTimeMillis();
        if (active.contains("agenda") && Math.abs(now - agendaAt) > 5 * MINUTE) agenda();
        if (active.contains("usage") && Math.abs(now - usageAt) > 15 * MINUTE) usage();
        if (active.contains("storage") && Math.abs(now - storageAt) > 30 * MINUTE) storage();
        if (active.contains("weather")) weather(false);
    }

    /** Al volver a inicio: lo que pudo cambiar en otra app. */
    void resumed() {
        agendaAt = 0;
        if (data.usageDays.length == 0) usageAt = 0;
        labels();
        minute();
        toggles();
    }

    private void changed(String type) {
        if (listener != null && active.contains(type)) listener.onCardChanged(type);
    }

    private void labels() {
        textLocale = Locale.getDefault();
        data.batteryTitle = caps(R.string.card_battery);
        data.agendaTitle = caps(R.string.agenda_today);
        data.usageTitle = caps(R.string.card_usage);
        data.storageTitle = caps(R.string.card_storage);
        data.musicTitle = caps(R.string.card_music);
        String name = config.str("user_name");
        data.hello = name.isEmpty() ? str(R.string.hello) : str(R.string.hello) + ", " + name;
        String phrase = config.str("phrase");
        data.phrase = phrase.isEmpty() ? str(R.string.phrase_default) : phrase;
        changed("message");
    }

    // ---- Reloj, batería, música ----

    private void clock() {
        Date now = new Date();
        Calendar today = Calendar.getInstance();
        data.hour = today.get(Calendar.HOUR_OF_DAY);
        data.minute = today.get(Calendar.MINUTE);
        data.shortDate = caps(DateFormat.format("EEE d MMM", now).toString().replace(".", ""));
        month(today);
        data.weekday = DateFormat.format("EEEE", now).toString().toUpperCase(textLocale);
        data.day = DateFormat.format("d MMMM yyyy", now).toString().toUpperCase(textLocale);
        data.time = DateFormat.format(DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm", now).toString();
        // El dibujo solo tiene cifras latinas.
        if (!DotFont.supports(data.time)) data.time = String.format(Locale.ROOT, "%tR", now);
        int hour = data.hour;
        data.greeting = caps(hour < 5 || hour >= 19 ? R.string.good_night
                : hour < 12 ? R.string.good_morning : R.string.good_afternoon);
        changed("clock");
        changed("time");
    }

    private void month(Calendar today) {
        int day = today.get(Calendar.DAY_OF_MONTH), days = today.getActualMaximum(Calendar.DAY_OF_MONTH);
        String title = caps(DateFormat.format("LLLL yyyy", today).toString());
        if (day == data.monthToday && title.equals(data.monthTitle)) return;
        int first = today.getFirstDayOfWeek();
        Calendar one = (Calendar) today.clone();
        one.set(Calendar.DAY_OF_MONTH, 1);
        data.monthOffset = (one.get(Calendar.DAY_OF_WEEK) - first + 7) % 7;
        data.monthDays = days;
        data.monthToday = day;
        data.monthTitle = title;
        String[] letters = new String[7];
        while (one.get(Calendar.DAY_OF_WEEK) != first) one.add(Calendar.DAY_OF_MONTH, 1);
        for (int i = 0; i < 7; i++) {
            letters[i] = DateFormat.format("EEEEE", one).toString().toUpperCase(textLocale);
            one.add(Calendar.DAY_OF_MONTH, 1);
        }
        data.weekLetters = letters;
        changed("calendar");
    }

    void battery(int percent, int status) {
        String state = caps(status == BatteryManager.BATTERY_STATUS_FULL ? R.string.battery_full
                : status == BatteryManager.BATTERY_STATUS_CHARGING ? R.string.battery_charging : R.string.battery_use);
        if (percent == data.battery && state.equals(data.batteryState)) return;
        data.battery = percent;
        data.batteryState = state;
        changed("battery");
    }

    private AudioManager audio() { return (AudioManager) context.getSystemService(Context.AUDIO_SERVICE); }

    void music() {
        boolean playing = audio().isMusicActive();
        if (playing == data.playing) return;
        data.playing = playing;
        changed("music");
    }

    /** El reproductor tarda un momento en reaccionar a los botones. */
    void musicSoon() {
        main.postDelayed(new Runnable() {
            @Override public void run() { music(); }
        }, 700);
    }

    // ---- Accesos rápidos ----

    void toggles() {
        data.wifi = Settings.Global.getInt(context.getContentResolver(), "wifi_on", 0) != 0;
        data.bluetooth = Settings.Global.getInt(context.getContentResolver(), "bluetooth_on", 0) != 0;
        data.rotation = Settings.System.getInt(context.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) != 0;
        LocationManager location = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        boolean on = false;
        try {
            on = location != null && (location.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    || location.isProviderEnabled(LocationManager.NETWORK_PROVIDER));
        } catch (RuntimeException ignored) {
            // Algunas tablets sin GPS no conocen el proveedor.
        }
        data.location = on;
        changed("toggles");
    }

    private CameraManager cameras() { return (CameraManager) context.getSystemService(Context.CAMERA_SERVICE); }

    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String cameraId, boolean enabled) {
            if (!cameraId.equals(torchId) || data.torch == enabled) return;
            data.torch = enabled;
            changed("toggles");
        }
    };

    private void registerTorch() {
        if (torchRegistered || torch() == null) return;
        try {
            cameras().registerTorchCallback(torchCallback, main);
            torchRegistered = true;
        } catch (RuntimeException e) {
            Log.w("Sobrio", "Linterna no disponible", e);
        }
    }

    private String torch() {
        if (torchSearched) return torchId;
        torchSearched = true;
        try {
            for (String id : cameras().getCameraIdList()) {
                Boolean flash = cameras().getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) {
                    torchId = id;
                    break;
                }
            }
        } catch (CameraAccessException | RuntimeException e) {
            Log.w("Sobrio", "Linterna no disponible", e);
        }
        return torchId;
    }

    /** @return false si la tablet no tiene flash. */
    boolean toggleTorch() {
        if (torch() == null) return false;
        try {
            cameras().setTorchMode(torchId, !data.torch);
            return true;
        } catch (CameraAccessException | RuntimeException e) {
            return false;
        }
    }

    // ---- Agenda ----

    boolean canReadCalendar() {
        return context.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    void agenda() {
        agendaAt = System.currentTimeMillis();
        if (!canReadCalendar()) {
            data.events = new ArrayList<>();
            data.agendaHint = str(R.string.agenda_connect);
            changed("agenda");
            return;
        }
        worker.execute(new Runnable() {
            @Override public void run() {
                final List<CardData.Event> events = readEvents();
                main.post(new Runnable() {
                    @Override public void run() {
                        data.events = events;
                        data.agendaHint = str(R.string.agenda_empty);
                        changed("agenda");
                    }
                });
            }
        });
    }

    private List<CardData.Event> readEvents() {
        List<CardData.Event> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        long[] days = dayStarts(1);
        int today = Time.getJulianDay(now, java.util.TimeZone.getDefault().getOffset(now) / 1000);
        Uri.Builder uri = Instances.CONTENT_URI.buildUpon();
        // Un día de margen: los eventos de todo el día se guardan en hora UTC.
        ContentUris.appendId(uri, days[0] - 24 * 60 * MINUTE);
        ContentUris.appendId(uri, days[1] + 24 * 60 * MINUTE);
        String[] columns = {Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END,
                Instances.ALL_DAY, Instances.START_DAY, Instances.END_DAY};
        String pattern = DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm";
        try (Cursor c = context.getContentResolver().query(uri.build(), columns,
                Instances.VISIBLE + "=1", null, Instances.ALL_DAY + " DESC, " + Instances.BEGIN + " ASC")) {
            while (c != null && c.moveToNext() && out.size() < 12) {
                boolean allDay = c.getInt(4) == 1;
                if (c.getInt(5) > today || c.getInt(6) < today || (!allDay && c.getLong(3) <= now)) continue;
                String title = c.getString(1);
                out.add(new CardData.Event(allDay ? str(R.string.all_day) : DateFormat.format(pattern, new Date(c.getLong(2))).toString(),
                        title == null || title.isEmpty() ? str(R.string.untitled) : title,
                        c.getLong(0), c.getLong(2), c.getLong(3)));
            }
        } catch (RuntimeException e) {
            Log.w("Sobrio", "Calendario no disponible", e);
        }
        return out;
    }

    /** Inicio de cada uno de los últimos n días y, al final, el de mañana. */
    private static long[] dayStarts(int n) {
        Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        day.add(Calendar.DAY_OF_MONTH, 1 - n);
        long[] out = new long[n + 1];
        for (int i = 0; i <= n; i++) {
            out[i] = day.getTimeInMillis();
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return out;
    }

    // ---- Tiempo de pantalla ----

    boolean canReadUsage() {
        AppOpsManager ops = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    private void usage() {
        usageAt = System.currentTimeMillis();
        if (!canReadUsage()) {
            data.usageDays = new long[0];
            data.usageHint = str(R.string.usage_connect);
            changed("usage");
            return;
        }
        worker.execute(new Runnable() {
            @Override public void run() {
                final long[] starts = dayStarts(DAYS), bins = new long[DAYS];
                try {
                    readUsage(starts, bins);
                } catch (RuntimeException e) {
                    Log.w("Sobrio", "Uso no disponible", e);
                }
                final String[] letters = new String[DAYS];
                for (int i = 0; i < DAYS; i++) {
                    String name = DateFormat.format("EEEEE", new Date(starts[i])).toString();
                    letters[i] = name.isEmpty() ? "" : name.substring(0, 1).toUpperCase(textLocale);
                }
                main.post(new Runnable() {
                    @Override public void run() {
                        long minutes = bins[DAYS - 1] / MINUTE;
                        data.usageDays = bins;
                        data.dayLetters = letters;
                        data.usageToday = glass ? (minutes >= 60 ? minutes / 60 + " h " : "") + minutes % 60 + " min"
                                : minutes >= 60 ? minutes / 60 + "H " + minutes % 60 + "M" : minutes + "M";
                        changed("usage");
                    }
                });
            }
        });
    }

    /** Suma los ratos con alguna app abierta; el propio launcher no cuenta. */
    private void readUsage(long[] starts, long[] bins) {
        UsageStatsManager manager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        long now = System.currentTimeMillis(), since = 0;
        UsageEvents events = manager.queryEvents(starts[0], now);
        if (events == null) return;
        UsageEvents.Event event = new UsageEvents.Event();
        String own = context.getPackageName(), current = null;
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            int type = event.getEventType();
            boolean opened = type == UsageEvents.Event.MOVE_TO_FOREGROUND;
            boolean closed = type == UsageEvents.Event.MOVE_TO_BACKGROUND && event.getPackageName().equals(current);
            boolean off = type == 16 || type == 26; // Pantalla apagada (API 28) o tablet apagada (API 29).
            if (!opened && !closed && !off) continue;
            if (current != null) Logic.addUsage(bins, starts, since, event.getTimeStamp());
            current = opened && !event.getPackageName().equals(own) ? event.getPackageName() : null;
            since = event.getTimeStamp();
        }
    }

    // ---- Almacenamiento ----

    private void storage() {
        storageAt = System.currentTimeMillis();
        worker.execute(new Runnable() {
            @Override public void run() {
                final StatFs fs;
                try {
                    fs = new StatFs(Environment.getDataDirectory().getPath());
                } catch (RuntimeException e) {
                    return;
                }
                final long total = Math.max(1, fs.getTotalBytes()), free = fs.getAvailableBytes();
                main.post(new Runnable() {
                    @Override public void run() {
                        data.storageUsed = (int) Math.round(100.0 * (total - free) / total);
                        data.storageDetail = caps(context.getString(R.string.storage_detail,
                                (int) Math.round(free / 1e9), (int) Math.round(total / 1e9)));
                        changed("storage");
                    }
                });
            }
        });
    }

    // ---- Clima (Open-Meteo, sin clave ni ubicación del dispositivo) ----

    /** city se guarda como "nombre|latitud|longitud". */
    private String[] place() {
        String[] part = config.str("city").split("\\|");
        if (part.length != 3) return null;
        try {
            Double.parseDouble(part[1]);
            Double.parseDouble(part[2]);
            return part;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    void weather(boolean force) {
        final String[] place = place();
        if (place == null) {
            data.weatherReady = false;
            data.weatherHint = str(R.string.weather_connect);
            changed("weather");
            return;
        }
        final String city = config.str("city");
        long now = System.currentTimeMillis(), savedAt = 0;
        if (!city.equals(weatherCity)) {
            weatherCity = city;
            weatherTriedAt = 0;
            data.weatherReady = false;
        }
        if (!force && data.weatherReady && Math.abs(now - weatherShownAt) < 15 * MINUTE) return;
        try {
            JSONObject saved = new JSONObject(config.raw("weather"));
            if (city.equals(saved.getString("city"))) {
                savedAt = saved.getLong("at");
                // Un pronóstico de hace horas confunde más que ayuda.
                if (Math.abs(now - savedAt) < 6 * 60 * MINUTE) showWeather(place[0], saved.getJSONObject("reply"));
                else data.weatherReady = false;
            }
        } catch (JSONException e) {
            savedAt = 0;
        }
        if (!data.weatherReady) {
            data.weatherHint = str(weatherTriedAt == 0 || force ? R.string.weather_loading : R.string.weather_failed);
            changed("weather");
        }
        boolean stale = Math.abs(now - savedAt) > 60 * MINUTE;
        boolean mayTry = Math.abs(now - weatherTriedAt) > 10 * MINUTE;
        if (!force && !(stale && mayTry)) return;
        weatherTriedAt = now;
        final String url = "https://api.open-meteo.com/v1/forecast?latitude=" + place[1].trim() + "&longitude=" + place[2].trim()
                + "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m&daily=temperature_2m_max,temperature_2m_min&forecast_hours=13&timezone=auto";
        worker.execute(new Runnable() {
            @Override public void run() {
                JSONObject reply = null;
                try {
                    reply = new JSONObject(download(url));
                    reply.getJSONObject("current").getDouble("temperature_2m");
                } catch (IOException | JSONException | RuntimeException e) {
                    Log.w("Sobrio", "Clima no disponible", e);
                    reply = null;
                }
                final JSONObject result = reply;
                main.post(new Runnable() {
                    @Override public void run() {
                        if (!city.equals(config.str("city"))) return;
                        if (result == null) {
                            data.weatherHint = str(R.string.weather_failed);
                            changed("weather");
                            return;
                        }
                        long at = System.currentTimeMillis();
                        try {
                            config.setRaw("weather", new JSONObject().put("city", city).put("at", at)
                                    .put("reply", result).toString());
                            showWeather(place[0], result);
                        } catch (JSONException e) {
                            Log.w("Sobrio", "Clima no disponible", e);
                        }
                    }
                });
            }
        });
    }

    private void showWeather(String name, JSONObject reply) throws JSONException {
        JSONObject current = reply.getJSONObject("current"), hourly = reply.getJSONObject("hourly");
        int code = current.getInt("weather_code");
        JSONArray temps = hourly.getJSONArray("temperature_2m"), times = hourly.getJSONArray("time");
        int n = Math.min(temps.length(), times.length());
        double[] values = new double[n];
        for (int i = 0; i < n; i++) values[i] = temps.getDouble(i);
        boolean day24 = DateFormat.is24HourFormat(context);
        List<String> labels = new ArrayList<>();
        for (int i = 0; n > 4 && i < 5; i++) {
            String time = times.getString(Math.round(i * (n - 1) / 4f)); // 2026-12-28T09:00
            int hour = Integer.parseInt(time.substring(11, 13));
            labels.add(day24 ? time.substring(11, 16) : (hour % 12 == 0 ? 12 : hour % 12) + (hour < 12 ? " AM" : " PM"));
        }
        data.temperature = Math.round(current.getDouble("temperature_2m")) + "°";
        data.skyKind = Logic.skyKind(code, current.optInt("is_day", 1) == 1);
        int sky = code == 0 ? R.string.sky_clear : code == 1 ? R.string.sky_mostly : code == 2 ? glass ? R.string.sky_partly_full : R.string.sky_partly
                : code == 3 ? R.string.sky_cloudy : code <= 48 ? R.string.sky_fog : code <= 57 ? R.string.sky_drizzle
                : data.skyKind == CardArt.RAIN ? R.string.sky_rain : data.skyKind == CardArt.SNOW ? R.string.sky_snow
                : R.string.sky_storm;
        data.sky = caps(sky);
        data.city = caps(name);
        JSONObject daily = reply.optJSONObject("daily");
        JSONArray high = daily == null ? null : daily.optJSONArray("temperature_2m_max");
        JSONArray low = daily == null ? null : daily.optJSONArray("temperature_2m_min");
        data.range = high == null || low == null || high.isNull(0) || low.isNull(0) ? ""
                : context.getString(R.string.weather_range, Math.round(high.getDouble(0)), Math.round(low.getDouble(0)));
        data.hourly = values;
        data.hourLabels = labels.toArray(new String[0]);
        data.weatherReady = true;
        weatherShownAt = System.currentTimeMillis();
        changed("weather");
    }

    /** Busca ciudades por nombre; devuelve null en el callback si falla la conexión. */
    void searchPlaces(final String query, final PlacesCallback callback) {
        worker.execute(new Runnable() {
            @Override public void run() {
                List<Place> found = new ArrayList<>();
                try {
                    JSONArray results = new JSONObject(download("https://geocoding-api.open-meteo.com/v1/search?count=8&name="
                            + URLEncoder.encode(query, "UTF-8") + "&language=" + Locale.getDefault().getLanguage()))
                            .optJSONArray("results");
                    for (int i = 0; results != null && i < results.length(); i++) {
                        JSONObject r = results.getJSONObject(i);
                        String name = r.getString("name").replace('|', ' ');
                        String region = r.optString("admin1"), country = r.optString("country");
                        found.add(new Place(name + (region.isEmpty() ? "" : ", " + region) + (country.isEmpty() ? "" : ", " + country),
                                name + "|" + r.getDouble("latitude") + "|" + r.getDouble("longitude")));
                    }
                } catch (IOException | JSONException | RuntimeException e) {
                    Log.w("Sobrio", "Búsqueda de ciudad", e);
                    found = null;
                }
                final List<Place> result = found;
                main.post(new Runnable() {
                    @Override public void run() { callback.onPlaces(result); }
                });
            }
        });
    }

    private static String download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("HTTP " + connection.getResponseCode());
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = in.read(buffer)) > 0 && out.size() < 262144; ) out.write(buffer, 0, n);
                return out.toString("UTF-8");
            }
        } finally {
            connection.disconnect();
        }
    }
}
