package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.VoidBlack

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = modifier.fillMaxSize().background(VoidBlack),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_auth_vinyl_1797217807813),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
      alpha = 0.42f,
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  VoidBlack.copy(alpha = 0.55f),
                  VoidBlack.copy(alpha = 0.85f),
                  VoidBlack,
                )
            )
          )
    )

    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .widthIn(max = 480.dp)
          .verticalScroll(rememberScrollState())
          .systemBarsPadding()
          .padding(horizontal = 24.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        shape = CircleShape,
        color = VoidBlack,
        border = BorderStroke(2.dp, AcidLime),
        modifier = Modifier.size(88.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_phonkwave_foreground_1797217803656),
          contentDescription = "SoundPulse logo",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      }

      Spacer(Modifier.height(18.dp))

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = ElevatedGraphite.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, HyperMagenta.copy(alpha = 0.6f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = null,
            tint = AcidLime,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "ALL GENRES  •  FULL TRACKS  •  CLOUD SYNC",
            style = MaterialTheme.typography.labelSmall,
            color = CyberCyan,
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      Text(
        text = stringResource(R.string.sign_in_title),
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(8.dp))

      Text(
        text = stringResource(R.string.sign_in_subtitle),
        style = MaterialTheme.typography.bodyLarge,
        color = MutedSlate,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(22.dp))

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CarbonSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, GraphiteStroke),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FeatureBullet(
            icon = Icons.Rounded.GraphicEq,
            text = "Full-length streaming tracks via Audius",
          )
          FeatureBullet(
            icon = Icons.Rounded.Headphones,
            text = "Background playback & lockscreen media controls",
          )
          FeatureBullet(
            icon = Icons.Rounded.Bolt,
            text = "Cloud-synced playlists & favorites across devices",
          )
        }
      }

      if (errorMessage != null) {
        Spacer(Modifier.height(14.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = HyperMagenta.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, HyperMagenta),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = errorMessage.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(12.dp),
            textAlign = TextAlign.Center,
          )
        }
      }

      Spacer(Modifier.height(24.dp))

      Button(
        onClick = {
          errorMessage = null
          isLoading = true
          onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
              isLoading = false
              onAuthSuccess()
            },
            onAuthError = { msg ->
              isLoading = false
              errorMessage = msg
            },
            onAuthCancelled = {
              isLoading = false
              errorMessage =
                "Google Sign-In was cancelled or failed app verification. Ensure a Google account is signed in on this device and the APK signing SHA-1 matches Firebase."
            },
          )
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .height(54.dp)
            .minimumInteractiveComponentSize()
            .testTag("google_sign_in_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = VoidBlack,
            strokeWidth = 2.5.dp,
          )
          Spacer(Modifier.width(10.dp))
          Text("Connecting...", fontWeight = FontWeight.Bold)
        } else {
          Text(
            text = stringResource(R.string.sign_in_google),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun FeatureBullet(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = AcidLime,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
