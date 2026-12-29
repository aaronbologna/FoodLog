package com.aaron.foodlog

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aaron.foodlog.data.Meal
import com.aaron.foodlog.ui.foods.EditAssemblyScreen
import com.aaron.foodlog.ui.foods.EditFoodScreen
import com.aaron.foodlog.ui.foods.FoodsScreen
import com.aaron.foodlog.ui.history.HistoryScreen
import com.aaron.foodlog.ui.settings.SettingsScreen
import com.aaron.foodlog.ui.components.CyberBackground
import com.aaron.foodlog.ui.theme.FoodLogTheme
import com.aaron.foodlog.ui.theme.Neon
import com.aaron.foodlog.ui.today.AddFoodScreen
import com.aaron.foodlog.ui.today.TodayScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent { FoodLogTheme { AppNav() } }
    }

    override fun onResume() {
        super.onResume()
        (application as FoodLogApp).container.refreshToday()
    }
}

private object Routes {
    const val TODAY = "today"
    const val HISTORY = "history"
    const val FOODS = "foods"
    const val SETTINGS = "settings"
    const val ADD_FOOD = "addFood/{meal}"
    const val EDIT_FOOD = "editFood?id={id}&name={name}"
    const val EDIT_ASSEMBLY = "editAssembly?id={id}"

    fun addFood(meal: Meal) = "addFood/${meal.ordinal}"
    fun editFood(id: Long = -1L, name: String? = null) =
        "editFood?id=$id" + if (name.isNullOrBlank()) "" else "&name=${Uri.encode(name)}"
    fun editAssembly(id: Long = -1L) = "editAssembly?id=$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.TODAY, "Today", Icons.Filled.Today),
    Tab(Routes.HISTORY, "History", Icons.Filled.History),
    Tab(Routes.FOODS, "Foods", Icons.Filled.Restaurant),
    Tab(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    val container = (LocalContext.current.applicationContext as FoodLogApp).container
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }

    CyberBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBar) {
                    NavigationBar(
                        containerColor = Neon.Bg.copy(alpha = 0.94f),
                        modifier = Modifier.drawBehind {
                            drawLine(
                                Brush.horizontalGradient(listOf(Neon.Cyan.copy(alpha = 0.1f), Neon.Cyan, Neon.Magenta, Neon.Magenta.copy(alpha = 0.1f))),
                                Offset(0f, 0f), Offset(size.width, 0f), 1.5.dp.toPx(),
                            )
                        },
                    ) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = {
                                    if (t.route == Routes.TODAY) container.selectedDate.value = LocalDate.now()
                                    nav.goTab(t.route)
                                },
                                icon = { Icon(t.icon, contentDescription = null) },
                                label = { Text(t.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Neon.Cyan,
                                    selectedTextColor = Neon.Cyan,
                                    indicatorColor = Neon.Cyan.copy(alpha = 0.14f),
                                    unselectedIconColor = Neon.TextDim,
                                    unselectedTextColor = Neon.TextDim,
                                ),
                            )
                        }
                    }
                }
            },
        ) { pad ->
            NavHost(nav, startDestination = Routes.TODAY, modifier = Modifier.padding(pad)) {
                composable(Routes.TODAY) {
                    TodayScreen(
                        onAddFood = { nav.navigate(Routes.addFood(it)) },
                        onViewHistory = { nav.goTab(Routes.HISTORY) },
                    )
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(onOpenDay = { d ->
                        container.selectedDate.value = d
                        nav.goTab(Routes.TODAY)
                    })
                }
                composable(Routes.FOODS) {
                    FoodsScreen(
                        onEditFood = { nav.navigate(Routes.editFood(it)) },
                        onEditAssembly = { nav.navigate(Routes.editAssembly(it)) },
                        onNewFood = { nav.navigate(Routes.editFood()) },
                        onNewAssembly = { nav.navigate(Routes.editAssembly()) },
                    )
                }
                composable(Routes.SETTINGS) { SettingsScreen() }
                composable(
                    Routes.ADD_FOOD,
                    arguments = listOf(navArgument("meal") { type = NavType.IntType }),
                ) { entry ->
                    AddFoodScreen(
                        initialMeal = Meal.of(entry.arguments?.getInt("meal") ?: Meal.SNACK.ordinal),
                        onBack = { nav.popBackStack() },
                        onCreateFood = { nav.navigate(Routes.editFood(name = it)) },
                        onCreateAssembly = { nav.navigate(Routes.editAssembly()) },
                    )
                }
                composable(
                    Routes.EDIT_FOOD,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("name") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) { entry ->
                    EditFoodScreen(
                        id = entry.arguments?.getLong("id") ?: -1L,
                        initialName = entry.arguments?.getString("name"),
                        onDone = { nav.popBackStack() },
                    )
                }
                composable(
                    Routes.EDIT_ASSEMBLY,
                    arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
                ) { entry ->
                    EditAssemblyScreen(
                        id = entry.arguments?.getLong("id") ?: -1L,
                        onDone = { nav.popBackStack() },
                    )
                }
            }
        }
    }
}
