package com.kyizz.kcalyou

import android.app.Application
import com.kyizz.kcalyou.data.ai.ApiKeyCheck
import com.kyizz.kcalyou.data.ai.ApiKeyStore
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ApiKeyTest {

    private val context get() = RuntimeEnvironment.getApplication()
    private val fakeOld = "fausse-cle-de-test-numero-1"
    private val fakeNew = "fausse-cle-de-test-numero-2"

    @Test
    fun la_cle_du_build_survit_a_une_mise_a_jour_sans_cle() {
        assertEquals(fakeOld, ApiKeyStore(context, builtInKey = fakeOld).key.value)
        // Mise à jour vers l'APK public, compilé sans clé
        assertEquals(fakeOld, ApiKeyStore(context, builtInKey = "").key.value)
    }

    @Test
    fun la_cle_saisie_passe_avant_celle_du_build() {
        ApiKeyStore(context, builtInKey = "").save(fakeNew)
        assertEquals(fakeNew, ApiKeyStore(context, builtInKey = fakeOld).key.value)
    }

    @Test
    fun aucune_cle_puis_effacement() {
        val store = ApiKeyStore(context, builtInKey = "")
        assertEquals("", store.key.value)
        store.save(fakeNew)
        store.clear()
        assertEquals("", ApiKeyStore(context, builtInKey = "").key.value)
    }

    @Test
    fun nettoyage_du_copier_coller() {
        assertEquals(fakeOld, ApiKeyStore.clean("  GEMINI_API_KEY=\"$fakeOld\"\n"))
        assertEquals(fakeOld, ApiKeyStore.clean("\u200B$fakeOld\u00A0"))
        assertFalse(ApiKeyStore.looksComplete("AQ.abc…"))
        assertTrue(ApiKeyStore.looksComplete(fakeOld))
        assertEquals("•••• ro-1", ApiKeyStore.masked(fakeOld))
    }

    private fun check(interceptor: Interceptor): ApiKeyCheck = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor(interceptor).build()
        GeminiNutritionService({ "" }, client = client).checkKey(fakeOld)
    }

    private fun answer(code: Int, body: String) = Interceptor { chain ->
        assertEquals(fakeOld, chain.request().header("x-goog-api-key"))
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("")
            .body(body.toResponseBody("application/json".toMediaType())).build()
    }

    @Test
    fun verification_de_la_cle() {
        assertEquals(ApiKeyCheck.VALID, check(answer(200, "{\"models\":[]}")))
        assertEquals(
            ApiKeyCheck.REFUSED,
            check(answer(400, "{\"error\":{\"message\":\"API key not valid.\",\"status\":\"INVALID_ARGUMENT\"}}"))
        )
        assertEquals(ApiKeyCheck.REFUSED, check(answer(401, "{}")))
        assertEquals(ApiKeyCheck.UNVERIFIED, check(answer(503, "{}")))
        assertEquals(ApiKeyCheck.UNVERIFIED, check { throw IOException("hors ligne") })
    }
}
