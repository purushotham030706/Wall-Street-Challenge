-- =====================================================================
-- Wall Street Challenge | db/seed_expand_universe.sql
-- Safe, idempotent expansion of Indian market instruments (160+ total).
-- Target database must be selected explicitly:
--   mysql -u root -p wsc < db/seed_expand_universe.sql
-- Preserves all existing instruments, users, careers, wallets, and trades.
-- =====================================================================
SET NAMES utf8mb4;

-- 1. Ensure additional sectors exist
INSERT IGNORE INTO sector (name) VALUES
 ('Infrastructure'),
 ('Metals & Mining'),
 ('Consumer Durables'),
 ('Chemicals'),
 ('Insurance'),
 ('Retail');

-- 2. Expand NSE Equities (all real NSE-listed companies; preserves existing 40)
INSERT IGNORE INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, 'IN', 'INR', s.id, ds.id, 1
FROM (VALUES
 -- Banking & Financial Services
 ROW('JIOFIN','Jio Financial Services','Financials'),
 ROW('PFC','Power Finance Corporation','Financials'),
 ROW('RECLTD','REC Limited','Financials'),
 ROW('CHOLAFIN','Cholamandalam Investment and Finance','Financials'),
 ROW('SHRIRAMFIN','Shriram Finance','Financials'),
 ROW('SBICARD','SBI Cards and Payment Services','Financials'),
 ROW('MUTHOOTFIN','Muthoot Finance','Financials'),
 ROW('BANKBARODA','Bank of Baroda','Financials'),
 ROW('PNB','Punjab National Bank','Financials'),
 ROW('CANBK','Canara Bank','Financials'),
 ROW('FEDERALBNK','Federal Bank','Financials'),
 ROW('IDFCFIRSTB','IDFC First Bank','Financials'),
 ROW('AUBANK','AU Small Finance Bank','Financials'),
 ROW('BANDHANBNK','Bandhan Bank','Financials'),
 ROW('BAJAJHLDNG','Bajaj Holdings & Investment','Financials'),
 -- Insurance
 ROW('SBILIFE','SBI Life Insurance Company','Insurance'),
 ROW('HDFCLIFE','HDFC Life Insurance Company','Insurance'),
 ROW('ICICIGI','ICICI Lombard General Insurance','Insurance'),
 ROW('ICICIPRULI','ICICI Prudential Life Insurance','Insurance'),
 ROW('LICI','Life Insurance Corporation of India','Insurance'),
 -- IT Services
 ROW('LTIM','LTIMindtree','IT'),
 ROW('PERSISTENT','Persistent Systems','IT'),
 ROW('COFORGE','Coforge Limited','IT'),
 ROW('MPHASIS','Mphasis Limited','IT'),
 ROW('LTTS','L&T Technology Services','IT'),
 ROW('OFSS','Oracle Financial Services Software','IT'),
 ROW('TATAELXSI','Tata Elxsi','IT'),
 ROW('KPITTECH','KPIT Technologies','IT'),
 -- Automotive
 ROW('TVSMOTOR','TVS Motor Company','Automobile'),
 ROW('ASHOKLEY','Ashok Leyland','Automobile'),
 ROW('BHARATFORG','Bharat Forge','Automobile'),
 ROW('MOTHERSON','Samvardhana Motherson International','Automobile'),
 ROW('BALKRISIND','Balkrishna Industries','Automobile'),
 ROW('MRF','MRF Limited','Automobile'),
 ROW('APOLLOTYRE','Apollo Tyres','Automobile'),
 ROW('BOSCHLTD','Bosch Limited','Automobile'),
 -- Pharmaceuticals & Healthcare
 ROW('TORNTPHARM','Torrent Pharmaceuticals','Healthcare'),
 ROW('LUPIN','Lupin Limited','Healthcare'),
 ROW('AUROPHARMA','Aurobindo Pharma','Healthcare'),
 ROW('ALKEM','Alkem Laboratories','Healthcare'),
 ROW('BIOCON','Biocon Limited','Healthcare'),
 ROW('ZYDUSLIFE','Zydus Lifesciences','Healthcare'),
 ROW('MAXHEALTH','Max Healthcare Institute','Healthcare'),
 ROW('APOLLOHOSP','Apollo Hospitals Enterprise','Healthcare'),
 ROW('FORTIS','Fortis Healthcare','Healthcare'),
 -- FMCG & Consumer Staples
 ROW('TATACONSUM','Tata Consumer Products','Consumer Staples'),
 ROW('MARICO','Marico Limited','Consumer Staples'),
 ROW('DABUR','Dabur India','Consumer Staples'),
 ROW('GODREJCP','Godrej Consumer Products','Consumer Staples'),
 ROW('COLPAL','Colgate-Palmolive (India)','Consumer Staples'),
 ROW('VBL','Varun Beverages','Consumer Staples'),
 ROW('UBL','United Breweries','Consumer Staples'),
 ROW('UNITDSPR','United Spirits','Consumer Staples'),
 -- Energy & Utilities
 ROW('BPCL','Bharat Petroleum Corporation','Energy'),
 ROW('IOC','Indian Oil Corporation','Energy'),
 ROW('GAIL','GAIL (India)','Energy'),
 ROW('IGL','Indraprastha Gas','Energy'),
 ROW('PETRONET','Petronet LNG','Energy'),
 ROW('TATAPOWER','Tata Power Company','Utilities'),
 ROW('ADANIGREEN','Adani Green Energy','Utilities'),
 ROW('JSWENERGY','JSW Energy','Utilities'),
 ROW('NHPC','NHPC Limited','Utilities'),
 ROW('SJVN','SJVN Limited','Utilities'),
 -- Infrastructure & Capital Goods
 ROW('ADANIENT','Adani Enterprises','Infrastructure'),
 ROW('SIEMENS','Siemens Limited','Infrastructure'),
 ROW('ABB','ABB India','Infrastructure'),
 ROW('HAL','Hindustan Aeronautics','Industrials'),
 ROW('BEL','Bharat Electronics','Industrials'),
 ROW('BHEL','Bharat Heavy Electricals','Industrials'),
 ROW('CGPOWER','CG Power and Industrial Solutions','Industrials'),
 ROW('CUMMINSIND','Cummins India','Industrials'),
 ROW('GMRAIRPORT','GMR Airports','Infrastructure'),
 ROW('IRB','IRB Infrastructure Developers','Infrastructure'),
 ROW('RVNL','Rail Vikas Nigam','Infrastructure'),
 ROW('IRCTC','Indian Railway Catering and Tourism Corp','Industrials'),
 ROW('INDIGO','InterGlobe Aviation','Industrials'),
 ROW('CONCOR','Container Corporation of India','Infrastructure'),
 ROW('DLF','DLF Limited','Infrastructure'),
 ROW('GODREJPROP','Godrej Properties','Infrastructure'),
 ROW('OBEROIRLTY','Oberoi Realty','Infrastructure'),
 -- Telecommunications
 ROW('IDEA','Vodafone Idea','Telecom'),
 ROW('INDUSTOWER','Indus Towers','Telecom'),
 ROW('TATACOMM','Tata Communications','Telecom'),
 -- Metals & Mining
 ROW('HINDALCO','Hindalco Industries','Metals & Mining'),
 ROW('VEDL','Vedanta Limited','Metals & Mining'),
 ROW('NMDC','NMDC Limited','Metals & Mining'),
 ROW('NATIONALUM','National Aluminium Company','Metals & Mining'),
 ROW('SAIL','Steel Authority of India','Metals & Mining'),
 ROW('JINDALSTEL','Jindal Steel & Power','Metals & Mining'),
 ROW('HINDZINC','Hindustan Zinc','Metals & Mining'),
 -- Consumer Durables
 ROW('HAVELLS','Havells India','Consumer Durables'),
 ROW('VOLTAS','Voltas Limited','Consumer Durables'),
 ROW('DIXON','Dixon Technologies (India)','Consumer Durables'),
 ROW('CROMPTON','Crompton Greaves Consumer Electricals','Consumer Durables'),
 ROW('BLUESTARCO','Blue Star Limited','Consumer Durables'),
 ROW('WHIRLPOOL','Whirlpool of India','Consumer Durables'),
 -- Chemicals
 ROW('PIDILITIND','Pidilite Industries','Chemicals'),
 ROW('SRF','SRF Limited','Chemicals'),
 ROW('DEEPAKNTR','Deepak Nitrite','Chemicals'),
 ROW('ATUL','Atul Limited','Chemicals'),
 ROW('NAVINFLUOR','Navin Fluorine International','Chemicals'),
 ROW('AARTIIND','Aarti Industries','Chemicals'),
 ROW('TATACHEM','Tata Chemicals','Chemicals'),
 ROW('UPL','UPL Limited','Chemicals'),
 -- Retail
 ROW('DMART','Avenue Supermarts','Retail'),
 ROW('TRENT','Trent Limited','Retail'),
 ROW('NYKAA','FSN E-Commerce Ventures','Retail'),
 ROW('JUBLFOOD','Jubilant FoodWorks','Retail'),
 ROW('ABFRL','Aditya Birla Fashion and Retail','Retail'),
 ROW('BATAINDIA','Bata India','Retail'),
 ROW('PAGEIND','Page Industries','Retail')
) AS v(symbol, name, sector_name)
JOIN instrument_type it ON it.code = 'EQUITY'
JOIN exchange ex        ON ex.code = 'NSE'
JOIN sector s           ON s.name  = v.sector_name
JOIN data_source ds     ON ds.code = 'MANUAL';

