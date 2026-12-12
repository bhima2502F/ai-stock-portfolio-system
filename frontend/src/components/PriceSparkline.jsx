import React from "react";

export default function PriceSparkline({ points = [], positive = true, width = 140, height = 42 }) {
  if (!points || points.length < 2) {
    return <div className="h-10 w-32 rounded bg-slate-800/50" />;
  }

  const values = points.map((p) => p.close);
  const min = Math.min(...values);
  const max = Math.max(...values);
  const span = max - min || 1;

  const coords = values.map((val, idx) => {
    const x = (idx / (values.length - 1)) * width;
    const y = height - 4 - ((val - min) / span) * (height - 8);
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  });

  const linePath = `M ${coords.join(" L ")}`;
  const areaPath = `${linePath} L ${width},${height} L 0,${height} Z`;
  const strokeColor = positive ? "#34d399" : "#f87171";
  const fillColor = positive ? "rgba(52, 211, 153, 0.14)" : "rgba(248, 113, 113, 0.14)";

  return (
    <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} className="overflow-visible">
      <path d={areaPath} fill={fillColor} />
      <path d={linePath} fill="none" stroke={strokeColor} strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
