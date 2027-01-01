# Presupuestos PR 1 (datos y lógica) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Guardar presupuestos mensuales y calcular gastado, comprometido y restante, con migración, respaldo, cambio de moneda y Excel; sin UI.

**Architecture:** Cuatro tablas Room nuevas (v1 → v2). Una consulta agrega los gastos por mes y categoría con la regla `COUNTED` de los saldos; funciones puras en `domain/model` la convierten en progreso. `BudgetRepository` es el único que escribe presupuestos y congela meses pasados.

**Tech Stack:** Kotlin, Room 2.8.4, Hilt, Gson, JUnit4, Robolectric, MigrationTestHelper.

**Spec:** `docs/superpowers/specs/2027-01-01-budgets-design.md`

## Global Constraints

- Rama `feat/budgets-data`. Nunca commit a `main`; no tocar `version.properties`.
- Solo `EXPENSE` cuenta. Gastado = `COUNTED` (tarjeta: fecha hasta hoy; otras: `isCleared`). Comprometido = el resto.
- Meses medio abiertos `[inicio, inicio del siguiente)`. Fechas: hora local guardada como UTC.
- Meses guardados como TEXT `yyyy-MM` (`YearMonth.toString()`). Montos en unidades menores de la moneda principal.
- Umbrales 80 y 100, con aritmética entera. Formato de respaldo 8; se aceptan 7 y 8.
- Textos en `values` y `values-es`.
- Paquete base `com.boxdev.boxwallet`; rutas abajo relativas a `app/src/main/java/com/boxdev/boxwallet/` y `app/src/test/java/com/boxdev/boxwallet/`.
- Commits Conventional Commits con `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

## Review Focus

1. Un gasto a las 00:00 del día 1 cuenta solo en el mes nuevo (Task 3).
2. Borrar una categoría de un presupuesto archivado conserva su historial (Task 4).
3. "Borrar movimientos" deja en 0 también los meses congelados (Task 4).
4. Cambiar a una moneda sin decimales nunca deja un límite en 0 (Task 6).
5. Un respaldo con referencias perdidas o una categoría en dos presupuestos activos se restaura saneado (Task 5).

---

### Task 1: Tablas y migración 1→2

**Files:**
- Create: `data/local/entity/BudgetEntities.kt`, `data/local/dao/BudgetDao.kt`, `data/local/database/Migrations.kt`
- Modify: `data/local/database/BoxWalletDatabase.kt` (version 2, comentario), `di/DatabaseModule.kt`
- Generated: `app/schemas/com.boxdev.boxwallet.data.local.database.BoxWalletDatabase/2.json` (commitear; `1.json` no cambia)
- Test: `data/local/database/MigrationsTest.kt`, `data/local/database/SchemaTest.kt`

**Interfaces (Produces):**
```kotlin
@Entity("budgets") data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val icon: String, val color: String,
    val isGlobal: Boolean, val periodType: String, val notificationsEnabled: Boolean,
    val isArchived: Boolean, val startMonth: String)
@Entity("budget_categories") data class BudgetCategoryEntity(val budgetId: Long, val categoryId: Long) // PK ambas, FK CASCADE, índice categoryId
@Entity("budget_months") data class BudgetMonthEntity(val budgetId: Long, val month: String, val limitMinor: Long,
    val spentMinor: Long? = null, val committedMinor: Long? = null) // PK (budgetId, month), FK CASCADE
