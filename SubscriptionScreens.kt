package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PlanConfig
import com.example.data.model.PlanTier
import com.example.data.model.UserProfile
import com.example.ui.components.CallAiCard
import com.example.ui.components.CallAiTopBar
import com.example.ui.components.FeatureBullet
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SubscriptionPlansScreen(
    profile: UserProfile?,
    planConfigs: Map<PlanTier, PlanConfig>,
    onBack: () -> Unit,
    onSelectPlan: (PlanTier) -> Unit,
    onRestoreNotice: () -> Unit,
) {
    val activeTier = profile?.tier ?: PlanTier.FREE
    val trialEligible = profile?.trialUsed == false

    Scaffold(
        topBar = { CallAiTopBar(title = "Subscription Plans", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Choose the plan that fits your calls", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = if (trialEligible) "First-time subscribers get a 3-day free Premium trial."
                        else "Free trial already used on this verified account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                PlanCard(
                    title = "Free Plan",
                    price = "$0",
                    period = "forever",
                    badge = if (activeTier == PlanTier.FREE) "Current Plan" else null,
                    features = listOf(
                        "${planConfigs[PlanTier.FREE]?.callLimit ?: 5} AI-handled calls / week",
                        "Max ${planConfigs[PlanTier.FREE]?.maxDurationMinutes ?: 3} min per call",
                        "Basic call summaries",
                        "${planConfigs[PlanTier.FREE]?.historyDays ?: 7}-day call history",
                        "1 AI voice & 2 languages",
                        "Short transcript previews • Ads enabled",
                    ),
                    primaryButtonText = if (activeTier == PlanTier.FREE) "Active" else "Switch to Free",
                    highlighted = false,
                    onClick = { if (activeTier != PlanTier.FREE) onSelectPlan(PlanTier.FREE) },
                    testTag = "plan_free_button",
                )
            }

            item {
                PlanCard(
                    title = "Premium Monthly",
                    price = "$9.99",
                    period = "per month",
                    badge = if (activeTier == PlanTier.PREMIUM_MONTHLY) "Current Plan"
                    else if (trialEligible) "3-Day Free Trial" else null,
                    features = listOf(
                        "${planConfigs[PlanTier.PREMIUM_MONTHLY]?.callLimit ?: 100} AI-handled calls / month",
                        "Max ${planConfigs[PlanTier.PREMIUM_MONTHLY]?.maxDurationMinutes ?: 15} min per call",
                        "Detailed call summaries & key extraction",
                        "${planConfigs[PlanTier.PREMIUM_MONTHLY]?.historyDays ?: 90}-day call history",
                        "6 AI voices & 10 languages",
                        "Full transcripts & custom AI instructions",
                        "Zero advertisements",
                    ),
                    primaryButtonText = if (trialEligible) "Start 3-Day Free Trial" else "Select Monthly",
                    highlighted = true,
                    onClick = { onSelectPlan(PlanTier.PREMIUM_MONTHLY) },
                    testTag = "plan_monthly_button",
                )
            }

            item {
                PlanCard(
                    title = "Premium Yearly",
                    price = "$79.99",
                    period = "per year • Save 33%",
                    badge = if (activeTier == PlanTier.PREMIUM_YEARLY) "Current Plan" else "Best Value",
                    features = listOf(
                        "Same full limits as Premium Monthly",
                        "100 AI-handled calls / month",
                        "Up to 15 min per call • 90-day history",
                        "All voices, languages & custom instructions",
                        "Zero advertisements",
                    ),
                    primaryButtonText = if (trialEligible) "Start 3-Day Free Trial" else "Select Yearly",
                    highlighted = false,
                    onClick = { onSelectPlan(PlanTier.PREMIUM_YEARLY) },
                    testTag = "plan_yearly_button",
                )
            }

            item {
                OutlinedButton(
                    onClick = onRestoreNotice,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_purchases_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Restore, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Restore Purchases")
                }
            }
        }
    }
}

@Composable
private fun PlanCard(
    title: String,
    price: String,
    period: String,
    badge: String?,
    features: List<String>,
    primaryButtonText: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    CallAiCard(
        containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                if (badge != null) {
                    StatusPill(
                        badge,
                        if (badge == "Current Plan") EmeraldSurface else MaterialTheme.colorScheme.surface,
                        if (badge == "Current Plan") EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        Icons.Rounded.WorkspacePremium,
                    )
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(price, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(period, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            features.forEach { FeatureBullet(it) }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag(testTag),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(primaryButtonText)
            }
        }
    }
}

@Composable
fun PaymentScreen(
    tier: PlanTier,
    profile: UserProfile?,
    busy: Boolean,
    onBack: () -> Unit,
    onStartTrial: (PlanTier) -> Unit,
    onCancelToFree: () -> Unit,
) {
    val trialEligible = profile?.trialUsed == false
    val expiryDate = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(
        Date(System.currentTimeMillis() + 3L * 24L * 60L * 60L * 1000L)
    )
    val currentTrialExpiry = profile?.trialEndsAtMillis?.takeIf { it > 0L }?.let {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(it))
    }

    Scaffold(
        topBar = { CallAiTopBar(title = "Review & Trial", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CallAiCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tier.displayName, style = MaterialTheme.typography.headlineMedium)
                        Text("${tier.priceLabel} ${tier.billingPeriod}", style = MaterialTheme.typography.titleMedium)
                        if (trialEligible && tier != PlanTier.FREE) {
                            StatusPill("3-Day Free Trial Eligible", EmeraldSurface, EmeraldSuccess, Icons.Rounded.CheckCircle)
                            Text("Trial expires on: $expiryDate", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item {
                CallAiCard(containerColor = AmberSurface) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Info, null, tint = AmberWarning)
                        Text(
                            text = "No real payment is charged in this build. Live billing charges require Google Play Billing Library products and backend receipt verification before production release.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item {
                CallAiCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Billing & Cancellation Terms", style = MaterialTheme.typography.titleMedium)
                        Text("• Premium features unlock immediately during the 3-day trial.", style = MaterialTheme.typography.bodySmall)
                        Text("• Trial eligibility is enforced once per verified account via Firestore security rules.", style = MaterialTheme.typography.bodySmall)
                        Text("• In production, cancel anytime in Google Play Store → Subscriptions before renewal.", style = MaterialTheme.typography.bodySmall)
                        if (currentTrialExpiry != null && profile.trialActive) {
                            Text("• Current trial active until $currentTrialExpiry.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item {
                when {
                    tier == PlanTier.FREE -> {
                        Button(
                            onClick = onCancelToFree,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Revert to Free Plan")
                        }
                    }
                    trialEligible -> {
                        Button(
                            onClick = { onStartTrial(tier) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("activate_trial_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Text("Activate 3-Day Free Trial ($0 Today)")
                            }
                        }
                    }
                    else -> {
                        CallAiCard {
                            Text(
                                "Your 3-day trial has already been used on this account. Paid subscription checkout activates once Google Play Billing products are linked in Play Console.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }

            if (profile?.tier != PlanTier.FREE && tier != PlanTier.FREE) {
                item {
                    OutlinedButton(
                        onClick = onCancelToFree,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Cancel Subscription / End Trial")
                    }
                }
            }
        }
    }
}
