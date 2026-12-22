package io.github.itsmikefan.profit.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.itsmikefan.profit.BuildConfig
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import androidx.compose.foundation.layout.fillMaxWidth
import io.github.itsmikefan.profit.feature.eat.AddFoodScreen
import io.github.itsmikefan.profit.feature.eat.EatScreen
import io.github.itsmikefan.profit.feature.eat.EatViewModel
import io.github.itsmikefan.profit.feature.eat.FoodEditScreen
import io.github.itsmikefan.profit.feature.eat.FoodsScreen
import io.github.itsmikefan.profit.feature.eat.RecipeEditScreen
import io.github.itsmikefan.profit.feature.eat.RecipesScreen
import io.github.itsmikefan.profit.feature.eat.TargetsSection
import io.github.itsmikefan.profit.feature.exercise.ExerciseScreen
import io.github.itsmikefan.profit.feature.game.CelebrationDialog
import io.github.itsmikefan.profit.feature.game.GameSection
import io.github.itsmikefan.profit.feature.game.GameViewModel
import io.github.itsmikefan.profit.feature.game.ProfileScreen
import io.github.itsmikefan.profit.feature.progress.ProgressScreen
import io.github.itsmikefan.profit.feature.scan.ScanScreen
import io.github.itsmikefan.profit.feature.settings.AppearanceSection
import io.github.itsmikefan.profit.feature.settings.BackupSection
import io.github.itsmikefan.profit.feature.settings.PlansSection
import io.github.itsmikefan.profit.feature.onboarding.OnboardingScreen
import io.github.itsmikefan.profit.data.Onboarding
import androidx.compose.ui.platform.LocalContext
import io.github.itsmikefan.profit.feature.settings.RemindersSection
import io.github.itsmikefan.profit.feature.session.SessionScreen
import io.github.itsmikefan.profit.feature.today.TodayScreen
import io.github.itsmikefan.profit.feature.train.PlanViewModel
import io.github.itsmikefan.profit.feature.train.TrainScreen
import io.github.itsmikefan.profit.feature.train.WorkoutEditScreen
import io.github.itsmikefan.profit.feature.train.WorkoutsScreen
import io.github.itsmikefan.profit.update.UpdateDialog
import io.github.itsmikefan.profit.update.UpdateSettingsSection
import io.github.itsmikefan.profit.update.UpdateViewModel

private enum class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    Today("today", R.string.tab_today, Icons.Rounded.Today),
    Train("train", R.string.tab_train, Icons.Rounded.FitnessCenter),
    Eat("eat", R.string.tab_eat, Icons.Rounded.Restaurant),
    Progress("progress", R.string.tab_progress, Icons.Rounded.ShowChart),
}