-- 3. Additional NSE ETFs (preserves existing 10)
INSERT IGNORE INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, 'IN', 'INR', s.id, ds.id, 1
FROM (VALUES
 ROW('MID150BEES','Nippon India ETF Nifty Midcap 150','Diversified'),
 ROW('CONSUMBEES','Nippon India ETF Nifty India Consumption','Retail'),
 ROW('PHARMABEES','Nippon India ETF Nifty Pharma','Healthcare'),
 ROW('AUTOBEES','Nippon India ETF Nifty Auto','Automobile'),
 ROW('LOWVOLIETF','ICICI Prudential Nifty 100 Low Volatility 30 ETF','Diversified'),
 ROW('MOM30IETF','ICICI Prudential Nifty 200 Momentum 30 ETF','Diversified'),
 ROW('SETFNIF50','SBI Nifty 50 ETF','Diversified'),
 ROW('HDFCSENSEX','HDFC BSE Sensex ETF','Diversified')
) AS v(symbol, name, sector_name)
JOIN instrument_type it ON it.code = 'ETF'
JOIN exchange ex        ON ex.code = 'NSE'
JOIN sector s           ON s.name  = v.sector_name
JOIN data_source ds     ON ds.code = 'MANUAL';

-- 4. Additional NSE Benchmark Indices (non-tradable)
INSERT IGNORE INTO instrument (symbol, name, instrument_type_id, exchange_id, country_code, currency_code, sector_id, data_source_id, is_tradable)
SELECT v.symbol, v.name, it.id, ex.id, 'IN', 'INR', NULL, ds.id, 0
FROM (VALUES
 ROW('NIFTYBANK','Nifty Bank Index','NSE'),
 ROW('NIFTYIT','Nifty IT Index','NSE'),
 ROW('NIFTYMID100','Nifty Midcap 100 Index','NSE')
) AS v(symbol, name, exchange_code)
JOIN instrument_type it ON it.code = 'INDEX'
JOIN exchange ex        ON ex.code = v.exchange_code
JOIN data_source ds     ON ds.code = 'MANUAL';
