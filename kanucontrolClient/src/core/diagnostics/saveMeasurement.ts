// Build-time opt-in. Random action IDs contain no event/person/tenant identifiers.
const enabled = import.meta.env.VITE_KC_PERFORMANCE === "true";
let activeId: string | undefined;
export const activeSaveMeasurementId = () => activeId;

export function startSaveMeasurement() {
  const id = enabled ? crypto.randomUUID() : undefined;
  const start = performance.now();
  const phases: Record<string, number> = {};
  if (id) activeId = id;
  return {
    async phase<T>(name: string, operation: () => Promise<T>): Promise<T> {
      if (!id) return operation();
      const begin = performance.now();
      try { return await operation(); } finally { phases[name] = performance.now() - begin; }
    },
    finish(success: boolean) {
      if (!id) return;
      // Keep attribution through React updates; readiness is approximated by two paints.
      let finished = false;
      const done = (paintObserved: boolean) => {
        if (finished) return;
        finished = true;
        if (activeId === id) activeId = undefined;
        const detail = { id, handlerCompleted: success, paintObserved, phases, durationMs: performance.now() - start };
        performance.clearMeasures("kc-kjfp-save");
        performance.measure("kc-kjfp-save", { start, detail });
        console.info("KC_PERF_UI", detail);
      };
      requestAnimationFrame(() => requestAnimationFrame(() => done(true)));
      // Background tabs may pause animation frames. Do not retain action IDs indefinitely.
      setTimeout(() => done(false), 5000);
    },
  };
}
