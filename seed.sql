-- =====================================================================
-- Wall Street Challenge | seed.sql | run AFTER schema.sql (MySQL 8.0.19+ for VALUES ROW)
-- Target database is selected explicitly by the caller (no hardcoded USE wsc):
--   mysql -u root -p wsc < seed.sql   (or wsc_test, or via db/init_dev.sql / db/init_test.sql)
-- MVP Scope: The initial 50 tradable instruments (40 NSE equities + 10 NSE ETFs) and
-- 2 Indian benchmark indices (NIFTY50 on NSE, SENSEX on BSE) form an India-focused MVP,
-- not a globally diversified market. Foreign currencies/exchanges are seeded as inactive/future
-- reference placeholders only.
-- Data Provenance: Manually seeded instrument metadata uses data_source = 'MANUAL'.
-- CSV_IMPORT is reserved strictly for historical OHLCV records imported from verified CSV files.
-- No prices are seeded and no historical prices are ever fabricated.
-- Admin/data-manager accounts are NOT seeded here: create the initial ADMIN via the one-time
-- AdminBootstrap process reading environment variables (BCrypt-hashed, never committed to Git).
-- =====================================================================
SET NAMES utf8mb4;

INSERT INTO role (id, code, description) VALUES
 (1,'PLAYER','Regular player'),
 (2,'ADMIN','Administrator'),
 (3,'DATA_MANAGER','Manages market data imports');

INSERT INTO currency (code, name, symbol, minor_units, is_active) VALUES
 ('INR','Indian Rupee','₹',2,1),
 ('USD','US Dollar','$',2,0),
 ('EUR','Euro','€',2,0),
 ('GBP','Pound Sterling','£',2,0);

INSERT INTO exchange (code, name, country_code, currency_code, timezone) VALUES
 ('NSE','National Stock Exchange of India','IN','INR','Asia/Kolkata'),
 ('BSE','BSE Limited','IN','INR','Asia/Kolkata'),
 ('NYSE','New York Stock Exchange','US','USD','America/New_York'),
 ('NASDAQ','Nasdaq','US','USD','America/New_York'),
 ('LSE','London Stock Exchange','GB','GBP','Europe/London');

INSERT INTO data_source (code, name, kind, description) VALUES
 ('CSV_IMPORT','Historical CSV import','CSV_IMPORT','Reserved strictly for operator-supplied historical OHLCV CSV files; record origin in import_batch.file_name'),
 ('SIM_GENERATED','Simulation engine','SYNTHETIC','Simulated future bars in price_path_bar only; never mixed into price_history'),
 ('MANUAL','Manual reference entry','MANUAL','Reference rows and manually curated instrument metadata entered via seed.sql or admin tooling');

INSERT INTO instrument_type (code, name) VALUES
 ('EQUITY','Equity'),('ETF','Exchange Traded Fund'),('BOND','Bond'),
 ('COMMODITY','Commodity'),('INDEX','Index'),('DERIVATIVE','Derivative');

INSERT INTO sector (name) VALUES
 ('Financials'),('IT'),('Energy'),('Consumer Staples'),('Consumer Discretionary'),
 ('Automobile'),('Healthcare'),('Materials'),('Industrials'),('Utilities'),
 ('Telecom'),('Diversified'),('Commodities'),('Debt');

