package com.rafa.audiodsp

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

/** Nama berkas panduan bawaan di dalam APK. */
private const val GUIDE_ASSET = "panduan-rafadsp.pdf"
private const val GUIDE_FILE_NAME = "Buku-Panduan-RafaDSP.pdf"

/** Daftar isi buku panduan — selaras dengan bab di dalam PDF. */
private val GUIDE_CHAPTERS = listOf(
    "1. Sekilas RafaDSP & izin aplikasi",
    "2. Rack EQUALIZER - cara setting 30 band per rentang frekuensi",
    "3. Preset Horeg & Gler Rafa Audio",
    "4. Rack DYNAMICS - Anti-Clip, MBC, Limiter, Clip Guard",
    "5. Rack FX - Bass Boost, Virtualizer, 8D Spatial",
    "6. Rack PRESETS - A/B Morph, Device Profile, .rafadsp",
    "7. Rack ANALYZER - membaca spektrum & mode ECO",
    "8. Notifikasi kontrol cepat (Bypass, Stop DSP, Horeg/Gler)",
    "9. Aktivasi lisensi, donasi QRIS/DANA & WA admin",
    "10. Pemecahan masalah (suara hilang, pecah, spektrum kosong)",
    "11. Resep cepat memulai (speaker, headphone, mendengar lama)"
)

private fun guideFileInCache(context: Context): File {
    val dir = File(context.cacheDir, "guides").apply { mkdirs() }
    val target = File(dir, GUIDE_FILE_NAME)
    context.assets.open(GUIDE_ASSET).use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    }
    return target
}

private fun guideUri(context: Context): Uri {
    val file = guideFileInCache(context)
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}

/** Rack Buku Panduan: daftar isi + buka/bagikan/simpan PDF panduan. */
@Composable
fun Rack6PanduanScreen(
    state: UiState,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.assets.open(GUIDE_ASSET).use { input ->
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        input.copyTo(out)
                    } ?: error("Output stream tidak tersedia")
                }
            }.isSuccess
            viewModel.reportStatus(
                if (ok) "Buku panduan berhasil disimpan" else "Gagal menyimpan buku panduan",
                isError = !ok
            )
        }
    }

    fun openGuide() {
        val ok = runCatching {
            val uri = guideUri(context)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Buka buku panduan"))
        }.isSuccess
        if (!ok) {
            viewModel.reportStatus("Tidak ada aplikasi pembaca PDF di perangkat", isError = true)
        }
    }

    fun shareGuide() {
        val ok = runCatching {
            val uri = guideUri(context)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Buku Panduan RafaDSP")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Bagikan buku panduan"))
        }.isSuccess
        if (!ok) {
            viewModel.reportStatus("Gagal membagikan buku panduan", isError = true)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Status strip
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ConsolePalette.Gold.copy(alpha = 0.45f),
            topColor = Color(0xFF171510),
            bottomColor = Color(0xFF0A0907),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "BUKU PANDUAN  •  PDF",
                    color = ConsolePalette.Gold,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.weight(1f))
                val status = state.statusMessage
                if (status != null) {
                    Text(
                        status,
                        color = if (state.statusIsError) ConsolePalette.Red else ConsolePalette.Green,
                        fontSize = 6.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                ConsoleStatusChip("PDF", true, ConsolePalette.Gold)
            }
        }

        ConsolePanelCard(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            borderColor = ConsolePalette.Cyan.copy(alpha = 0.65f),
            topColor = Color(0xFF101A24),
            bottomColor = Color(0xFF080D14),
            contentPadding = 6.dp,
            verticalSpacing = 5.dp
        ) {
            Text(
                "DAFTAR ISI",
                color = ConsolePalette.Cyan,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                GUIDE_CHAPTERS.forEach { chapter ->
                    Text(
                        chapter,
                        color = ConsolePalette.TextMuted,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    "Buku panduan PDF ($GUIDE_FILE_NAME) tersimpan di dalam aplikasi dan dapat dibuka, dibagikan, atau disimpan ke berkas kapan saja.",
                    color = ConsolePalette.TextDim,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ConsoleActionButton(
                    text = "BUKA PDF",
                    accent = ConsolePalette.Cyan,
                    onClick = { openGuide() },
                    modifier = Modifier.weight(1f).height(26.dp)
                )
                ConsoleActionButton(
                    text = "BAGIKAN",
                    accent = ConsolePalette.Gold,
                    onClick = { shareGuide() },
                    modifier = Modifier.weight(1f).height(26.dp)
                )
                ConsoleActionButton(
                    text = "SIMPAN PDF",
                    accent = ConsolePalette.Green,
                    onClick = { saveLauncher.launch(GUIDE_FILE_NAME) },
                    modifier = Modifier.weight(1f).height(26.dp)
                )
            }
        }
    }
}
