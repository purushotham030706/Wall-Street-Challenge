-- =====================================================================
-- Wall Street Challenge 2.0  |  db/seed_global_markets.sql
-- Idempotent seed for global currencies, exchanges, instruments,
-- FX rates, and inaugural competitive season.
-- Does NOT modify seed.sql (52-instrument baseline for DatabaseValidationIT).
-- =====================================================================

USE wsc;

-- 1. Activate USD, EUR, GBP and add JPY, HKD
UPDATE currency SET is_active = 1 WHERE code IN ('INR', 'USD', 'EUR', 'GBP');

INSERT IGNORE INTO currency (code, name, symbol, minor_units, is_active) VALUES
  ('JPY', 'Japanese Yen', '¥', 0, 1),
  ('HKD', 'Hong Kong Dollar', 'HK$', 2, 1);

-- 2. Ensure international exchanges exist
INSERT IGNORE INTO exchange (code, name, country_code, currency_code, timezone) VALUES
  ('TSE', 'Tokyo Stock Exchange', 'JP', 'JPY', 'Asia/Tokyo'),
  ('HKEX', 'Hong Kong Stock Exchange', 'HK', 'HKD', 'Asia/Hong_Kong');

-- 3. Ensure sectors exist for global equities
INSERT IGNORE INTO sector (name) VALUES
  ('Technology'),
  ('Financials'),
  ('Consumer Discretionary'),
  ('Energy'),
  ('Healthcare'),
  ('Industrials'),
  ('Communication Services'),
  ('Diversified');

-- 4. Seed Global Equities (NASDAQ, NYSE, LSE, TSE, HKEX)
INSERT IGNORE INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, v.country_code, v.currency_code, s.id, ds.id, 1
FROM (VALUES
  -- United States (NASDAQ / NYSE)
  ROW('AAPL',  'Apple Inc.',                   'NASDAQ', 'US', 'USD', 'Technology'),
  ROW('MSFT',  'Microsoft Corporation',        'NASDAQ', 'US', 'USD', 'Technology'),
  ROW('NVDA',  'NVIDIA Corporation',           'NASDAQ', 'US', 'USD', 'Technology'),
  ROW('GOOGL', 'Alphabet Inc.',                'NASDAQ', 'US', 'USD', 'Communication Services'),
  ROW('AMZN',  'Amazon.com Inc.',              'NASDAQ', 'US', 'USD', 'Consumer Discretionary'),
  ROW('META',  'Meta Platforms Inc.',          'NASDAQ', 'US', 'USD', 'Communication Services'),
  ROW('TSLA',  'Tesla Inc.',                   'NASDAQ', 'US', 'USD', 'Consumer Discretionary'),
  ROW('JPM',   'JPMorgan Chase & Co.',         'NYSE',   'US', 'USD', 'Financials'),
  ROW('V',     'Visa Inc.',                    'NYSE',   'US', 'USD', 'Financials'),
  ROW('JNJ',   'Johnson & Johnson',            'NYSE',   'US', 'USD', 'Healthcare'),
  -- United Kingdom (LSE)
  ROW('SHEL',  'Shell plc',                    'LSE',    'GB', 'GBP', 'Energy'),
  ROW('AZN',   'AstraZeneca plc',              'LSE',    'GB', 'GBP', 'Healthcare'),
  ROW('HSBA',  'HSBC Holdings plc',            'LSE',    'GB', 'GBP', 'Financials'),
  ROW('ULVR',  'Unilever plc',                 'LSE',    'GB', 'GBP', 'Consumer Discretionary'),
  ROW('BP',    'BP p.l.c.',                    'LSE',    'GB', 'GBP', 'Energy'),
  -- Japan (TSE)
  ROW('7203.T','Toyota Motor Corporation',     'TSE',    'JP', 'JPY', 'Consumer Discretionary'),
  ROW('6758.T','Sony Group Corporation',       'TSE',    'JP', 'JPY', 'Technology'),
  ROW('9984.T','SoftBank Group Corp.',         'TSE',    'JP', 'JPY', 'Communication Services'),
  ROW('8306.T','Mitsubishi UFJ Financial',     'TSE',    'JP', 'JPY', 'Financials'),
  -- Hong Kong (HKEX)
  ROW('0700.HK','Tencent Holdings Limited',    'HKEX',   'HK', 'HKD', 'Communication Services'),
  ROW('9988.HK','Alibaba Group Holding Ltd.',  'HKEX',   'HK', 'HKD', 'Consumer Discretionary'),
  ROW('0005.HK','HSBC Holdings (HK)',          'HKEX',   'HK', 'HKD', 'Financials')
) AS v(symbol, name, exchange_code, country_code, currency_code, sector_name)
JOIN instrument_type it ON it.code = 'EQUITY'
JOIN exchange ex        ON ex.code = v.exchange_code
JOIN sector s           ON s.name  = v.sector_name
JOIN data_source ds     ON ds.code = 'MANUAL';

