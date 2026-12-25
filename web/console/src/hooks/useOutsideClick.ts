// src/hooks/useOutsideClick.ts
import { useEffect, RefObject } from 'react';

/**
 * Hook to detect clicks outside of the specified element.
 * @param ref - The ref object of the element to watch.
 * @param handler - The function to call when an outside click is detected.
 */
function useOutsideClick(ref: RefObject<HTMLElement>, handler: (event: MouseEvent | TouchEvent) => void): void {
  useEffect(() => {
    const listener = (event: MouseEvent | TouchEvent) => {
      // 忽略点击 ref 元素本身或其子元素
      if (!ref.current || ref.current.contains(event.target as Node)) {
        return;
      }
      handler(event);
    };

    document.addEventListener('mousedown', listener);
    document.addEventListener('touchstart', listener);

    return () => {
      document.removeEventListener('mousedown', listener);
      document.removeEventListener('touchstart', listener);
    };
  }, [ref, handler]);
}

export default useOutsideClick;
