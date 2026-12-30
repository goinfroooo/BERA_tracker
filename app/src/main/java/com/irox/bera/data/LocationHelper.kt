package com.irox.bera.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class LocationHelper(context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): GeoPoint = suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationTokenSource()
        continuation.invokeOnCancellation { cancellation.cancel() }
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellation.token)
            .addOnSuccessListener { location: Location? ->
                if (location != null) {
                    continuation.resume(
                        GeoPoint(location.latitude, location.longitude, location.accuracy)
                    )
                } else {
                    client.lastLocation
                        .addOnSuccessListener { last ->
                            if (last != null) {
                                continuation.resume(GeoPoint(last.latitude, last.longitude, last.accuracy))
                            } else {
                                continuation.resumeWithException(
                                    IllegalStateException("Position GPS indisponible.")
                                )
                            }
                        }
                        .addOnFailureListener { continuation.resumeWithException(it) }
                }
            }
            .addOnFailureListener { continuation.resumeWithException(it) }
    }
}
