package dev.vitrax.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persisted settings. Plain maps keep the file human-editable and let new
 * modules add keys without a migration step.
 */
public final class Config {
    private final Map<String, Boolean> booleans = new LinkedHashMap<>();
    private final Map<String, Double> numbers = new LinkedHashMap<>();
    private final Map<String, String> strings = new LinkedHashMap<>();
    private final Map<String, List<Integer>> colors = new LinkedHashMap<>();

    public boolean getBool(String key, boolean def) {
        Boolean v = booleans.get(key);
        return v == null ? def : v;
    }

    public void setBool(String key, boolean value) { booleans.put(key, value); }

    public double getNum(String key, double def) {
        Double v = numbers.get(key);
        return v == null ? def : v;
    }

    public float getFloat(String key, float def) { return (float) getNum(key, def); }
    public int getInt(String key, int def) { return (int) Math.round(getNum(key, def)); }

    public void setNum(String key, double value) { numbers.put(key, value); }

    public String getString(String key, String def) {
        String v = strings.get(key);
        return v == null ? def : v;
    }

    public void setString(String key, String value) {
        if (value == null) strings.remove(key); else strings.put(key, value);
    }

    public int getColor(String key, int def) {
        List<Integer> v = colors.get(key);
        if (v == null || v.size() < 4) return def;
        return ColorUtil.rgba(v.get(0), v.get(1), v.get(2), v.get(3));
    }

    public void setColor(String key, int argb) {
        colors.put(key, List.of(ColorUtil.red(argb), ColorUtil.green(argb), ColorUtil.blue(argb), ColorUtil.alpha(argb)));
    }

    public Map<String, Boolean> booleans() { return booleans; }
    public Map<String, Double> numbers() { return numbers; }
    public Map<String, String> strings() { return strings; }
    public Map<String, List<Integer>> colors() { return colors; }
}
