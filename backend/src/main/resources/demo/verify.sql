WITH bounds AS (
    SELECT ?::timestamptz AS first_at, ?::timestamptz AS last_at, ?::timestamptz AS today_at
), ledger AS (
    SELECT product_id,
           sum(quantity_delta) OVER (PARTITION BY product_id ORDER BY occurred_at, id) AS balance
    FROM inventory_movements
), sale_totals AS (
    SELECT sale_id, count(*) AS lines, sum(line_total) AS total
    FROM sale_items GROUP BY sale_id
), failures AS (
    SELECT 'cantidades o roles' AS invariant
    WHERE (SELECT count(*) FROM categories) <> 6
       OR (SELECT count(*) FROM products) <> 60
       OR (SELECT count(*) FROM users WHERE active AND role = 'ADMIN') <> 1
       OR (SELECT count(*) FROM users WHERE active AND role = 'VENDEDOR') <> 4
       OR (SELECT count(*) FROM users) <> 5
       OR (SELECT count(*) FROM sales) <> 300
    UNION ALL
    SELECT 'saldos o secuencia de movimientos'
    WHERE EXISTS (SELECT 1 FROM ledger WHERE balance < 0)
       OR EXISTS (
           SELECT 1
           FROM products p LEFT JOIN inventory_movements m ON m.product_id = p.id
           GROUP BY p.id
           HAVING count(m.id) = 0 OR p.stock_quantity <> sum(m.quantity_delta)
       )
    UNION ALL
    SELECT 'totales o precios históricos'
    WHERE EXISTS (
        SELECT 1 FROM sales s LEFT JOIN sale_totals t ON t.sale_id = s.id
        WHERE t.total IS NULL OR s.total_amount <> t.total
    ) OR EXISTS (
        SELECT 1 FROM sale_items
        WHERE quantity < 1 OR unit_price <= 0 OR line_total <> quantity * unit_price
    ) OR NOT EXISTS (
        SELECT 1 FROM sale_items i JOIN products p ON p.id = i.product_id WHERE i.unit_price <> p.unit_price
    )
    UNION ALL
    SELECT 'salidas, cantidades, responsables o fecha de la línea'
    WHERE EXISTS (
        SELECT 1
        FROM sale_items i JOIN sales s ON s.id = i.sale_id
        LEFT JOIN inventory_movements m ON m.sale_item_id = i.id
        GROUP BY i.id
        HAVING count(m.id) <> 1 OR count(*) FILTER (
            WHERE m.type = 'SALE' AND m.product_id = i.product_id
              AND m.quantity_delta = -i.quantity AND m.user_id = s.user_id AND m.occurred_at = s.sold_at
        ) <> 1
    ) OR EXISTS (
        SELECT 1 FROM inventory_movements m JOIN users u ON u.id = m.user_id
        WHERE u.created_at > m.occurred_at OR (m.type <> 'SALE' AND u.role <> 'ADMIN')
    ) OR EXISTS (
        SELECT 1 FROM sales s JOIN users u ON u.id = s.user_id
        WHERE u.role <> 'VENDEDOR' OR u.created_at > s.sold_at
    )
    UNION ALL
    SELECT 'ventana histórica y ventas del día'
    FROM bounds
    WHERE EXISTS (SELECT 1 FROM sales WHERE sold_at NOT BETWEEN first_at AND last_at)
       OR EXISTS (SELECT 1 FROM inventory_movements WHERE occurred_at NOT BETWEEN first_at AND last_at)
       OR (SELECT count(*) FROM sales WHERE sold_at >= today_at) <> 5
       OR (SELECT count(DISTINCT (sold_at AT TIME ZONE 'America/Lima')::date) FROM sales) <> 90
       OR (SELECT count(DISTINCT user_id) FROM sales WHERE sold_at >= today_at) <> 4
    UNION ALL
    SELECT 'diversidad de productos, ventas o movimientos'
    WHERE EXISTS (
        SELECT 1 FROM products p JOIN categories c ON c.id = p.category_id WHERE p.active AND NOT c.active
    ) OR NOT EXISTS (SELECT 1 FROM products WHERE NOT active)
       OR NOT EXISTS (SELECT 1 FROM products WHERE active AND stock_quantity = 0)
       OR NOT EXISTS (SELECT 1 FROM products WHERE active AND stock_quantity BETWEEN 1 AND minimum_stock)
       OR NOT EXISTS (SELECT 1 FROM products WHERE active AND stock_quantity > minimum_stock)
       OR NOT EXISTS (SELECT 1 FROM sale_totals WHERE lines = 1)
       OR NOT EXISTS (SELECT 1 FROM sale_totals WHERE lines > 1)
       OR NOT EXISTS (SELECT 1 FROM inventory_movements WHERE type = 'ENTRY')
       OR NOT EXISTS (SELECT 1 FROM inventory_movements WHERE type = 'ADJUSTMENT' AND quantity_delta > 0)
       OR NOT EXISTS (SELECT 1 FROM inventory_movements WHERE type = 'ADJUSTMENT' AND quantity_delta < 0)
)
SELECT (SELECT string_agg(invariant, ', ') FROM failures) AS failure,
       format('%s categorías, %s productos, %s usuarios, %s ventas, %s líneas, %s movimientos.',
           (SELECT count(*) FROM categories), (SELECT count(*) FROM products), (SELECT count(*) FROM users),
           (SELECT count(*) FROM sales), (SELECT count(*) FROM sale_items),
           (SELECT count(*) FROM inventory_movements)) AS counts;
