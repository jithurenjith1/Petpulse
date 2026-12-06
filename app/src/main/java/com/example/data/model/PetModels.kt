package com.petpulse.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_pets")
data class UserPet(
    // autoGenerate primary key. Default 0L means a freshly-built UserPet is a
    // BRAND-NEW pet: Room generates a new row id (so new pets are APPENDED, never
    // replacing an existing row) and FirestorePetRepository.savePet creates a new
    // document. Existing pets carry their real (non-zero) id.
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    // NOTE: every field below defaults to an EMPTY / neutral value. There is no
    // invented demo pet identity (name, microchip, weight, certificate, ...) any
    // more: a UserPet built with defaults represents "no pet yet", and the UI
    // shows the real empty state for it (id 0). Defaults are still mandatory so
    // Room and Firestore toObject() keep working for documents that predate a
    // field.
    val name: String = "",
    val species: String = "",
    val breed: String = "",
    val gender: String = "",
    val ageYears: Int = 0,
    val ageMonths: Int = 0,
    val weightKg: Double = 0.0,
    val microchipNumber: String = "",
    val hasCertificate: Boolean = false,
    val certificateNumber: String = "",
    val certificateIssuedBy: String = "",
    val certificateDate: String = "",
    val favoriteFoods: String = "",
    val favoritePlays: String = "",
    val trainingStatus: String = "",
    val trainingLevel: String = "", // Basic, Advanced, In Progress, Blank
    val trainingMilestones: String = "",
    val avatarRes: String = "",
    val photoUri: String = "",
    val notes: String = "",
    // Free-text result of the Premium "AI Pet Photo Analysis" feature. Defaulted so
    // both Room and Firestore toObject() keep working for existing documents.
    val aiAnalysis: String = "",
    // Random, non-guessable id of this pet's PUBLIC QR tag (the "pet_tags"
    // document id). It is NOT the Firestore pet id and NOT the owner uid, so the
    // public page cannot be enumerated. Empty until the owner opens the QR Tag
    // screen; defaulted so Room and Firestore toObject() keep working for pets
    // that predate this field.
    val qrPublicId: String = "",
    // Cloudinary URL of the pet's profile photo. Defaulted so Room and Firestore
    // toObject() keep working for pets that predate this field. Empty means the
    // app falls back to the local `photoUri` (or the default avatar).
    val photoUrl: String = "",
    // Base64 JPEG of the pet's profile photo, stored in the Firestore pet document
    // so a CLOUD-SIDE copy of the photo always exists. The local `photoUri` is a
    // device content:// URI that is dead after an uninstall, so when the Cloudinary
    // upload produced no hosted URL this base64 is the only thing that lets a
    // freshly reinstalled app restore the photo. Defaulted so Room and Firestore
    // toObject() keep working for pets that predate this field. Empty = none.
    val photoData: String = ""
)

/** A real community post, stored in Firestore "community_posts". */
data class CommunityPost(
    val id: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val petName: String = "",
    val message: String = "",
    val photoData: String = "",
    val createdAt: Long = 0L,
    // Cloudinary URL of the post photo (empty = fall back to photoData base64).
    val photoUrl: String = ""
)
data class PetCertificate(
    val id: Long = 0L,
    val petId: Long = 1L,
    val title: String = "",          // "Kennel Club Registration", "Vaccination Certificate"...
    val registrationId: String = "",
    val issuedBy: String = "",
    val issueDate: String = "",
    val photoPaths: List<String> = emptyList(), // local cache files of the stored photos
    val createdAt: Long = 0L,
    // Cloudinary URLs of the certificate photos (empty = fall back to photoPaths).
    val photoUrls: List<String> = emptyList()
)

@Entity(tableName = "vaccination_records")
data class VaccinationRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val petId: Long = 1L,
    val vaccineName: String = "",
    val dateGiven: String = "",
    val nextDueDate: String = "",
    val status: String = "", // "Completed" or "Upcoming"
    val veterinarian: String = "Dr. Sarah Adams (PetCare Clinic)",
    val batchNumber: String = "VAX-2025-08"
)

