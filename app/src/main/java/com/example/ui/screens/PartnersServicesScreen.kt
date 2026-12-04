package com.petpulse.app.ui.screens

import com.petpulse.app.ui.components.maskPhone
import com.petpulse.app.data.model.VerifiedDoctor
import com.petpulse.app.data.model.TrainingGuide
import androidx.compose.ui.res.stringResource
import com.petpulse.app.R


import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.app.data.model.*
import com.petpulse.app.ui.components.IdVerifiedBadge
import com.petpulse.app.ui.theme.*
import com.petpulse.app.ui.viewmodel.PartnerSubTab
import com.petpulse.app.ui.components.EmptyStateCard
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnersServicesScreen(
    currentSubTab: PartnerSubTab,
    onSelectSubTab: (PartnerSubTab) -> Unit,
    boardingType: String,
    onSelectBoardingType: (String) -> Unit,
    groomingCenters: List<GroomingCenter>,
    foodSubscriptions: List<FoodSubscription>,
    boardingSitters: List<BoardingSitter>,
    lostPetAlerts: List<LostPetAlert>,
    petListings: List<PetListing>,
    gpsTrackers: List<ShopProduct>,
    newsPosts: List<NewsPost> = emptyList(),
    onTriggerSosDialog: () -> Unit,
    onAddListingDialog: () -> Unit,
    onPartnerJoinClick: (String) -> Unit,
    onActionNotification: (String) -> Unit,
    onSubmitSupportTicket: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onSubmitRescueReport: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onBookSitter: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onSubscribePlan: (String, String, String) -> Unit = { _, _, _ -> },
    onSubmitPartnerApplication: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    trainerPartners: List<BoardingSitter> = emptyList(),
    trainerSpeciality: String = "",
    onSelectTrainerSpeciality: (String) -> Unit = {},
    activePetName: String = "",
    // Vets and training guides moved here from the Market tab so all services live
    // in one place. Both default to empty so older call sites still compile.
    doctors: List<VerifiedDoctor> = emptyList(),
    onBookDoctor: (VerifiedDoctor) -> Unit = {},
    trainingGuides: List<TrainingGuide> = emptyList(),
    modifier: Modifier = Modifier
) {
    var showBusinessPartnerDialog by remember { mutableStateOf(false) }
    var partnerCategoryToJoin by remember { mutableStateOf("Grooming Salon") }
    var showPartnerCategoryMenu by remember { mutableStateOf(false) }
    var showFeaturedPlansDialog by remember { mutableStateOf(false) }
    var sitterToBook by remember { mutableStateOf<BoardingSitter?>(null) }
    // Landing page: show the card grid until a service is picked.
    var showServiceGrid by remember { mutableStateOf(true) }
    // Hoisted above the LazyColumn on purpose: state is never remembered inside a
    // lazy content lambda.
    var callbackTarget by remember { mutableStateOf<GroomingCenter?>(null) }
    // Pet taxi / ambulance request. Submits a normal support ticket so the admin sees
    // it in the Support tab - no new collection, no server work.
    var showTransportDialog by remember { mutableStateOf(false) }
    // The contact on a callback or a taxi request must be a phone number, not whatever
    // the sign-in provider happened to give us. A Google or email sign-in has no
    // phoneNumber, and the ticket used to arrive in the admin panel with an email that
    // nobody can call.
    var contactPhone by remember { mutableStateOf("") }
    fun contactDigits(): String = contactPhone.filter { it.isDigit() }

    // Callback request. The partner's number stays private; the request travels as a
    // normal support ticket, which the admin already reads in the Support tab.
    val cbTarget = callbackTarget
    if (cbTarget != null) {
        // Captured as a non-null val so the button lambdas never touch a nullable.
        val partner = cbTarget
        AlertDialog(
            onDismissRequest = { callbackTarget = null },
            title = { Text("Request a callback") },
            text = {
                Column {
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Your phone number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "The partner's number is private. Send a request and they will call you back.",
                        fontSize = 13.sp
                    )
                    Text(
                        partner.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        "We pass on the number linked to your account.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val digits = contactDigits()
                    if (digits.length < 10) {
                        onActionNotification("Enter a 10-digit phone number so we can call you back.")
                        return@TextButton
                    }
                    onSubmitSupportTicket(
                        "Callback",
                        "Callback request: " + partner.name,
                        "A customer asked for a callback from " + partner.name +
                            " (" + maskPhone(partner.phone) + "). Please call them back.",
                        contactDigits(),
                        { ok ->
                            onActionNotification(
                                if (ok) "Callback requested. " + partner.name + " will call you shortly."
                                else "Could not send the request. Please try again."
                            )
                        }
                    )
                    callbackTarget = null
                }) { Text("Send request") }
            },
            dismissButton = {
                TextButton(onClick = { callbackTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showTransportDialog) {
        AlertDialog(
            onDismissRequest = { showTransportDialog = false },
            title = { Text("Pet taxi / ambulance") },
            text = {
                Column {
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Your phone number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Tell us where to pick up and where to go. We call you back to " +
                            "confirm the vehicle and the fare before anything is booked.",
                        fontSize = 13.sp
                    )
                    Text(
                        "For an animal in immediate danger, call 112 first.",
                        fontSize = 12.sp,
                        color = Color(0xFFBF360C),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val digits = contactDigits()
                    if (digits.length < 10) {
                        onActionNotification("Enter a 10-digit phone number so we can call you back.")
                        return@TextButton
                    }
                    onSubmitSupportTicket(
                        "Pet transport",
                        "Pet taxi request",
                        "A customer asked for pet transport. Call them back to confirm the " +
                            "pickup, the destination and the fare.",
                        contactDigits(),
                        { ok ->
                            onActionNotification(
                                if (ok) "Request sent. We will call you to confirm the ride."
                                else "Could not send the request. Please try again."
                            )
                        }
                    )
                    showTransportDialog = false
                }) { Text("Request a ride") }
            },
            dismissButton = {
                TextButton(onClick = { showTransportDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("partners_services_screen"),
        contentPadding = PaddingValues(bottom = 90.dp, top = 8.dp)
    ) {
        // 1. Partner Hub Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BluePrimaryDark)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AccentAmber)
                            Text(
                                text = stringResource(R.string.partners_verified_business_care_network),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = "Partner grooming salons, curated subscriptions, 24hr sitters (Dora), 5km Lost Pet SOS & GPS tagging.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1E4FF)
                    )

                    Button(
                        onClick = { showPartnerCategoryMenu = true },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentAmber),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Handshake, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.partners_join_as_business_partner), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    DropdownMenu(
                        expanded = showPartnerCategoryMenu,
                        onDismissRequest = { showPartnerCategoryMenu = false }
                    ) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.partners_food_accessories)) }, onClick = { partnerCategoryToJoin = "Food & Accessories"; showPartnerCategoryMenu = false; showBusinessPartnerDialog = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.partners_pet_trainers)) }, onClick = { partnerCategoryToJoin = "Pet Trainers"; showPartnerCategoryMenu = false; showBusinessPartnerDialog = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.partners_veterinary_doctors_clinics)) }, onClick = { partnerCategoryToJoin = "Veterinary Doctors & Clinics"; showPartnerCategoryMenu = false; showBusinessPartnerDialog = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.partners_boarding)) }, onClick = { partnerCategoryToJoin = "Boarding"; showPartnerCategoryMenu = false; showBusinessPartnerDialog = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.partners_sales)) }, onClick = { partnerCategoryToJoin = "Sales"; showPartnerCategoryMenu = false; showBusinessPartnerDialog = true })
                    }
                }
            }
        }

        // 1b. Featured Listings Promotion (Revenue)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFA87A1F))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = Color(0xFFA87A1F),
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.partners_get_featured_top_placement),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF8A6D1C)
                        )
                        Text(
                            "Free during launch. Placement is first come, first served, and it costs nothing until we say otherwise in writing.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showFeaturedPlansDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFFA87A1F),
                            contentColor = Color.Black
                        )
                    ) {
                        Text(stringResource(R.string.partners_promote), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Service hub — a two-column card grid instead of 8 numbered tabs.
        item {
            if (showServiceGrid) {
                ServiceHubGrid(
                    header = "Services & partners",
                    helper = "Pick what you need. Each card does one job.",
                    items = listOf(
                        HubItem(PartnerSubTab.GROOMING_CENTERS.name, "\u2702\uFE0F", "Grooming", "Salons near you"),
                        HubItem(PartnerSubTab.VET_CONSULTATIONS.name, "\uD83E\uDE7A", "Vets", "Consult & clinics"),
                        HubItem(PartnerSubTab.PET_BOARDING.name, "\uD83C\uDFE1", "Boarding", "Sitters & stays"),
                        HubItem(PartnerSubTab.TRAINERS.name, "\uD83C\uDF93", "Training", "Trainers & videos"),
                        HubItem(PartnerSubTab.FIND_MY_PET.name, "\uD83D\uDEA8", "Lost pet", "Alerts & GPS"),
                        HubItem(PartnerSubTab.SALE_AND_ADOPTION.name, "\uD83D\uDC3E", "Adopt / sell", "Pet listings"),
                        HubItem(PartnerSubTab.FOOD_SUBSCRIPTION.name, "\uD83D\uDCE6", "Subscriptions", "Repeat food orders"),
                        HubItem(PartnerSubTab.SUPPORT.name, "\uD83C\uDD98", "Help & rescue", "Support & rescues"),
                        // "What's new" is deliberately NOT here. It lives in the Wagmiya hub,
                        // which is the one home for things that are not a bookable service.
                        // Two entry points for one screen is what made the app feel crowded.
                        HubItem("PET_TRANSPORT", "\uD83D\uDE95", "Pet taxi", "Ambulance & rides"),
                        HubItem("PET_PHOTOGRAPHY", "\uD83D\uDCF7", "Photography", "Coming soon"),
                        HubItem("MICROCHIPPING", "\uD83D\uDD16", "Microchipping", "Coming soon")
                    ),
                    soonIds = setOf("PET_PHOTOGRAPHY", "MICROCHIPPING"),
                    selectedId = currentSubTab.name,
                    onSelect = { id ->
                        if (id == "PET_TRANSPORT") {
                            showTransportDialog = true
                        } else {
                            PartnerSubTab.values().firstOrNull { it.name == id }?.let { picked ->
                                onSelectSubTab(picked)
                                showServiceGrid = false
                            }
                        }
                    }
                )
            } else {
                val icon = when (currentSubTab) {
                    PartnerSubTab.GROOMING_CENTERS -> "\u2702\uFE0F"
                    PartnerSubTab.VET_CONSULTATIONS -> "\uD83E\uDE7A"
                    PartnerSubTab.FOOD_SUBSCRIPTION -> "\uD83D\uDCE6"
                    PartnerSubTab.PET_BOARDING -> "\uD83C\uDFE1"
                    PartnerSubTab.FIND_MY_PET -> "\uD83D\uDEA8"
                    PartnerSubTab.SALE_AND_ADOPTION -> "\uD83D\uDC3E"
                    PartnerSubTab.NEWS_AND_EVENTS -> "\uD83D\uDCF0"
                    PartnerSubTab.SUPPORT -> "\uD83C\uDD98"
                    PartnerSubTab.TRAINERS -> "\uD83C\uDF93"
                }
                val label = when (currentSubTab) {
                    PartnerSubTab.GROOMING_CENTERS -> "Grooming"
                    PartnerSubTab.VET_CONSULTATIONS -> "Vets"
                    PartnerSubTab.FOOD_SUBSCRIPTION -> "Subscriptions"
                    PartnerSubTab.PET_BOARDING -> "Boarding & sitters"
                    PartnerSubTab.FIND_MY_PET -> "Lost pet & GPS"
                    PartnerSubTab.SALE_AND_ADOPTION -> "Sale & adoption"
                    PartnerSubTab.NEWS_AND_EVENTS -> stringResource(R.string.partners_tab_whatsnew)
                    PartnerSubTab.SUPPORT -> "Help & rescue"
                    PartnerSubTab.TRAINERS -> stringResource(R.string.partners_trainers_behaviour)
                }
                ServiceHubCollapsedBar(
                    icon = icon,
                    title = label,
                    subtitle = "Tap All services to switch",
                    onBack = { showServiceGrid = true }
                )
            }
        }

        // 3. Submenu Dynamic Content
        if (!showServiceGrid) {
        when (currentSubTab) {
            PartnerSubTab.VET_CONSULTATIONS -> {
                // Moved from the Market tab: verified vets for tele-consults.
                item {
                    MarketSectionHeader(
                        title = "Consult a vet",
                        subtitle = "Verified vets for tele-consults, vaccinations and check-ups",
                        icon = Icons.Default.LocalHospital
                    )
                }
                if (doctors.isEmpty()) {
                    item {
                        EmptyMarketState(message = "No vets listed in your region yet.")
                    }
                }
                items(doctors, key = { "vet_" + it.id }) { doctor ->
                    VerifiedDoctorCard(
                        doctor = doctor,
                        onBook = { onBookDoctor(doctor) }
                    )
                }
            }

            PartnerSubTab.GROOMING_CENTERS -> {
                // Section 1: Grooming Centers Nearby
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.partners_nearby_partner_grooming_salons),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BluePrimaryDark
                        )
                        Text(
                            text = "Verified grooming entities registered with our partner network",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(groomingCenters.sortedByDescending { it.isFeaturedPartner }) { center ->
                    GroomingCenterCard(
                        center = center,
                        onBookClick = { onActionNotification("Booking appointment at ${center.name}") },
                        onCallClick = { callbackTarget = center }
                    )
                }

                // Partner Join Callout
                item {
                    PartnerJoinCalloutCard(
                        title = "Own a Pet Grooming Center?",
                        description = "Join Wagmiya as a certified Grooming Business Entity to receive direct customer bookings.",
                        onJoinClick = {
                            partnerCategoryToJoin = "Grooming Salon"
                            showBusinessPartnerDialog = true
                        }
                    )
                }
            }

            PartnerSubTab.FOOD_SUBSCRIPTION -> {
                // Section 2: Food & Accessories Subscription
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.partners_pet_food_combos_accessories_subscriptions),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BluePrimaryDark
                        )
                        Text(
                            text = "Choose monthly or yearly recurring bundles with verified partner brands",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(foodSubscriptions) { sub ->
                    SubscriptionCard(
                        subscription = sub,
                        onSubscribe = { onSubscribePlan(sub.title, sub.planType, sub.monthlyEstimate) }
                    )
                }
            }

            PartnerSubTab.PET_BOARDING -> {
                // Section 3: Pet Boarding (4 Submenus)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.partners_pet_boarding_sitter_network),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BluePrimaryDark
                        )

                        // 4 Boarding Submenus
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Full Day (24hr)",
                                "Per Day Care",
                                "Pet Night Care",
                                "Feed on Time Only",
                                "Pet Walker"
                            ).forEach { type ->
                                FilterChip(
                                    selected = boardingType == type,
                                    onClick = { onSelectBoardingType(type) },
                                    label = { Text(type, fontSize = 11.sp) },
                                    modifier = Modifier.testTag("boarding_filter_$type")
                                )
                            }
                        }
                    }
                }

                val filteredSitters = boardingSitters.filter { it.sitterType == boardingType }
                if (filteredSitters.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = stringResource(R.string.empty_filter_title),
                            body = stringResource(R.string.empty_filter_body),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    items(filteredSitters) { sitter ->
                        BoardingSitterCard(
                            sitter = sitter,
                            onBook = { sitterToBook = sitter }
                        )
                    }
                }

                // Become a verified partner — opens the existing business/partner
                // onboarding dialog (same flow used across the partner hub).
                item {
                    PartnerJoinCalloutCard(
                        title = stringResource(R.string.verified_become_partner_title),
                        description = stringResource(R.string.verified_become_partner_desc),
                        onJoinClick = {
                            partnerCategoryToJoin = "Boarding"
                            showBusinessPartnerDialog = true
                        }
                    )
                }
            }

            PartnerSubTab.FIND_MY_PET -> {
                // Section 4: Find My Pet (5km SOS alert & GPS Tag)
                item {
                    val connectingHelplineText = stringResource(R.string.partners_connecting_helpline, HelplineWhatsAppDigits)
                    FindMyPetSection(
                        lostAlerts = lostPetAlerts,
                        gpsTrackers = gpsTrackers,
                        onBroadcastClick = onTriggerSosDialog,
                        onCallHelpline = { onActionNotification(connectingHelplineText) }
                    )
                }
            }

            PartnerSubTab.SALE_AND_ADOPTION -> {
                // Section 5: Pet for Sale & Adoption
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.partners_adoption_pet_listings),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BluePrimaryDark
                            )
                            Text(
                                text = "Post rescue adoptions or browse verified listings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = onAddListingDialog,
                            colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp).testTag("post_pet_listing_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.partners_post_pet), fontSize = 12.sp)
                        }
                    }
                }

                items(petListings, key = { it.id }) { listing ->
                    PetListingCard(
                        listing = listing,
                        onContact = { onActionNotification("Contacting ${listing.postedBy} at ${listing.contactNumber}") }
                    )
                }
            }

            PartnerSubTab.SUPPORT -> {
                // Section 7: Help & Support, Rescue, Donate
                item {
                    HelpAndRescueSection(
                        onSubmitSupportTicket = onSubmitSupportTicket,
                        onSubmitRescueReport = onSubmitRescueReport,
                        onNotify = onActionNotification
                    )
                }
            }

            PartnerSubTab.NEWS_AND_EVENTS -> {
                // Real admin-created news & events from the "news_posts" collection.
                if (newsPosts.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.whatsnew_empty_title),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    items(newsPosts, key = { it.id }) { post ->
                        NewsPostCard(post = post, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }

            PartnerSubTab.TRAINERS -> {
                // Training guides moved here from the Market tab, so the Services
                // Training tab is the single place for programmes AND trainers.
                item {
                    MarketSectionHeader(
                        title = "Training guides",
                        subtitle = "Basic to advanced programmes for your pet",
                        icon = Icons.Default.School
                    )
                }
                if (trainingGuides.isEmpty()) {
                    item {
                        EmptyMarketState(message = "No training guides published yet.")
                    }
                }
                items(trainingGuides, key = { "tg_" + it.title }) { guide ->
                    TrainingGuideCard(guide = guide)
                }

                // Section 8: Trainers & Behaviour — partner-listed trainers and
                // behaviourists, reusing the same listing + booking pattern as
                // boarding / sitters (Products collection, listType "Trainer").
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.partners_trainers_network),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BluePrimaryDark
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                stringResource(R.string.partners_trainers_speciality_trainer) to "Trainer",
                                stringResource(R.string.partners_trainers_speciality_behaviourist) to "Behaviourist",
                                stringResource(R.string.partners_trainers_speciality_obedience) to "Obedience"
                            ).forEach { pair ->
                                FilterChip(
                                    selected = trainerSpeciality == pair.second,
                                    onClick = { onSelectTrainerSpeciality(pair.second) },
                                    label = { Text(pair.first, fontSize = 11.sp) },
                                    modifier = Modifier.testTag("trainer_filter_" + pair.second)
                                )
                            }
                        }
                    }
                }

                val filteredTrainers = trainerPartners.filter { it.sitterType == trainerSpeciality }
                if (filteredTrainers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = stringResource(R.string.empty_filter_title),
                            body = stringResource(R.string.empty_filter_body),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    items(filteredTrainers) { trainer ->
                        BoardingSitterCard(
                            sitter = trainer,
                            onBook = { sitterToBook = trainer }
                        )
                    }
                }

                // Become a verified trainer / behaviourist partner — same dialog
                // used across the partner hub.
                item {
                    PartnerJoinCalloutCard(
                        title = stringResource(R.string.verified_become_partner_title),
                        description = stringResource(R.string.verified_become_partner_desc),
                        onJoinClick = {
                            partnerCategoryToJoin = "Trainer"
                            showBusinessPartnerDialog = true
                        }
                    )
                }
            }
        }
        }
    }

    if (showFeaturedPlansDialog) {
        FeaturedPlansDialog(
            onDismiss = { showFeaturedPlansDialog = false },
            onSubscribe = { planName ->
                showFeaturedPlansDialog = false
                onSubmitPartnerApplication("Featured Plan", "", "", "", "", planName)
                onPartnerJoinClick("Featured plan requested: $planName! Our team will contact you.")
            }
        )
    }

    if (showBusinessPartnerDialog) {
        BusinessPartnerJoinDialog(
            initialCategory = partnerCategoryToJoin,
            onDismiss = { showBusinessPartnerDialog = false },
            onSubmit = { name, category, city, phone ->
                onSubmitPartnerApplication("Business Partner", name, category, city, phone, "")
                onPartnerJoinClick("Application submitted for $name ($category) in $city!")
                showBusinessPartnerDialog = false
            }
        )
    }

    sitterToBook?.let { sitter ->
        SitterBookingDialog(
            sitter = sitter,
            petName = activePetName,
            onConfirm = { date, notes ->
                onBookSitter(sitter.name, sitter.sitterType, sitter.priceEstimate, date, notes)
                sitterToBook = null
            },
            onDismiss = { sitterToBook = null }
        )
    }
}

