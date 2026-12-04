package `in`.avaneeshc.newday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import `in`.avaneeshc.newday.navigation.AppNavigation
import `in`.avaneeshc.newday.ui.theme.NewDayTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NewDayTheme {
                AppNavigation(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