@Entity(tableName = "medical_reports")
data class MedicalReport(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val petId: Long = 1L,
    val title: String = "",
    val clinicName: String = "",
    val date: String = "",
    val diagnosis: String = "",
    val prescription: String = "",
    val followUpDate: String? = null
)

@Entity(tableName = "lost_pet_alerts")
data class LostPetAlert(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val petName: String,
    val species: String,
    val breed: String,
    val lastSeenLocation: String,
    val distanceKm: Double,
    val rewardAmount: String = "",
    val contactHelpline: String = "",
    val reportedTime: String = "",
    val isResolved: Boolean = false,
    val description: String,
    val collarColor: String = "Blue Tag Collar",
    // Second contact number supplied by the owner (Firestore: "alternatePhone").
    val alternatePhone: String = ""
)

/**
 * An "I saw this pet" sighting report submitted by any signed-in user for a
 * lost-pet alert. Stored in the Firestore "found_reports" collection.
 * Every field has a default so Firestore toObject() keeps working.
 */
data class FoundPetReport(
    val id: String = "",
    val alertId: String = "",
    val petName: String = "",
    val photoData: List<String> = emptyList(),
    // Cloudinary URLs of the sighting photos (empty = fall back to photoData).
    // Defaulted so Firestore toObject() keeps working for reports that predate
    // this field.
    val photoUrls: List<String> = emptyList(),
    val location: String = "",
    val finderPhone: String = "",
    val note: String = "",
    val createdAt: Long = 0L,
    val ownerNotified: Boolean = false
)

@Entity(tableName = "pet_listings")
data class PetListing(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val petName: String,
    val species: String,
    val breed: String,
    val age: String,
    val location: String,
    val description: String,
    val contactNumber: String,
    val listingType: String, // "Adoption" or "Sale"
    val priceEstimate: String = "Free for Adoption",
    val postedBy: String = "Community Member"
)

data class CustomerProfile(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "",
    val isLoggedIn: Boolean = false,
    val memberSince: String = "",
    // Premium gating. "" = free, "care", "premium". Defaults are mandatory so
    // Firestore toObject() keeps working for documents that predate this field.
    val carePlan: String = "",
    // Optional plan expiry as an epoch-millis timestamp (0 = no expiry).
    val carePlanUntil: Long = 0L,
    // Firebase Cloud Messaging registration token for this user's device. Empty
    // until the app registers with FCM (onNewToken) or after sign-in. Defaulted
    // so Firestore toObject() keeps working for documents that predate this field.
    val fcmToken: String = "",
    // Last known device coordinates, used by the 5 km lost-pet SOS push to only
    // notify nearby users. 0.0 means "never recorded" (no location saved yet).
    // Defaulted so Firestore toObject() keeps working for older documents.
    val lastLat: Double = 0.0,
    val lastLng: Double = 0.0,
    // The owner's own choice for the 5 km lost-pet SOS alerts. Defaults to true
    // so existing users keep receiving nearby alerts; when false the sender
    // skips this user's device. Defaulted so Firestore toObject() keeps working
    // for documents that predate this field.
    val sosRadiusEnabled: Boolean = true,
    // When the owner last opened the notification inbox (epoch millis, 0 = never).
    // The bell badge counts the inbox rows newer than this. It lives on the
    // existing profile document, so the inbox still needs no collection of its
    // own; the users/{uid} owner-update rule pins only carePlan / carePlanUntil,
    // so writing this field is already allowed. Defaulted so toObject() keeps
    // working for documents that predate it.
    val notificationsReadAt: Long = 0L
)

data class SpeciesCategory(
    val id: String,
    val name: String,
    val iconEmoji: String,
    val description: String
)

data class FoodItem(
    val name: String,
    val subType: String, // "Dry Food", "Wet Food", "Treats"
    val description: String,
    val recommendedPortion: String,
    val estimatedPrice: String,
    val rating: Double = 4.8
)

