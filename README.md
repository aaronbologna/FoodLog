# Food Log (Android)

A personal food and calorie tracker with a neon/cyberpunk interface. It's built with Kotlin, Jetpack Compose, Material 3 and Room, and keeps all data on the phone.

**Upgrading from v1:** just Run over the old install. The database migrates automatically and your foods, assemblies and log are kept. Everything existing stays serving-based until you change it.

## Install on your phone

1. Unzip the project and open the `FoodLog` folder in **Android Studio** (File › Open).
2. Let Gradle sync finish. If Studio offers to upgrade the Android Gradle Plugin, accepting is fine.
3. On the phone, turn on **Developer options › USB debugging** (or Wireless debugging) and connect it.
4. Select the phone in the device dropdown and press **Run ▶**. The app installs as "Food Log".

To get a standalone APK, use **Build › Build App Bundle(s)/APK(s) › Build APK(s)**. The file lands in `app/build/outputs/apk/debug/`.

Requirements: Android 8.0+ (minSdk 26). It targets Android 15.

## Build the APK on GitHub (no Android Studio needed)

The project includes `.github/workflows/build-apk.yml`. Every time you push to GitHub, it builds the APK and publishes it on the repo's **Releases** page.

1. Create a **private** repository on github.com (e.g. `FoodLog`).
2. On the empty repo page, click **uploading an existing file**. Drag in everything *inside* the `FoodLog` folder (including the `.github` folder), then **Commit changes**.
3. Open the **Actions** tab. Enable workflows if asked, and wait for "Build APK" to finish (about 5–10 minutes).
4. On your phone, open the repo › **Releases** › the latest build › tap the `.apk` to download and install it.

Every build is signed with the same key (`app/debug.keystore`), so later builds install over the previous one and keep your data.

## How it works

### Screens
| Tab | What's there |
|---|---|
| **Today** | Date switcher (‹ › arrows or tap the date for a calendar). The summary card shows eaten, burned and deficit/surplus plus macros. Below it: **Add food**, **Add burn**, quick-add chips for your most-logged foods, then Breakfast/Lunch/Dinner/Snack and calories burned. Further down are the 7-day calorie chart and the deficit/surplus counter. |
| **History** | Deficit/surplus counter, a scrollable chart of all history (toggle between *Deficit / surplus* and *Eaten vs burned*), and a list of every logged day. Tap a day to open it on the Today tab and edit it. |
| **Foods** | The master library. Search, filter (foods / assemblies), add or edit by hand, or import a CSV with the upload icon. |
| **Settings** | Baseline daily burn, CSV import/export, and a CSV format reminder. |

### Measurement units (servings, grams, ml, oz)
Each food has a **Measured by** setting on its edit page:
- **Servings**: nutrition is per serving ("1 cup", "1 medium"), and you log 0.5, 1, 2…
- **Grams / Milliliters / Ounces**: enter the nutrition label's basis (usually *per 100 g*) and the values. When logging, type the amount you ate (e.g. 185 g) and the app scales the nutrition.
- The log dialog remembers the last amount you logged for each food, and has −/+ buttons and quick presets.
- Switching an existing food's unit (e.g. "1 serving = 170 g" → grams per 170 g) automatically converts its amount inside any assemblies so recipes don't change. Past log entries keep what was recorded.

### Assemblies (e.g. a smoothie)
Foods › **New assembly** → name it → **Add ingredient** for each component. Each ingredient's amount is in its own unit (servings for serving-based foods, grams for gram-based foods). Totals roll up live.
- **Log it by: Servings** with *Recipe makes N servings* handles batch recipes. For a pot of chili that makes 6, logging 1 serving = 1/6 of the total. Leave it at 1 for a smoothie.
- **Log it by: Grams (or ml)**: enter the finished batch's weight (e.g. 2,400 g), then log however many grams you scoop out.
- Assemblies can contain other assemblies. The app won't let one contain itself.
- When logging, an assembly is picked like any other food (it shows a layered icon).

### Logging and editing
- New entries go on the date shown at the top (today by default). Navigate back to any earlier date to add, edit or delete entries for that day.
- Tap any logged item to change servings or meal, delete it, or **Refresh from library**.
- Each entry **snapshots** its nutrition when logged, so editing a food or an assembly recipe later doesn't rewrite past days. "Refresh from library" re-pulls the current values for one entry.

### Calories burned and deficit math
- **Add burn** logs calories burned (as many entries per day as you like).
- **Baseline daily burn** (Settings) is added to every day's burned total:
  - If you log only exercise, set this to your resting burn / TDEE.
  - If you log your watch's *total* daily burn, leave it at 0.
- Net = eaten − burned. Negative = **deficit**, positive = **surplus**.
- The **deficit/surplus counter** sums net over a period (7/30/90 days, this month, all time, or a custom range) and converts to lb at 3,500 kcal/lb.
  - Only days with at least one food logged count, so skipped days don't show up as huge deficits.
  - Presets end **yesterday** by default because today is still in progress. Tick *Include today* to count it.

## CSV import

The first row must be a header. Required columns: `name` and `calories`. Optional: `serving`, `measure`, `per`, `protein`, `carbs`, `fat`, `fiber`.

- `measure` is `serving`, `g`, `ml` or `oz` (also accepts "grams", "ounces", etc.). `per` is the amount the nutrition values describe, such as `100` for "per 100 g". It defaults to 1 serving or 100 g/ml.
- If there's no `measure` column, a **new** food whose serving looks like `100 g` or `250 ml` becomes gram/ml-based automatically. Existing foods only change unit when the CSV has an explicit `measure` column.

- Column order doesn't matter. Common variants are recognized (`Protein (g)`, `Total Fat`, `Carbohydrates`, `kcal`, separate `Serving Size` + `Unit` columns, etc.).
- Values are per serving.
- Re-importing a name that already exists (case-insensitive) **updates** that food instead of duplicating it. That makes it easy to maintain your master list in Excel and re-import.
- See `sample-foods.csv` for an example.

## Export
Settings › **Export food library** writes a CSV in the same format as import, including `measure` and `per`, so it's re-importable. **Export full log** writes one row per food entry and burn entry: date, type, meal, name, quantity, unit, calories and macros.

## Project layout
```
app/src/main/java/com/aaron/foodlog/
  data/        Room entities + DAOs, Repository, assembly macro roll-up, CSV parser, prefs, period math
  ui/today/    Today screen, Add-food screen
  ui/history/  History screen
  ui/foods/    Library, food editor, assembly editor, import/export ViewModel
  ui/settings/ Settings
  ui/components/ Dialogs, charts, period counter
```

## Fonts
Orbitron and Share Tech Mono are bundled under the SIL Open Font License 1.1. See `FONT-LICENSES.txt`.
