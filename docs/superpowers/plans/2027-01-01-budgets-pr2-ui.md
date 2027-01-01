# Presupuestos, PR 2: pantallas y avisos

Diseño: `docs/superpowers/specs/2027-01-01-budgets-design.md`. Base: PR 1 (`feat/budgets-data`).
Título del PR `feat:`; los commits internos usan `chore:` para no llegar a las notas de Play.

## Tareas

1. **Lógica** (con tests): `BudgetRepository.claimAlerts()` en una sola transacción y marcas silenciosas al guardar o
   reactivar; `observeCurrentMonth()`; `TransactionRepository.observeBudgetMovements(budget, month)`; `closestToLimit(n)`.
2. **Avisos:** `BudgetNotifier` con canal propio; se revisa con cada cambio de datos mientras la app vive y en `ReminderWorker`.
3. **Formulario:** `BudgetFormViewModel` / `BudgetFormScreen`.
4. **Lista y detalle:** `BudgetsScreen`, `BudgetDetailScreen`, `BudgetChart`.
5. **Inicio y formulario de gasto:** tarjeta y texto bajo la categoría.
6. Textos en es y en, `DESIGN.md`, suite completa, build de release y revisión en emulador.

## Decisiones

- Un archivado no se edita: primero se reactiva.
- El tipo (por categoría o global) solo se elige al crear; si ya hay un global activo, no se ofrece.
- Nombre vacío: usa el de la primera categoría, o "Gasto total" en el global.
- El texto del formulario de gasto muestra lo que queda según lo guardado, sin restar lo que se está escribiendo.
- Las flechas de mes van desde el primer presupuesto hasta 12 meses adelante.
- El aviso se marca antes de mostrarse: nunca sale dos veces.