-- 5. Seed Global ETFs
INSERT IGNORE INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, v.country_code, v.currency_code, s.id, ds.id, 1
FROM (VALUES
  ROW('SPY',  'SPDR S&P 500 ETF Trust', 'NYSE',   'US', 'USD', 'Diversified'),
  ROW('QQQ',  'Invesco QQQ Trust',      'NASDAQ', 'US', 'USD', 'Technology')
) AS v(symbol, name, exchange_code, country_code, currency_code, sector_name)
JOIN instrument_type it ON it.code = 'ETF'
JOIN exchange ex        ON ex.code = v.exchange_code
JOIN sector s           ON s.name  = v.sector_name
JOIN data_source ds     ON ds.code = 'MANUAL';

-- 6. Seed Global Benchmark Indices (non-tradable)
INSERT IGNORE INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, v.country_code, v.currency_code, NULL, ds.id, 0
FROM (VALUES
  ROW('SP500',   'S&P 500 Index',              'NYSE',   'US', 'USD'),
  ROW('IXIC',    'NASDAQ Composite Index',     'NASDAQ', 'US', 'USD'),
  ROW('DJI',     'Dow Jones Industrial Avg',   'NYSE',   'US', 'USD'),
  ROW('FTSE100', 'FTSE 100 Index',             'LSE',    'GB', 'GBP'),
  ROW('N225',    'Nikkei 225 Index',           'TSE',    'JP', 'JPY'),
  ROW('HSI',     'Hang Seng Index',            'HKEX',   'HK', 'HKD')
) AS v(symbol, name, exchange_code, country_code, currency_code)
JOIN instrument_type it ON it.code = 'INDEX'
JOIN exchange ex        ON ex.code = v.exchange_code
JOIN data_source ds     ON ds.code = 'MANUAL';

-- 7. Seed reference FX rates (base_currency -> quote_currency)
INSERT IGNORE INTO fx_rate (base_currency, quote_currency, rate_date, rate, data_source_id)
SELECT v.base_ccy, v.quote_ccy, v.rdate, v.rate, ds.id
FROM (VALUES
  ROW('USD', 'INR', '2026-12-01', 84.50000000),
  ROW('INR', 'USD', '2026-12-01', 0.01183432),
  ROW('GBP', 'INR', '2026-12-01', 107.25000000),
  ROW('INR', 'GBP', '2026-12-01', 0.00932401),
  ROW('EUR', 'INR', '2026-12-01', 89.40000000),
  ROW('INR', 'EUR', '2026-12-01', 0.01118568),
  ROW('JPY', 'INR', '2026-12-01', 0.56200000),
  ROW('INR', 'JPY', '2026-12-01', 1.77935943),
  ROW('HKD', 'INR', '2026-12-01', 10.86000000),
  ROW('INR', 'HKD', '2026-12-01', 0.09208103)
) AS v(base_ccy, quote_ccy, rdate, rate)
JOIN data_source ds ON ds.code = 'MANUAL';

-- 8. Seed Season 1 if a WORLD price_path exists and no season is defined yet
INSERT IGNORE INTO season (season_no, name, price_path_id, start_date, end_date, status)
SELECT 1, 'Season 1 — Global & India Inaugural Cup', pp.id, '2026-12-01', '2027-03-31', 'ACTIVE'
FROM price_path pp
WHERE pp.kind = 'WORLD' AND pp.status = 'ACTIVE'
ORDER BY pp.id ASC
LIMIT 1;
