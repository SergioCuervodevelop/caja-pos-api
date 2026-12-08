-- Garantía en la base de datos: un cajero no puede tener dos cajas abiertas,
-- aunque lleguen dos peticiones de apertura al mismo tiempo.
-- Índice parcial: solo PostgreSQL lo soporta, por eso está en la carpeta del motor.
CREATE UNIQUE INDEX uk_cash_sessions_one_open_per_cashier
    ON cash_sessions (cashier_id)
    WHERE status = 'OPEN';
