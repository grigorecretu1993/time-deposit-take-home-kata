INSERT INTO time_deposits (id, plan_type, days, balance) VALUES
    (1, 'basic', 31, 1000.00),
    (2, 'basic', 30, 1000.00),
    (3, 'student', 365, 1000.00),
    (4, 'student', 366, 1000.00),
    (5, 'premium', 45, 1000.00),
    (6, 'premium', 46, 1000.00);

INSERT INTO withdrawals (id, time_deposit_id, amount, date) VALUES
    (1, 1, 100.00, DATE '2026-11-01'),
    (2, 1, 25.50, DATE '2026-11-15');
