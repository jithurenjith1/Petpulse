package com.petpulse.app.ui.screens

import com.petpulse.app.data.remote.SosDispatch
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Posts a lost-pet SOS alert to the Firestore "lost_pet_alerts" collection.
 *
 * Every signed-in user sees new alerts in the Lost Pet Alerts feed in real time
 * (the feed uses a live snapshot listener, so an alert posted from one phone
 * appears on all other phones while the app is open).
 *
 * The document satisfies the deployed Firestore security rules, which require the
 * keys 'petName', 'ownerPhone', 'lat' and 'lng' (plus a signed-in user).
 *
 * Returns true on success, false on failure (e.g. not signed in or write denied).
 */
suspend fun postSosAlertCore(
    petName: String,
    species: String,
    breed: String,
    contactPhone: String,
    locationLink: String,
    reward: String = "",
    alternatePhone: String = "",
    lat: Double = 0.0,
    lng: Double = 0.0,
    priority: Boolean = false
): Boolean {
    val user = FirebaseAuth.getInstance().currentUser ?: return false
    val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
    return try {
        FirebaseFirestore.getInstance().collection("lost_pet_alerts")
            .add(
                mapOf(
                    "ownerId" to user.uid,
                    "petName" to petName,
                    "location" to locationLink,
                    "species" to species,
                    "breed" to breed,
                    "lastSeenLocation" to locationLink,
                    "reward" to reward,
                    // Rules require the key 'ownerPhone' (number/string) plus numeric
                    // 'lat' and 'lng'. 'contactPhone' is kept for the in-app readers.
                    "ownerPhone" to contactPhone,
                    "contactPhone" to contactPhone,
                    "alternatePhone" to alternatePhone,
                    "lat" to lat,
                    "lng" to lng,
                    "priority" to priority,
                    "date" to date
                )
            )
            .await()
        true
    } catch (e: Exception) {
        false
    }
}

/**
 * Saves the alert, then pings the relay so the push goes out in seconds.
 *
 * Same signature as before on purpose: every existing call site keeps working. The
 * alert is already in Firestore before the ping, so a failed ping cannot lose it -
 * the five-minute cron still covers it.
 */
suspend fun postSosAlert(
    petName: String,
    species: String,
    breed: String,
    contactPhone: String,
    locationLink: String,
    reward: String = "",
    alternatePhone: String = "",
    lat: Double = 0.0,
    lng: Double = 0.0,
    priority: Boolean = false
): Boolean {
    val saved = postSosAlertCore(
        petName, species, breed, contactPhone, locationLink,
        reward, alternatePhone, lat, lng, priority
    )
    if (saved) SosDispatch.dispatch(petName, species, lat, lng)
    return saved
}