private const val SETTINGS = "settings"
private const val SESSION = "session/{id}"
private const val EXERCISE = "exercise/{id}"
private const val ADD_FOOD = "eat/add/{slot}"
private const val FOODS = "foods"
private const val FOOD = "food/{id}?barcode={barcode}"
private const val SCAN = "scan"
private const val RECIPES = "recipes"
private const val RECIPE = "recipe/{id}"
private const val NEW_PLAN = "plan/new"
private const val PROFILE = "profile"
private const val WORKOUTS = "workouts"
private const val WORKOUT = "workout/{id}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProFitApp(open: String? = null) {
    // Only a fresh install (no plan, no workout when this version first ran) sees the quiz.
    val onboarding by Onboarding.state(LocalContext.current)
    if (onboarding == Onboarding.PENDING) {
        OnboardingScreen(firstRun = true)
        return
    }
    val nav = rememberNavController()
    // A tapped reminder names the tab to open.
    LaunchedEffect(open) {
        Tab.entries.firstOrNull { it.route == open && it != Tab.Today }?.let { nav.navigate(it.route) }
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tab = Tab.entries.firstOrNull { it.route == route }
    val updates: UpdateViewModel = viewModel()
    val plan: PlanViewModel = viewModel()
    val eat: EatViewModel = viewModel()
    val game: GameViewModel = viewModel()
    UpdateDialog(updates)
    // XP, level-ups and badges show once back from the workout screen.
    val gameSettings by game.settings
    if (route != SESSION && gameSettings.enabled) CelebrationDialog(game)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(tab?.label ?: when (route) {
                    SESSION -> R.string.workout
                    EXERCISE -> R.string.exercise
                    ADD_FOOD -> R.string.add_food
                    FOODS -> R.string.foods
                    FOOD -> R.string.food
                    RECIPES -> R.string.recipes
                    RECIPE -> R.string.recipe
                    SCAN -> R.string.scan_barcode
                    NEW_PLAN -> R.string.new_plan_from_quiz
                    PROFILE -> R.string.game_profile
                    WORKOUTS -> R.string.workouts
                    WORKOUT -> R.string.edit_workout
                    else -> R.string.settings
                })) },
                navigationIcon = {
                    if (tab == null) IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    if (tab == Tab.Today) IconButton(onClick = { nav.navigate(SETTINGS) }) {
                        Icon(Icons.Rounded.Settings, stringResource(R.string.settings))
                    }
                },
            )
        },
        bottomBar = {
            if (tab != null) Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = {
                            nav.navigate(t.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(t.icon, null) },
                        label = { Text(stringResource(t.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.Today.route, modifier = Modifier.padding(padding)) {
            val openExercise: (String) -> Unit = { id -> nav.navigate("exercise/$id") }
            val openSession: (String) -> Unit = { id -> nav.navigate("session/$id") }
            val openWorkouts = { nav.navigate(WORKOUTS) }
            val openProfile = { nav.navigate(PROFILE) }
            composable(Tab.Today.route) { TodayScreen(plan, game, openSession, openWorkouts, openExercise, openProfile) }
            composable(Tab.Train.route) { TrainScreen(plan, openWorkouts, openExercise) }
            composable(WORKOUTS) {
                // Finishing the workout goes back to where the list was opened from.
                WorkoutsScreen(plan, onEdit = { id -> nav.navigate("workout/${id ?: "new"}") }) { id ->
                    nav.navigate("session/$id") { popUpTo(WORKOUTS) { inclusive = true } }
                }
            }
            composable(WORKOUT) { entry ->
                WorkoutEditScreen(plan, entry.arguments?.getString("id")?.takeIf { it != "new" }) { nav.popBackStack() }
            }
            composable(Tab.Eat.route) { EatScreen(eat, onAdd = { slot -> nav.navigate("eat/add/$slot") }, onFoods = { nav.navigate(FOODS) }, onRecipes = { nav.navigate(RECIPES) }) }
            composable(RECIPES) { RecipesScreen(eat) { id -> nav.navigate("recipe/${id ?: "new"}") } }
            composable(RECIPE) { entry ->
                RecipeEditScreen(eat, entry.arguments?.getString("id")?.takeIf { it != "new" }) { nav.popBackStack() }
            }
            composable(ADD_FOOD) { entry ->
                AddFoodScreen(
                    eat,
                    entry.arguments?.getString("slot") ?: "snack",
                    onDone = { nav.popBackStack() },
                    onNewFood = { code -> nav.navigate("food/new" + (code?.let { "?barcode=$it" } ?: "")) },
                    onScan = { nav.navigate(SCAN) },
                    onDraft = { eat.draft = it; nav.navigate("food/draft") },
                )
            }
            composable(SCAN) {
                ScanScreen { code -> eat.scanned.value = code; nav.popBackStack() }
            }
            composable(FOODS) { FoodsScreen { id -> nav.navigate("food/${id ?: "new"}") } }
            composable(FOOD, arguments = listOf(navArgument("barcode") { type = NavType.StringType; nullable = true })) { entry ->
                val id = entry.arguments?.getString("id")
                val fromAddFood = nav.previousBackStackEntry?.destination?.route == ADD_FOOD
                FoodEditScreen(
                    foodId = id?.takeIf { it != "new" && it != "draft" },
                    initialBarcode = entry.arguments?.getString("barcode"),
                    draft = if (id == "draft") eat.draft else null,
                    // Back on the add-food screen, open the amount picker for the food just saved.
                    onSaved = { if (fromAddFood) eat.justSaved.value = it },
                ) { nav.popBackStack() }
            }
            composable(Tab.Progress.route) { ProgressScreen(plan, eat, game, openSession, openExercise, openProfile) }
            composable(PROFILE) { ProfileScreen(game) { nav.navigate(SETTINGS) } }
            composable(SETTINGS) { SettingsScreen(updates, eat, game) { nav.navigate(NEW_PLAN) } }
            composable(NEW_PLAN) { OnboardingScreen(firstRun = false) { nav.popBackStack() } }
            composable(SESSION) { entry ->
                SessionScreen(entry.arguments?.getString("id").orEmpty(), { nav.popBackStack() }, openExercise)
            }
            composable(EXERCISE) { entry -> ExerciseScreen(entry.arguments?.getString("id").orEmpty()) }
        }
    }
}

@Composable
private fun SettingsScreen(updates: UpdateViewModel, eat: EatViewModel, game: GameViewModel, onNewPlan: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // One flat card per section; the sections lay out their own content.
        listOf<@Composable () -> Unit>(
            { PlansSection(onNewPlan) },
            { AppearanceSection() },
            { GameSection(game) },
            { TargetsSection(eat) },
            { RemindersSection() },
            { BackupSection() },
            { UpdateSettingsSection(updates) },
        ).forEach { section -> ProFitCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(16.dp)) { section() } } }
        Text(stringResource(R.string.app_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.credits), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
