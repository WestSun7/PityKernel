package com.pitykernel.manager;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import java.util.Locale;

/** Idioma de la app: automatico (el del sistema) o elegido en Sistema > Idioma. */
public final class Lang {

    /* "" = seguir al sistema; res/values es espanol. */
    private static final String[] TAGS = {"", "es", "en", "ko"};
    /* El indice 0 lo reemplaza la UI por R.string.language_auto. */
    public static final String[] NAMES = {"", "Español", "English", "한국어"};

    private static final String KEY = "language";

    private Lang() {
    }

    public static int index(Context c) {
        String tag = c.getSharedPreferences("pity", Context.MODE_PRIVATE).getString(KEY, "");
        for (int i = 0; i < TAGS.length; i++) {
            if (TAGS[i].equals(tag)) return i;
        }
        return 0;
    }

    public static void save(Context c, int index) {
        c.getSharedPreferences("pity", Context.MODE_PRIVATE).edit()
                .putString(KEY, TAGS[index]).apply();
    }

    public static Context wrap(Context base) {
        String tag = TAGS[index(base)];
        if (tag.isEmpty()) tag = systemTag();
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(Locale.forLanguageTag(tag));
        return base.createConfigurationContext(cfg);
    }

    /**
     * Primer idioma del sistema que tenga traduccion. Se elige a mano porque Android no sabe
     * que res/values es espanol: con [es, en] en el sistema usaria values-en.
     */
    private static String systemTag() {
        LocaleList system = Resources.getSystem().getConfiguration().getLocales();
        for (int i = 0; i < system.size(); i++) {
            String lang = system.get(i).getLanguage();
            for (String tag : TAGS) {
                if (!tag.isEmpty() && tag.equals(lang)) return tag;
            }
        }
        return "es";
    }
}
