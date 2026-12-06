package com.petpulse.app.data.model

data class KeralaCity(
    val id: String,
    val name: String,
    val district: String,
    val deliveryHub: String,
    val expressAvailable: Boolean = true
)

enum class MarketplaceCategory {
    PET_LISTINGS,
    FOOD,
    MEDICINES,
    GROOMING_SERVICES,
    VET_CONSULTATIONS,
    ACCESSORIES,
    TRAINING
}

/**
 * A lost-pet SOS alert shown in the admin panel (Firestore "lost_pet_alerts").
 * Field names match the document keys written by postSosAlert().
 */
data class AdminLostPetAlert(
    val id: String = "",
    val petName: String = "",
    val species: String = "",
    val breed: String = "",
    val location: String = "",
    val reward: String = "",
    val contactPhone: String = "",
    // Owner's alternate contact number (Firestore: "alternatePhone").
    val alternatePhone: String = "",
    val date: String = "",
    // True when the owner's Care/Premium plan boosted this alert. Defaulted so
    // Firestore reads keep working for documents that predate the field.
    val priority: Boolean = false,
    // Alert coordinates written by postSosAlert() (Firestore: "lat" / "lng").
    // Defaulted to 0.0 so Firestore reads keep working for older documents that
    // predate the field; 0.0 means "no usable coordinates".
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    // The alert owner's uid (Firestore: "ownerId"). Defaulted so Firestore reads
    // keep working for documents that predate the field.
    val ownerId: String = ""
)

data class MarketPet(
    val id: String,
    val name: String,
    val species: String, // Dog, Cat, Bird, Reptile, Rabbit
    val breed: String,
    val age: String,
    val gender: String,
    val city: String, // Kochi, Trivandrum, Kozhikode, Thrissur
    val isImportedExotic: Boolean,
    val importCountry: String? = null,
    val listingType: String, // "Sale" or "Adoption"
    val priceInr: Double, // 0.0 for adoption
    val originalPriceInr: Double? = null,
    val isVaccinated: Boolean = true,
    val isMicrochipped: Boolean = true,
    val certificationDetails: String = "Kerala Kennel / Quarantine Verified",
    val sellerName: String,
    val sellerPhone: String = "",
    val isVerifiedBreeder: Boolean = true,
    val description: String,
    val temperament: String = "Playful & Healthy",
    val photoUris: List<String> = emptyList(), // multiple photos per listing
    // Cloudinary URLs of the listing photos (empty = fall back to photoUris).
    // Defaulted so Firestore toObject() keeps working for listings that predate
    // this field.
    val photoUrls: List<String> = emptyList(),
    // Raw base64 JPEG payloads exactly as stored in Firestore ("photoData").
    // The repository normally turns these into local cache files (photoUris); the
    // payload is kept here as the LAST-RESORT fallback so a listing whose photo
    // exists only as base64 still renders instead of showing a blank box.
    // Defaulted so every existing construction keeps compiling.
    val photoData: List<String> = emptyList(),
    val ownerId: String = "",
    val createdAt: Long = 0L
)

/**
 * Client-side FILTER + SORT state for the Market screen's pet listings.
 *
 * This is pure UI state: it never reaches Firestore. The listings are already
 * loaded into PetViewModel, so every filter below is applied in memory over that
 * loaded list - no query change, no new index, no rules change.
 *
 * Every field carries a default so existing constructions keep compiling.
 * The chip values are canonical English strings (like the existing species /
 * accessory filters) so the filter logic stays stable while the visible labels
 * come from strings.xml.
 */
