package dev.lune.launcher;

/** A color theme: accent, drawer surface, dialog card, text, and text-on-accent. */
final class LuneTheme {
    final String name;
    final int accent, surface, card, text, onAccent;

    private LuneTheme(String name, int accent, int surface, int card, int text, int onAccent) {
        this.name = name;
        this.accent = accent;
        this.surface = surface;
        this.card = card;
        this.text = text;
        this.onAccent = onAccent;
    }

    static final LuneTheme[] ALL = {
        new LuneTheme("Lune",  0xFFB4C6FF, 0xFF0C0C11, 0xFF1A1B24, 0xFFFFFFFF, 0xFF0C0C11),
        new LuneTheme("Ember", 0xFFFFB074, 0xFF120D0A, 0xFF241A14, 0xFFFFF4EC, 0xFF1A0E05),
        new LuneTheme("Mint",  0xFF8EE6B8, 0xFF0A110E, 0xFF152420, 0xFFF0FFF6, 0xFF06140D),
        new LuneTheme("Rose",  0xFFFFA8C5, 0xFF120A0E, 0xFF26161D, 0xFFFFF0F5, 0xFF1A0710),
        new LuneTheme("Ocean", 0xFF7FD6FF, 0xFF081016, 0xFF132430, 0xFFEEF9FF, 0xFF03141C),
        new LuneTheme("Mono",  0xFFE6E6E6, 0xFF0D0D0D, 0xFF1C1C1C, 0xFFFFFFFF, 0xFF000000),
        new LuneTheme("Paper", 0xFF3D5AFE, 0xFFF2F2F5, 0xFFFFFFFF, 0xFF111114, 0xFFFFFFFF),
    };

    static LuneTheme get(int i) {
        return ALL[(i >= 0 && i < ALL.length) ? i : 0];
    }

    static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
