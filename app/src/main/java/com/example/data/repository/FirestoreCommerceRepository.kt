package com.petpulse.app.data.repository

import com.petpulse.app.data.trackLoading
import com.petpulse.app.data.AppDataStatus
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.petpulse.app.data.model.AdminLogEntry
import com.petpulse.app.data.model.AdminLostPetAlert
import com.petpulse.app.data.model.ContentReport
import com.petpulse.app.data.model.FoundPetReport
import com.petpulse.app.data.model.LostPetAlert
import com.petpulse.app.data.model.AdminOrder
import com.petpulse.app.data.model.CommunityPost
import com.petpulse.app.data.model.NewsPost
import com.petpulse.app.data.model.PartnerApplication
import com.petpulse.app.data.model.RescueReport
import com.petpulse.app.data.model.SupportTicket
import com.petpulse.app.data.model.Dealer
import com.petpulse.app.data.model.OrderItemSnap
import com.petpulse.app.data.model.PartnerCommission
import com.petpulse.app.data.model.Review
import com.petpulse.app.data.model.ServiceBooking
import com.petpulse.app.data.model.ShopProduct
import com.petpulse.app.data.model.VerifiedDoctor
import com.petpulse.app.data.remote.CloudinaryUploader
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Commerce backend: owner-added products, customer orders, and dealers.
 * Firestore rules enforce that only the account listed in `admins` can
 * write products/dealers or see orders. Everyone can read products.
 */
class FirestoreCommerceRepository(private val appContext: Context) {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    // Single background thread for the products listener, so the base64 photo
    // decode + cache-file write in toShopProduct() never runs on the main
    // thread. Mirrors FirestoreMarketplaceRepository.bgExecutor.
    private val bgExecutor = Executors.newSingleThreadExecutor()

    companion object {
        // Generous read ceiling for whole-collection listeners: large enough that a
        // real admin/user list is never truncated, small enough that reads cannot
        // grow without limit. community_posts / news_posts keep their own 100.
        private const val LISTEN_LIMIT = 200L
    }

