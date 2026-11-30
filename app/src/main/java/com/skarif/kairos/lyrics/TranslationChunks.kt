package com.skarif.kairos.lyrics

/**
 * The pure half of lyric translation: how lines go out and come back aligned.
 *
 * Lines go out in small batches, joined with newlines, because the translation service
 * takes one request per batch and gives one block of text back. A batch whose answer does
 * not come back with the same number of lines is tried again line by line; a line that
 * still does not line up fails the whole translation, so a song never shows a translation
 * shifted by one line (worse than showing none). [translateBatch] turns a batch of lines
 * into translated lines, or null when the network or the service failed.
 */
object TranslationChunks {
    /** Lines per request: small enough to stay well inside URL limits. */
    const val BATCH = 10

    /** The translation of [lines], in order, or null when any part failed. */
    fun translateAll(lines: List<String>, translateBatch: (List<String>) -> List<String>?): List<String>? {
        if (lines.isEmpty()) return emptyList()
        val out = ArrayList<String>(lines.size)
        for (batch in lines.chunked(BATCH)) {
            val first = translateBatch(batch)
            // A batch that came back short (or empty) is tried again line by line, not trusted.
            val done = if (first != null && first.size == batch.size) first
                else translateOneByOne(batch, translateBatch) ?: return null
            if (done.size != batch.size) return null
            out.addAll(done)
        }
        return out
    }

    private fun translateOneByOne(batch: List<String>, translateBatch: (List<String>) -> List<String>?): List<String>? {
        val out = ArrayList<String>(batch.size)
        for (line in batch) {
            if (line.isBlank()) { out.add(line); continue }
            val one = translateBatch(listOf(line))?.singleOrNull() ?: return null
            out.add(one)
        }
        return out
    }
}
