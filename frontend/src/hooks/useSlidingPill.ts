import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';

export interface SlidingPillState {
  left: number;
  width: number;
  visible: boolean;
  animate: boolean;
  measured: boolean;
}

const INITIAL_PILL: SlidingPillState = {
  left: 0,
  width: 0,
  visible: false,
  animate: false,
  measured: false
};

export function useSlidingPill<K extends string>(activeKey: K | null) {
  const [pill, setPill] = useState<SlidingPillState>(INITIAL_PILL);
  const containerRef = useRef<HTMLElement | null>(null);
  const itemRefs = useRef<Partial<Record<K, HTMLElement | null>>>({});

  const registerItem = useCallback((key: K) => {
    return (el: HTMLElement | null) => {
      itemRefs.current[key] = el;
    };
  }, []);

  const measurePill = useCallback(
    (instant: boolean) => {
      const container = containerRef.current;
      if (!container) {
        return;
      }
      const containerRect = container.getBoundingClientRect();
      if (containerRect.width === 0) {
        return;
      }
      const target = activeKey ? itemRefs.current[activeKey] : null;
      if (!target) {
        setPill((prev) =>
          prev.visible ? { ...prev, visible: false, animate: !instant, measured: true } : prev
        );
        return;
      }
      const targetRect = target.getBoundingClientRect();
      const nextLeft = Math.round(targetRect.left - containerRect.left);
      const nextWidth = Math.round(targetRect.width);
      if (nextWidth === 0) {
        return;
      }
      setPill((prev) => {
        if (prev.measured && prev.visible && prev.left === nextLeft && prev.width === nextWidth) {
          return prev;
        }
        const shouldAnimate = !instant && prev.measured && prev.visible;
        return {
          left: nextLeft,
          width: nextWidth,
          visible: true,
          animate: shouldAnimate,
          measured: true
        };
      });
    },
    [activeKey]
  );

  useLayoutEffect(() => {
    measurePill(false);
  }, [measurePill]);

  useEffect(() => {
    const container = containerRef.current;
    if (!container) {
      return;
    }
    const onResize = () => measurePill(true);
    window.addEventListener('resize', onResize);
    const observer =
      typeof ResizeObserver === 'function' ? new ResizeObserver(() => measurePill(true)) : null;
    observer?.observe(container);
    let cancelled = false;
    void document.fonts?.ready?.then(() => {
      if (!cancelled) {
        measurePill(true);
      }
    });
    return () => {
      cancelled = true;
      window.removeEventListener('resize', onResize);
      observer?.disconnect();
    };
  }, [measurePill]);

  return { containerRef, registerItem, pill };
}
