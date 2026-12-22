package com.skarif.kairos.lyrics;

import java.util.Collections;
import java.util.List;

/** Lyrics for one song, either time-synced or plain. */
public final class Lyrics {
    public static final String SOURCE_EMBEDDED = "embedded";
    public static final String SOURCE_LRC_FILE = "lrc";
    public static final String SOURCE_ONLINE = "online";
    /** Lyrics you fixed by hand in the editor (they win over every other source). */
    public static final String SOURCE_EDITED = "edited";

    public final boolean synced;
    public final List<LyricLine> lines;
    public final String source;
    /** Which online service the lyrics came from (its name), or null for lyrics from the file. */
    public final String provider;
    /** True when the lines name two or more singers ("v1:", "v2:"), so the second can sit on the other side. */
    public final boolean duet;
    /** The last line with words. Many files end with an empty timed line that only marks where the singing stops. */
    private final int lastSung;

    public Lyrics(boolean synced, List<LyricLine> lines, String source) {
        this(synced, lines, source, null);
    }

    public Lyrics(boolean synced, List<LyricLine> lines, String source, String provider) {
        this.synced = synced;
        this.provider = provider;
        this.lines = Collections.unmodifiableList(lines);
        this.source = source;
        int first = 0;
        boolean two = false;
        for (LyricLine l : lines) {
            if (l.voice <= 0) continue;
            if (first == 0) first = l.voice;
            else if (l.voice != first) { two = true; break; }
        }
        this.duet = two;
        int last = lines.size() - 1;
        while (last > 0 && lines.get(last).text.trim().isEmpty()) last--;
        this.lastSung = last;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** True when lines are timed word by word, so the line fills as each word is sung. */
    public boolean hasWordTiming() {
        for (LyricLine l : lines) if (l.hasWords()) return true;
        return false;
    }

    /**
     * Index of the line that should be highlighted at {@code positionMs}, or -1 before the first line.
     * Binary search, so it is cheap to call on every position update.
     */
    public int indexAt(long positionMs) {
        if (!synced || lines.isEmpty()) return -1;
        int lo = 0, hi = lines.size() - 1, found = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).timeMs <= positionMs) {
                found = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return found;
    }

    /**
     * Like {@link #indexAt}, but the song's last line stays once it is reached: an empty line after it has
     * nothing to show, and moving on to it made the last words fade away.
     */
    public int shownAt(long positionMs) {
        return Math.min(indexAt(positionMs), lastSung);
    }

    /** True for the last line with words, and any empty ones after it. */
    public boolean isLastSung(int index) {
        return index >= lastSung;
    }
}
