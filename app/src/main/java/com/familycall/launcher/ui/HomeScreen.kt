package com.familycall.launcher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familycall.launcher.R
import com.familycall.launcher.data.Child
import com.familycall.launcher.domain.GridRules
import com.familycall.launcher.domain.LaunchPlan
import kotlinx.coroutines.launch

/** Mom's screen. Draws only what it is given, so it is easy to test. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    loadPhoto: suspend (String) -> Bitmap?,
    onChild: (Child) -> Unit,
    onSos: () -> Unit,
    onCall: () -> Unit,
    onBack: () -> Unit,
    onSetup: () -> Unit,
) {
    val visible = if (state.phoneMode) state.children.filter { it.phone != null } else state.children

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End) {
            if (!state.phoneMode) {
                // Small and grey on purpose: for the family, not for Mom.
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSetup).testTag("setup"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_menu), stringResource(R.string.setup), Modifier.size(24.dp), tint = Color.Gray)
                }
            }
        }

        if (state.loaded && state.children.isEmpty()) {
            EmptyHome(onSetup, Modifier.weight(1f))
        } else {
            ChildGrid(visible, state.phoneMode, loadPhoto, onChild, Modifier.weight(1f))
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.phoneMode) {
                BigButton(TileGrey, "back", onBack) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), Modifier.size(64.dp))
                }
            } else {
                BigButton(SosRed, "sos", onSos) {
                    Text(stringResource(R.string.sos), fontSize = 40.sp, fontWeight = FontWeight.Black)
                }
                BigButton(CallGreen, "call", onCall) {
                    Icon(painterResource(R.drawable.ic_call), stringResource(R.string.call), Modifier.size(64.dp))
                }
            }
        }
    }
}

@Composable
private fun RowScope.BigButton(color: Color, tag: String, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f).height(96.dp).testTag(tag),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        content = content,
    )
}

@Composable
private fun ChildGrid(
    children: List<Child>,
    phoneMode: Boolean,
    loadPhoto: suspend (String) -> Bitmap?,
    onChild: (Child) -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = GridRules.columns(children.size, maxWidth.value.toInt())
        val grid = rememberLazyGridState()
        val scope = rememberCoroutineScope()
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = grid,
            modifier = Modifier.fillMaxSize().testTag("children"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(children, key = { it.id }) { child -> ChildTile(child, phoneMode, loadPhoto) { onChild(child) } }
        }
        if (grid.canScrollForward) {
            // A button, because swiping is hard for someone new to touchscreens.
            Box(
                Modifier.align(Alignment.BottomCenter).padding(8.dp).size(80.dp).clip(CircleShape).background(Color.White)
                    .clickable(role = Role.Button) {
                        scope.launch { grid.animateScrollToItem(grid.firstVisibleItemIndex + columns) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_down), stringResource(R.string.more), Modifier.size(56.dp), tint = Color.Black)
            }
        }
    }
}

@Composable
private fun ChildTile(child: Child, phoneMode: Boolean, loadPhoto: suspend (String) -> Bitmap?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.85f)
            .clip(shape)
            .border(if (phoneMode) 8.dp else 3.dp, if (phoneMode) CallGreen else Color.White, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = child.name },
    ) {
        ChildPhoto(child.photoFile, loadPhoto, Modifier.fillMaxSize())
        if (phoneMode) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(16.dp).size(64.dp).clip(CircleShape).background(CallGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_call), contentDescription = null, modifier = Modifier.size(40.dp), tint = Color.White)
            }
        }
        Text(
            text = child.name,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.65f)).padding(8.dp),
            color = Color.White,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyHome(onSetup: () -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Button(onClick = onSetup, modifier = Modifier.padding(24.dp)) {
            Text(stringResource(R.string.add_first_child), Modifier.padding(16.dp), fontSize = 24.sp, lineHeight = 30.sp, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Shown between the tap and Telegram. It says "Opening Telegram" and nothing more, because we
 * cannot know whether a call really starts. When Mom must tap the phone icon herself and the
 * overlay is not allowed, this is where she sees the big picture of it.
 */
@Composable
fun OpeningScreen(message: HomeMessage.Opening, showHint: Boolean, loadPhoto: suspend (String) -> Bitmap?, onTap: () -> Unit) {
    val hint = showHint && (message.plan as? LaunchPlan.OpenChat)?.showPhoneHint == true
    Column(
        Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onTap).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (hint) {
            Row(
                Modifier.clip(RoundedCornerShape(40.dp)).background(CallGreen).padding(24.dp).testTag("phone-hint"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_call), stringResource(R.string.tap_phone_icon), Modifier.size(140.dp), tint = Color.White)
                Icon(painterResource(R.drawable.ic_arrow_up_right), contentDescription = null, modifier = Modifier.size(100.dp), tint = Color.White)
            }
            Spacer(Modifier.height(32.dp))
        }
        ChildPhoto(message.child.photoFile, loadPhoto, Modifier.size(if (hint) 140.dp else 260.dp).clip(CircleShape))
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.opening_telegram), fontSize = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (hint) Text(stringResource(R.string.tap_phone_icon), fontSize = 20.sp, textAlign = TextAlign.Center)
    }
}

/** Big message with one main button. Used when Telegram is missing or did not open. */
@Composable
fun ProblemScreen(title: String, body: String?, button: String, onButton: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Text(title, color = Color(0xFFFFD54F), fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        if (body != null) Text(body, fontSize = 22.sp, lineHeight = 30.sp, textAlign = TextAlign.Center)
        Button(
            onClick = onButton,
            modifier = Modifier.fillMaxWidth().height(96.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CallGreen, contentColor = Color.White),
        ) { Text(button, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().height(96.dp).testTag("back"),
            colors = ButtonDefaults.buttonColors(containerColor = TileGrey, contentColor = Color.White),
        ) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), Modifier.size(56.dp)) }
    }
}
