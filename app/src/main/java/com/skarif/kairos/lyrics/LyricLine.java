package com.skarif.kairos.lyrics;

/**
 * One line of lyrics. {@code timeMs} is -1 for plain (unsynced) lyrics.
 *
 * Some sources also say who sings ({@code voice}, from "v1:" / "v2:") and when each word starts
 * (enhanced LRC, "&lt;00:12.30&gt;"). Both are optional: a line without them behaves exactly as before.
 */
public final class LyricLine {
    public final long timeMs;
    public final String text;
    /** The singer from a "v1:" / "v2:" tag, or 0 when the line has none. */
    public final int voice;
    /** Start of each word in ms, when the source timed the words; null otherwise. */
    public final long[] wordStarts;
    /** Where each word begins in {@link #text}; the same length as {@link #wordStarts}. */
    public final int[] wordChars;
    /** When the last word ends, or -1 when the source did not say. */
    public final long wordsEndMs;

    public LyricLine(long timeMs, String text) {
        this(timeMs, text, 0, null, null, -1);
    }

    public LyricLine(long timeMs, String text, int voice, long[] wordStarts, int[] wordChars, long wordsEndMs) {
        this.timeMs = timeMs;
        this.text = text;
        this.voice = voice;
        this.wordStarts = wordStarts;
        this.wordChars = wordChars;
        this.wordsEndMs = wordsEndMs;
    }

    public boolean hasWords() {
        return wordStarts != null && wordStarts.length > 0;
    }

    /** Backing vocals are usually written in brackets: "(oh oh oh)". */
    public boolean isBackground() {
        String t = text.trim();
        return t.length() > 2 && t.charAt(0) == '(' && t.charAt(t.length() - 1) == ')';
    }

    /** The same line at a new time; the word times move by {@code wordDeltaMs} (never before 0). */
    public LyricLine moved(long newTimeMs, long wordDeltaMs) {
        if (!hasWords()) return new LyricLine(newTimeMs, text, voice, null, null, -1);
        long[] ws = new long[wordStarts.length];
        for (int i = 0; i < ws.length; i++) ws[i] = Math.max(0, wordStarts[i] + wordDeltaMs);
        long end = wordsEndMs < 0 ? -1 : Math.max(0, wordsEndMs + wordDeltaMs);
        return new LyricLine(newTimeMs, text, voice, ws, wordChars.clone(), end);
    }

    @Override
    public String toString() {
        return timeMs + " " + text;
    }
}
