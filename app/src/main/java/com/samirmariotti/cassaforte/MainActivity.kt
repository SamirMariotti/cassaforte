package com.samirmariotti.cassaforte

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samirmariotti.cassaforte.crypto.BiometricHelper
import com.samirmariotti.cassaforte.ui.CassaforteRoot
import com.samirmariotti.cassaforte.ui.LocalBiometric
import com.samirmariotti.cassaforte.ui.VaultViewModel

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val vm: VaultViewModel = viewModel()
            val biometric = remember { BiometricHelper(this@MainActivity) }
            CompositionLocalProvider(LocalBiometric provides biometric) {
                CassaforteRoot(vm)
            }
        }
    }
}
