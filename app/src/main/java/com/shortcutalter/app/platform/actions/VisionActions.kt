package com.shortcutalter.app.platform.actions

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.shortcutalter.app.ai.AnthropicClient
import com.shortcutalter.app.trigger.AiSettingsStore
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Phase 4 of docs/SMART_AI_PLAN.md — describes an image (from `media.pick_photo`,
 * `device.take_photo`, etc.) in plain language using Anthropic's vision input, the same
 * "bring your own API key" [AiSettingsStore] and [AnthropicClient] Phase 3/8 already use.
 */
class VisionActions(
    private val context: Context,
    private val aiSettingsStore: AiSettingsStore,
) {
    val describeImage = actionHandler(
        ActionDefinition(
            "vision.describe_image", "Describe Image", ActionCategory.DEVICE,
            "Uses AI to describe what's in an image, in plain language.",
            listOf(
                ParamSpec("image", "Image", default = "{{input}}"),
                ParamSpec("prompt", "What to ask about it", default = "Describe this image."),
            ),
        ),
    ) { input, _ ->
        val apiKey = aiSettingsStore.apiKey
        if (apiKey.isBlank()) {
            throw ShortcutException(
                "Add your Anthropic API key in Settings first — this feature sends your " +
                    "image to Anthropic's servers using your own key.",
            )
        }
        val (base64, mediaType) = withContext(Dispatchers.IO) { encodeImage(input.text("image")) }
        val reply = try {
            AnthropicClient.sendVisionMessage(apiKey, input.text("prompt"), base64, mediaType, maxTokens = 1024)
        } catch (e: AnthropicClient.AnthropicException) {
            throw ShortcutException(e.message ?: "Couldn't reach Anthropic")
        }
        Value.Text(reply.ifBlank { "Anthropic didn't return a usable description" })
    }

    private fun encodeImage(uriString: String): Pair<String, String> {
        val uri = try {
            Uri.parse(uriString)
        } catch (e: Exception) {
            throw ShortcutException("\"$uriString\" isn't a valid image")
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: throw ShortcutException("Couldn't read that image")
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            out.toByteArray()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP) to "image/jpeg"
    }

    val all = listOf(describeImage)
}
