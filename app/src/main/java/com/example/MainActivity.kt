package com.petpulse.app

import androidx.compose.ui.res.stringResource
import com.petpulse.app.R

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.app.data.model.GroomingServiceItem
import com.petpulse.app.data.model.MarketPet
import com.petpulse.app.data.model.MarketProduct
import com.petpulse.app.data.model.VerifiedDoctor
import com.petpulse.app.ui.components.PetAppBottomBar
import com.petpulse.app.data.AppDataStatus
import com.petpulse.app.ui.components.SessionExpiredDialog
import com.petpulse.app.data.model.EscrowOrder
import com.petpulse.app.data.model.NotificationTarget
import com.petpulse.app.ui.screens.OrderPlacedSuccess
import com.petpulse.app.ui.screens.WagmiyaHubScreen
import com.petpulse.app.ui.screens.WagmiyaHubItem
import com.petpulse.app.ui.components.LoadingBar
import com.petpulse.app.ui.components.OfflineBanner
import com.petpulse.app.ui.components.SlowConnectionBanner
import com.petpulse.app.ui.screens.MapScreen
import com.petpulse.app.ui.screens.NotificationsScreen
import com.petpulse.app.ui.screens.RealSosScreen
import com.petpulse.app.ui.screens.PetInsuranceScreen
import com.petpulse.app.ui.screens.PetCommunityScreen
import com.petpulse.app.ui.screens.LostPetAlertsScreen
import com.petpulse.app.ui.screens.MyOrdersScreen
import com.petpulse.app.ui.screens.PetCareTipsScreen
import com.petpulse.app.ui.screens.AiSymptomCheckerScreen
import com.petpulse.app.ui.screens.VetTeleconsultScreen
import com.petpulse.app.ui.screens.WhatsNewScreen
import com.petpulse.app.ui.screens.PetpulseCareScreen
import com.petpulse.app.ui.screens.OnboardingScreen
import com.petpulse.app.ui.screens.HealthRecordsHubScreen
import com.petpulse.app.ui.components.PetSwitcher
import com.petpulse.app.ui.components.AddPetDialog
import com.petpulse.app.ui.components.PetAppTopBar
import com.petpulse.app.ui.screens.*
import com.petpulse.app.ui.theme.MyApplicationTheme
import com.petpulse.app.ui.viewmodel.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.petpulse.app.ui.screens.AdminScreen
import com.petpulse.app.ui.screens.PetQrScreen

class MainActivity : AppCompatActivity() {

