package app.gatonet.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.exit_cancel
import app.gatonet.tv.ui.shared.resources.exit_confirm
import app.gatonet.tv.ui.shared.resources.exit_title
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.jetbrains.compose.resources.stringResource

/**
 * "Sair do app?" confirmation. Focus starts on "Cancelar" so an accidental extra OK never
 * closes the app; Back dismisses it.
 */
@Composable
fun ExitDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancelFocus.requestFocusAfterLayout() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .background(GatoNetTheme.colors.surface)
                .padding(horizontal = 40.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandCat(72.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(Res.string.exit_title),
                color = GatoNetTheme.colors.onSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PrimaryButton(stringResource(Res.string.exit_cancel), primary = false, focusRequester = cancelFocus, onClick = onDismiss)
                PrimaryButton(stringResource(Res.string.exit_confirm), onClick = onConfirm)
            }
        }
    }
}
