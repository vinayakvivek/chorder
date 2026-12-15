package com.vinayak.chorder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vinayak.chorder.ChorderViewModel
import com.vinayak.chorder.model.Bar

@Composable
fun SignInScreen(vm: ChorderViewModel) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 24.dp), Arrangement.spacedBy(14.dp, androidx.compose.ui.Alignment.Bottom),
) {
    val context = LocalContext.current
    BarRows(
        listOf("C", "G", "Am", "F").map { Bar(listOf(it)) }, 40.sp, 140.dp,
        Modifier.padding(bottom = 46.dp).clearAndSetSemantics { }, selected = 3,
    )
    Title("Chorder", 40.sp)
    Text(
        "Write chord sheets and read them while you play. Sign in to keep your songs backed up and on all your devices.",
        Modifier.padding(bottom = 18.dp), style = style(19.sp, color = Ink.lyric).copy(lineHeight = 27.sp),
    )
    PrimaryButton(if (vm.signingIn) "Signing in…" else "Sign in with Google", { vm.signIn(context) }, Modifier.fillMaxWidth(), enabled = !vm.signingIn)
}
