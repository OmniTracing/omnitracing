import * as React from 'react';
import * as ReactDOM from 'react-dom';

const ORB_SIZE = 54;
const VIEWPORT_MARGIN = 16;
const DRAG_THRESHOLD_PX = 5;
const ORB_BG_GRADIENT =
  'radial-gradient(120% 120% at 22% 18%, #EEF2FF 0%, #E2E8FF 40%, #E2F6FF 76%, #FFFFFF 100%)';
const ORB_SHADOW_IDLE =
  '0 8px 22px rgba(30, 105, 229, 0.18), 0 2px 8px rgba(15, 23, 42, 0.10), inset 0 2px 6px rgba(255, 255, 255, 0.92)';
const ORB_SHADOW_ELEVATED =
  '0 12px 28px rgba(30, 105, 229, 0.26), 0 4px 12px rgba(15, 23, 42, 0.12), inset 0 2px 6px rgba(255, 255, 255, 0.95)';

interface OrbOffset {
  right: number;
  bottom: number;
}

function clampOffset(next: OrbOffset): OrbOffset {
  if (typeof window === 'undefined') {
    return next;
  }
  const maxRight = Math.max(VIEWPORT_MARGIN, window.innerWidth - ORB_SIZE - VIEWPORT_MARGIN);
  const maxBottom = Math.max(VIEWPORT_MARGIN, window.innerHeight - ORB_SIZE - VIEWPORT_MARGIN);
  return {
    right: Math.min(maxRight, Math.max(VIEWPORT_MARGIN, next.right)),
    bottom: Math.min(maxBottom, Math.max(VIEWPORT_MARGIN, next.bottom)),
  };
}

function useDraggableOrb() {
  const [offset, setOffset] = React.useState<OrbOffset>({ right: 24, bottom: 64 });
  const [dragging, setDragging] = React.useState(false);
  const movedRef = React.useRef(false);

  const onMouseDown = React.useCallback(
    (e: React.MouseEvent<HTMLButtonElement>) => {
      if (e.button !== 0) return;
      const startX = e.clientX;
      const startY = e.clientY;
      const startOffset = offset;
      movedRef.current = false;

      const onMove = (ev: MouseEvent) => {
        const dx = ev.clientX - startX;
        const dy = ev.clientY - startY;
        if (!movedRef.current && Math.hypot(dx, dy) < DRAG_THRESHOLD_PX) return;
        movedRef.current = true;
        setDragging(true);
        setOffset(clampOffset({ right: startOffset.right - dx, bottom: startOffset.bottom - dy }));
      };

      const onUp = () => {
        setDragging(false);
        window.removeEventListener('mousemove', onMove);
        window.removeEventListener('mouseup', onUp);
      };

      window.addEventListener('mousemove', onMove);
      window.addEventListener('mouseup', onUp);
    },
    [offset],
  );

  return { offset, dragging, movedRef, onMouseDown };
}

function AgentRobotEmblem() {
  return (
    <svg width="30" height="30" viewBox="0 0 32 32" fill="none" aria-hidden="true">
      <defs>
        <linearGradient id="davis-bot-visor" x1="5" y1="9" x2="26" y2="25" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#1E69E5" />
          <stop offset="55%" stopColor="#0EA5E9" />
          <stop offset="100%" stopColor="#10B981" />
        </linearGradient>
        <linearGradient id="davis-bot-smile" x1="11" y1="21" x2="21" y2="21" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FF5A5F" />
          <stop offset="100%" stopColor="#FF9F43" />
        </linearGradient>
      </defs>
      <circle cx="15.5" cy="5.2" r="1.9" fill="#1E69E5" />
      <path d="M15.5 7.1V9.8" stroke="#1E69E5" strokeWidth="2.1" strokeLinecap="round" />
      <rect
        x="5.2"
        y="9.8"
        width="20.6"
        height="15.4"
        rx="7.7"
        fill="rgba(255, 255, 255, 0.82)"
        stroke="url(#davis-bot-visor)"
        strokeWidth="2.3"
      />
      <circle cx="11.8" cy="16.3" r="1.75" fill="#1E69E5" />
      <circle cx="19.2" cy="16.3" r="1.75" fill="#10B981" />
      <path
        d="M12.2 20.4C13.2 21.5 14.3 22 15.5 22C16.7 22 17.8 21.5 18.8 20.4"
        stroke="url(#davis-bot-smile)"
        strokeWidth="2.2"
        strokeLinecap="round"
      />
      <path
        d="M25.8 5.2L26.6 7.4L28.8 8.2L26.6 9L25.8 11.2L25 9L22.8 8.2L25 7.4L25.8 5.2Z"
        fill="url(#davis-bot-smile)"
      />
    </svg>
  );
}

