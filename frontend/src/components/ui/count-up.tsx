"use client";

import { useEffect, useState } from "react";

type CountUpProps = {
  value: number;
  durationMs?: number;
  className?: string;
};

export function CountUp({ value, durationMs = 600, className }: CountUpProps) {
  const [display, setDisplay] = useState(0);

  useEffect(() => {
    const start = performance.now();
    let frame = 0;

    function tick(now: number) {
      const progress = Math.min((now - start) / durationMs, 1);
      const eased = 1 - Math.pow(1 - progress, 3);
      setDisplay(Math.round(eased * value));
      if (progress < 1) {
        frame = window.requestAnimationFrame(tick);
      }
    }

    frame = window.requestAnimationFrame(tick);
    return () => window.cancelAnimationFrame(frame);
  }, [value, durationMs]);

  return <span className={className}>{display.toLocaleString()}</span>;
}
