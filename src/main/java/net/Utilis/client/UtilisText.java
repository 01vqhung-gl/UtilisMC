package net.Utilis.client;

import net.Utilis.UtilisLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Translations for Utilis' GUI. Uses Minecraft's language system when it knows the key; otherwise reads
 * the .lang files straight from the mod jar, so text never degrades to raw keys.
 */
public final class UtilisText {

    private static final Map<String, Map<String, String>> LOADED = new HashMap<String, Map<String, String>>();
    private static boolean warned;

    private UtilisText() {
    }

    /**
     * Copies Utilis' texts into Minecraft's own language table for keys it does not know. Forge's config screen
     * (and anything else that calls I18n directly) then shows translated names and tooltips even when the
     * resource manager did not load this mod's .lang files. Run after every resource reload.
     */
    public static void injectIntoMinecraft() {
        try {
            Object locale = field(I18n.class, "i18nLocale", "field_135054_a").get(null);
            @SuppressWarnings("unchecked")
            Map<String, String> table = (Map<String, String>) field(locale.getClass(), "properties", "field_135032_a").get(locale);
            Map<String, String> merged = new HashMap<String, String>(load("en_us"));
            String lang = Minecraft.getMinecraft().gameSettings.language;
            if (lang != null) {
                merged.putAll(load(lang));
            }
            int added = 0;
            for (Map.Entry<String, String> e : merged.entrySet()) {
                if (!table.containsKey(e.getKey())) {
                    table.put(e.getKey(), e.getValue());
                    added++;
                }
            }
            if (added > 0 && !injectLogged) {
                injectLogged = true;
                UtilisLog.info("Added {} Utilis texts to Minecraft's language table (the mod's lang files were not loaded by the resource manager).", added);
            }
        } catch (Throwable t) {
            UtilisLog.warn("Could not add Utilis texts to Minecraft's language table; the Forge config screen will show raw names.", t);
        }
    }

    private static boolean injectLogged;

    private static Field field(Class<?> owner, String... names) throws NoSuchFieldException {
        for (String n : names) {
            try {
                Field f = owner.getDeclaredField(n);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // try the next name (MCP name in dev, SRG name in production)
            }
        }
        throw new NoSuchFieldException(names[0]);
    }

    public static String format(String key, Object... args) {
        if (I18n.hasKey(key)) {
            return I18n.format(key, args);
        }
        if (!warned) {
            warned = true;
            UtilisLog.warn("Minecraft's language system has no key '{}' (the 'utilis' resource domain/lang files were not "
                    + "loaded by the resource manager); using the built-in loader instead.", key);
        }
        String value = null;
        String lang = Minecraft.getMinecraft().gameSettings.language;
        if (lang != null) {
            value = load(lang).get(key);
        }
        if (value == null) {
            value = load("en_us").get(key);
        }
        if (value == null) {
            return key;
        }
        try {
            return String.format(value, args); // also turns %% into %
        } catch (RuntimeException e) {
            return value;
        }
    }

    private static synchronized Map<String, String> load(String lang) {
        String code = lang.toLowerCase(java.util.Locale.ROOT);
        Map<String, String> map = LOADED.get(code);
        if (map != null) {
            return map;
        }
        map = new HashMap<String, String>();
        InputStream in = UtilisText.class.getResourceAsStream("/assets/utilis/lang/" + code + ".lang");
        if (in != null) {
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = r.readLine()) != null) {
                    int eq = line.indexOf('=');
                    if (eq > 0 && line.charAt(0) != '#') {
                        map.put(line.substring(0, eq).trim(), line.substring(eq + 1));
                    }
                }
            } catch (IOException e) {
                UtilisLog.warn("Could not read language file {}", code, e);
            } finally {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
        LOADED.put(code, map);
        return map;
    }
}