@Entity("budget_alerts") data class BudgetAlertEntity(val budgetId: Long, val month: String, val threshold: Int) // PK las tres, FK CASCADE
val MIGRATION_1_2: Migration
```
`BudgetDao`: `insert(BudgetEntity): Long`, `update`, `deleteById(id)`, `getById(id)`; `insertAll`, `insertCategories`, `insertAlerts`, `upsertMonths` (listas); `deleteCategoriesOf(budgetId)`, `clearFrozenTotals()` (pone null en los dos totales), `deleteAll()`; para cada tabla un `observeX(): Flow<List<…>>` y un `getX(): List<…>` con X = `Budgets`, `Categories`, `Months`, `Alerts`. Inserciones con ABORT.

- [ ] **Step 1: Tests que fallan.** `MigrationsTest` (Robolectric, `MigrationTestHelper`): `migrating from 1 keeps accounts, categories and movements` crea la v1, inserta por SQL una cuenta, una categoría y un gasto, corre `runMigrationsAndValidate(name, 2, true, MIGRATION_1_2)` y comprueba que las tres filas conservan sus valores y que `budgets` está vacía. En `SchemaTest`: `deleting a budget deletes its categories, months and alerts` y `deleting a category removes it from its budget`.
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*MigrationsTest" --tests "*SchemaTest"` → no compila.
- [ ] **Step 3:** Implementar. El SQL de la migración se copia de los `createSql` de `2.json`. En `DatabaseModule`: `.addMigrations(MIGRATION_1_2)`, quitar `fallbackToDestructiveMigration`, dejar el de downgrade y agregar `provideBudgetDao`.
- [ ] **Step 4:** Mismo comando → PASS. `git diff --stat app/schemas` solo agrega `2.json`.
- [ ] **Step 5:** Commit `feat: add budget tables with a lossless migration`.

### Task 2: Modelo y cálculo puro

**Files:**
- Create: `domain/model/Budget.kt`, `domain/model/BudgetMath.kt`
- Test: `domain/model/BudgetMathTest.kt`

**Interfaces (Produces):**
```kotlin
enum class BudgetPeriod { MONTHLY }
enum class BudgetState { OK, NEAR, EXCEEDED }
data class Budget(val id: Long = 0, val name: String, val icon: String, val color: AccountColor, val isGlobal: Boolean,
    val period: BudgetPeriod = BudgetPeriod.MONTHLY, val notificationsEnabled: Boolean, val isArchived: Boolean = false,
    val startMonth: YearMonth, val categoryIds: Set<Long>)
/** Gastos de un mes y categoría (null = sin categoría). */
data class MonthlyExpense(val month: String, val categoryId: Long?, val spentMinor: Long, val committedMinor: Long)
/** limitMinor es null antes de startMonth. */
data class BudgetProgress(val budget: Budget, val month: YearMonth, val limitMinor: Long?, val spentMinor: Long,
    val committedMinor: Long, val isFrozen: Boolean) {
    val remainingMinor: Long?   // límite − gastado; negativo si se pasó
    val percent: Int?           // truncado
    val state: BudgetState?
}
fun budgetProgress(budget: Budget, months: List<BudgetMonthEntity>, expenses: List<MonthlyExpense>, month: YearMonth): BudgetProgress
fun dailyAverage(spentMinor: Long, month: YearMonth, today: LocalDate): Long?      // null en meses futuros
fun projectedSpend(spentMinor: Long, month: YearMonth, today: LocalDate): Long?    // solo el mes actual
fun List<BudgetProgress>.forList(): List<BudgetProgress>                            // global primero, luego gastado/límite desc
```
`months` ya viene filtrado a ese presupuesto.

- [ ] **Step 1: Tests que fallan**, con límite 100_000 salvo que se indique:
  - gastado 10_000 → percent 10, restante 90_000, `OK`
  - 79_999 → percent 79, `OK`; 80_000 → `NEAR`; 99_999 → percent 99, `NEAR`; 100_000 → `EXCEEDED`; 112_000 → restante −12_000
  - el comprometido no cambia gastado ni restante
  - el global suma todas las categorías y la null; uno por categoría solo las suyas
  - filas de límite en 2026-10 (100_000) y 2026-12 (200_000): octubre y noviembre dan 100_000, diciembre y enero 200_000
  - un mes con totales congelados los usa aunque los gastos digan otra cosa, e `isFrozen` es true
  - antes de `startMonth`: límite, restante, percent y estado null, gastado en vivo
  - 30_000 gastados al 2027-01-10: promedio 3_000, proyección 93_000; en diciembre visto en enero: promedio entre 31, proyección null
  - `forList` pone el global primero y luego 90 %, 50 %, 10 %
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*BudgetMathTest"` → no compila.
- [ ] **Step 3:** Implementar las firmas. Proyección: `spent * lengthOfMonth / dayOfMonth`, multiplicando antes de dividir.
- [ ] **Step 4:** Mismo comando → PASS.
- [ ] **Step 5:** Commit `feat: compute budget progress`.