data class MarketPetFilter(
    val breedQuery: String = "",
    val minPriceInr: String = "",
    val maxPriceInr: String = "",
    // The three literals below mirror the constants of the same meaning in the
    // companion object (a plain literal keeps the default value independent of
    // any declaration order).
    val ageBand: String = "Any",
    val gender: String = "Any",
    val sort: String = "Newest first",
    // Pet SEGMENT. Empty string = every listing (All); otherwise it holds the
    // exact MarketPet.listingType value written by postListing(), i.e. "Sale" or
    // "Adoption". Defaulted to "" so existing constructions mean "All".
    val listingType: String = ""
) {
    /** True when at least one listing filter (not the sort) is narrowing the list. */
    val isActive: Boolean
        get() = breedQuery.isNotBlank() ||
            minPriceInr.isNotBlank() ||
            maxPriceInr.isNotBlank() ||
            ageBand != AGE_BAND_ANY ||
            gender != GENDER_ANY ||
            listingType.isNotBlank()

    companion object {
        const val AGE_BAND_ANY = "Any"
        const val AGE_BAND_UNDER_3M = "Under 3 months"
        const val AGE_BAND_3_TO_12M = "3-12 months"
        const val AGE_BAND_1_TO_2Y = "1-2 years"
        const val AGE_BAND_2Y_PLUS = "2+ years"

        const val GENDER_ANY = "Any"
        const val GENDER_MALE = "Male"
        const val GENDER_FEMALE = "Female"

        const val SORT_NEWEST_FIRST = "Newest first"
        const val SORT_PRICE_LOW_HIGH = "Price low to high"
        const val SORT_PRICE_HIGH_LOW = "Price high to low"

        // SEGMENT values. They are the REAL MarketPet.listingType literals that
        // postListing() writes to Firestore, so the filter never invents a value.
        const val LISTING_TYPE_ALL = ""
        const val LISTING_TYPE_SALE = "Sale"
        const val LISTING_TYPE_ADOPTION = "Adoption"

        val LISTING_TYPES: List<String> = listOf(
            LISTING_TYPE_ALL,
            LISTING_TYPE_SALE,
            LISTING_TYPE_ADOPTION
        )

        val AGE_BANDS: List<String> = listOf(
            AGE_BAND_ANY,
            AGE_BAND_UNDER_3M,
            AGE_BAND_3_TO_12M,
            AGE_BAND_1_TO_2Y,
            AGE_BAND_2Y_PLUS
        )

        val GENDERS: List<String> = listOf(GENDER_ANY, GENDER_MALE, GENDER_FEMALE)

        val SORTS: List<String> = listOf(SORT_NEWEST_FIRST, SORT_PRICE_LOW_HIGH, SORT_PRICE_HIGH_LOW)
    }
}

data class MarketProduct(
    val id: String,
    val name: String,
    val brand: String,
    val category: String, // "Dry Kibble", "Wet Food", "Fresh Meat", "Treats", "Dewormer", "Tick & Flea", "Antibiotics", "Supplements"
    val isMedicine: Boolean = false,
    val prescriptionRequired: Boolean = false,
    val packSize: String, // "3 kg", "100 ml", "10 Tablets"
    val priceInr: Double,
    val originalPriceInr: Double,
    val rating: Double = 0.0,
    val reviewsCount: Int = 0,
    val stockCount: Int = 25,
    val description: String,
    val keyBenefits: List<String> = emptyList(),
    val dosageOrUsage: String = "As recommended on packaging",
    val petType: String = "All",
    val foodType: String = "All",
    val lifeStage: String = "All",
    val photoUris: List<String> = emptyList(),
    // Cloudinary URLs of the product photos (empty = fall back to photoUris).
    val photoUrls: List<String> = emptyList(),
    // Sub-category chip for the Accessories section (Toys / Bed / Clothing /
    // Bowls / Cage & Carrier / Others). Defaulted so Firestore toObject() and
    // existing constructions keep working.
    val subCategory: String = ""
)

data class GroomingServiceItem(
    val id: String,
    val title: String,
    val subTitle: String,
    val isInHomeVan: Boolean = true,
    val durationMinutes: Int = 60,
    val priceInr: Double,
    val originalPriceInr: Double,
    val availableCities: List<String> = listOf("Kochi", "Trivandrum", "Kozhikode", "Thrissur"),
    val perks: List<String>,
    val description: String,
    val rating: Double = 4.9
)

