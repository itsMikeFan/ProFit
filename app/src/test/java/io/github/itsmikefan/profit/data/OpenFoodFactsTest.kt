package io.github.itsmikefan.profit.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenFoodFactsTest {
    // Trimmed from a real /api/v2/product response.
    private val sample = """
        {"code":"3017624010701","product":{"brands":"Nutella,Ferrero","code":"3017624010701",
         "product_name":"Nutella","serving_quantity":15,
         "nutriments":{"energy-kcal_100g":539,"proteins_100g":6.3,"carbohydrates_100g":57.5,"fat_100g":30.9,
         "sugars_100g":56.3,"saturated-fat_100g":10.6,"salt_100g":0.107}},"status":1}
    """.trimIndent()

    @Test fun mapsNutrimentsAndServing() {
        val p = JSONObject(sample).getJSONObject("product")
        val fw = OpenFoodFacts.fromProduct(p, "3017624010701")!!
        with(fw.food) {
            assertEquals("Nutella", name)
            assertEquals("Nutella", brand)
            assertEquals(539.0, kcal100, 0.0)
            assertEquals(6.3, protein100, 0.0)
            assertEquals(57.5, carbs100, 0.0)
            assertEquals(30.9, fat100, 0.0)
            assertNull(fibre100)
            assertEquals("3017624010701", barcode)
            assertEquals("off", source)
        }
        assertEquals(15.0, fw.units.single().grams, 0.0)
    }

    @Test fun kilojoulesWhenKcalMissing() {
        val p = JSONObject("""{"product_name":"X","nutriments":{"energy_100g":418.4}}""")
        assertEquals(100.0, OpenFoodFacts.fromProduct(p, null)!!.food.kcal100, 1e-9)
    }

    @Test fun skipsNamelessProducts() {
        assertNull(OpenFoodFacts.fromProduct(JSONObject("""{"code":"1"}"""), null))
    }
}