### Task 3: Gastos por mes y lectura del repositorio

**Files:**
- Create: `data/repository/BudgetRepository.kt`
- Modify: `data/local/dao/BudgetDao.kt`
- Test: `data/repository/BudgetRepositoryTest.kt`

**Interfaces:**
- Consumes: Tasks 1 y 2; `COUNTED` de `AccountDao.kt`; `CurrentDay`.
- Produces:
```kotlin
// BudgetDao; agrupa por strftime('%Y-%m', t.date/1000, 'unixepoch') y categoryId; start incluido, end excluido
fun observeMonthlyExpenses(start: Long, end: Long, endOfToday: Long): Flow<List<MonthlyExpense>>
suspend fun getMonthlyExpenses(start: Long, end: Long, endOfToday: Long): List<MonthlyExpense>
@Singleton class BudgetRepository @Inject constructor(database: BoxWalletDatabase, prefs: UserPreferences, lock: CurrencyChangeLock, currentDay: CurrentDay)
fun observeBudgets(): Flow<List<Budget>>                                   // archivados incluidos
fun observeMonth(month: YearMonth): Flow<List<BudgetProgress>>             // activos con startMonth <= month, en orden forList
fun observeHistory(budgetId: Long, from: YearMonth, to: YearMonth): Flow<List<BudgetProgress>>
suspend fun progressBetween(from: YearMonth, to: YearMonth): List<BudgetProgress> // archivados incluidos, desde startMonth, por mes
```

- [ ] **Step 1: Tests que fallan** (Room en memoria, `CurrentDay(MutableStateFlow(LocalDate.of(2027, 1, 15)))`, filas sembradas por DAO):
  - gasto pagado de 10_000 en categoría con límite 100_000 → 10 % y 90_000
  - US$10 con `amountMinor = 7_700` suma 7_700
  - `INCOME`, `TRANSFER_OUT`, `TRANSFER_IN`, `ADJUSTMENT_OUT` y `LOAN_OUT` no cambian nada, ni en el global
  - gasto programado en efectivo → comprometido; al poner `isCleared = true` → gastado
  - gasto de tarjeta sin `isCleared`: del día 10 es gastado, del día 20 comprometido; al pasar `days` al 20, gastado
  - compra de 120_000 en 3 cuotas creada con `InstallmentPlanRepository.create` (armado como en `InstallmentPlanRepositoryTest`) → gastado + comprometido = 40_000 en cada uno de los 3 meses de corte
  - cuenta con `includeInTotal = false` cuenta; gasto sin categoría solo suma al global
  - gasto del 2027-02-01T00:00 cuenta en febrero y no en enero; febrero arranca en 0 y enero conserva su total
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*BudgetRepositoryTest"` → no compila.
- [ ] **Step 3:** Implementar; los flujos se recalculan con `currentDay.days`.
- [ ] **Step 4:** Mismo comando → PASS.
- [ ] **Step 5:** Commit `feat: read budget progress from movements`.

### Task 4: Guardar, congelar, archivar y borrar

**Files:**
- Modify: `data/repository/BudgetRepository.kt`, `CategoryRepository.kt`, `DataManagementRepository.kt`
- Modify (constructor de `CategoryRepository`): `CategoryRepositoryTest.kt`, `AccountDetailViewModelTest.kt`, `InstallmentPlanDetailViewModelTest.kt`
- Test: `BudgetRepositoryTest.kt`, `CategoryRepositoryTest.kt`, `DataManagementRepositoryTest.kt` (nuevo)

