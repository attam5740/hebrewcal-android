package com.hebrewcal.ui.reader

/**
 * Fold state for the Weekly Portion's aliyah headings. [aliyahSectionIndices] lists, per aliyah
 * number (0 = Rishon), the section index of that aliyah in the reader list, or -1 when the
 * aliyah is outside the loaded window. Sections not listed (scroll-extension chapters before
 * or after the aliyot) are never folded.
 */
internal object AliyahFolds {
    /**
     * Every aliyah section except [openAliyah]'s starts folded; a null [openAliyah] folds nothing.
     * With [foldAll] (a special day's reading) every aliyah but the first in the window starts folded.
     */
    fun initialFolded(sectionCount: Int, aliyahSectionIndices: List<Int>, openAliyah: Int?, foldAll: Boolean = false): Set<Int> {
        if (openAliyah == null && !foldAll) return emptySet()
        val open = if (foldAll) aliyahSectionIndices.firstOrNull { it in 0 until sectionCount }
            else aliyahSectionIndices.getOrNull(openAliyah!!)
        return aliyahSectionIndices
            .filter { it in 0 until sectionCount && it != open }
            .toSet()
    }

    /** Section index to scroll to on open: today's aliyah, or null when there is none to show. */
    fun scrollTarget(aliyahSectionIndices: List<Int>, openAliyah: Int?): Int? =
        openAliyah?.let { aliyahSectionIndices.getOrNull(it) }?.takeIf { it >= 0 }
}