    // ---------- admin gate ----------
    fun observeIsAdmin(): Flow<Boolean> = callbackFlow {
        val registration = arrayOfNulls<ListenerRegistration>(1)
        val authListener = FirebaseAuth.AuthStateListener { fa ->
            registration[0]?.remove()
            val email = fa.currentUser?.email?.lowercase()
            if (email == null) {
                trySend(false)
                return@AuthStateListener
            }
            registration[0] = db.collection("admins").document(email)
                .addSnapshotListener { snap, err ->
                    trySend(err == null && snap != null && snap.exists())
                }
        }
        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            registration[0]?.remove()
        }
    }.trackLoading("isAdmin")

    // ---------- products ----------
    fun observeProducts(): Flow<List<ShopProduct>> = callbackFlow {
        val sub = db.collection("products").limit(LISTEN_LIMIT).addSnapshotListener(bgExecutor) { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "products listen failed", err)
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toShopProduct() } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }.trackLoading("products")

    private fun DocumentSnapshot.toShopProduct(): ShopProduct? {
        return try {
        @Suppress("UNCHECKED_CAST")
        val photoData: List<String> = (get("photoData") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val photoUrls: List<String> = (get("photoUrls") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        ShopProduct(
            id = id,
            name = getString("name") ?: return null,
            listType = getString("listType") ?: "Food",
            category = getString("category") ?: "General",
            priceInr = getDouble("priceInr") ?: 0.0,
            description = getString("description") ?: "",
            petType = getString("petType") ?: "All",
            foodType = getString("foodType") ?: "All",
            lifeStage = getString("lifeStage") ?: "All",
            verified = getBoolean("verified") ?: false,
            subCategory = getString("subCategory") ?: "",
            photoUris = photoData.mapIndexed { i, b64 -> productPhotoFileFor(id, i, b64) }.filter { it.isNotBlank() },
            photoUrls = photoUrls
        )
        } catch (e: Exception) {
            Log.e("FsCommerce", "Skipping malformed product ${id}", e)
            null
        }
    }

    suspend fun addProduct(p: ShopProduct, photoUris: List<Uri> = emptyList()): Result<Unit> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            // Cloudinary first: store good-size hosted URLs. Only photos whose upload
            // fails fall back to the old base64-in-document behaviour, so nothing
            // breaks before the owner pastes his Cloudinary values.
            val urls = mutableListOf<String>()
            val photos = mutableListOf<String>()
            for (uri in photoUris.take(3)) {
                val url = CloudinaryUploader.uploadImage(appContext, uri).getOrNull()
                if (url != null) urls.add(url)
                else compressProductPhotoToBase64(uri)?.let { photos.add(it) }
            }
            db.collection("products").document().set(
                mapOf(
                    "name" to p.name,
                    "listType" to p.listType,
                    "category" to p.category,
                    "priceInr" to p.priceInr,
                    "description" to p.description,
                    "petType" to p.petType,
                    "foodType" to p.foodType,
                    "lifeStage" to p.lifeStage,
                    "verified" to p.verified,
                    "subCategory" to p.subCategory,
                    "photoData" to photos,
                    "photoUrls" to urls,
                    "createdAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Decodes a stored base64 sitter photo into a cache file and returns its path for Coil. */
    private fun productPhotoFileFor(docId: String, index: Int, base64Data: String): String {
        return try {
            val dir = File(appContext.cacheDir, "sitter_photos").apply { mkdirs() }
            val f = File(dir, "${docId}_${index}.jpg")
            if (!f.exists()) {
                f.writeBytes(Base64.decode(base64Data, Base64.NO_WRAP))
            }
            f.absolutePath
        } catch (e: Exception) {
            Log.e("FsCommerce", "sitter photo decode failed for ${docId}/${index}", e)
            ""
        }
    }

    /** Downscale + JPEG-compress a picked photo, return base64 (or null). */
    private suspend fun compressProductPhotoToBase64(uri: Uri): String? {
        return withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1000 * 2) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (decoded == null) {
                    null
                } else {
                    val scale = minOf(1f, 1000f / maxOf(decoded.width, decoded.height, 1))
                    val bmp = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * scale).toInt().coerceAtLeast(1),
                            (decoded.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else decoded
                    val out = ByteArrayOutputStream()
                    var quality = 78
                    bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    while (out.size() > 110_000 && quality > 30) {
                        quality -= 16
                        out.reset()
                        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    }
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }
            } catch (e: Exception) {
                Log.e("FsCommerce", "sitter photo compress failed", e)
                null
            }
        }
    }

    suspend fun deleteProduct(id: String): Result<Unit> = try {
        db.collection("products").document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- dealers ----------
    fun observeDealers(): Flow<List<Dealer>> = callbackFlow {
        val sub = db.collection("dealers").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull {
                try {
                    val dealerName = it.getString("name")
                    if (dealerName.isNullOrBlank()) {
                        null
                    } else {
                        Dealer(
                            id = it.id,
                            name = dealerName,
                            phone = it.getString("phone") ?: "",
                            city = it.getString("city") ?: "Kochi"
                        )
                    }
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }.trackLoading("dealers")

    suspend fun addDealer(d: Dealer): Result<Unit> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            db.collection("dealers").document().set(
                mapOf("name" to d.name, "phone" to d.phone, "city" to d.city)
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteDealer(id: String): Result<Unit> = try {
        db.collection("dealers").document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- orders ----------
    fun observeOrders(): Flow<List<AdminOrder>> = callbackFlow {
        val sub = db.collection("orders").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "orders listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toAdminOrder() }
                    ?.filter { !it.archived }
                    ?.sortedByDescending { it.createdAt }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("orders")

    /** Live orders of the signed-in customer only (for the My Orders screen). */
    fun observeMyOrders(): Flow<List<AdminOrder>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val sub = db.collection("orders").whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    AppDataStatus.report(err)
                    Log.e("FsCommerce", "my orders listen failed", err)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents
                        ?.mapNotNull { it.toAdminOrder() }
                        ?.filter { !it.archived }
                        ?.sortedByDescending { it.createdAt }
                        ?: emptyList()
                )
            }
        awaitClose { sub.remove() }
    }.trackLoading("myOrders")

    private fun DocumentSnapshot.toAdminOrder(): AdminOrder? = try {
        val rawItems = (get("items") as? List<*>).orEmpty()
        AdminOrder(
            id = id,
            orderNumber = getString("orderNumber") ?: id.takeLast(6),
            customerName = getString("customerName") ?: "",
            customerPhone = getString("customerPhone") ?: "",
            address = getString("address") ?: "",
            city = getString("city") ?: "",
            items = rawItems.mapNotNull { raw ->
                val m = raw as? Map<*, *> ?: return@mapNotNull null
                OrderItemSnap(
                    name = m["name"] as? String ?: "",
                    priceInr = (m["price"] as? Number)?.toDouble() ?: 0.0,
                    quantity = (m["qty"] as? Number)?.toInt() ?: 1
                )
            },
            totalInr = getDouble("totalInr") ?: 0.0,
            status = getString("status") ?: "NEW",
            dealerName = getString("dealerName") ?: "",
            dealerPhone = getString("dealerPhone") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            accidentCover = getBoolean("accidentCover") ?: false,
            ownerId = getString("ownerId") ?: "",
            archived = getBoolean("archived") ?: false,
            archivedAt = getLong("archivedAt") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed order ${id}", e)
        null
    }

    suspend fun placeOrder(
        orderNumber: String,
        items: List<OrderItemSnap>,
        totalInr: Double,
        discountInr: Double = 0.0,
        // The pre-discount, pre-delivery value of the basket. Stored so the rules can
        // check that the discount is a sane fraction of what was actually bought,
        // instead of only a fraction of the final total (which a crafted client could
        // set to 1 rupee).
        subtotalInr: Double = 0.0,
        customerName: String,
        customerPhone: String,
        address: String,
        city: String,
        accidentCover: Boolean = false
    ): Result<String> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
        val docRef = db.collection("orders").document()
        docRef.set(
            mapOf(
                "ownerId" to (auth.currentUser?.uid ?: ""),
                "orderNumber" to orderNumber,
                "items" to items.map { mapOf("name" to it.name, "price" to it.priceInr, "qty" to it.quantity) },
                "totalInr" to totalInr,
                "discountInr" to discountInr,
                "subtotalInr" to if (subtotalInr > 0.0) subtotalInr else totalInr + discountInr,
                "customerName" to customerName,
                "customerPhone" to customerPhone,
                "address" to address,
                "city" to city,
                "status" to "NEW",
                "dealerName" to "",
                "dealerPhone" to "",
                "accidentCover" to accidentCover,
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Log.e("FsCommerce", "placeOrder failed", e)
            Result.failure(e)
        }
    }

    suspend fun assignDealer(orderId: String, dealer: Dealer): Result<Unit> = try {
        db.collection("orders").document(orderId).update(
            mapOf("status" to "ASSIGNED", "dealerName" to dealer.name, "dealerPhone" to dealer.phone)
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOrderStatus(orderId: String, status: String): Result<Unit> = try {
        db.collection("orders").document(orderId).update("status", status).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Customer cancels their OWN order while it is still at the "NEW" (Order
     * Placed) status. firestore.rules allow the owner to change exactly ONE field
     * - `status` - and only to "CANCELLED", so this writes exactly that one field.
     * The result is returned so the caller can surface a real error on failure.
     */
    suspend fun cancelOrder(orderId: String): Result<Unit> {
        return try {
            if (orderId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
            db.collection("orders").document(orderId).update("status", "CANCELLED").await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "cancelOrder failed for $orderId", e)
            Result.failure(e)
        }
    }

    /**
     * Delete a single order. Allowed by firestore.rules for an admin OR the
     * order's own owner (resource.data.ownerId == request.auth.uid).
     */
    suspend fun deleteOrder(orderId: String): Result<Unit> {
        return try {
            if (orderId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
            db.collection("orders").document(orderId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "deleteOrder failed for $orderId", e)
            Result.failure(e)
        }
    }

    /**
     * Delete several orders in one go (Reset / clear-finished). Every id is
     * attempted; the call reports failure if ANY delete failed so the UI can
     * show a real error instead of silently claiming success.
     */
    suspend fun deleteOrders(orderIds: List<String>): Result<Unit> {
        return try {
            var firstError: Exception? = null
            orderIds.filter { it.isNotBlank() }.forEach { id ->
                try {
                    db.collection("orders").document(id).delete().await()
                } catch (e: Exception) {
                    Log.e("FsCommerce", "deleteOrders failed for $id", e)
                    if (firstError == null) firstError = e
                }
            }
            val err = firstError
            if (err != null) Result.failure(err) else Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "deleteOrders failed", e)
            Result.failure(e)
        }
    }

    // ---------- bookings (doctor consults + trainer on-demand) ----------

    /** Live stream of ALL bookings (admin panel). */
    fun observeBookings(): Flow<List<ServiceBooking>> = callbackFlow {
        val sub = db.collection("bookings").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "bookings listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toServiceBooking() }
                    ?.filter { !it.archived }
                    ?.sortedByDescending { it.createdAt }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("bookings")

    /** Live bookings of the signed-in customer only (My Bookings tab). */
    fun observeMyBookings(): Flow<List<ServiceBooking>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val sub = db.collection("bookings").whereEqualTo("ownerId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    AppDataStatus.report(err)
                    Log.e("FsCommerce", "my bookings listen failed", err)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents
                        ?.mapNotNull { it.toServiceBooking() }
                        ?.filter { !it.archived }
                        ?.sortedByDescending { it.createdAt }
                        ?: emptyList()
                )
            }
        awaitClose { sub.remove() }
    }.trackLoading("myBookings")

    private fun DocumentSnapshot.toServiceBooking(): ServiceBooking? = try {
        ServiceBooking(
            id = id,
            type = getString("type") ?: "DOCTOR",
            ownerId = getString("ownerId") ?: "",
            customerName = getString("customerName") ?: "",
            customerPhone = getString("customerPhone") ?: "",
            petName = getString("petName") ?: "",
            providerName = getString("providerName") ?: "",
            serviceInfo = getString("serviceInfo") ?: "",
            dateLabel = getString("dateLabel") ?: "",
            slot = getString("slot") ?: "",
            notes = getString("notes") ?: "",
            feeInr = getDouble("feeInr") ?: 0.0,
            status = getString("status") ?: "NEW",
            assignedName = getString("assignedName") ?: "",
            assignedPhone = getString("assignedPhone") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            archived = getBoolean("archived") ?: false,
            archivedAt = getLong("archivedAt") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed booking ${id}", e)
        null
    }

    suspend fun placeBooking(booking: ServiceBooking): Result<String> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            val docRef = db.collection("bookings").document()
            docRef.set(
                mapOf(
                    "type" to booking.type,
                    "ownerId" to (auth.currentUser?.uid ?: ""),
                    "customerName" to booking.customerName,
                    "customerPhone" to booking.customerPhone,
                    "petName" to booking.petName,
                    "providerName" to booking.providerName,
                    "serviceInfo" to booking.serviceInfo,
                    "dateLabel" to booking.dateLabel,
                    "slot" to booking.slot,
                    "notes" to booking.notes,
                    "feeInr" to booking.feeInr,
                    "status" to "NEW",
                    "assignedName" to "",
                    "assignedPhone" to "",
                    "createdAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Log.e("FsCommerce", "placeBooking failed", e)
            Result.failure(e)
        }
    }

    /** Admin assigns a doctor/trainer → booking becomes CONFIRMED with contact details. */
    suspend fun assignBooking(bookingId: String, name: String, phone: String): Result<Unit> = try {
        db.collection("bookings").document(bookingId).update(
            mapOf("status" to "CONFIRMED", "assignedName" to name, "assignedPhone" to phone)
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateBookingStatus(bookingId: String, status: String): Result<Unit> = try {
        db.collection("bookings").document(bookingId).update("status", status).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Delete a single booking. Allowed by firestore.rules for an admin OR the
     * booking's own owner (resource.data.ownerId == request.auth.uid).
     */
    suspend fun deleteBooking(bookingId: String): Result<Unit> {
        return try {
            if (bookingId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
            db.collection("bookings").document(bookingId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "deleteBooking failed for $bookingId", e)
            Result.failure(e)
        }
    }

    /**
     * Delete several bookings in one go (Reset / clear-finished). Every id is
     * attempted; the call reports failure if ANY delete failed.
     */
    suspend fun deleteBookings(bookingIds: List<String>): Result<Unit> {
        return try {
            var firstError: Exception? = null
            bookingIds.filter { it.isNotBlank() }.forEach { id ->
                try {
                    db.collection("bookings").document(id).delete().await()
                } catch (e: Exception) {
                    Log.e("FsCommerce", "deleteBookings failed for $id", e)
                    if (firstError == null) firstError = e
                }
            }
            val err = firstError
            if (err != null) Result.failure(err) else Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "deleteBookings failed", e)
            Result.failure(e)
        }
    }

    // ---------- partner vets (admin-managed, public browse) ----------

    /** Live stream of partner vets added by the owner. */
    fun observeVets(): Flow<List<VerifiedDoctor>> = callbackFlow {
        val sub = db.collection("vets").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "vets listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toVet() }
                    ?.sortedByDescending { (it.experienceYears) }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("vets")

    private fun DocumentSnapshot.toVet(): VerifiedDoctor? {
        return try {
            VerifiedDoctor(
                id = id,
                name = getString("name") ?: return null,
                degrees = getString("degrees") ?: "BVSc & AH",
                ksvcRegNumber = getString("ksvcRegNumber") ?: "",
                specialization = getString("specialization") ?: "Veterinary Physician",
                experienceYears = (getLong("experienceYears") ?: 5L).toInt(),
                clinicName = getString("clinicName") ?: "",
                clinicCity = getString("clinicCity") ?: "Kochi",
                clinicAddress = getString("clinicAddress") ?: "",
                videoConsultFeeInr = getDouble("videoConsultFeeInr") ?: 349.0,
                inPersonConsultFeeInr = getDouble("inPersonConsultFeeInr") ?: 499.0,
                phone = getString("phone") ?: "",
                isOnline = getBoolean("isOnline") ?: false,
                // Read the admin-set verification flag instead of relying on the
                // model default, so an unverified vet is never shown as verified.
                isVerified = getBoolean("isVerified") ?: false
            )
        } catch (e: Exception) {
            Log.e("FsCommerce", "Skipping malformed vet ${id}", e)
            null
        }
    }

    suspend fun addVet(vet: VerifiedDoctor): Result<Unit> = try {
        db.collection("vets").document().set(
            mapOf(
                "name" to vet.name,
                "degrees" to vet.degrees,
                "ksvcRegNumber" to vet.ksvcRegNumber,
                "specialization" to vet.specialization,
                "experienceYears" to vet.experienceYears,
                "clinicName" to vet.clinicName,
                "clinicCity" to vet.clinicCity,
                "clinicAddress" to vet.clinicAddress,
                "videoConsultFeeInr" to vet.videoConsultFeeInr,
                "inPersonConsultFeeInr" to vet.inPersonConsultFeeInr,
                "phone" to vet.phone,
                "isOnline" to vet.isOnline,
                // Persist the admin-set verification flag so it survives a reload.
                "isVerified" to vet.isVerified,
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteVet(vetId: String): Result<Unit> = try {
        db.collection("vets").document(vetId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Admin: flip ONE partner vet's online/offline availability. Updates only
     * that vet's document (the `isOnline` field) so the customer side reflects
     * it live through observeVets(). Fails (rather than silently no-oping) when
     * the id is blank or the write is rejected.
     */
    suspend fun setVetOnline(vetId: String, isOnline: Boolean): Result<Unit> {
        if (vetId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_VET_ID"))
        return try {
            db.collection("vets").document(vetId).update("isOnline", isOnline).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "setVetOnline failed for $vetId", e)
            Result.failure(e)
        }
    }

    // ---------- community posts (Firestore-backed) ----------

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = callbackFlow {
        val sub = db.collection("community_posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    AppDataStatus.report(err)
                    Log.e("FsCommerce", "community posts listen failed", err)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull { it.toCommunityPost() } ?: emptyList()
                )
            }
        awaitClose { sub.remove() }
    }.trackLoading("communityPosts")

    private fun DocumentSnapshot.toCommunityPost(): CommunityPost? {
        return try {
            CommunityPost(
                id = id,
                ownerId = getString("ownerId") ?: "",
                authorName = getString("authorName") ?: "Pet Lover",
                petName = getString("petName") ?: "",
                message = getString("message") ?: return null,
                photoData = getString("photoData") ?: "",
                photoUrl = getString("photoUrl") ?: "",
                createdAt = getLong("createdAt") ?: 0L
            )
        } catch (e: Exception) {
            Log.e("FsCommerce", "Skipping malformed community post", e)
            null
        }
    }

    suspend fun addCommunityPost(authorName: String, petName: String, message: String, photoUri: Uri? = null) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        // Cloudinary first; base64 only if the upload fails.
        val photoUrl = photoUri?.let { CloudinaryUploader.uploadImage(appContext, it).getOrNull() } ?: ""
        val photo = if (photoUrl.isBlank()) {
            photoUri?.let { compressProductPhotoToBase64(it) } ?: ""
        } else ""
        db.collection("community_posts").add(
            mapOf(
                "ownerId" to uid,
                "authorName" to authorName,
                "petName" to petName,
                "message" to message,
                "photoData" to photo,
                "photoUrl" to photoUrl,
                "createdAt" to System.currentTimeMillis()
            )
        ).await()
    }

    suspend fun deleteCommunityPost(postId: String) {
        if (postId.isBlank()) return
        db.collection("community_posts").document(postId).delete().await()
    }

    // ---------- news & events (Firestore-backed "news_posts", public read) ----------

    fun observeNewsPosts(): Flow<List<NewsPost>> = callbackFlow {
        val sub = db.collection("news_posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    AppDataStatus.report(err)
                    Log.e("FsCommerce", "news posts listen failed", err)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull { it.toNewsPost() } ?: emptyList()
                )
            }
        awaitClose { sub.remove() }
    }.trackLoading("newsPosts")

    private fun DocumentSnapshot.toNewsPost(): NewsPost? {
        return try {
            NewsPost(
                id = id,
                title = getString("title") ?: return null,
                body = getString("body") ?: "",
                category = getString("category") ?: "",
                author = getString("author") ?: "Wagmiya",
                photoData = getString("photoData") ?: "",
                photoUrl = getString("photoUrl") ?: "",
                link = getString("link") ?: "",
                createdAt = getLong("createdAt") ?: 0L
            )
        } catch (e: Exception) {
            Log.e("FsCommerce", "Skipping malformed news post", e)
            null
        }
    }

    suspend fun addNewsPost(post: NewsPost, photoUri: Uri? = null): Result<Unit> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            // Cloudinary first; base64 only if the upload fails.
            val photoUrl = photoUri?.let { CloudinaryUploader.uploadImage(appContext, it).getOrNull() } ?: ""
            val photo = if (photoUrl.isBlank()) {
                photoUri?.let { compressProductPhotoToBase64(it) } ?: ""
            } else ""
            db.collection("news_posts").document().set(
                mapOf(
                    "title" to post.title,
                    "body" to post.body,
                    "category" to post.category,
                    "author" to post.author.ifBlank { "Wagmiya" },
                    "photoData" to photo,
                    "photoUrl" to photoUrl,
                    "link" to post.link,
                    "createdAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNewsPost(postId: String): Result<Unit> {
        return try {
            if (postId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
            db.collection("news_posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- admin: lost pet SOS alerts ----------

    fun observeLostPetAlerts(): Flow<List<AdminLostPetAlert>> = callbackFlow {
        val sub = db.collection("lost_pet_alerts")
            .orderBy("date", Query.Direction.DESCENDING)
            .limit(LISTEN_LIMIT)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    AppDataStatus.report(err)
                    Log.e("FsCommerce", "lost alerts listen failed", err)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull { doc ->
                        try {
                            AdminLostPetAlert(
                                id = doc.id,
                                petName = doc.getString("petName") ?: "",
                                species = doc.getString("species") ?: "",
                                breed = doc.getString("breed") ?: "",
                                location = doc.getString("location") ?: "",
                                reward = doc.getString("reward") ?: "",
                                contactPhone = doc.getString("contactPhone") ?: "",
                                alternatePhone = doc.getString("alternatePhone") ?: "",
                                date = doc.getString("date") ?: "",
                                priority = doc.getBoolean("priority") ?: false,
                                // Alert coordinates; absent / malformed decodes to 0.0
                                // ("no usable coordinates"), never a fabricated value.
                                lat = doc.getDouble("lat") ?: 0.0,
                                lng = doc.getDouble("lng") ?: 0.0,
                                // Owner uid; absent on very old documents decodes to "".
                                ownerId = doc.getString("ownerId") ?: ""
                            )
                        } catch (e: Exception) {
                            Log.e("FsCommerce", "Skipping malformed lost alert", e)
                            null
                        }
                    } ?: emptyList()
                )
            }
        awaitClose { sub.remove() }
    }.trackLoading("lostPetAlerts")

    suspend fun deleteLostPetAlert(alertId: String) {
        if (alertId.isBlank()) return
        db.collection("lost_pet_alerts").document(alertId).delete().await()
    }

    // ---------- support tickets (Help & Support) ----------
    fun observeSupportTickets(): Flow<List<SupportTicket>> = callbackFlow {
        val sub = db.collection("support_tickets").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                // Non-admin listeners are denied by rules - just show nothing.
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toSupportTicket() } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }.trackLoading("supportTickets")

    private fun DocumentSnapshot.toSupportTicket(): SupportTicket? = try {
        SupportTicket(
            id = id,
            category = getString("category") ?: "Other",
            subject = getString("subject") ?: "",
            details = getString("details") ?: "",
            contact = getString("contact") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            status = getString("status") ?: "New",
            ownerId = getString("ownerId") ?: "",
            adminReply = getString("adminReply") ?: "",
            adminReplyAt = getLong("adminReplyAt") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed support ticket {id}", e)
        null
    }

    /**
     * Live tickets the signed-in user filed themselves (for the notification inbox).
     *
     * Reads support_tickets where ownerId == uid. Until the rules change in
     * firestore.rules ships, this listener is denied (read is admin-only today), so
     * it reports the denial and emits an empty list - the inbox simply has no
     * support rows. Tickets filed before ownerId existed have no owner and stay
     * admin-only, which is intentional.
     */
    fun observeMySupportTickets(): Flow<List<SupportTicket>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val sub = db.collection("support_tickets")
            .whereEqualTo("ownerId", uid)
            .limit(LISTEN_LIMIT)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    AppDataStatus.report(err)
                    Log.e("FsCommerce", "my support tickets listen failed", err)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents
                        ?.mapNotNull { it.toSupportTicket() }
                        ?.sortedByDescending { it.createdAt }
                        ?: emptyList()
                )
            }
        awaitClose { sub.remove() }
    }.trackLoading("mySupportTickets")

    suspend fun submitSupportTicket(t: SupportTicket): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
        return try {
            db.collection("support_tickets").document().set(
                mapOf(
                    "category" to t.category,
                    "subject" to t.subject,
                    "details" to t.details,
                    "contact" to t.contact,
                    "createdAt" to System.currentTimeMillis(),
                    "status" to "New",
                    // The owner's uid. Without it firestore.rules cannot tell whose
                    // ticket this is (`contact` is free text), so the owner could
                    // never read the reply. Written on every new ticket from now on.
                    "ownerId" to user.uid
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Admin answers a ticket. Writes only the reply fields plus the status, so the
     * admin cannot silently rewrite what the user submitted. Needs the matching
     * support_tickets update rule (see the firestore.rules diff) - today
     * `allow update: if false` blocks this entirely.
     */
    suspend fun replyToSupportTicket(ticketId: String, reply: String): Result<Unit> {
        val text = reply.trim()
        if (ticketId.isBlank() || text.isEmpty()) return Result.failure(IllegalArgumentException("EMPTY_REPLY"))
        return try {
            db.collection("support_tickets").document(ticketId).update(
                mapOf(
                    "adminReply" to text,
                    "adminReplyAt" to System.currentTimeMillis(),
                    "status" to "Answered"
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSupportTicket(id: String): Result<Unit> = try {
        db.collection("support_tickets").document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- animal rescue reports ----------
    fun observeRescueReports(): Flow<List<RescueReport>> = callbackFlow {
        val sub = db.collection("rescue_reports").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toRescueReport() } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }.trackLoading("rescueReports")

    private fun DocumentSnapshot.toRescueReport(): RescueReport? = try {
        RescueReport(
            id = id,
            animalType = getString("animalType") ?: "",
            description = getString("description") ?: "",
            location = getString("location") ?: "",
            contact = getString("contact") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            status = getString("status") ?: "New"
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed rescue report {id}", e)
        null
    }

    suspend fun submitRescueReport(r: RescueReport): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
        return try {
            db.collection("rescue_reports").document().set(
                mapOf(
                    "animalType" to r.animalType,
                    "description" to r.description,
                    "location" to r.location,
                    "contact" to r.contact,
                    "createdAt" to System.currentTimeMillis(),
                    "status" to "New"
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteRescueReport(id: String): Result<Unit> = try {
        db.collection("rescue_reports").document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- partner applications (business join + featured plan requests) ----------
    fun observePartnerApplications(): Flow<List<PartnerApplication>> = callbackFlow {
        val sub = db.collection("partner_applications").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toPartnerApplication() } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }.trackLoading("partnerApplications")

    private fun DocumentSnapshot.toPartnerApplication(): PartnerApplication? = try {
        PartnerApplication(
            id = id,
            kind = getString("kind") ?: "Business Partner",
            name = getString("name") ?: "",
            category = getString("category") ?: "",
            city = getString("city") ?: "",
            phone = getString("phone") ?: "",
            planName = getString("planName") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            status = getString("status") ?: "NEW"
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed partner application", e)
        null
    }

    suspend fun submitPartnerApplication(a: PartnerApplication): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
        return try {
            db.collection("partner_applications").document().set(
                mapOf(
                    "kind" to a.kind,
                    "name" to a.name,
                    "category" to a.category,
                    "city" to a.city,
                    "phone" to a.phone,
                    "planName" to a.planName,
                    "createdAt" to System.currentTimeMillis(),
                    "status" to "NEW"
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Admin: move a partner application through the verification workflow.
     *
     * Only the verification fields are written. The partner's submitted details
     * (name, phone, city) are never touched here, and the Firestore rules reject
     * an update that changes anything else.
     */
    suspend fun setPartnerVerification(
        id: String,
        status: String,
        reason: String = "",
        docUrl: String = "",
        docExpiry: Long = 0L
    ): Result<Unit> {
        return try {
            val patch = mutableMapOf<String, Any>(
                "verificationStatus" to status,
                "rejectReason" to if (status == "REJECTED") reason else "",
                "verifiedAt" to if (status == "VERIFIED") System.currentTimeMillis() else 0L,
                "docExpiry" to docExpiry
            )
            if (docUrl.isNotBlank()) patch["docUrl"] = docUrl
            db.collection("partner_applications").document(id).update(patch).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "setPartnerVerification failed", e)
            Result.failure(e)
        }
    }

    suspend fun deletePartnerApplication(id: String): Result<Unit> = try {
        db.collection("partner_applications").document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- lost-pet alert write (owner SOS, includes alternatePhone) ----------

    /**
     * Persists a lost-pet SOS alert to "lost_pet_alerts". Mirrors the field names
     * written by postSosAlert(), including the owner's alternate contact number.
     */
    suspend fun submitLostPetAlert(alert: LostPetAlert): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date())
            db.collection("lost_pet_alerts").document().set(
                mapOf(
                    "ownerId" to user.uid,
                    "petName" to alert.petName,
                    "location" to alert.lastSeenLocation,
                    "species" to alert.species,
                    "breed" to alert.breed,
                    "lastSeenLocation" to alert.lastSeenLocation,
                    "reward" to alert.rewardAmount,
                    "contactPhone" to alert.contactHelpline,
                    "alternatePhone" to alert.alternatePhone,
                    "date" to date
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "submitLostPetAlert failed", e)
            Result.failure(e)
        }
    }

    // ---------- found reports ("I saw this pet" sightings) ----------

    /** Live stream of ALL sighting reports (admin sees all), newest first. */
    fun observeFoundReports(): Flow<List<FoundPetReport>> = callbackFlow {
        val sub = db.collection("found_reports").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "found reports listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toFoundPetReport() }
                    ?.sortedByDescending { it.createdAt }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("foundReports")

    private fun DocumentSnapshot.toFoundPetReport(): FoundPetReport? = try {
        @Suppress("UNCHECKED_CAST")
        val photoData: List<String> = (get("photoData") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val photoUrls: List<String> = (get("photoUrls") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        FoundPetReport(
            id = id,
            alertId = getString("alertId") ?: "",
            petName = getString("petName") ?: "",
            photoData = photoData.mapIndexed { i, b64 -> foundPhotoFileFor(id, i, b64) }.filter { it.isNotBlank() },
            photoUrls = photoUrls,
            location = getString("location") ?: "",
            finderPhone = getString("finderPhone") ?: "",
            note = getString("note") ?: "",
            createdAt = getLong("createdAt") ?: 0L,
            ownerNotified = getBoolean("ownerNotified") ?: false
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed found report", e)
        null
    }

    /** Decodes a stored base64 sighting photo into a cache file and returns its path for Coil. */
    private fun foundPhotoFileFor(docId: String, index: Int, base64Data: String): String {
        return try {
            val dir = File(appContext.cacheDir, "found_photos").apply { mkdirs() }
            val f = File(dir, "${docId}_${index}.jpg")
            if (!f.exists()) {
                f.writeBytes(Base64.decode(base64Data, Base64.NO_WRAP))
            }
            f.absolutePath
        } catch (e: Exception) {
            Log.e("FsCommerce", "found photo decode failed for ${docId}/${index}", e)
            ""
        }
    }

    /** Downscale + JPEG-compress a sighting photo, return base64 (or null). Kept under ~110 KB. */
    private suspend fun compressFoundPhotoToBase64(uri: Uri): String? {
        return withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1000 * 2) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (decoded == null) {
                    null
                } else {
                    val scale = minOf(1f, 1000f / maxOf(decoded.width, decoded.height, 1))
                    val bmp = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * scale).toInt().coerceAtLeast(1),
                            (decoded.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else decoded
                    val out = ByteArrayOutputStream()
                    var quality = 78
                    bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    while (out.size() > 110_000 && quality > 30) {
                        quality -= 16
                        out.reset()
                        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    }
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }
            } catch (e: Exception) {
                Log.e("FsCommerce", "found photo compress failed", e)
                null
            }
        }
    }

    /**
     * Stores a sighting report in "found_reports". The single picked photo is
     * compressed to base64 and stored INSIDE the document (no Firebase Storage).
     */
    suspend fun submitFoundReport(report: FoundPetReport, photoUri: Uri?): Result<Unit> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            // Cloudinary first: store good-size hosted URLs. Only a photo whose
            // upload fails falls back to the old base64-in-document behaviour, so
            // nothing breaks before the owner pastes his Cloudinary values.
            val urls = mutableListOf<String>()
            val photos = mutableListOf<String>()
            if (photoUri != null) {
                val url = CloudinaryUploader.uploadImage(appContext, photoUri).getOrNull()
                if (url != null) urls.add(url)
                else compressFoundPhotoToBase64(photoUri)?.let { photos.add(it) }
            }
            db.collection("found_reports").document().set(
                mapOf(
                    "alertId" to report.alertId,
                    "petName" to report.petName,
                    "photoData" to photos,
                    "photoUrls" to urls,
                    "location" to report.location,
                    "finderPhone" to report.finderPhone,
                    "note" to report.note,
                    "createdAt" to System.currentTimeMillis(),
                    "ownerNotified" to false
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "submitFoundReport failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteFoundReport(id: String): Result<Unit> = try {
        db.collection("found_reports").document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- partner ledger (admin commission tracking) ----------

    /**
     * Live stream of the admin's per-partner commission settings. Non-admin
     * listeners are denied by rules and simply see an empty list. The collection
     * holds ONLY the admin-configured percent and paid flag per partner - the
     * partners themselves come from the existing dealers/vets/bookings data.
     */
    fun observePartnerCommissions(): Flow<List<PartnerCommission>> = callbackFlow {
        val sub = db.collection("partner_ledger").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "partner ledger listen failed", err)
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toPartnerCommission() } ?: emptyList())
        }
        awaitClose { sub.remove() }
    }.trackLoading("partnerCommissions")

    private fun DocumentSnapshot.toPartnerCommission(): PartnerCommission? = try {
        PartnerCommission(
            id = id,
            partnerName = getString("partnerName") ?: "",
            partnerType = getString("partnerType") ?: "",
            phone = getString("phone") ?: "",
            commissionPercent = getDouble("commissionPercent") ?: 10.0,
            duesPaid = getBoolean("duesPaid") ?: false,
            updatedAt = getLong("updatedAt") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed partner ledger entry ${id}", e)
        null
    }

    /**
     * Creates/updates the commission settings for one partner, keyed by
     * [PartnerCommission.id]. Only the admin can write here (enforced by rules).
     */
    suspend fun upsertPartnerCommission(entry: PartnerCommission): Result<Unit> {
        if (entry.id.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            db.collection("partner_ledger").document(entry.id).set(
                mapOf(
                    "partnerName" to entry.partnerName,
                    "partnerType" to entry.partnerType,
                    "phone" to entry.phone,
                    "commissionPercent" to entry.commissionPercent,
                    "duesPaid" to entry.duesPaid,
                    "updatedAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "upsertPartnerCommission failed", e)
            Result.failure(e)
        }
    }

    // ---------- reviews (product + dealer ratings, public read) ----------

    /** Live stream of every review (product + dealer). Public read. */
    fun observeReviews(): Flow<List<Review>> = callbackFlow {
        val sub = db.collection("reviews").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "reviews listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toReview() }
                    ?.sortedByDescending { it.createdAt }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("reviews")

    private fun DocumentSnapshot.toReview(): Review? = try {
        Review(
            id = id,
            productId = getString("productId") ?: "",
            dealerName = getString("dealerName") ?: "",
            ownerId = getString("ownerId") ?: "",
            authorName = getString("authorName") ?: "",
            rating = (getLong("rating") ?: 0L).toInt(),
            text = getString("text") ?: "",
            orderId = getString("orderId") ?: "",
            createdAt = getLong("createdAt") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed review ${id}", e)
        null
    }

    /**
     * Persists a review. ownerId is always forced to the signed-in uid so it
     * matches the security rule (request.auth.uid == ownerId).
     */
    suspend fun addReview(review: Review): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            db.collection("reviews").document().set(
                mapOf(
                    "productId" to review.productId,
                    "dealerName" to review.dealerName,
                    "ownerId" to user.uid,
                    "authorName" to review.authorName,
                    "rating" to review.rating,
                    "text" to review.text,
                    "orderId" to review.orderId,
                    "createdAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "addReview failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> = try {
        db.collection("reviews").document(reviewId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ---------- soft archive (replaces hard delete) + admin audit log ----------

    /**
     * Writes one entry to the "adminLog" collection (admin-only per rules).
     * Called every time an admin archives (or deletes) an order / booking. A
     * logging failure never fails the archive itself - it is only logged locally.
     */
    private suspend fun writeAdminLog(action: String, targetType: String, targetId: String) {
        try {
            db.collection("adminLog").document().set(
                mapOf(
                    "actorUid" to (auth.currentUser?.uid ?: ""),
                    "actorEmail" to (auth.currentUser?.email ?: ""),
                    "action" to action,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "at" to System.currentTimeMillis()
                )
            ).await()
        } catch (e: Exception) {
            Log.e("FsCommerce", "writeAdminLog failed", e)
        }
    }

    /**
     * SOFT-ARCHIVE one order instead of deleting it. Sets archived = true and
     * archivedAt = now (an admin update, already permitted by the isAdmin()
     * branch of the orders update rule), then records an adminLog entry.
     */
    suspend fun archiveOrder(orderId: String): Result<Unit> {
        return try {
            if (orderId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
            db.collection("orders").document(orderId).update(
                mapOf("archived" to true, "archivedAt" to System.currentTimeMillis())
            ).await()
            writeAdminLog("ARCHIVE_ORDER", "order", orderId)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "archiveOrder failed for $orderId", e)
            Result.failure(e)
        }
    }

    /**
     * SOFT-ARCHIVE several orders at once (Clear finished). Every id is
     * attempted; the call reports failure if ANY archive failed so the UI can
     * show a real error instead of silently claiming success.
     */
    suspend fun archiveOrders(orderIds: List<String>): Result<Unit> {
        return try {
            var firstError: Exception? = null
            orderIds.filter { it.isNotBlank() }.forEach { id ->
                try {
                    db.collection("orders").document(id).update(
                        mapOf("archived" to true, "archivedAt" to System.currentTimeMillis())
                    ).await()
                    writeAdminLog("ARCHIVE_ORDER", "order", id)
                } catch (e: Exception) {
                    Log.e("FsCommerce", "archiveOrders failed for $id", e)
                    if (firstError == null) firstError = e
                }
            }
            val err = firstError
            if (err != null) Result.failure(err) else Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "archiveOrders failed", e)
            Result.failure(e)
        }
    }

    /**
     * SOFT-ARCHIVE one booking instead of deleting it. Sets archived = true and
     * archivedAt = now (an admin update, already permitted by the isAdmin()
     * branch of the bookings update rule), then records an adminLog entry.
     */
    suspend fun archiveBooking(bookingId: String): Result<Unit> {
        return try {
            if (bookingId.isBlank()) return Result.failure(IllegalArgumentException("EMPTY_ID"))
            db.collection("bookings").document(bookingId).update(
                mapOf("archived" to true, "archivedAt" to System.currentTimeMillis())
            ).await()
            writeAdminLog("ARCHIVE_BOOKING", "booking", bookingId)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "archiveBooking failed for $bookingId", e)
            Result.failure(e)
        }
    }

    /** SOFT-ARCHIVE several bookings at once (Clear finished). Reports failure if ANY failed. */
    suspend fun archiveBookings(bookingIds: List<String>): Result<Unit> {
        return try {
            var firstError: Exception? = null
            bookingIds.filter { it.isNotBlank() }.forEach { id ->
                try {
                    db.collection("bookings").document(id).update(
                        mapOf("archived" to true, "archivedAt" to System.currentTimeMillis())
                    ).await()
                    writeAdminLog("ARCHIVE_BOOKING", "booking", id)
                } catch (e: Exception) {
                    Log.e("FsCommerce", "archiveBookings failed for $id", e)
                    if (firstError == null) firstError = e
                }
            }
            val err = firstError
            if (err != null) Result.failure(err) else Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "archiveBookings failed", e)
            Result.failure(e)
        }
    }

    /** Live stream of the admin audit log, newest first (admin-only per rules). */
    fun observeAdminLog(): Flow<List<AdminLogEntry>> = callbackFlow {
        val sub = db.collection("adminLog").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "adminLog listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toAdminLogEntry() }
                    ?.sortedByDescending { it.at }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("adminLog")

    private fun DocumentSnapshot.toAdminLogEntry(): AdminLogEntry? = try {
        AdminLogEntry(
            id = id,
            actorUid = getString("actorUid") ?: "",
            actorEmail = getString("actorEmail") ?: "",
            action = getString("action") ?: "",
            targetType = getString("targetType") ?: "",
            targetId = getString("targetId") ?: "",
            at = getLong("at") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed adminLog ${id}", e)
        null
    }

    // ---------- content reports (community post / market listing / found report) ----------

    /**
     * Stores a report under the DETERMINISTIC id "{targetType}_{targetId}_{uid}",
     * so a user can hold at most ONE report per target (a repeat write lands on
     * the same document and is denied by the reports create-only rule). The
     * reporterUid is forced to the signed-in uid so it matches the security rule.
     */
    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
            if (targetType.isBlank() || targetId.isBlank()) {
                return Result.failure(IllegalArgumentException("EMPTY_TARGET"))
            }
            val docId = targetType + "_" + targetId + "_" + user.uid
            db.collection("reports").document(docId).set(
                mapOf(
                    "reporterUid" to user.uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to reason,
                    "createdAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FsCommerce", "submitReport failed", e)
            Result.failure(e)
        }
    }

    /** Live stream of every report, newest first (admin-only read per rules). */
    fun observeReports(): Flow<List<ContentReport>> = callbackFlow {
        val sub = db.collection("reports").limit(LISTEN_LIMIT).addSnapshotListener { snap, err ->
            if (err != null) {
                AppDataStatus.report(err)
                Log.e("FsCommerce", "reports listen failed", err)
                return@addSnapshotListener
            }
            trySend(
                snap?.documents
                    ?.mapNotNull { it.toContentReport() }
                    ?.sortedByDescending { it.createdAt }
                    ?: emptyList()
            )
        }
        awaitClose { sub.remove() }
    }.trackLoading("reports")

    private fun DocumentSnapshot.toContentReport(): ContentReport? = try {
        ContentReport(
            id = id,
            reporterUid = getString("reporterUid") ?: "",
            targetType = getString("targetType") ?: "",
            targetId = getString("targetId") ?: "",
            reason = getString("reason") ?: "",
            createdAt = getLong("createdAt") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("FsCommerce", "Skipping malformed report ${id}", e)
        null
    }

    suspend fun deleteReport(reportId: String): Result<Unit> = try {
        db.collection("reports").document(reportId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

}
