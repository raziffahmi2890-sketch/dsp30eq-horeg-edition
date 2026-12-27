package com.rafa.audiodsp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

@Composable
fun ConsoleFader(
    value: Float,
    label: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.width(32.dp)) {
        // Skala dB (Visual pemanis ala konsol)
        Text("12", color = Color.Gray, fontSize = 6.sp, fontFamily = FontFamily.Monospace)
        Spacer(modifier = Modifier.height(4.dp))
        
        Box(modifier = Modifier.height(180.dp).width(10.dp).background(Color.Black, RoundedCornerShape(2.dp)).border(1.dp, Color(0xFF333333), RoundedCornerShape(2.dp))) {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = -12f..12f,
                modifier = Modifier.height(180.dp).rotate(-90f).offset(y = 85.dp),
                colors = SliderDefaults.colors(thumbColor = Color(0xFF00F3FF), activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent)
            )
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        Text("-12", color = Color.Gray, fontSize = 6.sp, fontFamily = FontFamily.Monospace)
        Text(label, color = Color.LightGray, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun Header(
    masterOn: Boolean,
    deviceName: String,
    autoSwitch: Boolean,
    onMaster: (Boolean) -> Unit,
    onAutoSwitch: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF161622), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFF26263A), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "RafaDSP 2.0",
                    color = Color(0xFF00F3FF),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "OUTPUT: $deviceName",
                    color = Color.LightGray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (masterOn) "MASTER ON" else "MASTER OFF",
                    color = if (masterOn) Color(0xFF00F3FF) else Color.Gray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = masterOn,
                    onCheckedChange = onMaster,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00F3FF),
                        checkedTrackColor = Color(0xFF0B3B44)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "AUTO SWITCH",
                    color = Color.LightGray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = autoSwitch,
                    onCheckedChange = onAutoSwitch,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF00F3FF),
                        checkedTrackColor = Color(0xFF0B3B44)
                    )
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onExport) {
                    Text("EXPORT", color = Color(0xFF00F3FF), fontSize = 10.sp)
                }
                TextButton(onClick = onImport) {
                    Text("IMPORT", color = Color(0xFF00F3FF), fontSize = 10.sp)
                }
                TextButton(onClick = onAbout) {
                    Text("ABOUT", color = Color(0xFF00F3FF), fontSize = 10.sp)
                }
            }
        }
    }
}
