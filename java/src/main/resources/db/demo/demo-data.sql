DELETE FROM withdrawals WHERE time_deposit_id BETWEEN 1 AND 6;

INSERT INTO time_deposits (id, plan_type, days, balance) VALUES
    (1, 'basic', 31, 1000.00),
    (2, 'basic', 30, 1000.00),
    (3, 'student', 365, 1000.00),
    (4, 'student', 366, 1000.00),
    (5, 'premium', 45, 1000.00),
    (6, 'premium', 46, 1000.00)
ON CONFLICT (id) DO UPDATE SET
    plan_type = EXCLUDED.plan_type,
    days = EXCLUDED.days,
    balance = EXCLUDED.balance;

INSERT INTO withdrawals (id, time_deposit_id, amount, date) VALUES
    (1, 1, 100.00, DATE '2026-11-01'),
    (2, 1, 25.50, DATE '2026-11-15')
ON CONFLICT (id) DO UPDATE SET
    time_deposit_id = EXCLUDED.time_deposit_id,
    amount = EXCLUDED.amount,
    date = EXCLUDED.date;