function OrbHoverLabel({ contextLabel }: { contextLabel?: string }) {
  return (
    <div
      style={{
        padding: '6px 12px',
        borderRadius: '9999px',
        background: 'rgba(15, 23, 42, 0.88)',
        color: '#FFFFFF',
        fontSize: '12px',
        fontWeight: 500,
        lineHeight: '16px',
        whiteSpace: 'nowrap',
        boxShadow: '0 6px 20px rgba(15, 23, 42, 0.18)',
        pointerEvents: 'none',
      }}
    >
      Davis 智能体{contextLabel ? ` · ${contextLabel}` : ''}
    </div>
  );
}

function buildContainerStyle(offset: OrbOffset, open: boolean, dragging: boolean): React.CSSProperties {
  return {
    position: 'fixed',
    right: `${offset.right}px`,
    bottom: `${offset.bottom}px`,
    zIndex: 1030,
    display: 'flex',
    alignItems: 'center',
    gap: '10px',
    opacity: open ? 0 : 1,
    pointerEvents: open ? 'none' : 'auto',
    transform: open ? 'scale(0.82)' : 'scale(1)',
    transition: dragging ? 'none' : 'opacity 180ms ease, transform 180ms ease',
  };
}

function buildButtonStyle(elevated: boolean, dragging: boolean): React.CSSProperties {
  return {
    width: `${ORB_SIZE}px`,
    height: `${ORB_SIZE}px`,
    borderRadius: '9999px',
    border: '2px solid rgba(255, 255, 255, 0.96)',
    background: ORB_BG_GRADIENT,
    boxShadow: elevated ? ORB_SHADOW_ELEVATED : ORB_SHADOW_IDLE,
    display: 'inline-flex',
    alignItems: 'center',
    justifyContent: 'center',
    cursor: dragging ? 'grabbing' : 'pointer',
    userSelect: 'none',
    outline: 'none',
    transform: elevated ? 'translateY(-2px) scale(1.06)' : 'translateY(0) scale(1)',
    transition: dragging ? 'none' : 'transform 180ms cubic-bezier(0.16, 1, 0.3, 1), box-shadow 180ms ease',
    position: 'relative',
  };
}

export interface FloatingAgentOrbProps {
  open: boolean;
  streaming: boolean;
  contextLabel?: string;
  onOpen: () => void;
}

export function FloatingAgentOrb({ open, streaming, contextLabel, onOpen }: FloatingAgentOrbProps) {
  const [hovered, setHovered] = React.useState(false);
  const { offset, dragging, movedRef, onMouseDown } = useDraggableOrb();

  if (typeof document === 'undefined') {
    return null;
  }

  const elevated = hovered && !dragging;

  return ReactDOM.createPortal(
    <div className="davis-ui" style={buildContainerStyle(offset, open, dragging)}>
      {elevated && !open && <OrbHoverLabel contextLabel={contextLabel} />}
      <button
        type="button"
        aria-label="唤起 Davis 可观测 SRE 智能体"
        onMouseEnter={() => setHovered(true)}
        onMouseLeave={() => setHovered(false)}
        onMouseDown={onMouseDown}
        onClick={() => {
          if (movedRef.current) {
            movedRef.current = false;
            return;
          }
          onOpen();
        }}
        style={buildButtonStyle(elevated, dragging)}
      >
        <AgentRobotEmblem />
        {streaming && (
          <span
            style={{
              position: 'absolute',
              top: '2px',
              right: '2px',
              width: '10px',
              height: '10px',
              borderRadius: '9999px',
              background: '#10B981',
              border: '2px solid #FFFFFF',
            }}
          />
        )}
      </button>
    </div>,
    document.body,
  );
}
