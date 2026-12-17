package com.ozcar.core.domain.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ArabicSearchTest {
    @Test fun `normalizes hamza, taa marbuta, alef maqsura, diacritics and tatweel`() {
        assertThat(ArabicSearch.normalize("أَحْمَد")).isEqualTo("احمد")
        assertThat(ArabicSearch.normalize("مدرسة")).isEqualTo("مدرسه")
        assertThat(ArabicSearch.normalize("مستشفى")).isEqualTo("مستشفي")
        assertThat(ArabicSearch.normalize("مـــوسيقى")).isEqualTo("موسيقي")
        assertThat(ArabicSearch.normalize("إذاعة آمنة مؤمن رئيس")).isEqualTo("اذاعه امنه مومن رييس")
        assertThat(ArabicSearch.normalize("  Maps ")).isEqualTo("maps")
    }

    @Test fun `matches is containment after normalization`() {
        assertThat(ArabicSearch.matches("خرائط Google", "خرايط")).isTrue()
        assertThat(ArabicSearch.matches("Spotify", "SPOT")).isTrue()
        assertThat(ArabicSearch.matches("Spotify", "")).isTrue()
        assertThat(ArabicSearch.matches("Spotify", "maps")).isFalse()
    }
}
