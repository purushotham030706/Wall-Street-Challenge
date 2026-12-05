(function () {
    "use strict";

    const cfg = window.WSC_MARKET_CONFIG;
    if (!cfg) return;

    const chartEl = document.getElementById("wsc-chart-container");
    if (!chartEl || typeof LightweightCharts === "undefined") return;

    const chart = LightweightCharts.createChart(chartEl, {
        layout: {
            background: { color: "#090d14" },
            textColor: "#8b9bb4",
            fontFamily: "ui-monospace, SFMono-Regular, Menlo, Consolas, monospace",
            fontSize: 11
        },
        grid: {
            vertLines: { color: "#141c2b" },
            horzLines: { color: "#141c2b" }
        },
        crosshair: {
            mode: LightweightCharts.CrosshairMode.Normal
        },
        rightPriceScale: {
            borderColor: "#1e293b"
        },
        timeScale: {
            borderColor: "#1e293b",
            timeVisible: false
        }
    });

    const candleSeries = chart.addCandlestickSeries({
        upColor: "#22c55e",
        downColor: "#ef4444",
        borderUpColor: "#22c55e",
        borderDownColor: "#ef4444",
        wickUpColor: "#22c55e",
        wickDownColor: "#ef4444"
    });

    const volumeSeries = chart.addHistogramSeries({
        priceFormat: { type: "volume" },
        priceScaleId: "volume"
    });
    chart.priceScale("volume").applyOptions({
        scaleMargins: { top: 0.78, bottom: 0 }
    });

    const sma20Series = chart.addLineSeries({ color: "#f59e0b", lineWidth: 1.5, priceLineVisible: false, lastValueVisible: false });
    const sma50Series = chart.addLineSeries({ color: "#38bdf8", lineWidth: 1.5, priceLineVisible: false, lastValueVisible: false });
    const ema20Series = chart.addLineSeries({ color: "#a3e635", lineWidth: 1.5, priceLineVisible: false, lastValueVisible: false });

    let currentInstrumentId = cfg.selectedInstrumentId;
    let currentTimeframe = "1M";
    let currentSide = "BUY";
    let lastCandles = [];

    const fmtInr = new Intl.NumberFormat("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });

    function setOhlcReadout(bar) {
        if (!bar) return;
        document.getElementById("ohlc-o").textContent = fmtInr.format(bar.open);
        document.getElementById("ohlc-h").textContent = fmtInr.format(bar.high);
        document.getElementById("ohlc-l").textContent = fmtInr.format(bar.low);
        document.getElementById("ohlc-c").textContent = fmtInr.format(bar.close);
        document.getElementById("ohlc-v").textContent = Number(bar.volume || 0).toLocaleString("en-IN");
        document.getElementById("ohlc-t").textContent = bar.time || "--";
    }

    chart.subscribeCrosshairMove(param => {
        if (!param || !param.time) {
            if (lastCandles.length > 0) setOhlcReadout(lastCandles[lastCandles.length - 1]);
            return;
        }
        const bar = lastCandles.find(c => c.time === param.time);
        if (bar) setOhlcReadout(bar);
    });

    const resizeObserver = new ResizeObserver(() => {
        chart.applyOptions({ width: chartEl.clientWidth, height: chartEl.clientHeight });
    });
    resizeObserver.observe(chartEl);

    function applyIndicatorVisibility() {
        const showSma20 = document.getElementById("ind-sma20").checked;
        const showSma50 = document.getElementById("ind-sma50").checked;
        const showEma20 = document.getElementById("ind-ema20").checked;
        const showVol = document.getElementById("ind-vol").checked;

        sma20Series.applyOptions({ visible: showSma20 });
        sma50Series.applyOptions({ visible: showSma50 });
        ema20Series.applyOptions({ visible: showEma20 });
        volumeSeries.applyOptions({ visible: showVol });
    }

    function updateOrderPreview() {
        const select = document.getElementById("order-instrument-select");
        const qtyInput = document.getElementById("order-qty-input");
        const opt = select.options[select.selectedIndex];
        const price = opt ? parseFloat(opt.getAttribute("data-price") || "0") : 0;
        const held = opt ? parseFloat(opt.getAttribute("data-held") || "0") : 0;
        const ccy = opt ? (opt.getAttribute("data-ccy") || "INR") : "INR";
        const fx = opt ? parseFloat(opt.getAttribute("data-fx") || "1") : 1;
        const qty = Math.max(0, parseInt(qtyInput.value || "0", 10) || 0);

        const grossBase = price * qty * fx;
        const fee = qty > 0 ? Math.max(1.0, grossBase * 0.0005) : 0;
        const totalImpact = currentSide === "BUY" ? -(grossBase + fee) : (grossBase - fee);
        const remaining = cfg.availableCash + totalImpact;

        document.getElementById("order-sim-price").textContent = fmtInr.format(price) + " " + ccy;
        const fxEl = document.getElementById("order-fx-rate");
        if (fxEl) fxEl.textContent = ccy === "INR" ? "1.0000 (Base INR)" : `1 ${ccy} = ₹${fx.toFixed(4)}`;
        document.getElementById("order-held-qty").textContent = held.toLocaleString("en-IN");
        document.getElementById("order-est-value").textContent = "₹" + fmtInr.format(grossBase);
        document.getElementById("order-est-fee").textContent = "₹" + fmtInr.format(fee);
        document.getElementById("order-est-rem").textContent = "₹" + fmtInr.format(remaining);

        const submitBtn = document.getElementById("order-submit-btn");
        const sideInput = document.getElementById("order-side-input");
        sideInput.value = currentSide;
        if (currentSide === "BUY") {
            submitBtn.textContent = "Place Market BUY";
            submitBtn.classList.remove("sell-mode");
        } else {
            submitBtn.textContent = "Place Market SELL";
            submitBtn.classList.add("sell-mode");
        }
    }

    function renderChartPayload(data) {
        if (!data || !data.instrument) return;
        lastCandles = data.candles || [];

        document.getElementById("chart-symbol").textContent = data.instrument.symbol;
        document.getElementById("chart-name").textContent = data.instrument.name;
        document.getElementById("chart-meta").textContent =
            `${data.instrument.exchange} · ${data.instrument.sector} · ${data.instrument.type}`;
        document.getElementById("chart-date-note").textContent = data.timeframeNote || "";

        const latest = data.latest;
        document.getElementById("chart-last-price").textContent = "₹" + fmtInr.format(latest.close);
        const chgEl = document.getElementById("chart-change");
        const sign = latest.changePct > 0 ? "+" : "";
        chgEl.textContent = `${sign}₹${fmtInr.format(latest.changeAbs)} (${sign}${Number(latest.changePct).toFixed(2)}%)`;
        chgEl.className = "mono " + (latest.changePct >= 0 ? "pos" : "neg");

        candleSeries.setData(lastCandles.map(c => ({
            time: c.time,
            open: Number(c.open),
            high: Number(c.high),
            low: Number(c.low),
            close: Number(c.close)
        })));

        volumeSeries.setData(lastCandles.map(c => ({
            time: c.time,
            value: Number(c.volume),
            color: Number(c.close) >= Number(c.open) ? "rgba(34, 197, 94, 0.38)" : "rgba(239, 68, 68, 0.38)"
        })));

        sma20Series.setData(lastCandles.filter(c => c.sma20 !== null).map(c => ({ time: c.time, value: Number(c.sma20) })));
        sma50Series.setData(lastCandles.filter(c => c.sma50 !== null).map(c => ({ time: c.time, value: Number(c.sma50) })));
        ema20Series.setData(lastCandles.filter(c => c.ema20 !== null).map(c => ({ time: c.time, value: Number(c.ema20) })));

        applyIndicatorVisibility();
        if (lastCandles.length > 0) setOhlcReadout(lastCandles[lastCandles.length - 1]);
        chart.timeScale().fitContent();
    }

    async function loadChart(instrumentId, timeframe) {
        currentInstrumentId = instrumentId;
        currentTimeframe = timeframe;

        document.querySelectorAll(".tf-btn").forEach(btn => {
            btn.classList.toggle("active", btn.getAttribute("data-tf") === timeframe);
        });

        document.querySelectorAll(".watchlist-row").forEach(row => {
            row.classList.toggle("selected-row", Number(row.getAttribute("data-id")) === Number(instrumentId));
        });

        const orderSelect = document.getElementById("order-instrument-select");
        if (orderSelect && Array.from(orderSelect.options).some(o => Number(o.value) === Number(instrumentId))) {
            orderSelect.value = String(instrumentId);
            updateOrderPreview();
        }

        const url = `${cfg.chartEndpoint}?instrumentId=${encodeURIComponent(instrumentId)}&timeframe=${encodeURIComponent(timeframe)}`;
        try {
            const resp = await fetch(url, { credentials: "same-origin" });
            if (!resp.ok) return;
            const data = await resp.json();
            renderChartPayload(data);
        } catch (err) {
            console.error("Chart load failed", err);
        }
    }

    function formatSignedPct(val) {
        const num = Number(val || 0);
        return (num >= 0 ? "+" : "") + num.toFixed(2) + "%";
    }

    function updateMarketQuotes(quotes) {
        if (!Array.isArray(quotes)) return;
        const byId = new Map(quotes.map(q => [Number(q.instrumentId), q]));

        document.querySelectorAll(".index-tile").forEach(tile => {
            const q = byId.get(Number(tile.getAttribute("data-id")));
            if (!q) return;
            const nums = tile.querySelectorAll(".num");
            if (nums.length >= 2) {
                nums[0].textContent = fmtInr.format(q.currentPrice);
                nums[1].textContent = formatSignedPct(q.dailyChangePct);
                nums[1].className = "num " + (Number(q.dailyChangePct) >= 0 ? "pos" : "neg");
            }
        });

        document.querySelectorAll(".watchlist-row").forEach(row => {
            const q = byId.get(Number(row.getAttribute("data-id")));
            if (!q) return;
            const cells = row.querySelectorAll("td");
            if (cells.length >= 7) {
                const absChg = Number(q.absoluteChange || 0);
                const pct = Number(q.dailyChangePct || 0);
                cells[3].textContent = fmtInr.format(q.currentPrice);
                cells[4].textContent = (absChg >= 0 ? "+" : "") + fmtInr.format(absChg);
                cells[4].className = "num " + (absChg >= 0 ? "pos" : "neg");
                cells[5].textContent = formatSignedPct(pct);
                cells[5].className = "num " + (pct >= 0 ? "pos" : "neg");
                cells[6].textContent = Number(q.volume || 0).toLocaleString("en-IN");
            }
        });

        const orderSelect = document.getElementById("order-instrument-select");
        if (orderSelect) {
            Array.from(orderSelect.options).forEach(opt => {
                const q = byId.get(Number(opt.value));
                if (!q) return;
                opt.setAttribute("data-price", String(q.currentPrice));
                opt.setAttribute("data-held", String(q.heldQuantity || 0));
                opt.setAttribute("data-ccy", String(q.currencyCode || "INR"));
                opt.textContent = `${q.symbol} (${q.exchangeCode}) — ${fmtInr.format(q.currentPrice)} ${q.currencyCode || "INR"}`;
            });
            updateOrderPreview();
        }
    }

    function renderMoverList(containerId, items, showVolume) {
        const container = document.getElementById(containerId);
        if (!container || !Array.isArray(items)) return;
        container.textContent = "";
        items.forEach(m => {
            const row = document.createElement("div");
            row.className = "mover-row";
            row.setAttribute("data-id", String(m.instrumentId));

            const left = document.createElement("div");
            const sym = document.createElement("div");
            sym.className = "mono";
            sym.style.fontWeight = "700";
            sym.textContent = m.symbol;
            const sub = document.createElement("div");
            sub.className = "muted";
            sub.style.fontSize = "11px";
            sub.textContent = showVolume
                ? "Vol: " + Number(m.volume || 0).toLocaleString("en-IN")
                : (m.sectorName || "");
            left.appendChild(sym);
            left.appendChild(sub);

            const right = document.createElement("div");
            right.style.textAlign = "right";
            const pr = document.createElement("div");
            pr.className = "num";
            pr.textContent = "₹" + fmtInr.format(m.currentPrice);
            const chg = document.createElement("div");
            const pct = Number(m.dailyChangePct || 0);
            chg.className = "num " + (pct >= 0 ? "pos" : "neg");
            chg.style.fontSize = "11px";
            chg.textContent = formatSignedPct(pct);
            right.appendChild(pr);
            right.appendChild(chg);

            row.appendChild(left);
            row.appendChild(right);
            row.addEventListener("click", () => loadChart(Number(m.instrumentId), currentTimeframe));
            container.appendChild(row);
        });
    }

    function updateMovers(movers) {
        if (!movers) return;
        renderMoverList("movers-gainers", movers.gainers, false);
        renderMoverList("movers-losers", movers.losers, false);
        renderMoverList("movers-active", movers.mostActive, true);
    }

    let liveSimTimer = null;
    let simTickInFlight = false;

    async function runSimTick() {
        if (simTickInFlight || !cfg.tickEndpoint) return;
        simTickInFlight = true;
        try {
            const body = new URLSearchParams({
                instrumentId: String(currentInstrumentId),
                timeframe: currentTimeframe,
                scope: cfg.marketScope || "INDIA"
            });
            const resp = await fetch(cfg.tickEndpoint, {
                method: "POST",
                credentials: "same-origin",
                headers: {
                    "Content-Type": "application/x-www-form-urlencoded",
                    "X-CSRF-Token": cfg.csrfToken || ""
                },
                body: body.toString()
            });
            if (!resp.ok) return;
            const data = await resp.json();
            const simDatePill = document.getElementById("topbar-sim-date");
            if (simDatePill && data.simDate) {
                simDatePill.textContent = "SIM DATE: " + data.simDate;
            }
            updateMarketQuotes(data.quotes);
            updateMovers(data.movers);
            if (data.chart) renderChartPayload(data.chart);
        } catch (err) {
            console.error("Live sim tick failed", err);
        } finally {
            simTickInFlight = false;
        }
    }

    const liveSimBtn = document.getElementById("live-sim-toggle");
    if (liveSimBtn) {
        liveSimBtn.addEventListener("click", () => {
            if (liveSimTimer) {
                clearInterval(liveSimTimer);
                liveSimTimer = null;
                liveSimBtn.textContent = "Live Sim: OFF";
                liveSimBtn.className = "btn-secondary";
            } else {
                liveSimBtn.textContent = "Live Sim: ON (3s)";
                liveSimBtn.className = "btn-primary";
                runSimTick();
                liveSimTimer = setInterval(runSimTick, 3000);
            }
        });
    }

    document.querySelectorAll(".tf-btn").forEach(btn => {
        btn.addEventListener("click", () => loadChart(currentInstrumentId, btn.getAttribute("data-tf")));
    });

    ["ind-sma20", "ind-sma50", "ind-ema20", "ind-vol"].forEach(id => {
        const el = document.getElementById(id);
        if (el) el.addEventListener("change", applyIndicatorVisibility);
    });

    document.querySelectorAll(".watchlist-row, .index-tile, .mover-row").forEach(el => {
        el.addEventListener("click", () => {
            const id = Number(el.getAttribute("data-id"));
            if (id > 0) loadChart(id, currentTimeframe);
        });
    });

    document.querySelectorAll(".order-tab").forEach(tab => {
        tab.addEventListener("click", () => {
            currentSide = tab.getAttribute("data-side");
            document.querySelectorAll(".order-tab").forEach(t => t.classList.toggle("active", t === tab));
            updateOrderPreview();
        });
    });

    document.querySelectorAll(".mover-tab").forEach(tab => {
        tab.addEventListener("click", () => {
            const target = tab.getAttribute("data-target");
            document.querySelectorAll(".mover-tab").forEach(t => t.classList.toggle("active", t === tab));
            document.querySelectorAll(".mover-list").forEach(l => l.classList.toggle("active", l.id === target));
        });
    });

    const orderSelect = document.getElementById("order-instrument-select");
    const qtyInput = document.getElementById("order-qty-input");
    if (orderSelect) orderSelect.addEventListener("change", () => {
        updateOrderPreview();
        loadChart(Number(orderSelect.value), currentTimeframe);
    });
    if (qtyInput) qtyInput.addEventListener("input", updateOrderPreview);

    updateOrderPreview();
    loadChart(currentInstrumentId, currentTimeframe);
})();
