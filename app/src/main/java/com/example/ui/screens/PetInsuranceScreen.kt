package com.petpulse.app.ui.screens

import android.util.Log
import androidx.compose.ui.res.stringResource
import com.petpulse.app.R

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme

// ---- App palette ----
private val CoralPrimary = Color(0xFF6A4C93)
private val CoralLight = Color(0xFFEDE3F8)
private val CreamBg = Color(0xFFFBF6F0)
private val TealAccent = Color(0xFF1D7A6E)
private val DarkText = Color(0xFF241F2B)

// ---- Model ----
data class InsurancePlan(
    val id: Int,
    val name: String,
    val pricePerMonth: Int,
    val coverageAmount: Int,
    val features: List<String>
)

private val insurancePlans = listOf(
    InsurancePlan(
        id = 1,
        name = "Basic Coverage",
        pricePerMonth = 299,
        coverageAmount = 50_000,
        features = listOf(
            "Accident coverage up to ₹50,000",
            "Outpatient consultations",
            "Diagnostics & lab tests",
            "Cashless at partner clinics"
        )
    ),
    InsurancePlan(
        id = 2,
        name = "Standard",
        pricePerMonth = 599,
        coverageAmount = 150_000,
        features = listOf(
            "Accident + illness coverage up to ₹1,50,000",
            "Surgeries & hospitalization",
            "Specialist consultations",
            "Cashless at partner clinics",
            "Annual wellness checkup"
        )
    ),
    InsurancePlan(
        id = 3,
        name = "Premium",
        pricePerMonth = 999,
        coverageAmount = 500_000,
        features = listOf(
            "Comprehensive coverage up to ₹5,00,000",
            "Surgeries, ICU & chronic care",
            "Dental & grooming included",
            "Cashless at partner clinics",
            "Quarterly wellness checkups",
            "24x7 tele-vet support"
        )
    )
)

private fun formatRupee(amount: Int): String = "₹" + "%,d".format(amount)

// ---- Insurance contact (owner follows up on WhatsApp) ----
private const val INSURANCE_WHATSAPP_NUMBER = "919526632311"

private fun openInsuranceWhatsApp(context: Context, planName: String?) {
    val message = if (planName.isNullOrEmpty()) {
        "Hi! I'd like to know more about pet insurance on Wagmiya. Please share the details."
    } else {
        "Hi! I'm interested in the \"$planName\" pet insurance plan on Wagmiya. Please share the details and next steps."
    }
    val uri = "https://wa.me/$INSURANCE_WHATSAPP_NUMBER?text=${Uri.encode(message)}"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
    } catch (e: Exception) {
        Log.e("Wagmiya/PetInsuranceScreen", "swallowed exception", e)
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https:/
                Log.e("Wagmiya/PetInsuranceScreen", "swallowed exception", e)/wa.me/$INSURANCE_WHATSAPP_NUMBER")))
        } catch (_: Exception) { }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetInsuranceScreen() {
    val context = LocalContext.current
    var selectedPlanId by remember { mutableStateOf(2) } // Standard selected by default

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.insurance_pet_insurance),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)
        ) {
            items(insurancePlans, key = { it.id }) { plan ->
                InsurancePlanCard(
                    plan = plan,
                    isSelected = plan.id == selectedPlanId,
                    onGetInsured = {
                        selectedPlanId = plan.id
                        openInsuranceWhatsApp(context, plan.name)
                    }
                )
            }
            item {
                // Contact card — owner follows up on WhatsApp and helps complete the policy
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = TealAccent)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Need help choosing a plan?",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Our team will contact you and help you get the right insurance from our partner insurers.",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { openInsuranceWhatsApp(context, null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = TealAccent
                            )
                        ) {
                            Text("Chat on WhatsApp", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun InsurancePlanCard(
    plan: InsurancePlan,
    isSelected: Boolean,
    onGetInsured: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) TealAccent else Color.Transparent,
        label = "insuranceBorder"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.name,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Coverage: ${formatRupee(plan.coverageAmount)}",
                        color = TealAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(TealAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatRupee(plan.pricePerMonth),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.insurance_month),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            // Features
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.features.forEach { feature ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TealAccent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = feature,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = onGetInsured,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSelected) TealAccent else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (isSelected) "Enquired ✓" else "Enquire on WhatsApp",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

