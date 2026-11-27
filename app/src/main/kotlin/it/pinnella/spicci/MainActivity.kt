package it.pinnella.spicci

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.theme.SpicciTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpicciTheme {
                AppScaffold((application as SpicciApp).container)
            }
        }
    }
}
