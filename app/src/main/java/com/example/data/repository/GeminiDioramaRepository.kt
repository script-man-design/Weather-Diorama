package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ArchitectureInsight
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiDioramaRepo"

class GeminiDioramaRepository {

    // Image-generation Gemini model ("Nano Banana 2.1")
    private val imageModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )
    }

    // Fast general-purpose Gemini model for architectural breakdown and weather storytelling
    private val textModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash"
        )
    }

    fun buildPrompt(
        cityName: String,
        country: String,
        landmarks: List<String>,
        weatherCondition: String,
        isDay: Boolean,
        tempC: Double
    ): String {
        val landmarksJoined = if (landmarks.isNotEmpty()) {
            landmarks.joinToString(", ")
        } else {
            "signature high-rises, historical town hall, central bridge, and monument"
        }

        val lightingAtmosphere = when {
            weatherCondition.contains("Rain", ignoreCase = true) || weatherCondition.contains("Showers", ignoreCase = true) ->
                "reflective wet streets, glossy rain puddles, soft overcast sky with gentle rain droplets"
            weatherCondition.contains("Snow", ignoreCase = true) || weatherCondition.contains("Blizzard", ignoreCase = true) ->
                "fresh powdered snow dusting the roofs, frozen canals, cozy glowing windows, frosty mist"
            weatherCondition.contains("Thunder", ignoreCase = true) ->
                "dramatic storm clouds, cinematic rim lighting, electric ambiance with glistening city surfaces"
            weatherCondition.contains("Fog", ignoreCase = true) ->
                "atmospheric low fog creeping between miniature towers, ethereal diffused morning light"
            !isDay ->
                "nighttime illumination, warm golden streetlamps, glowing skyscraper windows, starry velvet sky"
            else ->
                "bright sunny daylight, crisp soft shadows, vibrant architectural colors, golden sunlit rooftops"
        }

        return """
            Isometric 3D miniature diorama of $cityName, $country, built as a detailed architectural cluster on a floating rounded stone pedestal.
            Featured miniature landmarks: $landmarksJoined.
            Atmosphere & Weather: $weatherCondition (${tempC.toInt()}°C), $lightingAtmosphere.
            Style: Tilt-shift photography perspective, stylized 3D clay and octane render, exquisite miniature craftsmanship, warm volumetric lighting, high dynamic range, clean pedestal base floating in space, ultra detailed 3D miniature concept art.
        """.trimIndent()
    }

    suspend fun generateDioramaImage(prompt: String): Bitmap {
        Log.d(TAG, "Requesting Gemini 3D miniature generation with prompt: $prompt")
        try {
            // Mandated realistic 60s timeout for image synthesis
            val response = withTimeout(60_000L) {
                imageModel.generateContent(prompt)
            }

            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()

            val bitmap = imagePart?.image
            if (bitmap != null) {
                Log.d(TAG, "Successfully synthesized 3D miniature diorama bitmap (${bitmap.width}x${bitmap.height})")
                return bitmap
            } else {
                throw IllegalStateException("Model completed but returned no image payload.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out after 60s", e)
            throw IllegalStateException("Diorama synthesis timed out after 60 seconds. Please retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate miniature diorama with Firebase AI", e)
            throw e
        }
    }

    suspend fun generateArchitectureInsight(
        cityName: String,
        country: String,
        landmarks: List<String>,
        weatherCondition: String,
        temperatureC: Double
    ): ArchitectureInsight {
        val landmarksStr = landmarks.joinToString(", ")
        val prompt = """
            You are an architectural visualizer and meteorologist.
            Create a concise scenic assessment for a 3D miniature diorama of $cityName, $country.
            The current weather is $weatherCondition, ${temperatureC.toInt()}°C.
            The landmark cluster includes: $landmarksStr.

            Provide 4 brief sections separated by triple dashes (---):
            1. Landmarks Summary (1 sentence listing the key icons featured in the diorama)
            2. Miniature Styling (1 sentence on how the isometric diorama is styled)
            3. Weather Atmosphere (1 sentence on how current weather colors the diorama's mood)
            4. Fun Fact (1 fascinating architectural or climatic fact about $cityName)
        """.trimIndent()

        return try {
            val response = withTimeout(25_000L) {
                textModel.generateContent(prompt)
            }
            val text = response.text.orEmpty()
            val sections = text.split("---").map { it.trim() }

            ArchitectureInsight(
                cityName = cityName,
                landmarksSummary = sections.getOrNull(0)?.replace(Regex("^1\\.\\s*"), "") ?: "Showcasing $landmarksStr in a compact miniature cluster.",
                miniatureStyling = sections.getOrNull(1)?.replace(Regex("^2\\.\\s*"), "") ?: "Crafted with isometric tilt-shift perspective and clay-octane rendering.",
                weatherVibe = sections.getOrNull(2)?.replace(Regex("^3\\.\\s*"), "") ?: "Enveloped in $weatherCondition atmosphere with warm ambient illumination.",
                funFact = sections.getOrNull(3)?.replace(Regex("^4\\.\\s*"), "") ?: "$cityName combines iconic heritage architecture with breathtaking skyline vistas."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch AI insight, using default narrative", e)
            ArchitectureInsight(
                cityName = cityName,
                landmarksSummary = "Featuring $landmarksStr rendered in a dense isometric diorama.",
                miniatureStyling = "Isometric miniature architecture on a floating pedestal platform.",
                weatherVibe = "$weatherCondition conditions with dynamic ambient lighting.",
                funFact = "$cityName is globally renowned for its distinct architectural heritage."
            )
        }
    }
}
