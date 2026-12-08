package dev.controlcenter.launcher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.SearchStyle
import dev.controlcenter.launcher.style.cased
import dev.controlcenter.launcher.ui.TestTags
import dev.controlcenter.launcher.ui.theme.LocalLightWallpaper

/** Search input in the current look's style: a pill, an underline, or an underline with end ticks. */
@Composable
fun SearchField(
    state: TextFieldState,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Go,
) {
    val color = LocalContentColor.current
    val look = LocalLook.current
    // A tint that sets the text off the wallpaper: dark behind light text, light behind dark text.
    val pillColor = if (LocalLightWallpaper.current) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.35f)
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TextStyle(color = color, fontSize = 18.sp, fontFamily = look.fontFamily),
        cursorBrush = SolidColor(color),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        onKeyboardAction = KeyboardActionHandler { onGo() },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag(TestTags.SEARCH_FIELD),
        decorator = TextFieldDecorator { inner ->
            // The vertical margin sits inside the decoration box so taps there still focus the
            // field: the visible field is short, but the touch target stays well over 48dp.
            val shape = Modifier
                .fillMaxWidth()
                .let {
                    when (look.search) {
                        SearchStyle.Pill -> it.background(pillColor, RoundedCornerShape(24.dp))
                        SearchStyle.Line, SearchStyle.Ticks -> it.drawBehind {
                            val stroke = 1.dp.toPx()
                            val y = size.height - stroke
                            val lineColor = color.copy(alpha = 0.5f)
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke)
                            if (look.search == SearchStyle.Ticks) {
                                val tick = 6.dp.toPx()
                                drawLine(lineColor, Offset(stroke / 2, y - tick), Offset(stroke / 2, y), stroke)
                                drawLine(lineColor, Offset(size.width - stroke / 2, y - tick), Offset(size.width - stroke / 2, y), stroke)
                            }
                        }
                    }
                }
                .padding(horizontal = 20.dp, vertical = 10.dp)
            Box(modifier = Modifier.padding(vertical = 12.dp)) {
                Box(modifier = shape) {
                    if (state.text.isEmpty()) {
                        val hint = stringResource(R.string.search_hint)
                        Text(
                            text = cased(hint),
                            color = color.copy(alpha = 0.6f),
                            fontSize = 18.sp,
                            letterSpacing = look.letterSpacing,
                        )
                    }
                    inner()
                }
            }
        },
    )
}
