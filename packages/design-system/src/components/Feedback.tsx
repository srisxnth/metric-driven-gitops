import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { Button } from "./Primitives";

type ToastTone = "success" | "danger" | "neutral";
interface ToastItem { id: number; tone: ToastTone; title: string; detail?: string }

const ToastContext = createContext<(t: Omit<ToastItem, "id">) => void>(() => undefined);

const Icons = {
  success: <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.6"><circle cx="8" cy="8" r="6.5" /><path d="M5.2 8.2l1.9 1.9 3.8-4" /></svg>,
  danger: <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.6"><circle cx="8" cy="8" r="6.5" /><path d="M8 4.8v3.8M8 10.9v.3" /></svg>,
  neutral: <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.6"><circle cx="8" cy="8" r="6.5" /><path d="M8 7.2v4M8 4.9v.3" /></svg>,
};

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<ToastItem[]>([]);
  const seq = useRef(0);
  const push = useCallback((t: Omit<ToastItem, "id">) => {
    const id = ++seq.current;
    setItems((xs) => [...xs, { ...t, id }]);
    window.setTimeout(() => setItems((xs) => xs.filter((x) => x.id !== id)), 4500);
  }, []);
  return (
    <ToastContext.Provider value={push}>
      {children}
      <div className="ds-toasts" role="status" aria-live="polite">
        {items.map((t) => (
          <div key={t.id} className={`ds-toast ${t.tone}`}>
            {Icons[t.tone]}
            <div>
              <div style={{ fontWeight: 500 }}>{t.title}</div>
              {t.detail && <div className="muted" style={{ marginTop: 2 }}>{t.detail}</div>}
            </div>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export const useToast = () => useContext(ToastContext);

export function ConfirmDialog({ open, title, body, confirmLabel, tone = "danger", onConfirm, onCancel }: {
  open: boolean; title: string; body: ReactNode; confirmLabel: string; tone?: "danger" | "accent";
  onConfirm: () => void; onCancel: () => void;
}) {
  const ref = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (!open) return;
    ref.current?.focus();
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onCancel();
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onCancel]);
  if (!open) return null;
  return (
    <div className="ds-dialog-backdrop" onMouseDown={onCancel}>
      <div className="ds-dialog" role="alertdialog" aria-modal="true" aria-labelledby="ds-dialog-title"
        onMouseDown={(e) => e.stopPropagation()}>
        <div className="ds-dialog-body">
          <h2 id="ds-dialog-title" className="ds-card-title">{title}</h2>
          <div className="muted" style={{ fontSize: 13 }}>{body}</div>
        </div>
        <div className="ds-dialog-actions">
          <Button onClick={onCancel}>Cancel</Button>
          <Button ref={ref} variant={tone} onClick={onConfirm}>{confirmLabel}</Button>
        </div>
      </div>
    </div>
  );
}

export function Callout({ tone = "info", icon, children }: { tone?: "info" | "warning" | "danger" | "success"; icon?: ReactNode; children: ReactNode }) {
  return (
    <div className={`ds-callout ${tone}`} role={tone === "danger" ? "alert" : undefined}>
      {icon ?? (tone === "success" ? Icons.success : tone === "danger" ? Icons.danger : Icons.neutral)}
      <div>{children}</div>
    </div>
  );
}
