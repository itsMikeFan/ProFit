package io.github.itsmikefan.profit

import android.app.Application
import io.github.itsmikefan.profit.data.Onboarding
import io.github.itsmikefan.profit.data.ProFitDatabase
import io.github.itsmikefan.profit.data.SeedLoader
import io.github.itsmikefan.profit.data.SessionRepository
import io.github.itsmikefan.profit.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the app-wide singletons (manual DI; the app is small enough not to need Hilt). */
class ProFitApplication : Application() {
    val db: ProFitDatabase by lazy { ProFitDatabase.create(this) }
    val sessions: SessionRepository by lazy { SessionRepository(db) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            // Before any seeding: an install with a plan or a workout never sees the first-run quiz.
            Onboarding.resolve(this@ProFitApplication, db)
            SeedLoader.refreshBuiltinExercises(this@ProFitApplication, db)
            SeedLoader.seedWorkouts(this@ProFitApplication, db)
            SeedLoader.upgradeBuiltinPlan(this@ProFitApplication, db)
            SeedLoader.mergeLoadingVariants(db)
            SeedLoader.seedFoodIfEmpty(this@ProFitApplication, db)
            SeedLoader.seedRecipesIfEmpty(this@ProFitApplication, db)
            if (db.body().reminderCount() == 0) db.body().insertReminders(Reminders.defaults())
            Reminders.scheduleAll(this@ProFitApplication)
        }
    }
}
