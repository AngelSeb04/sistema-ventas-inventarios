# 02. Reglas de negocio

| ID | Regla |
| --- | --- |
| RN-01 | Una venta contiene al menos un producto activo. Cada producto aparece una sola vez en la venta y su cantidad es un entero positivo. El backend rechaza líneas duplicadas. |
| RN-02 | El backend verifica que el stock de cada producto cubra su cantidad solicitada. Si un producto tiene existencias insuficientes, se rechaza la venta completa. El stock mínimo se usa para alertas. Vender hasta dejar un saldo igual a cero está permitido. |
| RN-03 | La venta, sus líneas, sus movimientos y los cambios de stock forman una sola transacción. Cualquier fallo antes del `COMMIT` revierte todos los cambios de la operación. La confirmación se devuelve después del `COMMIT`. |
| RN-04 | Las ventas, entradas, ajustes y cambios de precio o estado bloquean las filas de los productos afectados antes de leer y validar el estado que usarán para escribir. Las operaciones sobre varios productos adquieren los bloqueos por `products.id` ascendente. PostgreSQL exige además `stock_quantity >= 0`. Si un intento de adquirir un bloqueo supera el límite configurable de 5 segundos, se revierte la transacción y se informa al usuario que vuelva a intentar la operación. |
| RN-05 | El precio unitario es mayor que cero, se expresa en PEN, admite hasta dos decimales y debe entrar en el rango de `NUMERIC(19,2)`. Java utiliza `BigDecimal` a partir de valores decimales exactos. Cada `line_total` es el precio unitario multiplicado por la cantidad y `total_amount` es la suma de las líneas. Se rechazan operaciones cuyo resultado exceda la capacidad del campo. |
| RN-06 | La confirmación compara el precio mostrado al usuario con el precio vigente leído bajo bloqueo. Si cambió algún precio, se solicita revisar el carrito y confirmar de nuevo. Las líneas confirmadas conservan `unit_price` y `line_total` históricos. Los cálculos y los importes persistidos proceden del backend. |
| RN-07 | Todo producto nace con stock cero. Las entradas lo incrementan y requieren producto y categoría activos. Los ajustes pueden incrementarlo o reducirlo y también permiten corregir productos inactivos sin reactivarlos. El resultado debe quedar entre cero y `2147483647`. Entradas y ajustes requieren cantidad entera positiva y motivo. |
| RN-08 | Cada variación genera un movimiento inmutable con producto, instante, usuario, tipo y variación firmada `quantity_delta`. Una línea de venta genera exactamente un movimiento `SALE` por el negativo de su cantidad. La autoría proviene de la sesión autenticada. |
| RN-09 | Los productos se desactivan lógicamente y mantienen sus referencias históricas. Un producto desactivado queda fuera de ventas y entradas. El ADMIN conserva la consulta y puede registrar ajustes correctivos con motivo. Una venta confirmada y sus movimientos permanecen disponibles en las consultas autorizadas. |
| RN-10 | El backend comprueba que la cuenta esté activa y aplica los permisos de `ADMIN` y `VENDEDOR`. Los filtros por autor para el vendedor se aplican en el servidor incluso cuando se consulta una venta por identificador. |
| RN-11 | Se registra el instante de cada venta y movimiento con `TIMESTAMPTZ`. El dashboard y los filtros por fecha usan el calendario de `America/Lima`. Un rango de fechas incluye el inicio del primer día y excluye el inicio del día siguiente al fin seleccionado. |
| RN-12 | Debe quedar al menos un `ADMIN` activo al desactivar una cuenta o cambiar un rol. Las modificaciones concurrentes de cuentas se serializan en PostgreSQL. Un cambio de rol, estado o nombre de usuario revoca todas las sesiones anteriores de la cuenta. |
| RN-13 | Un producto activo pertenece a una categoría activa. Desactivar una categoría requiere desactivar o reasignar explícitamente sus productos activos. Las dos operaciones se coordinan por bloqueo de fila sobre la categoría. |
| RN-14 | El SKU se guarda recortado y en mayúsculas, es único y permanece fijo tras el alta. El nombre de categoría, ya recortado, es único sin distinguir mayúsculas. Ambos recursos conservan sus referencias cuando cambian de estado. Las escrituras de catálogo protegen el saldo y rechazan campos de stock en el cuerpo. |

## Criterios para pruebas futuras

- Con 5 unidades disponibles, dos confirmaciones concurrentes de 4 unidades dejan una venta confirmada, una rechazada por falta de stock y un saldo de 1 unidad, con una sola salida de 4 unidades.
- Si falla una escritura después de generar el encabezado de una venta, se mantienen los saldos previos y quedan revertidos el encabezado, las líneas y los movimientos de ese intento.
- Si otra transacción mantiene un producto bloqueado más allá de la espera configurada, la venta se revierte y la API devuelve un `503` con un mensaje comprensible.
- Un cambio de precio anterior a la confirmación requiere revisar el carrito. Un cambio posterior conserva los importes de las ventas ya registradas.
- Un ajuste que dejaría el stock bajo cero se rechaza. Un vendedor que solicita el detalle de una venta ajena recibe `404`.

[Requisitos y permisos](01_requisitos.md) · [Arquitectura](03_arquitectura.md) · [Modelo de datos](04_modelo_datos.md)