@Composable
private fun SitterBookingDialog(
    sitter: BoardingSitter,
    petName: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var date by remember { mutableStateOf("Today") }
    var notes by remember { mutableStateOf("") }
    var slot by remember { mutableStateOf(sitter.timeSlots.firstOrNull() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Book " + sitter.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(sitter.sitterType + " \u2022 " + sitter.priceEstimate, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                if (petName.isNotBlank()) {
                    Text("Pet: " + petName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("When do you need the sitter?", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Today", "Tomorrow", "This Weekend").forEach { d ->
                        FilterChip(
                            selected = date == d,
                            onClick = { date = d },
                            label = { Text(d, fontSize = 10.sp) }
                        )
                    }
                }
                if (sitter.timeSlots.isNotEmpty()) {
                    Text("Preferred time", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        sitter.timeSlots.forEach { s ->
                            FilterChip(
                                selected = slot == s,
                                onClick = { slot = s },
                                label = { Text(s, fontSize = 10.sp) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (pet habits, medicines, timing)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Text(
                    "Our team will confirm and connect you with the sitter. Payment after service (COD).",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val merged = if (slot.isBlank()) notes.trim()
                    else "Time: " + slot + if (notes.isBlank()) "" else " | " + notes.trim()
                onConfirm(date, merged)
            }) { Text("Confirm Booking") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ---------------- 1. Grooming Card ----------------
@Composable
fun GroomingCenterCard(
    center: GroomingCenter,
    onBookClick: () -> Unit,
    onCallClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Show studio photo for Wagmiya's Grooming Studio
            if (center.name.contains("Wagmiya's")) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_grooming_studio),
                        contentDescription = stringResource(R.string.partners_grooming_studio_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.partners_featured_partner),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(center.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                        if (center.verified) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = Color(0xFF4CAF50), modifier = Modifier.size(12.dp))
                                    Text(stringResource(R.string.partners_verified), fontSize = 9.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Text(center.tagLine, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text("${center.address} • ${center.distance}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.partners_popular_packages), fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                    center.packages.forEach { pkg ->
                        Text("• $pkg", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.partners_starting_from), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(center.startingPrice, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCallClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.partners_call), fontSize = 11.sp)
                    }

                    Button(
                        onClick = onBookClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(stringResource(R.string.partners_book_spa_slot), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ---------------- 2. Subscriptions Card ----------------
@Composable
fun SubscriptionCard(
    subscription: FoodSubscription,
    onSubscribe: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${subscription.planType.uppercase()} RECURRING PLAN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (subscription.planType == "Yearly") AccentGreen else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(subscription.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AccentAmber.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = subscription.savingsTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB76E00),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text("Combo Items: ${subscription.comboContents}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            Text("Partner Brands: ${subscription.brandsIncluded}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(subscription.monthlyEstimate, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)

                Button(
                    onClick = onSubscribe,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(stringResource(R.string.partners_select_subscription), fontSize = 11.sp)
                }
            }
        }
    }
}

// ---------------- 3. Boarding Sitter Card ----------------
@Composable
fun BoardingSitterCard(
    sitter: BoardingSitter,
    onBook: () -> Unit
) {
    val ctx = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(sitter.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                            if (sitter.verified) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = AccentGreen, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(sitter.experience, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

            }

            Text(sitter.tagline, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)

            // Green ID-verified badge + explanatory line (reuses the admin-set
            // verified flag that is already toggled in the admin console).
            if (sitter.verified) {
                IdVerifiedBadge()
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sitter.features.forEach { feat ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp))
                            Text(feat, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            if (sitter.timeSlots.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sitter.timeSlots.forEach { slot ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                slot,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Prefer the hosted Cloudinary URLs; fall back to the local base64 photos.
            val placePhotos = if (sitter.photoUrls.isNotEmpty()) sitter.photoUrls else sitter.photoUris
            if (placePhotos.isNotEmpty()) {
                Text(
                    "Place photos (" + placePhotos.size + ")",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(placePhotos) { path ->
                        AsyncImage(
                            model = path,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(sitter.priceEstimate, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val msg = "Hello Wagmiya! I want to book " + sitter.sitterType + " with " +
                                sitter.name + " (" + sitter.priceEstimate + ")."
                            val encoded = java.net.URLEncoder.encode(msg, "UTF-8")
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://wa.me/919526632311?text=$encoded")
                                )
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("WhatsApp", fontSize = 11.sp)
                    }
                    Button(
                        onClick = onBook,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(stringResource(R.string.partners_book_care), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ---------------- 4. Find My Pet & GPS Tag ----------------
@Composable
fun FindMyPetSection(
    lostAlerts: List<LostPetAlert>,
    gpsTrackers: List<ShopProduct>,
    onBroadcastClick: () -> Unit,
    onCallHelpline: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 5km SOS Alert Broadcast Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationImportant, contentDescription = null, tint = Color(0xFFD32F2F), modifier = Modifier.size(26.dp))
                        Text(stringResource(R.string.partners_find_my_pet_5km_sos_network), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.error)
                    }
                }

                Text(
                    text = stringResource(R.string.partners_sos_broadcast_desc),
                    fontSize = 12.sp,
                    color = Color(0xFF4A148C)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onBroadcastClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp).testTag("trigger_sos_5km_dialog")
                    ) {
                        Icon(Icons.Default.Emergency, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.partners_broadcast_5km_sos), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onCallHelpline,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.partners_helpline), fontSize = 12.sp)
                    }
                }
            }
        }

        // Admin-managed GPS tracker collars (Products collection, listType = "GPS")
        if (gpsTrackers.isNotEmpty()) {
            Text(
                text = "GPS Tracker Collars",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            gpsTrackers.forEach { tracker ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = tracker.category.uppercase(),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(tracker.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("₹ ${tracker.priceInr.toInt()}", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        if (tracker.description.isNotBlank()) {
                            Text(tracker.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            val marketCtx = LocalContext.current
                            FilledTonalButton(
                                onClick = {
                                    val message = "Hello Wagmiya! I want to order: ${tracker.name} (₹ ${tracker.priceInr.toInt()}). Please share details."
                                    runCatching {
                                        val encoded = java.net.URLEncoder.encode(message, "UTF-8")
                                        marketCtx.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse("https://wa.me/919526632311?text=$encoded")
                                            )
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Order via WhatsApp", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Sponsored Hardware: Pet GPS Tag Showcase (shown when admin has not added GPS products yet)
        if (gpsTrackers.isEmpty()) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = stringResource(R.string.partners_hardware_sponsor_coming_soon),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(stringResource(R.string.partners_smart_collar_gps_tracker_prototype), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Render image of GPS Tag
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_gps_tag),
                        contentDescription = "Pet GPS Tracker Tag Dummy Model",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Text(
                    text = "Real-time satellite tracking, geo-fence escape alarms, and IP68 waterproof design. Sponsored company models & pricing will be announced in upcoming release.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.partners_price_tba_sponsored_partner), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    FilledTonalButton(onClick = {}, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(32.dp)) {
                        Text(stringResource(R.string.partners_notify_on_launch), fontSize = 11.sp)
                    }
                }
            }
        }
        }

        // Active Lost Pet Alerts. The feed is NOT location-filtered (it lists every
        // alert in lost_pet_alerts), so the heading no longer claims "in Your Area".
        Text(
            text = stringResource(R.string.partners_lost_alerts_title),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary
        )

        lostAlerts.forEach { alert ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${alert.petName} (${alert.breed})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFD32F2F))
                        // Show the distance only when it is known (> 0.0). A real
                        // alert is never 0.0 km away, so 0.0 is the "unknown" sentinel
                        // and the line is omitted rather than showing a fake value.
                        if (alert.distanceKm > 0.0) {
                            Text(
                                text = stringResource(R.string.partners_km_away, alert.distanceKm),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text("Last seen: ${alert.lastSeenLocation} • ${alert.reportedTime}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(alert.description, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reward: ${alert.rewardAmount}", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = AccentGreen)
                        Button(
                            onClick = onCallHelpline,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(stringResource(R.string.partners_i_saw_this_pet), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------- 5. Pet Listings (Sale & Adoption) ----------------
@Composable
fun PetListingCard(
    listing: PetListing,
    onContact: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = listing.listingType.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (listing.listingType == "Adoption") AccentGreen else Color(0xFFE65100),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(listing.petName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                }

                Text(listing.priceEstimate, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            }

            Text("${listing.species} • ${listing.breed} • ${listing.age}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(listing.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("📍 Location: ${listing.location} (Posted by ${listing.postedBy})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onContact,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.partners_contact_guardian), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun PartnerJoinCalloutCard(
    title: String,
    description: String,
    onJoinClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text(description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(
                onClick = onJoinClick,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(stringResource(R.string.partners_apply), fontSize = 11.sp)
            }
        }
    }
}

// Dialog for Business Partner application
@Composable
fun BusinessPartnerJoinDialog(
    initialCategory: String,
    onDismiss: () -> Unit,
    onSubmit: (businessName: String, category: String, city: String, phone: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(initialCategory) }
    var city by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var regNumber by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    val categoryDescriptions = mapOf(
        "Food & Accessories" to "Register your pet food brand, treat shop, or accessories store on Wagmiya.",
        "Pet Trainers" to "Join as a certified pet trainer. Offer obedience, agility, and behavior training.",
        "Veterinary Doctors & Clinics" to "Register your veterinary clinic or practice. Connect with pet owners.",
        "Boarding" to "List your boarding facility, pet daycare, or home sitting service.",
        "Sales" to "Register as a pet sales partner — breeders, pet shops, and adoption centers.",
        "Grooming Salon" to "Register your grooming salon on Wagmiya."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join: $category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    categoryDescriptions[category] ?: "Register your business on Wagmiya.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.partners_business_store_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.partners_email_address)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.partners_phone_number)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text(stringResource(R.string.partners_city_location)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = regNumber,
                    onValueChange = { regNumber = it },
                    label = { Text("Registration / License No. (for Verified badge)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.partners_brief_description_of_your_services)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && phone.isNotBlank() && city.isNotBlank()) {
                        onSubmit(name, category, city, phone)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(stringResource(R.string.partners_submit_application))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.partners_cancel)) }
        }
    )
}



// ------------------------------------------------------------------
// Featured Plans Dialog — promotional placement packages (revenue)
// ------------------------------------------------------------------
@Composable
fun FeaturedPlansDialog(
    onDismiss: () -> Unit,
    onSubscribe: (planName: String) -> Unit
) {
    // Free during launch. There is no price and no paid tier here on purpose: featured
    // placement is first come, first served until the app has enough partners to make a
    // paid slot worth anything. Paid placement will be offered later, in writing.
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.partners_get_featured)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Free during launch",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Listing and promotion cost nothing while we are launching in Kochi. " +
                        "Placement is first come, first served, so the order partners appear in " +
                        "is simply the order they joined.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("What you get", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                listOf(
                    "A listing under your service, visible to pet parents nearby",
                    "The Verified badge once your documents are checked",
                    "Reviews from customers who completed a booking, and only them",
                    "A callback request instead of a public phone number"
                ).forEach { line ->
                    Text("\u2022  " + line, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                }
                Text("What we do not do", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                listOf(
                    "We do not guarantee orders, calls or footfall",
                    "There is no homepage banner and no paid ranking today",
                    "We never charge without a signed one-page rate agreement"
                ).forEach { line ->
                    Text("\u2022  " + line, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "Paid placement will be offered later, and only after both sides agree it in writing.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubscribe("Free launch listing") }) {
                Text("Request a listing review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

// ---------------- 7. Help, Rescue & Donate ----------------
@Composable
fun HelpAndRescueSection(
    onSubmitSupportTicket: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onSubmitRescueReport: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    var showSupportForm by remember { mutableStateOf(false) }
    var showRescueForm by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 1. Help & Support ----
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                    Text("Help & Support", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                }

                FaqItem(
                    "How do I track my COD order?",
                    "Open My Orders from the Market section. You can also WhatsApp us your order number and we will update you instantly."
                )
                FaqItem(
                    "How do I cancel or change an order?",
                    "Orders are packed fast. WhatsApp us within 2 hours of ordering and we will cancel or change it free of cost."
                )
                FaqItem(
                    "My vaccination record is not showing",
                    "Check you are on the right pet tab, then close and reopen the app. If it is still missing, use Report a Problem below."
                )
                FaqItem(
                    "Which areas do you deliver to?",
                    "We deliver across Kerala through our dealer network. Enter your address at checkout to confirm availability."
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            runCatching {
                                val encoded = java.net.URLEncoder.encode("Hello Wagmiya! I need help with... ", "UTF-8")
                                ctx.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://wa.me/919526632311?text=$encoded")
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                ctx.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_SENDTO,
                                        android.net.Uri.parse("mailto:itspetpulse@gmail.com")
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Email", fontSize = 12.sp)
                    }
                }

                OutlinedButton(
                    onClick = { showSupportForm = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Icon(Icons.Default.ReportProblem, contentDescription = null, tint = Color(0xFFE65100), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report a Problem", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ---- 2. Rescue Help ----
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Pets, contentDescription = null, tint = Color(0xFFE65100), modifier = Modifier.size(26.dp))
                    Text("Rescue Help - Animals in Need", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFFBF360C))
                }

                Text(
                    "See a stray animal injured, sick, or being mistreated? Send us a report with the location. Our team coordinates with rescue volunteers, NGOs and the authorities to get help to the animal.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    "If an animal is in immediate danger or a cruelty act is happening now, call Police 112 first, then send us the report.",
                    fontSize = 11.sp,
                    color = Color(0xFFBF360C)
                )

                Button(
                    onClick = { showRescueForm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Icon(Icons.Default.Report, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report Animal in Need / Cruelty", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Text("Helpline Directory", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                HelplineRow(
                    label = "Police Emergency (112)",
                    action = "Call",
                    onClick = {
                        runCatching {
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_DIAL,
                                    android.net.Uri.parse("tel:112")
                                )
                            )
                        }
                    }
                )
                HelplineRow(
                    label = "Wagmiya Rescue Coordination",
                    action = "WhatsApp",
                    onClick = {
                        runCatching {
                            val encoded = java.net.URLEncoder.encode("Hello Wagmiya! I want to report an animal in need. Details: ", "UTF-8")
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://wa.me/919526632311?text=$encoded")
                                )
                            )
                        }
                    }
                )
            }
        }

        // ---- 3. Donate & Help ----
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(26.dp))
                    Text("Donate & Help Shelters", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text(
                    "Help Kerala's stray animals and shelters. Donate pet food, blankets, medicines or supplies - our team collects them and delivers to partner shelters and street feed points.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        runCatching {
                            val encoded = java.net.URLEncoder.encode("Hello Wagmiya! I want to donate food/supplies for shelter animals. Please share what is needed. ", "UTF-8")
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://wa.me/919526632311?text=$encoded")
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Donate Food & Supplies", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    "Running a shelter or feed point? Partner with us free - WhatsApp us.",
                    fontSize = 11.sp,
                    color = Color(0xFF2E7D32)
                )
            }
        }
    }

    if (showSupportForm) {
        SupportTicketDialog(
            onSubmit = onSubmitSupportTicket,
            onDismiss = { showSupportForm = false },
            onResult = onNotify
        )
    }
    if (showRescueForm) {
        RescueReportDialog(
            onSubmit = onSubmitRescueReport,
            onDismiss = { showRescueForm = false },
            onResult = onNotify
        )
    }
}

@Composable
private fun FaqItem(question: String, answer: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { expanded = !expanded }
            .padding(vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (expanded) "v " else "> ", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(4.dp))
            Text(question, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (expanded) {
            Text(
                answer,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 14.dp, top = 2.dp)
            )
        }
    }
}

@Composable
private fun HelplineRow(label: String, action: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Tap to contact", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(8.dp)) {
                Text(action, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SupportTicketDialog(
    onSubmit: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    var category by remember { mutableStateOf("Order Issue") }
    var subject by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = { Text("Report a Problem", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Order Issue", "App Bug", "Other").forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c, fontSize = 10.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = subject, onValueChange = { subject = it },
                    label = { Text("Subject") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = details, onValueChange = { details = it },
                    label = { Text("What happened?") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3
                )
                OutlinedTextField(
                    value = contact, onValueChange = { contact = it },
                    label = { Text("Your contact number") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !sending && subject.isNotBlank() && details.isNotBlank(),
                onClick = {
                    sending = true
                    onSubmit(category, subject.trim(), details.trim(), contact.trim()) { ok ->
                        sending = false
                        if (ok) {
                            onResult("Report sent! Our team will contact you soon.")
                            onDismiss()
                        } else {
                            onResult("Could not send. Check internet and try again.")
                        }
                    }
                }
            ) { Text(if (sending) "Sending..." else "Submit") }
        },
        dismissButton = {
            TextButton(onClick = { if (!sending) onDismiss() }) { Text("Cancel") }
        }
    )
}

@Composable
private fun RescueReportDialog(
    onSubmit: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    var animalType by remember { mutableStateOf("Dog") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = { Text("Report Animal in Need", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Dog", "Cat", "Bird", "Cattle", "Other").forEach { a ->
                        FilterChip(
                            selected = animalType == a,
                            onClick = { animalType = a },
                            label = { Text(a, fontSize = 10.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("What is happening? (injury, sickness, cruelty...)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3
                )
                OutlinedTextField(
                    value = location, onValueChange = { location = it },
                    label = { Text("Location (area, landmark, city)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = contact, onValueChange = { contact = it },
                    label = { Text("Your contact number") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !sending && description.isNotBlank() && location.isNotBlank(),
                onClick = {
                    sending = true
                    onSubmit(animalType, description.trim(), location.trim(), contact.trim()) { ok ->
                        sending = false
                        if (ok) {
                            onResult("Rescue report sent! Our team will coordinate help.")
                            onDismiss()
                        } else {
                            onResult("Could not send. Check internet and try again.")
                        }
                    }
                }
            ) { Text(if (sending) "Sending..." else "Send Report") }
        },
        dismissButton = {
            TextButton(onClick = { if (!sending) onDismiss() }) { Text("Cancel") }
        }
    )
}