-- 40 equities (NSE, INR, India-focused MVP, MANUAL metadata source) ---
INSERT INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, 'IN', 'INR', s.id, ds.id, 1
FROM (VALUES
 ROW('RELIANCE','Reliance Industries','Energy'),
 ROW('TCS','Tata Consultancy Services','IT'),
 ROW('HDFCBANK','HDFC Bank','Financials'),
 ROW('INFY','Infosys','IT'),
 ROW('ICICIBANK','ICICI Bank','Financials'),
 ROW('HINDUNILVR','Hindustan Unilever','Consumer Staples'),
 ROW('ITC','ITC Limited','Consumer Staples'),
 ROW('SBIN','State Bank of India','Financials'),
 ROW('BHARTIARTL','Bharti Airtel','Telecom'),
 ROW('KOTAKBANK','Kotak Mahindra Bank','Financials'),
 ROW('LT','Larsen & Toubro','Industrials'),
 ROW('AXISBANK','Axis Bank','Financials'),
 ROW('ASIANPAINT','Asian Paints','Materials'),
 ROW('MARUTI','Maruti Suzuki India','Automobile'),
 ROW('SUNPHARMA','Sun Pharmaceutical Industries','Healthcare'),
 ROW('TITAN','Titan Company','Consumer Discretionary'),
 ROW('ULTRACEMCO','UltraTech Cement','Materials'),
 ROW('BAJFINANCE','Bajaj Finance','Financials'),
 ROW('NESTLEIND','Nestle India','Consumer Staples'),
 ROW('WIPRO','Wipro','IT'),
 ROW('HCLTECH','HCL Technologies','IT'),
 ROW('TECHM','Tech Mahindra','IT'),
 ROW('NTPC','NTPC Limited','Utilities'),
 ROW('POWERGRID','Power Grid Corporation of India','Utilities'),
 ROW('ONGC','Oil and Natural Gas Corporation','Energy'),
 ROW('TATAMOTORS','Tata Motors','Automobile'),
 ROW('TATASTEEL','Tata Steel','Materials'),
 ROW('JSWSTEEL','JSW Steel','Materials'),
 ROW('ADANIPORTS','Adani Ports and SEZ','Industrials'),
 ROW('COALINDIA','Coal India','Energy'),
 ROW('M&M','Mahindra & Mahindra','Automobile'),
 ROW('BAJAJFINSV','Bajaj Finserv','Financials'),
 ROW('DRREDDY','Dr. Reddy''s Laboratories','Healthcare'),
 ROW('CIPLA','Cipla','Healthcare'),
 ROW('DIVISLAB','Divi''s Laboratories','Healthcare'),
 ROW('EICHERMOT','Eicher Motors','Automobile'),
 ROW('GRASIM','Grasim Industries','Materials'),
 ROW('HEROMOTOCO','Hero MotoCorp','Automobile'),
 ROW('BRITANNIA','Britannia Industries','Consumer Staples'),
 ROW('INDUSINDBK','IndusInd Bank','Financials')
) AS v(symbol, name, sector_name)
JOIN instrument_type it ON it.code = 'EQUITY'
JOIN exchange ex        ON ex.code = 'NSE'
JOIN sector s           ON s.name  = v.sector_name
JOIN data_source ds     ON ds.code = 'MANUAL';

-- 10 ETFs (NSE, INR, India-focused MVP, MANUAL metadata source) -------
INSERT INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, 'IN', 'INR', s.id, ds.id, 1
FROM (VALUES
 ROW('NIFTYBEES','Nippon India ETF Nifty 50 BeES','Diversified'),
 ROW('BANKBEES','Nippon India ETF Nifty Bank BeES','Financials'),
 ROW('JUNIORBEES','Nippon India ETF Nifty Next 50 Junior BeES','Diversified'),
 ROW('ITBEES','Nippon India ETF Nifty IT','IT'),
 ROW('PSUBNKBEES','Nippon India ETF PSU Bank BeES','Financials'),
 ROW('GOLDBEES','Nippon India ETF Gold BeES','Commodities'),
 ROW('SILVERBEES','Nippon India Silver ETF','Commodities'),
 ROW('LIQUIDBEES','Nippon India ETF Nifty 1D Rate Liquid BeES','Debt'),
 ROW('CPSEETF','CPSE ETF','Diversified'),
 ROW('MON100','Motilal Oswal Nasdaq 100 ETF','Diversified')
) AS v(symbol, name, sector_name)
JOIN instrument_type it ON it.code = 'ETF'
JOIN exchange ex        ON ex.code = 'NSE'
JOIN sector s           ON s.name  = v.sector_name
JOIN data_source ds     ON ds.code = 'MANUAL';

-- Reference indices (benchmarks only, not tradable; NIFTY50 on NSE, SENSEX on BSE)
INSERT INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, 'IN', 'INR', NULL, ds.id, 0
FROM (VALUES
 ROW('NIFTY50','Nifty 50 Index','NSE'),
 ROW('SENSEX','S&P BSE Sensex','BSE')
) AS v(symbol, name, exchange_code)
JOIN instrument_type it ON it.code = 'INDEX'
JOIN exchange ex        ON ex.code = v.exchange_code
JOIN data_source ds     ON ds.code = 'MANUAL';

INSERT INTO benchmark (code, name, instrument_id)
SELECT 'NIFTY50', 'Nifty 50', i.id
FROM instrument i
JOIN exchange ex ON ex.id = i.exchange_id
WHERE i.symbol = 'NIFTY50' AND ex.code = 'NSE'
UNION ALL
SELECT 'SENSEX', 'S&P BSE Sensex', i.id
FROM instrument i
JOIN exchange ex ON ex.id = i.exchange_id
WHERE i.symbol = 'SENSEX' AND ex.code = 'BSE';

-- Levels (rank titles are display names, XP thresholds are tunable) ---
INSERT INTO investor_level (level_no, rank_title, min_xp, unlocks) VALUES
 (1,'Intern',0,'All five starter AI rivals'),
 (2,'Analyst',200,NULL),
 (3,'Associate',500,NULL),
 (4,'Trader',1000,NULL),
 (5,'Senior Trader',2000,NULL),
 (6,'Portfolio Manager',3500,NULL),
 (7,'Fund Manager',5500,NULL),
 (8,'Managing Director',8500,NULL),
 (9,'Market Maker',12500,NULL),
 (10,'Wall Street Legend',18000,NULL);

