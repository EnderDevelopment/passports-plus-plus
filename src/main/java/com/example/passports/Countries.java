package com.example.passports;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Customizable country data, persisted as a JSON file next to the world. */
public final class Countries {
    private static final Map<String, Country> COUNTRIES = new LinkedHashMap<>();

    public record Country(String id, String name, String color, int flagTexture) {
    }

    private Countries() {
    }

    public static synchronized void load(Path folder) {
        COUNTRIES.clear();
        Path file = folder.resolve("passports_countries.json");
        try {
            if (Files.exists(file)) {
                String json = Files.readString(file);
                parse(json).forEach(c -> COUNTRIES.put(c.id().toLowerCase(Locale.ROOT), c));
            }
        } catch (IOException e) {
            // keep defaults below
        }
        if (COUNTRIES.isEmpty()) {
            COUNTRIES.put("ua", new Country("ua", "Україна", "#005bbb", 0));
            COUNTRIES.put("pl", new Country("pl", "Polska", "#dc143c", 1));
            COUNTRIES.put("de", new Country("de", "Deutschland", "#111111", 2));
        }
        save(folder);
    }

    public static synchronized void save(Path folder) {
        Path file = folder.resolve("passports_countries.json");
        StringBuilder sb = new StringBuilder("[\n");
        List<Country> list = new ArrayList<>(COUNTRIES.values());
        for (int i = 0; i < list.size(); i++) {
            Country c = list.get(i);
            sb.append("  {\"id\":\"").append(c.id()).append("\",\"name\":\"").append(c.name())
                    .append("\",\"color\":\"").append(c.color()).append("\",\"flag\":").append(c.flagTexture()).append("}");
            if (i < list.size() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }
        sb.append("]\n");
        try {
            Files.createDirectories(folder);
            Files.writeString(file, sb.toString());
        } catch (IOException ignored) {
        }
    }

    private static List<Country> parse(String json) {
        List<Country> out = new ArrayList<>();
        for (String entry : json.split("\\{")) {
            if (!entry.contains("\"id\"")) {
                continue;
            }
            String id = str(entry, "id");
            String name = str(entry, "name");
            String color = str(entry, "color");
            if (id == null || name == null) {
                continue;
            }
            out.add(new Country(id, name, color == null ? "#ffffff" : color, flag(entry)));
        }
        return out;
    }

    private static String str(String entry, String key) {
        int i = entry.indexOf("\"" + key + "\"");
        if (i < 0) {
            return null;
        }
        int a = entry.indexOf('"', entry.indexOf(':', i) + 1);
        int b = entry.indexOf('"', a + 1);
        return a < 0 || b < 0 ? null : entry.substring(a + 1, b);
    }

    private static int flag(String entry) {
        int i = entry.indexOf("\"flag\"");
        if (i < 0) {
            return 0;
        }
        int colon = entry.indexOf(':', i);
        StringBuilder n = new StringBuilder();
        for (int k = colon + 1; k < entry.length() && Character.isDigit(entry.charAt(k)); k++) {
            n.append(entry.charAt(k));
        }
        return n.isEmpty() ? 0 : Integer.parseInt(n.toString());
    }

    public static synchronized List<Country> all() {
        return new ArrayList<>(COUNTRIES.values());
    }

    public static synchronized Country find(String id) {
        return COUNTRIES.get(id.toLowerCase(Locale.ROOT));
    }
}