data class VerifiedDoctor(
    val id: String,
    val name: String,
    val degrees: String, // "BVSc & AH, MVSc Surgery"
    val ksvcRegNumber: String, // "KSVC/2018/4821"
    val specialization: String, // "Canine & Feline Surgeon", "Avian & Exotic Specialist"
    val experienceYears: Int,
    val clinicName: String,
    val clinicCity: String,
    val clinicAddress: String,
    val videoConsultFeeInr: Double = 399.0,
    val inPersonConsultFeeInr: Double = 599.0,
    val rating: Double = 0.0,
    val reviewsCount: Int = 0,
    val availableDays: String = "Mon - Sat (9:00 AM - 7:00 PM)",
    val phone: String = "",
    val isEmergencyAvailable: Boolean = true,
    val isOnline: Boolean = false,
    // Admin-controlled ID-verification. Defaults to false: a vet is shown as
    // ID-verified ONLY when the admin has actually set isVerified on the
    // document - never from a fabricated default. Defaults are mandatory for
    // Firestore toObject().
    val isVerified: Boolean = false
)

data class CartItem(
    val id: String,
    val itemId: String,
    val title: String,
    val subtitle: String,
    val priceInr: Double,
    val isMedicine: Boolean = false,
    val prescriptionRequired: Boolean = false,
    val quantity: Int = 1
)

// The REAL order statuses, matching the Firestore order document's `status`
// field (NEW / ASSIGNED / DELIVERED / CANCELLED). There is no device-built
// progression any more: the UI shows only the order's current status.
enum class OrderStatus {
    NEW,
    ASSIGNED,
    DELIVERED,
    CANCELLED
}

data class EscrowOrder(
    val orderId: String,
    val items: List<CartItem>,
    val subtotalInr: Double,
    val deliveryFeeInr: Double,
    // Plan discount actually applied to the order total (Care 10% / Premium 15%).
    // Defaulted so existing constructions and Firestore toObject() keep working.
    val discountInr: Double = 0.0,
    val ecoPackagingFeeInr: Double = 10.0,
    val totalInr: Double,
    val deliveryCity: String,
    val deliveryAddress: String,
    val customerName: String,
    val customerPhone: String,
    val paymentMethod: String, // "Cash on Delivery (COD)" — the app has no online payment SDK
    val isEscrowProtected: Boolean = false,
    val status: OrderStatus = OrderStatus.NEW,
    val deliveryOtp: String = "",
    val deliveryRiderName: String = "",
    val deliveryRiderVehicle: String = "",
    val deliveryRiderPhone: String = "",
    val orderDate: String
)

data class DoctorBooking(
    val bookingId: String,
    val doctorName: String,
    val doctorSpecialization: String,
    val clinicName: String,
    val city: String,
    val consultType: String, // "Video Consultation" or "In-Person Clinic Visit"
    val petName: String,
    val date: String,
    val timeSlot: String,
    val feeInr: Double,
    val status: String = "Confirmed",
    val meetingLinkOrAddress: String = ""
)


// ---------- Owner-managed shop (Firestore-backed) ----------

data class ShopProduct(
    val id: String,
    val name: String,
    val listType: String, // "Food", "Medicine", "Grooming"
    val category: String = "General",
    val priceInr: Double,
    val description: String = "",
    // --- Food categorisation (defaults keep Firestore toObject() working) ---
    val petType: String = "All",    // Dog / Cat / Other / All
    val foodType: String = "All",   // Dry / Wet / Treats / Supplements / All
    val lifeStage: String = "All",  // Puppy & Kitten / Adult / Senior / All
    // --- Sitter / walker trust (defaults keep Firestore toObject() working) ---
    val verified: Boolean = false,
    val photoUris: List<String> = emptyList(),
    // Cloudinary URLs of the product / sitter-place photos
    // (empty = fall back to photoUris).
    val photoUrls: List<String> = emptyList(),
    // Accessories sub-category chip (see MarketProduct.subCategory).
    // Defaulted so Firestore toObject() keeps working for older documents.
    val subCategory: String = ""
)

