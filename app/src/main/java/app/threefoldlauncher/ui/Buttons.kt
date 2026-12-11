package app.threefoldlauncher.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/*
 * Button roles (DESIGN.md § Colour). Red is a signal, so it marks one thing per screen:
 * - Primary: the screen's one main action. A plain `TextButton`, which takes `primary` (red).
 * - Quiet: navigation (Back, ‹ Scenes), secondary actions (Add time, Cancel) and a Delete that
 *   still asks first. Ink at 85%.
 * - Destructive: the confirm button of a dialog that deletes or replaces something. `error` (red),
 *   and only inside that dialog.
 */

/** Navigation or a secondary action: the ink colour at 85%, never red. */
@Composable
fun QuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = TextButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    // The scheme's ink, not the ambient content colour: AlertDialog gives its button row `primary`.
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_ALPHA)),
    content = content,
)

/** The confirm button of a dialog that deletes or replaces something: the error role. */
@Composable
fun DestructiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = TextButton(
    onClick = onClick,
    modifier = modifier,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    content = content,
)

/** Ink share of a quiet button's label. */
const val QUIET_ALPHA = .85f