**Interfaces (Produces):**
```kotlin
data class BudgetDraft(val id: Long? = null, val name: String, val icon: String, val color: AccountColor, val isGlobal: Boolean,
    val limit: Money, val categoryIds: Set<Long>, val notificationsEnabled: Boolean)
sealed interface BudgetSaveResult {
    data class Saved(val id: Long) : BudgetSaveResult
    data class CategoryTaken(val categoryId: Long, val budgetName: String) : BudgetSaveResult
    data object GlobalExists : BudgetSaveResult
    /** La moneda principal cambió mientras el formulario estaba abierto; no se escribió nada. */
    data object CurrencyChanged : BudgetSaveResult
}
suspend fun save(draft: BudgetDraft): BudgetSaveResult
suspend fun archive(id: Long)
suspend fun reactivate(id: Long): Boolean
suspend fun delete(id: Long)
/** Borra las categorías (null = todas) tras congelar sus presupuestos; los que quedan vacíos se archivan. */
suspend fun deleteCategories(ids: Set<Long>?)
class CategoryRepository(categoryDao: CategoryDao, budgets: BudgetRepository)
class DataManagementRepository(transactionDao, categoryDao, loanDao, database, budgets: BudgetRepository)
```
Cada escritura corre bajo `lock.mutex` y en una transacción. `isGlobal` no cambia al editar. `require`: límite > 0, nombre no vacío, al menos una categoría salvo el global.

- [ ] **Step 1: Tests que fallan:**
  - crear guarda `startMonth = 2027-01` y la fila de límite de enero
  - límite cambiado el 15 de enero de 100_000 a 200_000: diciembre sigue en 100_000; enero y febrero dan 200_000
  - categoría de otro activo → `CategoryTaken` con su nombre; de un archivado → `Saved`
  - segundo global activo → `GlobalExists`; límite en otra moneda → `CurrencyChanged`, sin filas nuevas
  - quitar una categoría congela los meses pasados con su total y su límite; el mes actual sigue en vivo
  - guardar sin cambiar categorías no congela nada; un mes ya congelado no se sobrescribe
  - `deleteCategory` conserva el gastado de diciembre, saca la categoría y archiva el presupuesto si queda vacío; también con uno ya archivado
  - `reactivate` omite las categorías ocupadas y congela antes; devuelve false si no queda ninguna o ya hay un global activo
  - `delete` elimina presupuesto y meses
  - `DataManagementRepositoryTest`: `clearCategories` archiva los de categoría y deja el global activo; `clearAll` deja 0 presupuestos; `clearTransactions` conserva los presupuestos y deja en 0 los meses congelados
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*BudgetRepositoryTest" --tests "*CategoryRepositoryTest" --tests "*DataManagementRepositoryTest"` → falla.
- [ ] **Step 3:** Implementar con un `freezePast(budget, today)` privado: por cada mes de `startMonth` al anterior al actual sin totales, upsert de límite efectivo y totales en vivo.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` completo → PASS.
- [ ] **Step 5:** Commit `feat: save, archive and delete budgets keeping past results`.

### Task 5: Respaldo formato 8

**Files:**
- Modify: `domain/model/BackupData.kt`, `data/repository/BackupRepository.kt`, `data/local/entity/InstallmentPlanEntity.kt`, `app/proguard-rules.pro`
- Test: `data/repository/BackupRepositoryTest.kt`

**Interfaces (Produces):** `BackupData` gana `budgets`, `budgetCategories`, `budgetMonths`, `budgetAlerts` (listas de entidades, por defecto vacías); `CURRENT_VERSION = 8`, `OLDEST_READABLE_VERSION = 7`. Usar `database.budgetDao()`; el constructor no cambia.

**Error existente que se corrige aquí:** `proguard-rules.pro` no conserva `InstallmentPlanEntity`, así que los respaldos del build 21 guardan sus campos con nombres ofuscados (`a`, `b`, …; ver `mapping-v1.0.0.txt` del release). Otro build puede ofuscarlos distinto y, al restaurar, se pierden los planes y sus cuotas.

- [ ] **Step 1: Tests que fallan** (y actualizar los dos que esperan versión 7):
  - un JSON versión 7 con un plan escrito con los nombres ofuscados del build 21 restaura el plan y sus cuotas con todos sus valores
  - ida y vuelta conserva las cuatro tablas, totales congelados y avisos incluidos
  - un JSON versión 7 sin los campos nuevos da `Restored`, sin presupuestos, y borra los locales
  - versiones 6 y 9 → `Incompatible`, sin cambios
  - saneado: categoría inexistente sale; meses y avisos huérfanos salen; categoría en dos activos se queda en el de menor id; uno sin categorías queda archivado; segundo global activo queda archivado
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*BackupRepositoryTest"` → falla.
- [ ] **Step 3:** Implementar. Gson deja null los campos ausentes: normalizarlos a listas vacías en `parse`. Borrar presupuestos antes que categorías; insertar presupuestos después de categorías. En ProGuard, `-keep class … { <fields>; }` para `InstallmentPlanEntity` y las cuatro entidades de presupuestos. En cada campo de `InstallmentPlanEntity`, `@SerializedName(value = "<nombre real>", alternate = ["<nombre en mapping-v1.0.0.txt>"])`.
- [ ] **Step 4:** Mismo comando más `--tests "*OnboardingViewModelTest"` → PASS.
- [ ] **Step 5:** Commit `feat: include budgets in backups`.

