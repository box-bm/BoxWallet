# Correcciones de la crítica de diseño

Aprobado el 2027-01-01. Resuelve la crítica de las 61 capturas del 2026-12-30 y la convierte en reglas permanentes.

## Alcance

- Cuatro ramas **encadenadas**, un PR por sección: usabilidad → jerarquía → consistencia → accesibilidad.
- Cada rama agrega sus reglas a `DESIGN.md`; `CLAUDE.md` apunta a la lista de revisión. Lo comprobable tiene test.
- Fuera: funciones nuevas, cambios de datos o migraciones, nuevas capturas de Play.
- No debe pasar: que dos pantallas den totales distintos del mismo periodo, o que un texto prometa algo que el código no hace.

## Enfoques

- **Encadenadas (elegido):** cada rama sale de la anterior. Sin conflictos en las pantallas compartidas; a cambio, se integran en orden.
- **Independientes desde `main`:** cualquier orden, pero con conflictos en Reportes, Tarjeta, Préstamos y Presupuestos.

## 1. Usabilidad (`fix/usability`)

- Barras superiores con fondo `surface`, también al desplazar.
- Reportes y el Excel cuentan lo mismo que los saldos (regla `COUNTED`); lo programado del periodo se muestra aparte.
- Inicio: "Recientes" llega hasta hoy. En Movimientos, los días futuros van bajo "Próximos".
- Proyección de presupuesto = ritmo + comprometido; lo comprometido es un segundo tramo de la barra.
- Filtros en hoja inferior desplazable. Los botones flotantes se ocultan al bajar y vuelven al subir.
- Deuda de tarjeta con "−" en Inicio y Cuentas.
- Categorías por uso reciente; la elegida queda a la vista al abrir.
- Textos veraces en borrado, cuotas, respaldo y bienvenida.

## 2. Jerarquía (`feat/visual-hierarchy`)

- Tarjetas de cuenta de Inicio cerca de un tercio más bajas.
- Tarjeta de crédito: un botón principal (Pagar); Editar y Ajustar saldo en el menú.
- Próxima cuota: chip marigold, fila en tono de tarjeta.
- Dona: 7 categorías antes de "Otros". Conserva un solo tono: `DESIGN.md` prohíbe distinguir categorías solo por color.
- Patrón de gasto: la escala se corta cuando un día aplasta al resto, y la barra cortada se marca con su valor.

## 3. Consistencia (`chore/ui-consistency`)

- Fechas solo por `DateFormats`; un selector de mes y una etiqueta de mes.
- Mayúscula solo inicial en español e inglés; "Ícono"; "Todas" para categorías y cuentas.
- Pantallas secundarias con un mismo patrón de título; un solo tamaño de botón flotante extendido.
- "Crear" de categoría siempre activo: al tocarlo señala lo que falta.

## 4. Accesibilidad (`fix/accessibility`)

- Texto ≥ 4.5:1 y partes gráficas con significado ≥ 3:1, con test sobre los esquemas claro y oscuro.
- Íconos y colores de los selectores con nombre localizado.
- Áreas táctiles ≥ 48dp, medidas. Al 130 % no se cortan nombres, horas ni montos.
