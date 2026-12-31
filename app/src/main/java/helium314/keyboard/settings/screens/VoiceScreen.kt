// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import helium314.keyboard.latin.R
import helium314.keyboard.latin.permissions.PermissionsUtil
import helium314.keyboard.latin.voice.VoiceModel
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.preferences.Preference

@Composable
fun VoiceScreen(onClickBack: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(PermissionsUtil.checkAllPermissionsGranted(context, Manifest.permission.RECORD_AUDIO)) }
    val importStatus by VoiceModel.importStatus.collectAsState()
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (!granted) // Android does not ask again after two refusals, so show where to allow it
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
    val pickModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) VoiceModel.import(context.applicationContext, tree)
    }
    SearchSettingsScreen(onClickBack = onClickBack, title = stringResource(R.string.voice_settings), settings = emptyList()) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) { innerPadding ->
            Column(Modifier.padding(innerPadding)) {
                Preference(
                    name = stringResource(R.string.voice_microphone),
                    description = stringResource(if (allowed) R.string.voice_microphone_allowed else R.string.voice_microphone_missing),
                    onClick = { if (!allowed) askPermission.launch(Manifest.permission.RECORD_AUDIO) },
                    icon = R.drawable.sym_keyboard_voice_rounded
                )
                Preference(
                    name = stringResource(R.string.voice_model),
                    description = importStatus
                        ?: stringResource(if (VoiceModel.isInstalled(context)) R.string.voice_model_installed else R.string.voice_model_none),
                    onClick = { pickModel.launch(null) },
                    icon = R.drawable.ic_dictionary
                )
            }
        }
    }
}
