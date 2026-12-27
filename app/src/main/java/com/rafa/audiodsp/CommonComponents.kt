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