    private val viewModel: PetViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Android 13+ requires runtime permission for local notifications
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            androidx.core.app.ActivityCompat.requestPermissions(
                this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001
            )
        }
        setContent {
            // Reactive theme preference - toggling in Settings switches instantly.
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            MyApplicationTheme(darkTheme = darkTheme) {
                val authState by authViewModel.authState.collectAsStateWithLifecycle()

                // First-run onboarding: shown once after install, before login.
                val prefs = remember { getSharedPreferences("wagmiya_prefs", MODE_PRIVATE) }
                var showOnboarding by remember { mutableStateOf(!prefs.getBoolean("onboarding_done", false)) }
                // One-time privacy consent (India DPDP-style), shown after onboarding and
                // before the login / main app. Stored in the same "wagmiya_prefs" file.
                var showConsent by remember { mutableStateOf(!prefs.getBoolean("consent_accepted", false)) }

                if (showOnboarding) {
                    OnboardingScreen(onFinish = {
                        prefs.edit().putBoolean("onboarding_done", true).apply()
                        showOnboarding = false
                    })
                } else if (showConsent) {
                    ConsentScreen(
                        onAgree = {
                            prefs.edit().putBoolean("consent_accepted", true).apply()
                            showConsent = false
                        },
                        onExit = { finish() }
                    )
                } else if (authState.isAuthenticated && authState.user != null) {
                WagmiyaApp(viewModel = viewModel, authViewModel = authViewModel)
                } else {
                    LoginScreen(authViewModel = authViewModel, onAuthSuccess = { })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WagmiyaApp(viewModel: PetViewModel, authViewModel: AuthViewModel? = null) {
    // Theme preference - collected here (not just in MainActivity's setContent scope) so the
    // Settings switch recomposes this composable and MyPetsScreen reactively.
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentMainTab.collectAsStateWithLifecycle()
    val allPets by viewModel.allPets.collectAsStateWithLifecycle()
    val activePetId by viewModel.activePetId.collectAsStateWithLifecycle()
    val activePet by viewModel.activePet.collectAsStateWithLifecycle()
    val customer by viewModel.customerProfile.collectAsStateWithLifecycle()
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    // Real care-plan key and derived priority flag, threaded into checkout, SOS
    // and the QR screen so every promised benefit is actually applied.
    val planKey = customer.carePlan.trim().lowercase()
    val isPriorityMember = planKey == "care" || planKey == "premium"
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminOrders by viewModel.adminOrders.collectAsStateWithLifecycle()
    val adminDealers by viewModel.adminDealers.collectAsStateWithLifecycle()
    val partnerCommissions by viewModel.partnerCommissions.collectAsStateWithLifecycle()
    val shopProducts by viewModel.shopProducts.collectAsStateWithLifecycle()
    val adminBookings by viewModel.adminBookings.collectAsStateWithLifecycle()
    val myBookings by viewModel.myBookings.collectAsStateWithLifecycle()
    val adminVets by viewModel.partnerVets.collectAsStateWithLifecycle()
    val vaccinations by viewModel.vaccinations.collectAsStateWithLifecycle()

    val medicalReports by viewModel.medicalReports.collectAsStateWithLifecycle()
    val certificates by viewModel.certificates.collectAsStateWithLifecycle()
    val activePetTag by viewModel.activePetTag.collectAsStateWithLifecycle()
    val tagScans by viewModel.tagScans.collectAsStateWithLifecycle()
    val communityPosts by viewModel.communityPosts.collectAsStateWithLifecycle()
    val newsPosts by viewModel.newsPosts.collectAsStateWithLifecycle()

    val speciesList by viewModel.speciesList.collectAsStateWithLifecycle()
    val selectedSpecies by viewModel.selectedSpecies.collectAsStateWithLifecycle()
    val exploreSubTab by viewModel.exploreSubTab.collectAsStateWithLifecycle()
    val foodCategory by viewModel.foodCategory.collectAsStateWithLifecycle()
    val accessoryCategory by viewModel.accessoryCategory.collectAsStateWithLifecycle()
    val foodItems by viewModel.foodItems.collectAsStateWithLifecycle()
    val accessoryItems by viewModel.accessoryItems.collectAsStateWithLifecycle()
    val healthCareItems by viewModel.healthCareItems.collectAsStateWithLifecycle()
    val trainingGuides by viewModel.trainingGuides.collectAsStateWithLifecycle()
    val accessoryProducts by viewModel.marketAccessoriesFiltered.collectAsStateWithLifecycle()
    val accessorySubCategory by viewModel.accessorySubCategory.collectAsStateWithLifecycle()
    val marketTrainingGuides by viewModel.marketTrainingGuides.collectAsStateWithLifecycle()
    val marketFoodSubs by viewModel.marketFoodSubscriptions.collectAsStateWithLifecycle()
    val marketBoarding by viewModel.marketBoardingSitters.collectAsStateWithLifecycle()
    val marketTrainerPartners by viewModel.marketTrainerPartners.collectAsStateWithLifecycle()
    val adminListings by viewModel.adminListings.collectAsStateWithLifecycle()
    val adminLostAlerts by viewModel.adminLostAlerts.collectAsStateWithLifecycle()

    val partnerSubTab by viewModel.partnerSubTab.collectAsStateWithLifecycle()
    val boardingType by viewModel.boardingType.collectAsStateWithLifecycle()
    val trainerSpeciality by viewModel.trainerSpeciality.collectAsStateWithLifecycle()
    val groomingCenters by viewModel.groomingCenters.collectAsStateWithLifecycle()
    val foodSubscriptions by viewModel.foodSubscriptions.collectAsStateWithLifecycle()
    val boardingSitters by viewModel.boardingSitters.collectAsStateWithLifecycle()
    val lostAlerts by viewModel.lostPetAlerts.collectAsStateWithLifecycle()
    val lostAlertsUiState by viewModel.lostPetAlertsUiState.collectAsStateWithLifecycle()
    // Rows in the merged notification inbox, and how many of them the owner has not
    // seen yet - the bell badge counts this.
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val petListings by viewModel.petListings.collectAsStateWithLifecycle()
val gpsTrackers by viewModel.gpsTrackers.collectAsStateWithLifecycle()
val adminSupportTickets by viewModel.supportTickets.collectAsStateWithLifecycle()
val adminRescueReports by viewModel.rescueReports.collectAsStateWithLifecycle()
val adminFoundReports by viewModel.foundReports.collectAsStateWithLifecycle()
val adminLogEntries by viewModel.adminLog.collectAsStateWithLifecycle()
val contentReports by viewModel.contentReports.collectAsStateWithLifecycle()
val adminPartnerApplications by viewModel.partnerApplications.collectAsStateWithLifecycle()
val appCtx = LocalContext.current
    val healthScore by viewModel.healthScore.collectAsStateWithLifecycle()

    // Kerala Marketplace states
    val selectedKeralaCity by viewModel.selectedKeralaCity.collectAsStateWithLifecycle()
    val keralaCities by viewModel.keralaCities.collectAsStateWithLifecycle()
    val marketCategory by viewModel.marketCategory.collectAsStateWithLifecycle()
    val isExoticsOnly by viewModel.isExoticsOnly.collectAsStateWithLifecycle()
    val marketSpeciesFilter by viewModel.marketSpeciesFilter.collectAsStateWithLifecycle()
    val isExpressDelivery by viewModel.isExpressDelivery.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val cartItemCount by viewModel.cartItemCount.collectAsStateWithLifecycle()
    val escrowOrders by viewModel.escrowOrders.collectAsStateWithLifecycle()
    val myOrders by viewModel.myOrders.collectAsStateWithLifecycle()
    val reviews by viewModel.reviews.collectAsStateWithLifecycle()

    val filteredMarketPets by viewModel.filteredMarketPets.collectAsStateWithLifecycle()
    // Pet listing filter state lives in the ViewModel (above every lazy container)
    // and allMarketPets is the listing list BEFORE the breed/price/age/gender
    // filters, used for the "Showing X of Y" counter.
    val marketPetFilter by viewModel.marketPetFilter.collectAsStateWithLifecycle()
    val allMarketPets by viewModel.marketPets.collectAsStateWithLifecycle()
    val marketFoods by viewModel.marketFoodsFiltered.collectAsStateWithLifecycle()
    val foodPetType by viewModel.foodPetType.collectAsStateWithLifecycle()
    val foodKind by viewModel.foodKind.collectAsStateWithLifecycle()
    val foodStage by viewModel.foodStage.collectAsStateWithLifecycle()
    val marketMedicines by viewModel.marketMedicines.collectAsStateWithLifecycle()
    val groomingServices by viewModel.groomingServices.collectAsStateWithLifecycle()
    val verifiedDoctors by viewModel.verifiedDoctors.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Dialog state controllers
    var showLoginDialog by remember { mutableStateOf(false) }

    // ---- Repository error plumbing -------------------------------------------------
    // Firestore listeners used to swallow failures into emptyList(), so a failed read
    // looked exactly like an empty catalogue. They now report through AppDataStatus and
    // surface here: a snackbar for ordinary failures, a sign-in prompt for access errors.
    val dataIssue by AppDataStatus.issue.collectAsStateWithLifecycle()
    var showSessionExpired by remember { mutableStateOf(false) }

    LaunchedEffect(dataIssue) {
        val current = dataIssue ?: return@LaunchedEffect
        if (current.isSessionExpired) {
            showSessionExpired = true
        } else if (!current.isOffline) {
            snackbarHostState.showSnackbar(current.message)
        }
        AppDataStatus.clear()
    }

    if (showSessionExpired) {
        SessionExpiredDialog(
            onSignIn = {
                showSessionExpired = false
                authViewModel?.signOut()
                showLoginDialog = true
            },
            onDismiss = { showSessionExpired = false }
        )
    }
    var showEditPetDialog by remember { mutableStateOf(false) }
    var showAddListingDialog by remember { mutableStateOf(false) }
    var showMapScreen by remember { mutableStateOf(false) }
    var showSosScreen by remember { mutableStateOf(false) }
    var showNotificationsScreen by remember { mutableStateOf(false) }
    var showInsuranceScreen by remember { mutableStateOf(false) }
    var showCommunityScreen by remember { mutableStateOf(false) }
    var showWhatsNewScreen by remember { mutableStateOf(false) }
    var showLostPetAlertsScreen by remember { mutableStateOf(false) }
    var showCareTipsScreen by remember { mutableStateOf(false) }
    var showSymptomScreen by remember { mutableStateOf(false) }
    var showAiPhotoScreen by remember { mutableStateOf(false) }
    var showVetScreen by remember { mutableStateOf(false) }
    var showSubscriptionScreen by remember { mutableStateOf(false) }
    var showHealthRecordsScreen by remember { mutableStateOf(false) }
    var showToxicFoodScreen by remember { mutableStateOf(false) }
    var showEmergencyScreen by remember { mutableStateOf(false) }
    var showServicePriceScreen by remember { mutableStateOf(false) }
    var showHousingHelpScreen by remember { mutableStateOf(false) }
    var showConsentInfoScreen by remember { mutableStateOf(false) }
    var showPetQrScreen by remember { mutableStateOf(false) }
    var showProfileSettingsScreen by remember { mutableStateOf(false) }
    var showVaccinationRemindersScreen by remember { mutableStateOf(false) }
    var exploreSubTabUnused by remember { mutableStateOf(0) } // sub-tabs removed
    var showAddPetDialog by remember { mutableStateOf(false) }

    // Marketplace Modal controllers
    var showCartModal by remember { mutableStateOf(false) }
    var showAdminScreen by remember { mutableStateOf(false) }
    var showEscrowCheckoutModal by remember { mutableStateOf(false) }
    // Set the moment an order is created; drives the full-screen confirmation.
    var placedOrder by remember { mutableStateOf<EscrowOrder?>(null) }
    var showMyOrdersScreen by remember { mutableStateOf(false) }
    // Which tab My Orders opens on: 0 = Orders, 1 = Bookings. The inbox sets it
    // before opening the screen so a booking row lands on the booking tab.
    var myOrdersInitialTab by remember { mutableStateOf(0) }
    var showListPetModal by remember { mutableStateOf(false) }
    var selectedDoctorForBooking by remember { mutableStateOf<VerifiedDoctor?>(null) }
    var showTrainerRequestModal by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_main_scaffold"),
        topBar = {
            PetAppTopBar(
                customer = customer,
                pet = activePet,
                cartItemCount = cartItemCount,
                onCartClick = { showCartModal = true },
                onSosClick = { showSosScreen = true },
                onBellClick = { showNotificationsScreen = true },
                notificationCount = unreadNotifications,
                onLoginClick = { showLoginDialog = true },
                onProfileClick = { showProfileSettingsScreen = true },
                darkTheme = darkTheme,
                onToggleDarkTheme = { viewModel.setDarkTheme(it) }
            )

        },
        bottomBar = {
            PetAppBottomBar(
                currentTab = currentTab,
                onTabSelected = { viewModel.setMainTab(it) }
            )

        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 80.dp)
            )

        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            // Global connectivity banner — appears on every screen while offline.
            OfflineBanner()
            SlowConnectionBanner()
            // Thin progress bar while listeners are still fetching their first snapshot.
            LoadingBar()
            // Pet selector row — shown ONLY in My Pet section
            if (currentTab == MainNavTab.MY_PETS) {
            PetSwitcher(
                pets = allPets,
                activePetId = activePetId,
                onPetSelected = { viewModel.switchPet(it) },
                onAddPetClick = { showAddPetDialog = true },
                onPetLongPress = { pet ->
                    viewModel.deletePetById(pet.id)
                    coroutineScope.launch { snackbarHostState.showSnackbar("Pet '" + pet.name + "' removed") }
                }
            )
            }
        Crossfade(
            targetState = currentTab,
            label = "ScreenTransition",
            modifier = Modifier
                .fillMaxSize()
        ) { tab ->
            when (tab) {
                MainNavTab.MY_PETS -> {
                    MyPetsScreen(
                        pet = activePet,
                        customer = customer,
                        vaccinations = vaccinations,
                        medicalReports = medicalReports,
                        healthScore = healthScore,
                        certificates = certificates,
                        onAddCertificate = { title, regId, issuedBy, issueDate, photos ->
                            viewModel.addCertificate(title, regId, issuedBy, issueDate, photos)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("📜 Certificate '$title' uploaded and saved to your account!")
                            }
                        },
                        onDeleteCertificate = { cert ->
                            viewModel.deleteCertificate(cert)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Certificate '${cert.title}' removed.")
                            }
                        },
                        onEditPetClick = { showEditPetDialog = true },
                        onToggleVaccine = { viewModel.toggleVaccinationStatus(it) },
                        onAddVaccine = { name, date, due, status, doc ->
                            viewModel.addVaccinationRecord(name, date, due, status, doc)
                            coroutineScope.launch { snackbarHostState.showSnackbar("Vaccination '$name' recorded!") }
                        },
                        onAddMedicalReport = { title, clinic, diag, presc ->
                            viewModel.addMedicalReport(title, clinic, diag, presc)
                            coroutineScope.launch { snackbarHostState.showSnackbar("Medical report added successfully!") }
                        },
                        onUpdateFoodPlays = { foods, plays ->
                            viewModel.updatePetFavoriteFoodsAndPlays(foods, plays)
                            coroutineScope.launch { snackbarHostState.showSnackbar("Favorite food & plays updated for ${activePet.name}!") }
                        },
                        onSaveTraining = { level, status, milestones ->
                            viewModel.updateTraining(level, status, milestones)
                            coroutineScope.launch { snackbarHostState.showSnackbar("Training updated for ${activePet.name}!") }
                        },
                        trainingPrograms = marketTrainingGuides,
                        onBookTraining = { program ->
                            val msg = "Hello Wagmiya! I want to book training: " + program.title + " (" + program.level + "). Please share details."
                            runCatching {
                                val encoded = java.net.URLEncoder.encode(msg, "UTF-8")
                                appCtx.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://wa.me/919526632311?text=$encoded")
                                    )
                                )
                            }
                        },
                        onLoginClick = { showLoginDialog = true },
                        onSavePetDirectly = { newName, newBreed, newAge, newGender ->
                            viewModel.renameAndConfigurePet(newName, newBreed, newAge, newGender)
                        },
                        onShowMessage = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        onDeleteAccount = {
                            viewModel.deleteAccount { success ->
                                if (success) {
                                    authViewModel?.signOut()
                                }
                                // On failure the accountDeleteEvent collector below
                                // shows the SPECIFIC message (a generic failure vs
                                // the half-success where the data is already gone
                                // but the Auth account could not be removed).
                            }
                        },
                        onDeletePet = {
                            viewModel.deleteCurrentPet()
                            coroutineScope.launch { snackbarHostState.showSnackbar("Pet removed") }
                        },
                        onPhotoSelected = { uri ->
                            viewModel.updatePetPhoto(uri)
                        },
                        isPremium = isPremium,
                        onOpenAiPhoto = { showAiPhotoScreen = true },
                        onOpenEmergency = { showEmergencyScreen = true },
                        onOpenSos = { showLostPetAlertsScreen = true },
                        lostPetAlerts = viewModel.lostPetAlertsUiState.collectAsStateWithLifecycle().value,
                        // Broadcast must OPEN THE POST FORM, not the list. A prominent
                        // card that cannot start an alert is decoration.
                        onBroadcastSos = { showSosScreen = true },
                        onOpenServicePrice = { showServicePriceScreen = true },
                        onOpenHousingHelp = { showHousingHelpScreen = true },
                        onOpenConsentInfo = { showConsentInfoScreen = true },
                        onOpenQrTag = { showPetQrScreen = true },
                        onOpenInsurance = { showInsuranceScreen = true },
                        onOpenVaccinationReminders = { showVaccinationRemindersScreen = true }
                    )

                }

                MainNavTab.MARKETPLACE -> {
                    MarketplaceScreen(
                        selectedCity = selectedKeralaCity,
                        onSelectCity = { viewModel.selectKeralaCity(it) },
                        cities = keralaCities,
                        currentCategory = marketCategory,
                        onSelectCategory = { viewModel.setMarketCategory(it) },
                        isExoticsOnly = isExoticsOnly,
                        onToggleExotics = { viewModel.toggleExoticsFilter(it) },
                        speciesFilter = marketSpeciesFilter,
                        onSelectSpeciesFilter = { viewModel.setMarketSpeciesFilter(it) },
                        pets = filteredMarketPets,
                        petFilter = marketPetFilter,
                        onPetFilterChange = { viewModel.setMarketPetFilter(it) },
                        petFilterTotalCount = allMarketPets.size,
                        foods = marketFoods,
                        medicines = marketMedicines,
                        groomingServices = groomingServices,
                        doctors = verifiedDoctors,
                        cartItemCount = cartItemCount,
                        onOpenCart = { showCartModal = true },
                        onOpenOrders = { showMyOrdersScreen = true },
                        onOpenListPetModal = { showListPetModal = true },
                        currentUid = viewModel.currentUid,
                        foodPetType = foodPetType,
                        onSelectFoodPetType = { viewModel.setFoodPetType(it) },
                        foodKind = foodKind,
                        onSelectFoodKind = { viewModel.setFoodKind(it) },
                        foodStage = foodStage,
                        onSelectFoodStage = { viewModel.setFoodStage(it) },
                        onDeleteListing = { pet ->
                            viewModel.deleteMyListing(pet)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("🗑️ '${pet.name}' listing removed.")
                            }
                        },
                        onReportListing = { id, reason -> viewModel.submitContentReport("market_listing", id, reason) },
                        onAddToCart = { product ->
                            viewModel.addProductToCart(product)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Added '${product.name}' to Kerala cart!")
                            }
                        },
                        onAddAccessoryToCart = { item ->
                            viewModel.addAccessoryToCart(item)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Added '" + item.name + "' to cart!")
                            }
                        },
                        onAddFoodItemToCart = { item ->
                            viewModel.addFoodItemToCart(item)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Added '" + item.name + "' to cart!")
                            }
                        },
                        onBookHealthCare = { item ->
                            viewModel.placeHealthCareBooking(item)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Booking requested: " + item.title)
                            }
                        },
                        onBookDoctor = { doctor ->
                            selectedDoctorForBooking = doctor
                        },
                        onRequestTrainer = { showTrainerRequestModal = true },
                        onBookGrooming = { service ->
                            viewModel.placeGroomingBooking(service.title, selectedKeralaCity)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("✂️ Grooming requested for ${service.title}! Our team will call you to confirm.")
                            }
                        },
                        onPetSelected = { pet ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Reservation requested for ${pet.name} (${pet.breed}) in ${pet.city}!")
                            }
                        },
                        guideFoods = foodItems,
                        accessoryProducts = accessoryProducts,
                        accessorySubCategory = accessorySubCategory,
                        onSelectAccessorySubCategory = { viewModel.setAccessorySubCategory(it) },
                        healthCareItems = healthCareItems,
                        trainingGuides = marketTrainingGuides,
                        onGuideItemAction = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        reviews = reviews,
                        myOrders = myOrders,
                        onSubmitReview = { product, rating, text, orderId ->
                            viewModel.submitProductReview(product.id, rating, text, orderId)
                        }
                    )
                }

                MainNavTab.PARTNERS_SERVICES -> {
                    PartnersServicesScreen(
                        currentSubTab = partnerSubTab,
                        onSelectSubTab = { viewModel.setPartnerSubTab(it) },
                        boardingType = boardingType,
                        onSelectBoardingType = { viewModel.setBoardingType(it) },
                        groomingCenters = groomingCenters,
                        foodSubscriptions = marketFoodSubs,
                        boardingSitters = marketBoarding,
                        trainerPartners = marketTrainerPartners,
                        trainerSpeciality = trainerSpeciality,
                        onSelectTrainerSpeciality = { viewModel.setTrainerSpeciality(it) },
                        lostPetAlerts = lostAlerts,
                        petListings = petListings,
                        gpsTrackers = gpsTrackers,
                        onSubmitSupportTicket = { cat, subj, det, cont, cb ->
                            viewModel.submitSupportTicket(cat, subj, det, cont, cb)
                        },
                        onSubmitRescueReport = { animal, desc, loc, cont, cb ->
                            viewModel.submitRescueReport(animal, desc, loc, cont, cb)
                        },
                        onSubmitPartnerApplication = { kind, name, category, city, phone, planName ->
                            viewModel.submitPartnerApplication(kind, name, category, city, phone, planName)
                        },
                        onBookSitter = { sitterName, sitterType, priceEstimate, date, notes ->
                            viewModel.placeSitterBooking(sitterName, sitterType, priceEstimate, activePet.name, date, notes)
                        },
                        onSubscribePlan = { title, planType, monthlyEstimate ->
                            viewModel.placeSubscriptionBooking(title, planType, monthlyEstimate)
                        },
                        activePetName = activePet.name,
                        doctors = verifiedDoctors,
                        onBookDoctor = { doctor -> selectedDoctorForBooking = doctor },
                        trainingGuides = marketTrainingGuides,
                        newsPosts = newsPosts,
                        onTriggerSosDialog = { showSosScreen = true },
                        onAddListingDialog = { showAddListingDialog = true },
                        onPartnerJoinClick = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        onActionNotification = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )

                }
                MainNavTab.WAGMIYA -> {
                    WagmiyaHubScreen(
                        onOpen = { item ->
                            when (item) {
                                WagmiyaHubItem.CARE_PLANS -> showSubscriptionScreen = true
                                WagmiyaHubItem.PRICE_LIST -> showServicePriceScreen = true
                                WagmiyaHubItem.INSURANCE -> showInsuranceScreen = true
                                WagmiyaHubItem.RECORDS -> showHealthRecordsScreen = true
                                WagmiyaHubItem.FIRST_AID -> showEmergencyScreen = true
                                WagmiyaHubItem.TOXIC_FOOD -> showToxicFoodScreen = true
                                WagmiyaHubItem.SYMPTOMS -> showSymptomScreen = true
                                WagmiyaHubItem.VET_ONLINE -> showVetScreen = true
                                WagmiyaHubItem.NEARBY -> showMapScreen = true
                                WagmiyaHubItem.COMMUNITY -> showCommunityScreen = true
                                WagmiyaHubItem.CARE_TIPS -> showCareTipsScreen = true
                                WagmiyaHubItem.WHATS_NEW -> showWhatsNewScreen = true
                                WagmiyaHubItem.QR_TAG -> showPetQrScreen = true
                                WagmiyaHubItem.REMINDERS -> showVaccinationRemindersScreen = true
                                WagmiyaHubItem.HOUSING_HELP -> showHousingHelpScreen = true
                                WagmiyaHubItem.SETTINGS -> showProfileSettingsScreen = true
                            }
                        },
                        // The card says "Message us on WhatsApp", so it must open
                        // WhatsApp. It used to open the profile settings screen.
                        onContactSupport = {
                            try {
                                val url = "https://wa.me/919526632311?text=" +
                                    java.net.URLEncoder.encode("Hi Wagmiya, I need help with the app.", "UTF-8")
                                appCtx.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                )
                            } catch (e: Exception) {
                                android.util.Log.e("Wagmiya/Main", "whatsapp open failed", e)
                            }
                        }
                    )
                }
            }
        }
        }
    }

    if (showMapScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            MapScreen(onLocation = { lat, lng -> viewModel.saveLastLocation(lat, lng) })
            FloatingActionButton(
                onClick = { showMapScreen = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }

    if (showNotificationsScreen) {
        NotificationsScreen(
            notifications = notifications,
            onBack = { showNotificationsScreen = false },
            onScreenOpened = {
                // Stamp the read marker (clears the badge) and pull the two
                // date-driven rows, which are read once rather than listened to.
                viewModel.markNotificationsRead()
                viewModel.refreshNotificationReminders()
            },
            onOpen = { target ->
                showNotificationsScreen = false
                when (target) {
                    NotificationTarget.LOST_PET_ALERTS -> showLostPetAlertsScreen = true
                    NotificationTarget.MY_ORDERS -> {
                        myOrdersInitialTab = 0
                        showMyOrdersScreen = true
                    }
                    NotificationTarget.MY_BOOKINGS -> {
                        myOrdersInitialTab = 1
                        showMyOrdersScreen = true
                    }
                    NotificationTarget.SUPPORT -> {
                        viewModel.setPartnerSubTab(PartnerSubTab.SUPPORT)
                        viewModel.setMainTab(MainNavTab.PARTNERS_SERVICES)
                    }
                    NotificationTarget.VACCINATIONS -> showVaccinationRemindersScreen = true
                    NotificationTarget.CARE_PLAN -> showSubscriptionScreen = true
                }
            }
        )
        return
    }

    if (showSosScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            RealSosScreen(
                petName = activePet.name,
                species = activePet.species,
                breed = activePet.breed,
                ownerPhone = customer.phone,
                isPriorityMember = isPriorityMember,
                onLocation = { lat, lng -> viewModel.saveLastLocation(lat, lng) }
            )
            FloatingActionButton(
                onClick = { showSosScreen = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                containerColor = Color(0xFFA87A1F)
            ) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }

    // Interactive Dialogs
    if (showLoginDialog) {
        CustomerLoginDialog(
            currentCustomer = customer,
            onDismiss = { showLoginDialog = false },
            isAdmin = isAdmin,
            onOpenAdmin = {
                showLoginDialog = false
                showAdminScreen = true
            },
            onLogin = { name, email, phone ->
                viewModel.updateCustomerProfile(name, email, phone)
                coroutineScope.launch { snackbarHostState.showSnackbar("Welcome back, $name!") }
            },
            onLogout = {
                authViewModel!!.signOut()
                viewModel.updateCustomerProfile("Guest Customer", "guest@wagmiya.app", "")
                coroutineScope.launch { snackbarHostState.showSnackbar("Signed out successfully.") }
            }
        )
    }

    if (showEditPetDialog) {
        EditPetProfileDialog(
            pet = activePet,
            onDismiss = { showEditPetDialog = false },
            onDeletePet = {
                viewModel.deleteCurrentPet()
                coroutineScope.launch { snackbarHostState.showSnackbar("Pet removed") }
            },
            onSave = { name, breed, gender, ageYears, ageMonths, weightKg, foods, plays, trainingStatus, trainingLevel, notes ->
                viewModel.updateFullPetDetails(
                    name, breed, gender, ageYears, ageMonths, weightKg,
                    foods, plays, trainingStatus, trainingLevel, notes
                )

                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Updated profile for $name!")
                }
            }
        )
    }

    // Old SOS dialog removed — use FeatureButton SOS + Lost Alerts instead

    if (showAddListingDialog) {
        AddPetListingDialog(
            onDismiss = { showAddListingDialog = false },
            onSubmit = { name, species, breed, age, location, type, price, desc, phone ->
                viewModel.addPetListing(name, species, breed, age, location, type, price, desc, phone)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Pet listing for $name posted successfully!")
                }
            }
        )
    }

    // Marketplace Specific Modals
    if (showCartModal) {
        SlideOutCartModal(
            cartItems = cartItems,
            selectedCity = selectedKeralaCity,
            isExpress = isExpressDelivery,
            onToggleExpress = { viewModel.toggleExpressDelivery(it) },
            onUpdateQuantity = { id, delta -> viewModel.updateCartItemQuantity(id, delta) },
            onRemoveItem = { id -> viewModel.removeFromCart(id) },
            onClearCart = { viewModel.clearCart() },
            onDismiss = { showCartModal = false },
            planKey = planKey,
            onProceedToEscrowCheckout = {
                showCartModal = false
                showEscrowCheckoutModal = true
            }
        )
    }

    if (showEscrowCheckoutModal) {
        SecureEscrowCheckoutModal(
            cartItems = cartItems,
            customer = customer,
            selectedCity = selectedKeralaCity,
            isExpress = isExpressDelivery,
            petName = activePet.name,
            planKey = planKey,
            onDismiss = { showEscrowCheckoutModal = false },
            onConfirmOrder = { city, address, name, phone, paymentMethod, addAccidentCover ->
                // Hold the new order so the confirmation screen opens only AFTER the
                // Firestore write succeeds. Showing it optimistically told the customer
                // "Order placed!" even when the order was never saved.
                var pendingOrder: EscrowOrder? = null
                val newOrder = viewModel.placeEscrowOrder(
                    city = city,
                    address = address,
                    name = name,
                    phone = phone,
                    paymentMethod = paymentMethod,
                    addAccidentCover = addAccidentCover,
                    onSaved = { saved, needsSignIn ->
                        if (saved) {
                            placedOrder = pendingOrder
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (needsSignIn) {
                                        "Please sign in first - the order was not saved."
                                    } else {
                                        "The order could not be saved. Please check your connection and try again."
                                    }
                                )
                            }
                        }
                    }
                )
                pendingOrder = newOrder
                showEscrowCheckoutModal = false
            }
        )
    }

    placedOrder?.let { order ->
        OrderPlacedSuccess(
            order = order,
            onTrackOrder = {
                placedOrder = null
                showMyOrdersScreen = true
            },
            onContinueShopping = { placedOrder = null }
        )
    }

    if (showMyOrdersScreen) {
        MyOrdersScreen(
            orders = myOrders,
            bookings = myBookings,
            initialTab = myOrdersInitialTab,
            dealerReviews = reviews,
            onSubmitDealerReview = { name, rating, text, orderId ->
                viewModel.submitDealerReview(name, rating, text, orderId)
            },
            onConfirmReceived = { id -> viewModel.markBookingReceived(id) },
            onCancelOrder = { id -> viewModel.cancelMyOrder(id) },
            onDeleteOrder = { id -> viewModel.deleteMyOrder(id) },
            onDeleteBooking = { id -> viewModel.deleteMyBooking(id) },
            onDeleteOrders = { ids -> viewModel.deleteMyOrders(ids) },
            onDeleteBookings = { ids -> viewModel.deleteMyBookings(ids) },
            onBuyAgain = { order ->
                viewModel.reorderFromOrder(order)
                showMyOrdersScreen = false
                showCartModal = true
            },
            onClose = { showMyOrdersScreen = false }
        )
    }

    if (showAdminScreen) {
        AdminScreen(
            orders = adminOrders,
            dealers = adminDealers,
            products = shopProducts,
            bookings = adminBookings,
            onAssignDealer = { id, dealer -> viewModel.adminAssignDealer(id, dealer) },
            onUpdateStatus = { id, status -> viewModel.adminUpdateOrderStatus(id, status) },
            onAddProduct = { n, lt, c, p, d, pt, ft, ls, sc, uris, vf -> viewModel.adminAddProduct(n, lt, c, p, d, pt, ft, ls, sc, uris, vf) },
            onDeleteProduct = { id -> viewModel.adminDeleteProduct(id) },
            onAddDealer = { n, ph, c -> viewModel.adminAddDealer(n, ph, c) },
            onDeleteDealer = { id -> viewModel.adminDeleteDealer(id) },
            onAssignBooking = { id, name, phone -> viewModel.adminAssignBooking(id, name, phone) },
            onUpdateBookingStatus = { id, status -> viewModel.adminUpdateBookingStatus(id, status) },
            onDeleteOrder = { id -> viewModel.adminArchiveOrder(id) },
            onDeleteBooking = { id -> viewModel.adminArchiveBooking(id) },
            onDeleteOrders = { ids -> viewModel.adminArchiveOrders(ids) },
            onDeleteBookings = { ids -> viewModel.adminArchiveBookings(ids) },
            reports = contentReports,
            adminLog = adminLogEntries,
            onDeleteReport = { id -> viewModel.adminDeleteContentReport(id) },
            onReportFoundReport = { id, reason -> viewModel.submitContentReport("found_report", id, reason) },
            vets = adminVets,
            listings = adminListings,
            lostAlerts = adminLostAlerts,
            foundReports = adminFoundReports,
            onDeleteListing = { id -> viewModel.adminDeleteListing(id) },
            onDeleteLostAlert = { id -> viewModel.adminDeleteLostAlert(id) },
            onDeleteFoundReport = { id -> viewModel.adminDeleteFoundReport(id) },
            onAddVet = { n, sp, c, city, ph, vf, inf, on, vfy -> viewModel.adminAddVet(n, sp, c, city, ph, vf, inf, on, vfy) },
            onDeleteVet = { id -> viewModel.adminDeleteVet(id) },
            onSetVetOnline = { id, isOnline -> viewModel.adminSetVetOnline(id, isOnline) },
            newsPosts = newsPosts,
            onAddNewsPost = { t, b, cat, a, l, uri -> viewModel.adminAddNewsPost(t, b, cat, a, l, uri) },
            onDeleteNewsPost = { id -> viewModel.adminDeleteNewsPost(id) },
            reviews = reviews,
            onDeleteReview = { id -> viewModel.adminDeleteReview(id) },
            supportTickets = adminSupportTickets,
            rescueReports = adminRescueReports,
            onDeleteSupportTicket = { id -> viewModel.adminDeleteSupportTicket(id) },
            onReplySupportTicket = { id, reply ->
                viewModel.adminReplyToSupportTicket(id, reply) { ok ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            if (ok) "Reply sent" else "Could not send the reply - check the support_tickets update rule"
                        )
                    }
                }
            },
            onDeleteRescueReport = { id -> viewModel.adminDeleteRescueReport(id) },
            partnerApplications = adminPartnerApplications,
            onDeletePartnerApplication = { id -> viewModel.adminDeletePartnerApplication(id) },
            onSetPartnerVerification = { id, status, reason -> viewModel.adminSetPartnerVerification(id, status, reason) },
            partnerCommissions = partnerCommissions,
            onSetPartnerCommission = { entry -> viewModel.setPartnerCommission(entry) },
            onSetPartnerDuesPaid = { entry, paid -> viewModel.setPartnerDuesPaid(entry, paid) },
            onDismiss = { showAdminScreen = false }
        )
    }

    val marketCtx = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.marketPostEvent.collect { ev ->
            if (ev != null) {
                snackbarHostState.showSnackbar(marketCtx.getString(ev))
                viewModel.onMarketPostEventShown()
            }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.commerceEvent.collect { ev ->
            if (ev != null) {
                snackbarHostState.showSnackbar(marketCtx.getString(ev))
                viewModel.onCommerceEventShown()
            }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.accountDeleteEvent.collect { ev ->
            if (ev != null) {
                snackbarHostState.showSnackbar(marketCtx.getString(ev))
                viewModel.onAccountDeleteEventShown()
            }
        }
    }

    if (showListPetModal) {
        val uploadingMsg = stringResource(R.string.market_post_uploading)
        ListPetFormModal(
            onDismiss = { showListPetModal = false },
            onSubmit = { name, species, breed, age, gender, city, isExotic, listingType, price, desc, phone, photos ->
                viewModel.listPetForSaleOrAdoption(
                    name = name,
                    species = species,
                    breed = breed,
                    age = age,
                    gender = gender,
                    city = city,
                    isImportedExotic = isExotic,
                    listingType = listingType,
                    priceInr = price,
                    description = desc,
                    phone = phone,
                    photos = photos
                )

                coroutineScope.launch {
                    snackbarHostState.showSnackbar(uploadingMsg)
                }
            }
        )
    }

    if (showAddPetDialog) {
        AddPetDialog(
            onDismiss = { showAddPetDialog = false },
            onAddPet = { name, species, breed, gender, ageYears, ageMonths ->
                viewModel.addNewPet(name, species, breed, gender, ageYears, ageMonths)
                showAddPetDialog = false
                coroutineScope.launch { snackbarHostState.showSnackbar("Welcome $name to the family!") }
            }
        )
    }


    // === Feature Screen Overlays ===
    if (showInsuranceScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            PetInsuranceScreen()
            FloatingActionButton(onClick = { showInsuranceScreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), containerColor = MaterialTheme.colorScheme.primary) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
    if (showCommunityScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            PetCommunityScreen(
                posts = communityPosts,
                currentUid = viewModel.currentUid,
                onAddPost = { message, petName, photoUri ->
                    viewModel.addCommunityPost(message, petName, photoUri)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("📝 Post shared with the community!")
                    }
                },
                onDeletePost = { post ->
                    viewModel.deleteCommunityPost(post)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Post deleted.")
                    }
                },
                onReportPost = { id, reason -> viewModel.submitContentReport("community_post", id, reason) },
                onOpenLostPetAlerts = { showLostPetAlertsScreen = true }
            )
            FloatingActionButton(onClick = { showCommunityScreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), containerColor = MaterialTheme.colorScheme.primary) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
    if (showWhatsNewScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            WhatsNewScreen(posts = newsPosts)
            FloatingActionButton(onClick = { showWhatsNewScreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), containerColor = MaterialTheme.colorScheme.primary) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
    if (showLostPetAlertsScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            LostPetAlertsScreen(
                uiState = lostAlertsUiState,
                foundReports = adminFoundReports,
                onSubmitFoundReport = { report, photoUri -> viewModel.submitFoundReport(report, photoUri) }
            )
            FloatingActionButton(onClick = { showLostPetAlertsScreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), containerColor = MaterialTheme.colorScheme.primary) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
    if (showCareTipsScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            PetCareTipsScreen()
            FloatingActionButton(onClick = { showCareTipsScreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), containerColor = MaterialTheme.colorScheme.primary) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }

    if (showSymptomScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            AiSymptomCheckerScreen(
                petName = activePet.name,
                onBookVet = { showSymptomScreen = false; showVetScreen = true },
                onClose = { showSymptomScreen = false }
            )
        }
    }

    if (showAiPhotoScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            AiPetPhotoAnalysisScreen(
                isPremium = isPremium,
                petName = activePet.name,
                onClose = { showAiPhotoScreen = false },
                onSaveResult = { breed, notes ->
                    viewModel.saveAiAnalysis(breed, notes)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("AI analysis saved to ${activePet.name}'s profile")
                    }
                }
            )
        }
    }

    if (showVetScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            VetTeleconsultScreen(
                onClose = { showVetScreen = false },
                vets = adminVets,
                onBookVet = { doctor -> selectedDoctorForBooking = doctor }
            )
        }
    }

    if (showSubscriptionScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            PetpulseCareScreen(
                onClose = { showSubscriptionScreen = false },
                activePlan = when (customer.carePlan.trim().lowercase()) {
                    "premium" -> "Premium"
                    "care" -> "Care"
                    else -> "Basic"
                }
            )
        }
    }

    if (showHealthRecordsScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            HealthRecordsHubScreen(
                petName = activePet.name,
                onClose = { showHealthRecordsScreen = false }
            )
        }
    }

    if (showEmergencyScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            EmergencyFirstAidScreen(
                onClose = { showEmergencyScreen = false },
                vets = adminVets,
                savedVet = selectedDoctorForBooking,
                onOpenToxicFood = { showToxicFoodScreen = true }
            )
        }
    }

    if (showToxicFoodScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            ToxicFoodScreen(onClose = { showToxicFoodScreen = false })
        }
    }

    if (showServicePriceScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            ServicePriceCardScreen(
                onClose = { showServicePriceScreen = false },
                onOpenServices = {
                    showServicePriceScreen = false
                    viewModel.setMainTab(MainNavTab.PARTNERS_SERVICES)
                }
            )
        }
    }

    if (showHousingHelpScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            HousingHelpScreen(onClose = { showHousingHelpScreen = false })
        }
    }

    if (showConsentInfoScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            ConsentScreen(
                onAgree = { showConsentInfoScreen = false },
                onExit = { showConsentInfoScreen = false }
            )
        }
    }

    if (showPetQrScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            PetQrScreen(
                pet = activePet,
                tag = activePetTag,
                tagScans = tagScans,
                isPremium = isPremium,
                onEnsureTag = { viewModel.ensureActivePetQrTag() },
                onToggleLost = { lost -> viewModel.setActivePetTagLost(lost) },
                onClose = { showPetQrScreen = false }
            )
        }
    }

    if (showProfileSettingsScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            ProfileSettingsScreen(
                customer = customer,
                pet = activePet,
                vaccinations = vaccinations,
                healthScore = healthScore,
                onEditPetClick = { showEditPetDialog = true },
                onLoginClick = { showLoginDialog = true },
                onSavePetDirectly = { newName, newBreed, newAge, newGender ->
                    viewModel.renameAndConfigurePet(newName, newBreed, newAge, newGender)
                },
                onShowMessage = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                },
                sosRadiusEnabled = customer.sosRadiusEnabled,
                onSosRadiusToggle = { enabled -> viewModel.setSosRadiusEnabled(enabled) }
            )
            FloatingActionButton(
                onClick = { showProfileSettingsScreen = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }

    if (showVaccinationRemindersScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            VaccinationRemindersScreen(vaccinations = vaccinations)
            FloatingActionButton(
                onClick = { showVaccinationRemindersScreen = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) { Text("X", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }

    selectedDoctorForBooking?.let { doctor ->
        DoctorBookingModal(
            doctor = doctor,
            defaultPetName = activePet.name,
            defaultPhone = customer.phone,
            onDismiss = { selectedDoctorForBooking = null },
            onConfirm = { consultType, petName, phone, date, slot, notes ->
                viewModel.placeDoctorBooking(doctor, consultType, petName, phone, date, slot, notes)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("📅 Booking requested! We will call $phone to confirm your ${doctor.name} appointment for $petName.")
                }
            },
            onOpenInsurance = {
                selectedDoctorForBooking = null
                showInsuranceScreen = true
            }
        )
    }

    if (showTrainerRequestModal) {
        TrainerRequestModal(
            defaultPetName = activePet.name,
            defaultPhone = customer.phone,
            onDismiss = { showTrainerRequestModal = false },
            onConfirm = { petName, phone, trainingNeed ->
                viewModel.placeTrainerBooking(petName, phone, trainingNeed)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("🎓 Trainer requested! Our team will call you to confirm the schedule.")
                }
            }
        )
    }
}

/**
 * A tab chip. Outline by default: a light/transparent fill with a coloured border and
 * coloured text. When [selected] is true it is filled with the primary colour instead.
 * The chip is sized to its content (no fixed width, no weight) with compact but readable
 * padding, and the label stays at 11sp so it never becomes unreadable.
 */
@Composable
private fun FeatureButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    outlined: Boolean = true,
    onClick: () -> Unit
) {
    if (outlined && !selected) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(36.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, color),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = color
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = color, maxLines = 1, softWrap = false)
        }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier.height(36.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun FeatureScreenWrapper(title: String, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        content()
        FloatingActionButton(
            onClick = { },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            shape = CircleShape
        ) {
            Text("X", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
















