package com.nuvio.app.core.poster

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.ErrorResult

/**
 * Coil interceptor that detects failed custom poster loads and retries with the
 * original poster URL stored in [memoryCacheKeyExtras] under [FALLBACK_URL_KEY].
 *
 * It also swaps in the poster picked for a title (see [PosterChoiceRepository]). Requests
 * carrying [KEEP_POSTER_KEY], such as the picker itself, load exactly what they ask for.
 */
class CustomPosterFallbackInterceptor : Interceptor {

    companion object {
        const val FALLBACK_URL_KEY = "custom_poster_fallback_url"
        const val KEEP_POSTER_KEY = "keep_poster"
    }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val extras = chain.request.memoryCacheKeyExtras
        val hasFallback = extras.containsKey(FALLBACK_URL_KEY)

        if (KEEP_POSTER_KEY !in extras) {
            val replacement = sequenceOf(chain.request.data as? String, extras[FALLBACK_URL_KEY])
                .filterNotNull()
                .firstNotNullOfOrNull(PosterChoiceRepository::replacementFor)
            if (replacement != null) {
                val picked = chain.request.newBuilder().data(replacement).build()
                val result = chain.withRequest(picked).proceed()
                if (result !is ErrorResult) return result
            }
        }

        val result = chain.proceed()

        if (result is ErrorResult && hasFallback) {
            val fallbackUrl = extras[FALLBACK_URL_KEY]
            if (!fallbackUrl.isNullOrBlank()) {
                val fallbackRequest = chain.request.newBuilder()
                    .data(fallbackUrl)
                    .memoryCacheKeyExtras(extras - FALLBACK_URL_KEY)
                    .build()
                return chain.withRequest(fallbackRequest).proceed()
            }
        }

        return result
    }
}
