package no.berlar.matlager

import no.berlar.matlager.language.*

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import no.berlar.matlager.ui.*

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: android.content.Context) = super.attachBaseContext(AppLanguage.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val model: MatlagerViewModel = viewModel()
            androidx.compose.runtime.LaunchedEffect(Unit) {
                if (savedInstanceState == null && intent.getBooleanExtra("show_expiry", false)) model.navigate(Page.Dates)
            }
            no.berlar.matlager.sync.SharingConnection(model)
            MatlagerApp(model)
        }
    }
}
