#!/usr/bin/env python3
"""
Loads real historical daily OHLCV bars (from listing/IPO to present) for all active
Wall Street Challenge instruments from Yahoo Finance into MySQL `price_path_bar`.

Usage:
  pip install yfinance mysql-connector-python
  python scripts/load_real_nse_history.py
"""

import getpass
import math
import os
import sys
from datetime import date

try:
    import yfinance as yf
except ImportError:
    print("Missing dependency: yfinance. Install with: pip install yfinance mysql-connector-python", file=sys.stderr)
    sys.exit(1)

try:
    import mysql.connector
except ImportError:
    print("Missing dependency: mysql-connector-python. Install with: pip install yfinance mysql-connector-python", file=sys.stderr)
    sys.exit(1)

INDEX_TICKER_MAP = {
    "NIFTY50": "^NSEI",
    "SENSEX": "^BSESN",
    "NIFTYBANK": "^NSEBANK",
    "NIFTYIT": "^CNXIT",
    "NIFTYMID100": "NIFTY_MIDCAP_100.NS",
    "SP500": "^GSPC",
    "IXIC": "^IXIC",
    "DJI": "^DJI",
    "FTSE100": "^FTSE",
    "N225": "^N225",
    "HSI": "^HSI",
}

SYMBOL_OVERRIDES = {
    "ZOMATO": "ETERNAL.NS",
    "MCDOWELL-N": "UNITDSPR.NS",
    "LTIM": "LTIM.NS",
    "TATAMOTORS": "TATAMOTORS.NS",
}


def resolve_yahoo_ticker(symbol: str, exchange_code: str, instrument_type: str) -> str:
    sym = symbol.strip().upper()
    exch = exchange_code.strip().upper()
    if instrument_type == "INDEX" and sym in INDEX_TICKER_MAP:
        return INDEX_TICKER_MAP[sym]
    if sym in SYMBOL_OVERRIDES:
        return SYMBOL_OVERRIDES[sym]
    if exch in ("NASDAQ", "NYSE", "TSE", "HKEX"):
        return sym
    if exch == "LSE":
        return sym if sym.endswith(".L") else f"{sym}.L"
    suffix = ".BO" if exch == "BSE" else ".NS"
    return f"{sym}{suffix}"


def connect_db():
    host = os.getenv("WSC_DB_HOST", "127.0.0.1")
    port = int(os.getenv("WSC_DB_PORT", "3306"))
    database = os.getenv("WSC_DB_NAME", "wsc")
    user = os.getenv("WSC_LOADER_DB_USER", "root")
    password = os.getenv("WSC_LOADER_DB_PASSWORD") or getpass.getpass(f"MySQL password for {user}@{host}/{database}: ")
    return mysql.connector.connect(host=host, port=port, database=database, user=user, password=password)


def get_or_create_world_path(cur) -> int:
    cur.execute("SELECT id FROM price_path WHERE kind = 'WORLD' AND status = 'ACTIVE' ORDER BY id ASC LIMIT 1")
    row = cur.fetchone()
    if row:
        return int(row[0])
    today = date.today().isoformat()
    cur.execute(
        "INSERT INTO price_path (kind, seed, base_date, max_generated_date, generator_version, status) "
        "VALUES ('WORLD', 20261201, %s, %s, 'yf-real-v1', 'ACTIVE')",
        (today, today),
    )
    return int(cur.lastrowid)


def sanitize_bar(bar_date: str, o: float, h: float, l: float, c: float, v: float):
    if any(math.isnan(x) or math.isinf(x) for x in (o, h, l, c)):
        return None
    high_val = max(o, h, l, c)
    low_val = min(o, h, l, c)
    if low_val <= 0:
        return None
    vol_val = 0 if (math.isnan(v) or v < 0) else int(v)
    return (
        bar_date,
        f"{o:.4f}",
        f"{high_val:.4f}",
        f"{low_val:.4f}",
        f"{c:.4f}",
        vol_val,
    )


def main():
    conn = connect_db()
    conn.autocommit = False
    cur = conn.cursor()

    try:
        path_id = get_or_create_world_path(cur)
        cur.execute(
            """
            SELECT i.id, i.symbol, e.code AS exchange_code, it.code AS instrument_type
            FROM instrument i
            JOIN exchange e ON e.id = i.exchange_id
            JOIN instrument_type it ON it.id = i.instrument_type_id
            WHERE i.is_active = 1
            ORDER BY i.id ASC
            """
        )
        instruments = cur.fetchall()
        print(f"Found {len(instruments)} active instruments. Target price_path_id={path_id}.")

        upsert_sql = """
            INSERT INTO price_path_bar
                (price_path_id, instrument_id, bar_date, open_price, high_price, low_price, close_price, volume)
            VALUES (%s, %s, %s, %s, %s, %s, %s, %s)
            ON DUPLICATE KEY UPDATE
                open_price = VALUES(open_price),
                high_price = VALUES(high_price),
                low_price = VALUES(low_price),
                close_price = VALUES(close_price),
                volume = VALUES(volume)
        """

        total_bars = 0
        succeeded = 0
        failed = []
        latest_date_seen = None

        for idx, (inst_id, symbol, exch, itype) in enumerate(instruments, start=1):
            ticker = resolve_yahoo_ticker(symbol, exch, itype)
            try:
                hist = yf.Ticker(ticker).history(period="max", interval="1d", auto_adjust=True)
                if hist is None or hist.empty:
                    failed.append((symbol, ticker, "empty history"))
                    print(f"[{idx}/{len(instruments)}] SKIP {symbol} ({ticker}): empty history")
                    continue

                rows = []
                for ts, rec in hist.iterrows():
                    bdate = ts.date().isoformat()
                    bar = sanitize_bar(
                        bdate,
                        float(rec["Open"]),
                        float(rec["High"]),
                        float(rec["Low"]),
                        float(rec["Close"]),
                        float(rec.get("Volume", 0) or 0),
                    )
                    if bar is not None:
                        rows.append((path_id, inst_id, *bar))
                        if latest_date_seen is None or bdate > latest_date_seen:
                            latest_date_seen = bdate

                for start in range(0, len(rows), 1000):
                    cur.executemany(upsert_sql, rows[start : start + 1000])
                conn.commit()
                total_bars += len(rows)
                succeeded += 1
                first_d = rows[0][2] if rows else "?"
                last_d = rows[-1][2] if rows else "?"
                print(f"[{idx}/{len(instruments)}] OK   {symbol:<12} ({ticker:<16}) -> {len(rows):>5} bars ({first_d} .. {last_d})")
            except Exception as exc:
                conn.rollback()
                failed.append((symbol, ticker, str(exc)))
                print(f"[{idx}/{len(instruments)}] ERR  {symbol} ({ticker}): {exc}")

        if latest_date_seen:
            cur.execute(
                "UPDATE price_path SET max_generated_date = GREATEST(COALESCE(max_generated_date, %s), %s) WHERE id = %s",
                (latest_date_seen, latest_date_seen, path_id),
            )
            cur.execute(
                "UPDATE simulation SET sim_date = %s WHERE price_path_id = %s AND kind = 'CAREER' AND status = 'ACTIVE'",
                (latest_date_seen, path_id),
            )
            conn.commit()

        print(f"\nCompleted: {succeeded}/{len(instruments)} instruments loaded, {total_bars} total bars, latest_date={latest_date_seen}.")
        if failed:
            print(f"Skipped/failed ({len(failed)}): " + ", ".join(f"{s}({t})" for s, t, _ in failed))
    finally:
        cur.close()
        conn.close()


if __name__ == "__main__":
    main()
