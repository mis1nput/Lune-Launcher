package dev.lune.launcher;

import android.content.ComponentName;

/** One launchable activity. */
final class AppEntry {
    final String label;
    final ComponentName component;
    final String key;        // flattened component, used for prefs + icon cache
    final String sortKey;    // lowercase label
    final char letter;       // section letter for the scrubber ('#' for non-letters)

    AppEntry(String label, ComponentName component) {
        this.label = label;
        this.component = component;
        this.key = component.flattenToString();
        this.sortKey = label.toLowerCase();
        this.letter = letterFor(label);
    }

    static char letterFor(String label) {
        if (label == null || label.isEmpty()) return '#';
        char c = Character.toUpperCase(label.charAt(0));
        return (c >= 'A' && c <= 'Z') ? c : '#';
    }
}
