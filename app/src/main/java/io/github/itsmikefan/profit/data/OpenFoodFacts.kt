package io.github.itsmikefan.profit.data

import io.github.itsmikefan.profit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Open Food Facts lookups. Only the barcode or the search text leaves the device.
 * Results are drafts: the user confirms them and they are saved locally, so each product is fetched once.
 */
object OpenFoodFacts {
    private const val BASE = "https://world.openfoodfacts.org"
    private const val FIELDS = "code,product_name,product_name_en,brands,nutriments,serving_quantity"
    // shortcut: contact is the repo URL, swap in a public support email before any store release.
    private val userAgent = "ProFit/${BuildConfig.VERSION_NAME} (https://github.com/itsMikeFan/ProFit)"

    // OFF allows 15 product reads and 10 searches per minute; stay well below.
    private val productGate = Gate(6_000)
    private val searchGate = Gate(10_000)

    /** The product, or null when OFF does not know the barcode. Throws on network errors. */
    suspend fun product(barcode: String): FoodWithUnits? {
        productGate.await()
        val json = get("$BASE/api/v2/product/${URLEncoder.encode(barcode, "UTF-8")}?fields=$FIELDS") ?: return null
        if (json.optInt("status") != 1) return null
        return fromProduct(json.getJSONObject("product"), barcode)
    }

    /** Keyword search. Full-text search is only on the legacy search.pl endpoint (not in API v2/v3). */
    suspend fun search(query: String): List<FoodWithUnits> {
        searchGate.await()
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val json = get("$BASE/cgi/search.pl?search_terms=$q&search_simple=1&action=process&json=1&page_size=20&fields=$FIELDS")
            ?: return emptyList()
        val products = json.optJSONArray("products") ?: return emptyList()
        return (0 until products.length()).mapNotNull { fromProduct(products.getJSONObject(it), null) }
    }

    /** Maps an OFF product to a draft food (per 100 g), with its serving as a portion. Null if it has no name. */
    fun fromProduct(p: JSONObject, barcode: String?): FoodWithUnits? {
        val name = p.optString("product_name").ifBlank { p.optString("product_name_en") }.trim()
        if (name.isEmpty()) return null
        val n = p.optJSONObject("nutriments") ?: JSONObject()
        fun num(key: String): Double? = if (n.has(key)) n.optDouble(key).takeIf { !it.isNaN() } else null
        val kcal = num("energy-kcal_100g") ?: num("energy_100g")?.let { it / 4.184 } // energy_100g is kJ
        val food = Food(
            name = name,
            brand = p.optString("brands").substringBefore(',').trim().ifBlank { null },
            kcal100 = kcal ?: 0.0,
            protein100 = num("proteins_100g") ?: 0.0,
            carbs100 = num("carbohydrates_100g") ?: 0.0,
            fat100 = num("fat_100g") ?: 0.0,
            fibre100 = num("fiber_100g"),
            sugar100 = num("sugars_100g"),
            satFat100 = num("saturated-fat_100g"),
            salt100 = num("salt_100g"),
            barcode = (barcode ?: p.optString("code")).ifBlank { null },
            source = "off",
        )
        val serving = p.optDouble("serving_quantity").takeIf { !it.isNaN() && it > 0 }
        return FoodWithUnits(food, listOfNotNull(serving?.let { FoodUnit(foodId = food.id, label = "1 serving", grams = it) }))
    }

    /** Body as JSON, or null on 404. */
    private suspend fun get(url: String): JSONObject? = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", userAgent)
        }
        try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return@withContext null
            check(conn.responseCode == HttpURLConnection.HTTP_OK) { "Open Food Facts answered ${conn.responseCode}" }
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private class Gate(private val intervalMs: Long) {
        private val mutex = Mutex()
        private var last = 0L
        suspend fun await() = mutex.withLock {
            val wait = last + intervalMs - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            last = System.currentTimeMillis()
        }
    }
}
