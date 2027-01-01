# Correcciones de la crítica de diseño: plan

Diseño: `docs/superpowers/specs/2027-01-01-design-critique-design.md`. Ejecución en la misma sesión, tarea por tarea.

## Restricciones

- Ramas encadenadas; cada PR apunta a la rama anterior. Commits internos `chore:`; el título del PR decide la versión.
- Textos siempre en `values` y `values-es`. Lógica pura con test junto a su paquete.
- Cada rama cierra con `./gradlew testDebugUnitTest`, compilación e inspección en el emulador con los datos de demostración.

## Casos a vigilar

- Gasto con tarjeta sin marcar y fecha de hoy: cuenta. El mismo mañana: programado.
- Movimiento en efectivo pasado sin marcar: no cuenta, sigue apareciendo como pendiente.
- Periodo con solo movimientos programados: no se ve como "sin datos".
- Lista ordenada por monto o ascendente: sin grupo "Próximos" mal ubicado.
- Presupuesto excedido con comprometido: la barra no pasa de 100 %.

## Rama 1: `fix/usability`

1. `Transaction.isCounted(cardIds, today)` y `splitCounted` en `TransactionTotals.kt`. Tests: los dos primeros casos. Usarlo en `AnalyticsViewModel` y `ExcelReportGenerator`; `AnalyticsUiState.scheduledIncome/scheduledExpense`.
2. `projectedSpend(spentMinor, committedMinor, month, today)` y `BudgetProgress.committedShare` (limitado a lo que queda de barra). Tests en `BudgetMathTest`. Barra de dos tramos.
3. `getLatestTransactions` corta en `endOfToday`. Test en `TransactionDaoTest`. Grupo "Próximos" en Movimientos.
4. `CategoryRepository`: categorías por último uso (`MAX(date)` hasta hoy), luego alfabético. Test. Selector con desplazamiento al elegido.
5. Signo de la deuda: `CardSummary.primaryOwed/secondOwed` negativos. Test en `CardSummaryTest`.
6. Barras superiores, hoja de filtros, botones flotantes al desplazar.
7. Textos. Reglas en `DESIGN.md`, lista en `CLAUDE.md`.

## Rama 2: `feat/visual-hierarchy`

1. Altura de las tarjetas de cuenta (`HomeAccounts.kt`).
2. Menú en el detalle de tarjeta (`CardBlock.kt`, `AccountDetailScreen.kt`).
3. Chip de próxima cuota (`LoanDetailScreen.kt`).
4. `MAX_CATEGORY_SLICES = 7`; `chartCap(values): Long?` en `ReportMath.kt` con test (sin atípicos, uno, todos cero).
5. Reglas.

## Rama 3: `chore/ui-consistency`

1. `DateFormats` cubre todos los formatos; test que falla ante `ofPattern` en `ui/`.
2. Textos en mayúscula inicial; test con lista de nombres propios permitidos.
3. Títulos, `MonthSwitcher`, botón flotante.
4. `CategoryFormSheet`: error al crear sin nombre. Test en `CategoryFormStateTest`.
5. Reglas.

## Rama 4: `fix/accessibility`

1. Test de contraste sobre los esquemas; corregir los pares que fallen.
2. Nombres localizados de íconos y colores; test que exige nombre para cada opción.
3. Medir áreas táctiles y recorrer las pantallas al 130 %.
4. Reglas.