fun ShopProduct.toMarketProduct() = MarketProduct(
    id = id,
    name = name,
    brand = "Wagmiya",
    category = category.ifBlank { "General" },
    isMedicine = listType == "Medicine",
    packSize = "1 Unit",
    priceInr = priceInr,
    originalPriceInr = priceInr,
    description = description,
    petType = petType,
    foodType = foodType,
    lifeStage = lifeStage,
    photoUris = photoUris,
    photoUrls = photoUrls,
    subCategory = subCategory
)

data class Dealer(
    val id: String,
    val name: String,
    val phone: String,
    val city: String = "Kochi"
)

data class OrderItemSnap(
    val name: String,
    val priceInr: Double,
    val quantity: Int
)

data class AdminOrder(
    val id: String,
    val orderNumber: String,
    val customerName: String,
    val customerPhone: String,
    val address: String,
    val city: String,
    val items: List<OrderItemSnap>,
    val totalInr: Double,
    val status: String = "NEW",
    val dealerName: String = "",
    val dealerPhone: String = "",
    val createdAt: Long = 0L,
    // Optional accident-cover add-on chosen at checkout. Recorded on the order
    // document ("accidentCover") so the team can follow up and activate it via the
    // existing enquiry. Defaulted so Firestore toObject() keeps working for orders
    // that predate this field.
    val accidentCover: Boolean = false,
    // The signed-in customer's uid that placed the order (Firestore: "ownerId").
    // Used by the admin Customers list to group orders per real customer.
    // Defaulted so Firestore toObject() keeps working for documents that predate
    // this field.
    val ownerId: String = "",
    // SOFT-ARCHIVE flag (Firestore: "archived"). When true the order is hidden
    // from every order list - the admin tabs AND the customer's My Orders -
    // instead of being hard-deleted. Defaulted so Firestore toObject() keeps
    // working for documents that predate this field.
    val archived: Boolean = false,
    // Epoch millis the order was archived (0 = never archived). Defaulted.
    val archivedAt: Long = 0L
)

/**
 * Service booking (doctor consultation or trainer on-demand request).
 * Stored in the Firestore "bookings" collection — same pattern as orders.
 */
data class ServiceBooking(
    val id: String,
    val type: String,            // "DOCTOR" | "TRAINER"
    val ownerId: String,
    val customerName: String,
    val customerPhone: String,
    val petName: String,
    val providerName: String,   // doctor name for doctor bookings ("" for trainer)
    val serviceInfo: String,    // "Video Consultation" / "In-Person Clinic Visit" / "Home Training Visit"
    val dateLabel: String,      // "Today" / "Tomorrow" / ...
    val slot: String,           // "10:30 AM - 11:00 AM"
    val notes: String,          // symptoms or training need
    val feeInr: Double,
    val status: String = "NEW", // NEW | CONFIRMED | COMPLETED | CANCELLED
    val assignedName: String = "",
    val assignedPhone: String = "",
    val createdAt: Long = 0L,
    // SOFT-ARCHIVE flag (Firestore: "archived"). When true the booking is hidden
    // from every booking list - the admin tabs AND the customer's My Orders -
    // instead of being hard-deleted. Defaulted so Firestore toObject() keeps
    // working for documents that predate this field.
    val archived: Boolean = false,
    // Epoch millis the booking was archived (0 = never archived). Defaulted.
    val archivedAt: Long = 0L
)

// Help & Support ticket submitted by a user (admin reads/resolves in panel).
data class SupportTicket(
    val id: String = "",
    val category: String = "Other",
    val subject: String = "",
    val details: String = "",
    val contact: String = "",
    val createdAt: Long = 0L,
    val status: String = "New",
    // The uid that filed the ticket (Firestore: "ownerId"). Written by
    // submitSupportTicket() from now on. Tickets filed before this field existed
    // have no ownerId and stay admin-only - firestore.rules keys the owner read
    // on it, and `contact` is free text so it cannot identify anyone.
    val ownerId: String = "",
    // The admin's reply, shown to the owner in the notification inbox and on the
    // ticket itself. Blank until an admin answers. Defaulted so toObject() keeps
    // working for tickets that predate the reply workflow.
    val adminReply: String = "",
    // Epoch millis of that reply (0 = never replied). Defaulted.
    val adminReplyAt: Long = 0L
)