### Task 6: Cambio de moneda principal

**Files:**
- Modify: `data/rates/MainCurrencyChanger.kt`
- Test: `data/rates/MainCurrencyChangerTest.kt`

**Interfaces:** Consumes `database.budgetDao()`. Firmas públicas y `ChangeSummary` sin cambios (cuenta solo movimientos).

- [ ] **Step 1: Tests que fallan** (principal USD, tasa GTQ 8, hoy 2026-11-07):
  - límite de 10_000 desde 2026-09 → tres filas (09, 10, 11) con 80_000
  - con tasa distinta el 2026-10-01, octubre usa esa tasa
  - totales congelados se convierten con la tasa de su mes; los null siguen null
  - un archivado también se convierte
  - límite de 1 centavo de USD a JPY (tasa 150 → 1.5; y a una tasa 0.1) nunca queda en 0: mínimo 1
  - `prefetch` descarga el día 1 de cada mes que falte, aunque no haya movimientos
  - sin tasa → `MissingRateException` y los límites no cambian
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*MainCurrencyChangerTest"` → falla.
- [ ] **Step 3:** En `recalculate`, tras los movimientos: por presupuesto, una fila por mes de `startMonth` al actual, con `resolver.resolve(mes.atDay(1), from, to)` y `Money.convert`. En `prefetch`, sumar esos días con la moneda principal actual.
- [ ] **Step 4:** Mismo comando → PASS.
- [ ] **Step 5:** Commit `feat: convert budget limits with the main currency`.

### Task 7: Hoja de Excel y cierre

**Files:**
- Modify: `util/ExcelReportGenerator.kt`, `ui/screens/analytics/AnalyticsViewModel.kt`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values-es/strings.xml`
- Test: `util/ExcelReportGeneratorTest.kt`

**Interfaces:** Consumes `BudgetRepository.progressBetween`. Produces dos parámetros al final de `create`: `budgets: List<BudgetProgress> = emptyList()`, `budgetTitles: BudgetTitles = BudgetTitles()`, con `data class BudgetTitles(val sheet: String = "Budgets", val month: String = "Month", val name: String = "Name", val limit: String = "Limit", val spent: String = "Spent", val committed: String = "Committed", val remaining: String = "Remaining")`.

- [ ] **Step 1: Tests que fallan:** con presupuestos, la última hoja se llama "Presupuestos" si se pasa ese título y tiene una fila `2027-01`, nombre, 1000.0, 100.0, 50.0, 900.0; uno excedido da restante negativo; sin presupuestos no hay hoja.
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*ExcelReportGeneratorTest"` → no compila.
- [ ] **Step 3:** Implementar. Strings `report_budget_*` en es: Presupuestos, Mes, Nombre, Límite, Gastado, Comprometido, Restante. `exportToExcel` pide los meses completos que toca el rango.
- [ ] **Step 4:** `./gradlew testDebugUnitTest assembleDebug` → PASS. Luego `./gradlew minifyReleaseWithR8` y comprobar en `app/build/outputs/mapping/release/mapping.txt` que `InstallmentPlanEntity` y las cuatro entidades de presupuestos conservan clase y campos.
- [ ] **Step 5:** Commit `feat: add a budgets sheet to the Excel report`.
- [ ] **Step 6:** Push y PR a `main` con título `chore: add the budgets data layer` (aún no hay nada visible; el `feat:` va en el PR 2). Esperar PR Checks; no hacer merge sin permiso.
