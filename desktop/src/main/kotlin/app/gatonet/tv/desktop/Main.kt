package app.gatonet.tv.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.gatonet.tv.core.model.AppLanguage
import app.gatonet.tv.desktop.player.VlcCheck
import app.gatonet.tv.desktop.player.rememberDesktopPlayer
import app.gatonet.tv.ui.MainScreen
import app.gatonet.tv.ui.MainViewModel
import app.gatonet.tv.ui.components.DesktopBack
import app.gatonet.tv.ui.components.LocalAppVersion
import app.gatonet.tv.ui.components.LocalScreenAwake
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import java.util.Locale
import kotlin.system.exitProcess

/** The OS language, captured before the in-app choice overrides the JVM default. */
private val systemLocale: Locale = Locale.getDefault()

/** Compose Resources (the shared strings) follow the JVM default locale. */
private fun applyLanguage(language: AppLanguage) = Locale.setDefault(language.locale ?: systemLocale)

@OptIn(ExperimentalComposeUiApi::class) // PointerEvent.button (the mouse back button)
fun main(args: Array<String>) {
    if ("--check-vlc" in args) exitProcess(VlcCheck.run())
    TitleBar.prepare() // before AWT starts
    val container = DesktopContainer()
    applyLanguage(container.language.get())
    // Channel logos on the shared OkHttp, as on Android.
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.okHttp })) }
            .crossfade(true)
            .build()
    }
    val version = System.getProperty("gatonet.version") ?: "dev"

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 720.dp)
        var language by remember { mutableStateOf(container.language.get()) }
        // App-lifetime objects: they outlive a language change (which rebuilds the screens).
        val vm = remember { MainViewModel(container.settings, container.playlists, container.epg) }
        val screenAwake = remember { DesktopScreenAwake() }

        Window(
            onCloseRequest = ::exitApplication,
            title = "GatoNet TV",
            state = windowState,
            onPreviewKeyEvent = { event ->
                if (event.type != KeyEventType.KeyDown) return@Window false
                when (event.key) {
                    // Escape = the remote's Back (same handlers as Android, see DesktopBack).
                    Key.Escape -> DesktopBack.dispatch()
                    Key.F11 -> {
                        windowState.placement =
                            if (windowState.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating
                            else WindowPlacement.Fullscreen
                        true
                    }
                    else -> false
                }
            },
        ) {
            val player = rememberDesktopPlayer(container.okHttp)
            LaunchedEffect(Unit) { TitleBar.apply(window, background = 0x0E0E10) } // GatoNetTheme's background
            // The mouse's back button = Back, wherever the pointer is (seen before any child).
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press && event.button == PointerButton.Back) {
                            event.changes.forEach { it.consume() }
                            DesktopBack.dispatch()
                        }
                    }
                }
            }) {
            GatoNetTheme {
                Column(Modifier.fillMaxSize().background(GatoNetTheme.colors.background)) {
                // macOS draws the app under its transparent title bar: keep this band for the traffic
                // lights (in fullscreen the title bar is hidden, so no band).
                if (TitleBar.isMac && windowState.placement != WindowPlacement.Fullscreen) {
                    // The app's content covers the title bar, so this band moves the window itself.
                    WindowDraggableArea { Spacer(Modifier.fillMaxWidth().height(TitleBar.macTitleBarHeight)) }
                }
                CompositionLocalProvider(
                    LocalAppVersion provides version,
                    LocalScreenAwake provides screenAwake,
                ) {
                    // A new language rebuilds the screens (Android recreates the activity); the
                    // ViewModel and the player above survive it.
                    key(language) {
                        MainScreen(
                            vm = vm,
                            controller = player,
                            onExitApp = ::exitApplication,
                            language = language,
                            onLanguageChange = { chosen ->
                                if (chosen != language) {
                                    container.language.set(chosen)
                                    applyLanguage(chosen)
                                    language = chosen
                                }
                            },
                        )
                    }
                }
                }
            }
            }
        }
    }
}
