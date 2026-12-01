package com.nafis.calories.data.offline

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BundledOfflineNutritionCatalogTest {

    private fun catalog(json: String) = BundledOfflineNutritionCatalog { json.encodeToByteArray() }

    @Test
    fun foodIsFoundByLabelIgnoringCase() = runTest {
        val food = catalog(VALID_CATALOG).find("  nasi goreng ")

        assertEquals("Nasi Goreng Spesial", food?.name)
        assertEquals(250.0, food?.servingWeightG)
        assertEquals("piring", food?.servingUnitName)
        assertEquals(168.0, food?.nutritionPer100g?.energyKcal)
        assertNull(food?.nutritionPer100g?.fiberG)
    }

    @Test
    fun entriesWithoutEnergyOrServingAreSkipped() = runTest {
        assertEquals(listOf("Nasi Goreng Spesial"), catalog(VALID_CATALOG).supportedFoodNames())
    }

    @Test
    fun malformedCatalogIsTreatedAsEmpty() = runTest {
        val catalog = catalog("{ not json")

        assertTrue(catalog.supportedFoodNames().isEmpty())
        assertNull(catalog.find("Nasi Goreng"))
    }

    private companion object {
        const val VALID_CATALOG = """
            {
              "foods": [
                {
                  "label": "Nasi Goreng",
                  "name": "Nasi Goreng Spesial",
                  "food_code": "AP001",
                  "serving_weight_g": 250,
                  "serving_unit_name": "piring",
                  "source_name": "TKPI",
                  "source_version": "2020",
                  "nutrition_per_100g": { "energy_kcal": 168, "protein_g": 3.2, "fat_g": 3.2, "carbohydrate_g": 30.0 }
                },
                {
                  "label": "Rendang",
                  "name": "Rendang",
                  "serving_weight_g": 0,
                  "source_name": "TKPI",
                  "nutrition_per_100g": { "energy_kcal": 193 }
                },
                {
                  "label": "Soto",
                  "name": "Soto",
                  "serving_weight_g": 300,
                  "source_name": "TKPI",
                  "nutrition_per_100g": { "protein_g": 4.0 }
                }
              ]
            }
        """
    }
}
