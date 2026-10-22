package com.naturaldisasters.weather;

import com.naturaldisasters.Config;

/**
 * Hemisphere picked on the Create World screen. The integrated server runs in the same JVM, so the choice is
 * read when the world's weather data is created for the first time; dedicated servers use the config default.
 */
public final class HemisphereSetting {
    private static volatile Boolean pendingSouth;
    private static volatile Boolean pendingVolcanoes;

    private HemisphereSetting() {}

    public static void setPending(boolean south) {
        pendingSouth = south;
    }

    public static void clearPending() {
        pendingSouth = null;
        pendingVolcanoes = null;
    }

    public static void setPendingVolcanoes(boolean enabled) {
        pendingVolcanoes = enabled;
    }

    /** Volcanoes setting for a world being created now. */
    public static boolean volcanoesForNewWorld() {
        Boolean p = pendingVolcanoes;
        return p != null ? p : Config.DEFAULT_VOLCANOES.get();
    }

    public static boolean forNewWorld() {
        Boolean p = pendingSouth;
        return p != null ? p : Config.DEFAULT_HEMISPHERE.get() == Config.Hemisphere.SOUTH;
    }
}
