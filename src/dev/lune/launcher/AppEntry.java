package dev.lune.launcher;

import android.content.ComponentName;

/** One launchable activity. */
final class AppEntry {
    final String label;      // what Lune shows: the custom name if the app was renamed
    final String original;   // the app's own label
    final ComponentName component;
    final String key;        // flattened component, used for prefs + icon cache
    final String sortKey;    // lowercase label
    final String origKey;    // lowercase original label (search finds renamed apps by either name)
    final char letter;       // section letter for the scrubber ('#' for non-letters)

    AppEntry(String label, String original, ComponentName component) {
        this.label = label;
        this.original = original;
        this.component = component;
        this.key = component.flattenToString();
        this.sortKey = label.toLowerCase();
        this.origKey = original.toLowerCase();
        this.letter = letterFor(label);
    }

    boolean renamed() { return !label.equals(original); }

    static char letterFor(String label) {
        if (label == null || label.isEmpty()) return '#';
        char c = Character.toUpperCase(label.charAt(0));
        return (c >= 'A' && c <= 'Z') ? c : '#';
    }
}
