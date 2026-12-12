import React, { useState } from "react";
import { X } from "lucide-react";

export default function TradeModal({ stock, defaultType = "BUY", cashBalance = 0, ownedQty = 0, onClose, onSubmit }) {
  const [tradeType, setTradeType] = useState(defaultType);
  const [quantity, setQuantity] = useState("1");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  if (!stock) return null;

  const qtyNum = Number(quantity) || 0;
  const price = Number(stock.currentPrice || 0);
  const total = qtyNum * price;

  async function handleSubmit(e) {
    e.preventDefault();
    if (qtyNum <= 0) {
      setError("Enter a quantity greater than 0");
      return;
    }
    setLoading(true);
    setError("");
    try {
      await onSubmit({
        symbol: stock.symbol,
        tradeType,
        quantity: qtyNum,
        price,
      });
      onClose();
    } catch (err) {
      setError(err.message || "Trade failed");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 p-4 backdrop-blur-sm">
      <div className="w-full max-w-md rounded-2xl border border-slate-800 bg-slate-900 p-6 shadow-2xl">
        <div className="mb-4 flex items-start justify-between">
          <div>
            <h3 className="text-lg font-semibold text-white">Trade {stock.symbol}</h3>
            <p className="text-sm text-slate-400">{stock.companyName}</p>
          </div>
          <button onClick={onClose} className="rounded-lg p-1 text-slate-400 hover:bg-slate-800 hover:text-white">
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="mb-4 grid grid-cols-2 gap-2 rounded-xl bg-slate-950 p-1">
          {["BUY", "SELL"].map((type) => (
            <button
              key={type}
              type="button"
              onClick={() => setTradeType(type)}
              className={`rounded-lg py-2 text-sm font-semibold transition ${
                tradeType === type
                  ? type === "BUY"
                    ? "bg-emerald-500 text-slate-950"
                    : "bg-rose-500 text-white"
                  : "text-slate-400 hover:text-white"
              }`}
            >
              {type}
            </button>
          ))}
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3 text-sm">
            <div className="flex justify-between text-slate-400">
              <span>Market / AI Reference Price</span>
              <span className="font-semibold text-white">${price.toFixed(2)}</span>
            </div>
            <div className="mt-1 flex justify-between text-slate-400">
              <span>Available Cash</span>
              <span className="text-slate-200">${Number(cashBalance).toFixed(2)}</span>
            </div>
            <div className="mt-1 flex justify-between text-slate-400">
              <span>Shares Owned</span>
              <span className="text-slate-200">{Number(ownedQty).toFixed(4).replace(/\.?0+$/, "")}</span>
            </div>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-medium uppercase tracking-wider text-slate-400">
              Quantity (Shares)
            </label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              value={quantity}
              onChange={(e) => setQuantity(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-white outline-none focus:border-indigo-500"
            />
          </div>

          <div className="flex items-center justify-between rounded-xl bg-slate-800/50 px-4 py-3 text-sm">
            <span className="text-slate-300">Estimated Order Total</span>
            <span className="text-base font-bold text-white">${total.toFixed(2)}</span>
          </div>

          {error && <p className="rounded-lg bg-rose-500/10 px-3 py-2 text-sm text-rose-400">{error}</p>}

          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-xl bg-indigo-500 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-400 disabled:opacity-50"
          >
            {loading ? "Executing Order..." : `Confirm ${tradeType} Order`}
          </button>
        </form>
      </div>
    </div>
  );
}
