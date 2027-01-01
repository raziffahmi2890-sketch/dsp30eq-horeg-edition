package com.rafa.audiodsp

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val CREATOR_NAME = "Rafa Audio"
private const val WHATSAPP_NUMBER = "+6287812412047"
private const val WHATSAPP_DIGITS = "6287812412047"

/** Layar pengunci saat trial habis dan belum ada kode aktivasi. */
@Composable
fun LicenseGateScreen(
    state: LicenseState,
    activationError: String?,
    onActivate: (String) -> Unit,
    onCopyDeviceCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ConsolePalette.PanelTop, ConsolePalette.Background))),
        contentAlignment = Alignment.Center
    ) {
        LicenseActivationCard(
            state = state,
            activationError = activationError,
            locked = true,
            onActivate = onActivate,
            onCopyDeviceCode = onCopyDeviceCode,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .heightIn(min = 280.dp)
        )
    }
}

/** Dialog aktivasi yang bisa dibuka kapan saja lewat badge lisensi di header. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ActivationDialog(
    state: LicenseState,
    activationError: String?,
    onDismiss: () -> Unit,
    onActivate: (String) -> Unit,
    onCopyDeviceCode: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF11131B),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        LicenseActivationCard(
            state = state,
            activationError = activationError,
            locked = false,
            onActivate = onActivate,
            onCopyDeviceCode = onCopyDeviceCode,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        )
    }
}

@Composable
private fun LicenseActivationCard(
    state: LicenseState,
    activationError: String?,
    locked: Boolean,
    onActivate: (String) -> Unit,
    onCopyDeviceCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var qrExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000L)
            copied = false
        }
    }

    fun submit() {
        if (code.isNotBlank()) onActivate(code)
    }

    fun openWhatsApp() {
        val message = "Halo $CREATOR_NAME, saya mau aktivasi RafaDSP 2.0 (DONASI by DANA atau QRis). Kode perangkat: ${state.deviceCode}"
        val url = "https://wa.me/$WHATSAPP_DIGITS?text=${Uri.encode(message)}"
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    ConsolePanelCard(
        modifier = modifier,
        borderColor = if (locked) ConsolePalette.Gold else ConsolePalette.Cyan,
        topColor = Color(0xFF141824),
        bottomColor = Color(0xFF0A0C14),
        scrollable = true,
        contentPadding = 12.dp,
        verticalSpacing = 6.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "RAFADSP 2.0  •  ${if (locked) "AKTIVASI DIPERLUKAN" else "LISENSI & AKTIVASI"}",
                color = if (locked) ConsolePalette.Gold else ConsolePalette.Cyan,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (locked) {
                Text(
                    state.message ?: "",
                    color = ConsolePalette.TextMuted,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }

        Text(
            if (locked) {
                "Trial ${BuildConfig.TRIAL_DAYS} hari telah berakhir. DSP global dikunci sementara; semua preset & profil perangkat tetap tersimpan."
            } else {
                state.message ?: "Masukkan kode aktivasi untuk memperpanjang penggunaan."
            },
            color = ConsolePalette.TextPrimary,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C1018), RoundedCornerShape(6.dp))
                .border(1.dp, Color(0xFF2A3442), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "KODE PERANGKAT",
                    color = ConsolePalette.TextDim,
                    fontSize = 6.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    state.deviceCode,
                    color = ConsolePalette.Cyan,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .border(
                        1.dp,
                        (if (copied) ConsolePalette.Green else ConsolePalette.Cyan).copy(alpha = 0.6f),
                        RoundedCornerShape(5.dp)
                    )
                    .clickable {
                        clipboard.setText(AnnotatedString(state.deviceCode))
                        copied = true
                        onCopyDeviceCode()
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    if (copied) "DISALIN" else "SALIN",
                    color = if (copied) ConsolePalette.Green else ConsolePalette.Cyan,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                placeholder = {
                    Text(
                        "RAFA-YYYYMMDD-XXXXXXXX",
                        color = ConsolePalette.TextDim,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ConsolePalette.TextPrimary,
                    unfocusedTextColor = ConsolePalette.TextPrimary,
                    focusedBorderColor = ConsolePalette.Cyan,
                    unfocusedBorderColor = Color(0xFF303A48),
                    cursorColor = ConsolePalette.Cyan
                ),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { submit() },
                enabled = code.isNotBlank(),
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ConsolePalette.Cyan,
                    contentColor = ConsolePalette.Background
                )
            ) {
                Text(
                    "AKTIVASI",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
        }

        val errorText = activationError
        if (errorText != null) {
            Text(
                errorText,
                color = ConsolePalette.Red,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                textAlign = TextAlign.Start
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C1018), RoundedCornerShape(6.dp))
                .border(1.dp, Color(0xFF2A3442), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Silahkan DONASI by DANA atau QRis",
                    color = ConsolePalette.Gold,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    "Hubungi admin WA $WHATSAPP_NUMBER",
                    color = ConsolePalette.Green,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .border(1.dp, ConsolePalette.Green.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                    .clickable { openWhatsApp() }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    "CHAT WA",
                    color = ConsolePalette.Green,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C1018), RoundedCornerShape(6.dp))
                .border(1.dp, ConsolePalette.Gold.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.qris_rafa_mart),
                contentDescription = "QRIS RAFA_mart untuk donasi",
                modifier = Modifier
                    .size(if (qrExpanded) 190.dp else 104.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
                    .clickable { qrExpanded = !qrExpanded }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "DONASI by DANA / QRIS",
                    color = ConsolePalette.Gold,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    "RAFA_mart • NMID ID1022233789190",
                    color = ConsolePalette.TextPrimary,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    "Ketuk QR untuk memperbesar",
                    color = ConsolePalette.TextDim,
                    fontSize = 6.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    "Admin WA: $WHATSAPP_NUMBER",
                    color = ConsolePalette.Green,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Spacer(modifier = Modifier.height(1.dp))
    }
}