// Animal rescue / cruelty report submitted by a user (admin coordinates rescue).
data class RescueReport(
    val id: String = "",
    val animalType: String = "",
    val description: String = "",
    val location: String = "",
    val contact: String = "",
    val createdAt: Long = 0L,
    val status: String = "New"
)

// Business partner joining form / featured-plan request (admin reviews these).
data class PartnerApplication(
    val id: String = "",
    val kind: String = "Business Partner", // "Business Partner" | "Featured Plan"
    val name: String = "",
    val category: String = "",
    val city: String = "",
    val phone: String = "",
    val planName: String = "",
    val createdAt: Long = 0L,
    val status: String = "NEW",
    // ---- Verification workflow -------------------------------------------
    // PENDING  = submitted, nothing checked yet
    // VERIFIED = documents checked, the "Verified" badge may be shown
    // REJECTED = checked and refused; rejectReason says why
    // Every field is defaulted so Firestore toObject() keeps working for
    // applications that predate the workflow.
    val verificationStatus: String = "PENDING",
    val rejectReason: String = "",
    val docUrl: String = "",
    val verifiedAt: Long = 0L,
    val docExpiry: Long = 0L
)

/**
 * Admin-configured commission settings for a partner in the Wagmiya Partner Ledger.
 * Stored in the Firestore "partner_ledger" collection, keyed by a stable id built
 * from the partner's type, name and phone so a single partner keeps one record.
 * This is NOT a partner model (dealers/vets already exist) - it only holds the
 * admin's commission percent and the paid/unpaid dues flag. Every field has a
 * default so Firestore toObject() keeps working.
 */
data class PartnerCommission(
    val id: String = "",              // stable key: "TYPE|name|phone" (lowercased)
    val partnerName: String = "",
    val partnerType: String = "",      // DEALER | VET | SITTER | TRAINER | GROOMER | OTHER
    val phone: String = "",
    val commissionPercent: Double = 10.0,
    val duesPaid: Boolean = false,
    val updatedAt: Long = 0L
)

/**
 * A customer review for a product or a dealer / service provider.
 * Stored in the Firestore "reviews" collection. Every field carries a default so
 * Firestore toObject() keeps working for documents that predate a field.
 * productId is set for product reviews, dealerName for dealer reviews.
 */
data class Review(
    val id: String = "",
    val productId: String = "",
    val dealerName: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val rating: Int = 0,
    val text: String = "",
    val orderId: String = "",
    val createdAt: Long = 0L
)

/**
 * One admin action recorded in the Firestore "adminLog" collection. Written every
 * time an admin archives (or deletes) an order / booking. Every field carries a
 * default so Firestore toObject() keeps working. Admin-only read/write per rules.
 */
data class AdminLogEntry(
    val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",      // e.g. ARCHIVE_ORDER, ARCHIVE_BOOKING
    val targetType: String = "",  // e.g. order, booking
    val targetId: String = "",
    val at: Long = 0L             // epoch millis
)

/**
 * A user-submitted report about a community post, market listing or found report.
 * Stored in the Firestore "reports" collection under a DETERMINISTIC document id
 * "{targetType}_{targetId}_{reporterUid}" so one report per user per target is
 * enforced simply (a repeat write lands on the same document and is denied by
 * rules). Every field carries a default so Firestore toObject() keeps working.
 */
data class ContentReport(
    val id: String = "",
    val reporterUid: String = "",
    val targetType: String = "",  // community_post | market_listing | found_report
    val targetId: String = "",
    val reason: String = "",
    val createdAt: Long = 0L
)
