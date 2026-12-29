package app.sobrio.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

/** Ajustes guardados. {@link #revision} cambia con cada modificación. */
final class Config {
    private static Config instance;

    private final SharedPreferences prefs;
    int revision = 1;

    private Config(Context context) {
        prefs = context.getSharedPreferences("sobrio", Context.MODE_PRIVATE);
    }

    static synchronized Config get(Context context) {
        if (instance == null) instance = new Config(context.getApplicationContext());
        return instance;
    }

    boolean bool(String key) { return prefs.getBoolean(key, (Boolean) Logic.SPECS.get(key).def); }
    int num(String key) { return prefs.getInt(key, (Integer) Logic.SPECS.get(key).def); }
    String str(String key) { return prefs.getString(key, (String) Logic.SPECS.get(key).def); }
    boolean is(String key, String value) { return str(key).equals(value); }

    void set(String key, Object value) {
        SharedPreferences.Editor editor = prefs.edit();
        put(editor, key, value);
        editor.apply();
        revision++;
    }

    private static void put(SharedPreferences.Editor editor, String key, Object raw) {
        Object value = Logic.coerce(key, raw);
        if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof String) editor.putString(key, (String) value);
    }

    /** Marcas internas ("ya se vio la ayuda"), que no se exportan. */
    boolean flag(String name) { return prefs.getBoolean("_" + name, false); }

    void setFlag(String name) {
        if (flag(name)) return;
        prefs.edit().putBoolean("_" + name, true).apply();
        revision++;
    }

    /** Datos internos que no son ajustes: no se exportan ni repintan la pantalla. */
    String raw(String name) { return prefs.getString("_" + name, ""); }
    void setRaw(String name, String value) { prefs.edit().putString("_" + name, value).apply(); }

    List<String> list(String key) { return Logic.lines(str(key)); }
    void setList(String key, List<String> items) { set(key, Logic.join(items)); }

    void toggleIn(String key, String item) {
        List<String> items = list(key);
        if (!items.remove(item)) items.add(item);
        setList(key, items);
    }

    Map<String, String> renames() { return Logic.parseRenames(str("renames")); }

    void rename(String appKey, String name) {
        Map<String, String> renames = renames();
        renames.remove(appKey);
        if (name != null) renames.put(appKey, name);
        set("renames", Logic.formatRenames(renames));
    }

    void reset() {
        prefs.edit().clear().apply();
        revision++;
    }

    private static boolean isCards(String key) { return key.equals("cards") || key.equals("glass_cards"); }

    String exportJson() throws JSONException {
        JSONObject settings = new JSONObject();
        for (Map.Entry<String, Logic.Spec> e : Logic.SPECS.entrySet()) {
            Object def = e.getValue().def;
            Object value;
            if (def instanceof Boolean) value = bool(e.getKey());
            else if (def instanceof Integer) value = num(e.getKey());
            else if (isCards(e.getKey())) value = Logic.withoutWidgets(str(e.getKey()));
            else value = str(e.getKey());
            settings.put(e.getKey(), value);
        }
        return new JSONObject().put("app", "sobrio").put("version", 1)
                .put("settings", settings).toString(2);
    }

    /** Aplica solo claves conocidas con valores válidos. */
    void importJson(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        if (!"sobrio".equals(root.optString("app"))) throw new JSONException("not a Sobrio file");
        JSONObject settings = root.getJSONObject("settings");
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : Logic.SPECS.keySet()) {
            if (!settings.has(key)) continue;
            Object value = settings.get(key);
            if (isCards(key)) value = Logic.importCards(String.valueOf(value), str(key));
            put(editor, key, value);
        }
        editor.putBoolean("_seeded", true).apply();
        revision++;
    }
}
