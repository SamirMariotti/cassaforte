package com.samirmariotti.cassaforte.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.samirmariotti.cassaforte.crypto.BiometricHelper

val LocalBiometric = staticCompositionLocalOf<BiometricHelper> {
    error("BiometricHelper non fornito")
}
