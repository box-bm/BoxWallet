# Presupuestos: diseño

Aprobado el 2027-01-01. El usuario define cuánto quiere gastar al mes y ve en todo momento cuánto lleva y cuánto le queda.

## Alcance

- Presupuestos por categoría (una o varias) y uno global opcional. Periodo mensual; el tipo de periodo se guarda para agregar otros.
- Fuera: rollover, otros periodos en la UI, widgets, cambios a Reportes.
- No debe pasar: perder datos al actualizar, que un presupuesto contradiga los saldos, avisos repetidos.

## Enfoques

Resultado de los meses pasados cuando cambian las categorías de un presupuesto o se borra una categoría:

- **A. Congelar (elegido):** antes del cambio se guardan lo gastado y lo comprometido de los meses pasados. Conserva el resultado. A cambio, esos meses no reflejan ediciones posteriores de gastos viejos y su lista de movimientos puede no sumar igual.
- **B. Recalcular siempre:** más simple, pero borrar una categoría puede dejar meses pasados en 0.

## Datos (base v1 → v2)

- `budgets`: id, name, icon, color, isGlobal, periodType (`MONTHLY`), notificationsEnabled, isArchived, startMonth.
- `budget_categories`: PK (budgetId, categoryId), ambas FK con CASCADE. Una categoría está como máximo en un presupuesto **activo**; se valida en la transacción del repositorio. Archivar libera las categorías.
- `budget_months`: PK (budgetId, month), limitMinor, spentMinor?, committedMinor?, typedLimitMinor?, typedCurrencyCode?. Un mes sin fila usa el límite de la última fila anterior. Totales null = se calculan en vivo; con valor = congelados. Los dos `typed` guardan el límite como lo escribió el usuario, solo mientras la moneda principal es otra.
- `budget_alerts`: PK (budgetId, month, threshold), umbrales 80 y 100.
- Como máximo un global activo (validado en el repositorio).
- Migración 1→2 real. Se quita `fallbackToDestructiveMigration`; el de downgrade se queda.

## Cálculo

- Mes: `[día 1 00:00, día 1 del mes siguiente 00:00)`, medio abierto. Las fechas ya se guardan como hora local.
- Solo `EXPENSE`. Quedan fuera ingresos, transferencias (incluido el pago de tarjeta), ajustes y préstamos.
- **Gastado:** la regla `COUNTED` de los saldos. Tarjeta: fecha hasta hoy. Otras cuentas: `isCleared`.
- **Comprometido:** los demás gastos del mes, incluidas las cuotas cuyo corte no ha llegado.
- Monto: `amountMinor` (tasa congelada). Cuentan las cuentas excluidas del total. Los gastos sin categoría solo suman al global.
- Estados con enteros: cerca si gastado × 100 ≥ límite × 80; excedido si gastado ≥ límite. El porcentaje mostrado se trunca.
- Promedio diario: gastado entre días transcurridos (mes pasado: todos sus días). Proyección solo en el mes actual: gastado × días del mes / días transcurridos.
- Empieza en `startMonth`. La gráfica muestra lo gastado antes, sin límite. Los meses futuros solo tienen comprometido.

## Cambios

- **Límite:** escribe la fila del mes actual; antes de eso, los meses pasados ya tienen su valor por herencia.
- **Categorías editadas o borradas:** en la misma transacción y antes del cambio, se congelan los meses desde `startMonth` hasta el anterior al actual que no estén congelados.
- **Sin categorías:** un presupuesto no global se archiva. "Borrar categorías" sigue la misma regla; "Borrar todo" elimina los presupuestos.
- **Reactivar:** sin las categorías que ya usa otro activo; si no queda ninguna, o ya hay un global activo, no se puede.
- **Moneda principal:** se crea una fila por cada mes desde `startMonth` hasta el actual y cada una (límite y totales congelados) se convierte con la tasa del día 1 de su mes, en la transacción del cambio. El límite siempre se convierte desde lo que escribió el usuario, así que volver a su moneda da el mismo monto. `prefetch` incluye esos días.

## Avisos (PR 2)

- Canal propio. Se revisan con cada cambio de datos mientras la app vive y en `ReminderWorker` cada 12 horas.
- Solo el mes actual y presupuestos activos. Si se cruzan ambos umbrales a la vez, sale solo el de 100% y se marcan los dos.
- Crear o editar un presupuesto que ya pasó un umbral lo marca sin avisar. También se marca sin avisar si el toggle o el permiso están apagados.
- Una marca no se quita si el gasto baja.

## Respaldo y Excel

- Formato 8, con las cuatro tablas. Se aceptan 7 (sin presupuestos) y 8; los anteriores se rechazan. Se limpian referencias perdidas.
- Hoja "Presupuestos" (título localizado): mes, nombre, límite, gastado, comprometido, restante; una fila por presupuesto y mes del rango desde `startMonth`, archivados incluidos.

## Pantallas (PR 2)

- **Inicio:** tarjeta siempre visible tras saldo y cuentas (columna izquierda en dos paneles): los 3 más cerca del límite o la invitación a crear.
- **Lista:** flechas de mes, global arriba, resto por porcentaje usado; "Archivados" al final.
- **Formulario:** pantalla completa; nombre, monto, categorías (ocupadas deshabilitadas con el nombre de su presupuesto), icono, color, notificaciones.
- **Detalle:** progreso, promedio, proyección, movimientos, comprometidos, gráfica de 6 meses. Dos paneles en ancho. Un mes congelado lo indica.
- **Formulario de gasto:** "Te quedan / Te pasaste" bajo la categoría, según el mes de la fecha elegida. No bloquea.
- Excedido usa el color de gasto, no el de error. Textos en es y en.

## Entrega

1. Datos y lógica: tablas, migración, repositorio, cálculo, respaldo, cambio de moneda, Excel, tests.
2. UI y avisos.
