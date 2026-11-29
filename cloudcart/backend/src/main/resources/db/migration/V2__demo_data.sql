-- Synthetic demonstration records only: no real customer or payment data (report §8.5).
INSERT INTO product (sku, name, category, price, stock, low_stock_threshold) VALUES
  ('CC-LAP-001', 'CloudBook Pro 14',        'Laptops',     2999.00, 500, 10),
  ('CC-PHN-002', 'Nimbus Phone X',          'Phones',       999.00, 800, 15),
  ('CC-AUD-003', 'Stratus Noise-Cancel Buds','Audio',        199.00, 1200, 25),
  ('CC-WCH-004', 'Cirrus Smart Watch',      'Wearables',    349.00, 600, 10),
  ('CC-TAB-005', 'Cumulus Tab 11',          'Tablets',      649.00, 400, 10);

INSERT INTO customer (name, email, city) VALUES
  ('Asha Rao',      'asha.rao@example.test',      'Vijayawada'),
  ('Ravi Teja',     'ravi.teja@example.test',     'Guntur'),
  ('Meera Iyer',    'meera.iyer@example.test',    'Hyderabad'),
  ('Karthik Varma', 'karthik.varma@example.test', 'Visakhapatnam'),
  ('Sana Sheikh',   'sana.sheikh@example.test',   'Bengaluru');
