package com.example.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.Hospital
import java.util.Locale

object IntentActions {

    fun dialPhoneNumber(context: Context, phoneNumber: String) {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' }
        if (sanitized.isEmpty()) return
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$sanitized")
        }
        launchSafely(context, intent, "No phone dialer available")
    }

    fun openGoogleMapsNavigation(context: Context, hospital: Hospital) {
        val navUri = Uri.parse(
            "google.navigation:q=${hospital.latitude},${hospital.longitude}&mode=d"
        )
        val mapIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(mapIntent)
        } catch (_: ActivityNotFoundException) {
            val fallbackUrl = hospital.googleMapsUri
                ?: "https://www.google.com/maps/dir/?api=1&destination=${hospital.latitude},${hospital.longitude}"
            launchSafely(
                context,
                Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)),
                "Unable to open Maps"
            )
        }
    }

    fun openWebsite(context: Context, url: String) {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
            url
        } else {
            "https://$url"
        }
        launchSafely(
            context,
            Intent(Intent.ACTION_VIEW, Uri.parse(normalized)),
            "No browser available"
        )
    }

    fun shareHospital(context: Context, hospital: Hospital) {
        val mapsLink = hospital.googleMapsUri
            ?: "https://www.google.com/maps/search/?api=1&query=${hospital.latitude},${hospital.longitude}"
        val phoneLine = hospital.phoneNumber?.let { "\nPhone: $it" } ?: ""
        val shareText = "${hospital.name}\n${hospital.address}$phoneLine\nLocation: $mapsLink"

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, hospital.name)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share hospital details"))
    }

    fun formatDistance(distanceKm: Double): String {
        return when {
            distanceKm < 1.0 -> "${(distanceKm * 1000).toInt().coerceAtLeast(50)} m"
            distanceKm < 10.0 -> String.format(Locale.US, "%.1f km", distanceKm)
            else -> String.format(Locale.US, "%.0f km", distanceKm)
        }
    }

    private fun launchSafely(context: Context, intent: Intent, errorMessage: String) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
        }
    }
}
