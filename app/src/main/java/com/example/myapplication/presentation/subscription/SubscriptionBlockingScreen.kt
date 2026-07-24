package com.example.myapplication.presentation.subscription

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.domain.model.SubscriptionStatus

@Composable
fun SubscriptionBlockingScreen(
    status: SubscriptionStatus,
    onLogout: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Warning, 
            contentDescription = null, 
            modifier = Modifier.size(64.dp),
            tint = Color.Red
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = when (status) {
                is SubscriptionStatus.Expired -> "Votre abonnement a expiré."
                is SubscriptionStatus.Suspended -> "Votre compte a été suspendu."
                is SubscriptionStatus.UpdateRequired -> "Une mise à jour est obligatoire (v${(status as SubscriptionStatus.UpdateRequired).minVersion})."
                is SubscriptionStatus.OfflineBlocked -> "Veuillez vous connecter à Internet pour vérifier votre licence."
                else -> "Accès restreint."
            },
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            "Veuillez contacter le support ou renouveler votre abonnement sur le portail client pour continuer à utiliser Caissty.",
            textAlign = TextAlign.Center,
            color = Color.Gray
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Button(
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("Réessayer")
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TextButton(onClick = onLogout) {
            Text("Se déconnecter")
        }
    }
}
