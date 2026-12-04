package com.nafis.calories.data.remote.dto

import com.nafis.calories.core.serialization.AppJson
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MealLogRequestDtoTest {

    @Test
    fun hydrationIsSentAsAWholeNumberAndUnknownSugarIsOmitted() {
        val json = AppJson.parseToJsonElement(AppJson.encodeToString(request(hydrationMl = 333))).jsonObject

        assertEquals("333", json.getValue("hydration_ml").jsonPrimitive.content)
        assertEquals(333, json.getValue("hydration_ml").jsonPrimitive.int)
        val nutrition = json.getValue("nutrition").jsonObject
        assertFalse("free_sugars_g" in nutrition)
        assertFalse("free_sugars_source" in json)
    }

    @Test
    fun knownZeroFreeSugarsAreSent() {
        val dto = request(hydrationMl = null).copy(
            nutrition = BasicNutritionDto(energyKcal = 0.0, sugarG = 0.0, freeSugarsG = 0.0),
            freeSugarsSource = "recipe"
        )
        val json = AppJson.parseToJsonElement(AppJson.encodeToString(dto)).jsonObject

        assertEquals("0.0", json.getValue("nutrition").jsonObject.getValue("free_sugars_g").jsonPrimitive.content)
        assertTrue("free_sugars_source" in json)
        assertFalse("hydration_ml" in json)
    }

    private fun request(hydrationMl: Int?) = MealLogRequestDto(
        clientId = "c1",
        clientLogId = "c1",
        source = "scan",
        referenceId = null,
        mealName = "Air mineral",
        mealType = "snack",
        consumedWeightG = 333.3,
        nutrition = BasicNutritionDto(energyKcal = 0.0),
        hydrationMl = hydrationMl,
        loggedAt = 1_764_000_000_000
    )
}
