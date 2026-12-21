package com.runai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.runai.app.data.ChatMsg
import com.runai.app.ui.AppViewModel
import com.runai.app.ui.components.AppBackground
import com.runai.app.ui.components.BgStyle
import com.runai.app.ui.components.ChipRow
import com.runai.app.ui.components.MarkdownText
import com.runai.app.ui.components.OrangeCard
import com.runai.app.ui.components.OrangeField
import com.runai.app.ui.components.PrimaryButton
import com.runai.app.ui.components.ScreenHeader
import com.runai.app.ui.theme.CardBg
import com.runai.app.ui.theme.DangerRed
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeLight

private val suggestions = listOf(
    "Should I run tomorrow?",
    "My knee hurts after running",
    "How can I improve my pace?",
    "What should I eat before a run?"
)

@Composable
fun CoachScreen(vm: AppViewModel) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(vm.chat.size, vm.chatBusy) {
        val count = vm.chat.size + (if (vm.chatBusy) 1 else 0)
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    AppBackground(BgStyle.TRACK) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ScreenHeader("AI Coach", "Ask about training, recovery, pain or food")

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (vm.chat.isEmpty()) {
                    item {
                        OrangeCard {
                            Text("Hi, I am your RunAI coach.", fontWeight = FontWeight.Bold)
                            Text(
                                "I know your profile and your recent running load. Ask me anything, or tap a suggestion below.",
                                color = OrangeLight
                            )
                        }
                    }
                }
                items(vm.chat) { m -> Bubble(m) }
                if (vm.chatBusy) {
                    item { Text("Coach is typing...", color = OrangeLight, fontSize = 13.sp) }
                }
            }

            if (vm.chat.isEmpty()) {
                ChipRow(suggestions, "") { vm.sendChat(it) }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrangeField(input, { input = it }, "Message your coach", Modifier.weight(1f))
                PrimaryButton("Send", { vm.sendChat(input); input = "" }, enabled = input.isNotBlank() && !vm.chatBusy)
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg) {
    val shape = RoundedCornerShape(18.dp)
    if (m.fromUser) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Text(
                m.text, color = Color.Black, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(shape).background(Orange).padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    } else {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Column(
                Modifier.clip(shape).background(CardBg)
                    .border(1.dp, if (m.isError) DangerRed else Orange, shape)
                    .padding(14.dp)
            ) {
                if (m.isError) Text(m.text, color = DangerRed, fontSize = 13.sp) else MarkdownText(m.text)
            }
        }
    }
}
