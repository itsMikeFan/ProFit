# ProFit

Personal Android fitness app: training log for a 12-week Upper/Lower program, food and macro tracking, body weight.
Native Kotlin + Jetpack Compose, offline-first.

All changes land through pull requests. Every merge to `main` builds a signed APK and publishes it as a GitHub Release; the app checks Releases and updates itself.

## Credits

Exercise data and photos: [free-exercise-db](https://github.com/yuhonas/free-exercise-db) (Unlicense). `tools/make_seed.py` builds `app/src/main/assets/seed/program.json` from it.

Food data: [Open Food Facts](https://world.openfoodfacts.org) (ODbL, product images CC BY-SA). The app only sends the scanned barcode or the search text.