-- Five AI personas (strategy_code selects the Java strategy class) ----
INSERT INTO ai_persona (code, name, strategy_code, risk_tolerance, description, starting_capital, unlock_level, params) VALUES
 ('VALUE','Value Investor','VALUE','LOW','Buys beaten-down quality names well below their 252-day high; patient holder.',1000000.0000,1,
   JSON_OBJECT('discount_to_high',0.15,'take_profit_pct',25,'stop_loss_pct',20,'max_positions',10)),
 ('MOMENTUM','Momentum Trader','MOMENTUM','HIGH','Rides 20/50-day trend crossovers and exits on reversals.',1000000.0000,1,
   JSON_OBJECT('fast_ma',20,'slow_ma',50,'trailing_stop_pct',8,'max_positions',8)),
 ('QUANT','Quant Investor','QUANT','MEDIUM','Mean-reversion on 60-day z-scores with volatility-scaled sizing.',1000000.0000,1,
   JSON_OBJECT('lookback',60,'entry_z',-2.0,'exit_z',0.0,'max_positions',12)),
 ('SCALPER','Scalper','SCALPER','HIGH','Trades short-term reversals with small size and high turnover.',1000000.0000,1,
   JSON_OBJECT('entry_sigma',1.5,'take_profit_pct',1,'max_hold_days',2,'max_positions',6)),
 ('DEFENSIVE','Defensive Investor','DEFENSIVE','LOW','Favours low-volatility names, gold and liquid funds; cuts risk in drawdowns.',1000000.0000,1,
   JSON_OBJECT('max_drawdown_pct',7,'rebalance_days',21,'max_positions',10));

-- Achievements -----------------------------------------------------------
INSERT INTO achievement (code, name, description, xp_reward) VALUES
 ('FIRST_TRADE','First Trade','Execute your first order.',50),
 ('FIRST_PROFIT','In the Green','Close a position at a profit.',50),
 ('DIVERSIFIED','Diversified','Hold 5 different instruments at once.',75),
 ('TEN_TRADES','Active Trader','Execute 10 trades.',75),
 ('BEAT_AI','Beat the Machine','Finish a season ahead of at least one AI rival.',150),
 ('SEASON_DONE','Season Veteran','Complete a season.',100),
 ('RETURN_10','Double Digits','Reach +10% total return.',150),
 ('SURVIVOR','Steady Hands','Recover from a 5% drawdown to a new net-worth high.',100);

-- Default system settings ---------------------------------------------
INSERT INTO system_setting (setting_key, setting_value, description) VALUES
 ('starting_capital','1000000.00','Career and practice starting cash (INR)'),
 ('default_valuation_currency','INR','Default portfolio snapshot valuation currency (MVP: INR)'),
 ('fee_rate','0.0005','Brokerage rate on gross order value'),
 ('fee_min_amount','1.00','Minimum fee per fill (INR)'),
 ('slippage_bps','0','Market-order slippage in basis points (0 = none)'),
 ('max_order_quantity','100000','Maximum shares per order'),
 ('max_advance_days','30','Maximum trading days per advance call'),
 ('default_advance_days','1','Default days per advance'),
 ('price_gen_chunk_days','30','Days of bars generated at a time'),
 ('min_historical_bars','260','Minimum valid daily trading sessions per active instrument before enabling world path and all 5 AI strategies'),
 ('season_length_days','60','Default season length in trading days'),
 ('season_min_days_for_global_rank','10','Minimum trading days a late-joining career must participate to qualify for GLOBAL final rankings'),
 ('season_allow_late_join','true','Allow careers entering mid-season to join the active season with a frozen entry net worth'),
 ('world_horizon_date','','Optional YYYY-MM-DD maximum simulated date allowed for CAREER advancement; blank disables cap in local demo mode'),
 ('login_max_attempts','5','Failed logins allowed within the window'),
 ('login_window_minutes','15','Login throttling window'),
 ('session_timeout_minutes','30','Idle session timeout'),
 ('reset_token_ttl_minutes','30','Password reset token lifetime'),
 ('xp_first_trade','50','XP for first trade'),
 ('xp_per_trade','10','XP per executed trade (max 5 per sim day)'),
 ('xp_profitable_sell','25','XP per profitable sell'),
 ('xp_per_sim_day','5','XP per simulated day survived'),
 ('xp_season_complete','100','XP for completing a season'),
 ('xp_league_rank_1','250','XP for league rank 1'),
 ('xp_league_rank_2','150','XP for league rank 2'),
 ('xp_league_rank_3','75','XP for league rank 3');