data class AccessoryItem(
    val name: String,
    val subType: String, // "Clothing", "Toys", "Wearables", "Other"
    val description: String,
    val estimatedPrice: String,
    val material: String
)

data class HealthCareItem(
    val title: String,
    val subType: String, // "Grooming", "Vaccination", "Checkups", "Treatments"
    val description: String,
    val frequencyOrTimeline: String,
    val estimatedCost: String
)

data class TrainingGuide(
    val title: String,
    val level: String, // "Basic", "Advanced"
    val steps: List<String>,
    val tips: String,
    val recommendedAge: String
)

data class GroomingCenter(
    val name: String,
    val tagLine: String,
    val address: String,
    val distance: String,
    // No rating is stored on a partner: it stays at the default and the partner
    // card shows no stars until the partner genuinely has reviews.
    val rating: Double = 0.0,
    val reviewCount: Int,
    val packages: List<String>,
    val startingPrice: String,
    val phone: String,
    val isFeaturedPartner: Boolean = true,
    // Defaults to false: a partner is only verified after an admin has actually
    // checked the documents. Firestore reads already fall back to false, but a
    // locally built object used to claim verification it had not earned.
    val verified: Boolean = false,
    val verificationId: String = ""
)

data class FoodSubscription(
    val title: String,
    val planType: String, // "Monthly" or "Yearly"
    val comboContents: String,
    val brandsIncluded: String,
    val monthlyEstimate: String,
    val savingsTag: String
)

data class BoardingSitter(
    val name: String,
    val sitterType: String, // "Full Day (24hr)", "Per Day Care", "Pet Night Care", "Feed on Time Only"
    val tagline: String,
    val experience: String,
    // No rating is stored on a partner: it stays at the default and the partner
    // card shows no stars until the partner genuinely has reviews.
    val rating: Double = 0.0,
    val priceEstimate: String,
    val features: List<String>,
    // Defaults to false: a partner is only verified after an admin has actually
    // checked the documents. Firestore reads already fall back to false, but a
    // locally built object used to claim verification it had not earned.
    val verified: Boolean = false,
    val photoUris: List<String> = emptyList(),
    val timeSlots: List<String> = emptyList(),
    // Cloudinary URLs of the place photos (empty = fall back to photoUris).
    val photoUrls: List<String> = emptyList()
)

/**
 * A real news / events post, stored in Firestore "news_posts".
 * Public read (auth-independent); only an admin can write. Every field is
 * defaulted so Firestore's toObject()/map decoding never fails on old docs.
 */
data class NewsPost(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "",
    val author: String = "Wagmiya",
    val photoData: String = "",
    val link: String = "",
    val createdAt: Long = 0L,
    // Cloudinary URL of the news photo (empty = fall back to photoData base64).
    val photoUrl: String = ""
)

/**
 * The PUBLIC, non-sensitive projection of a pet shown when a stranger scans the
 * pet's QR tag. Stored in the Firestore "pet_tags" collection with the random
 * publicId as the document id. It deliberately holds ONLY safe fields - the
 * owner's phone number, email, address and the pet's microchip number are NEVER
 * written here. Every field has a default so Firestore toObject() keeps working.
 */
data class PetTag(
    val publicId: String = "",
    val petName: String = "",
    val species: String = "",
    val breed: String = "",
    val photoData: String = "",   // base64 JPEG of the pet photo, or ""
    val lost: Boolean = false,
    val ownerUid: String = "",
    val createdAt: Long = 0L,
    // Cloudinary URL of the pet photo (empty = fall back to photoData base64).
    val photoUrl: String = ""
)

/**
 * A "someone scanned this pet's tag" notification, created by the public scan
 * page and stored in the Firestore "tag_scans" collection. The owner reads their
 * own rows (matched on ownerUid). message / lat / lng are optional and default
 * to safe values so Firestore toObject() keeps working.
 */
data class TagScan(
    val id: String = "",
    val publicId: String = "",
    val ownerUid: String = "",
    val message: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val createdAt: Long = 0L
)


