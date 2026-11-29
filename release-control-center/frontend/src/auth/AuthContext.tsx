import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { api, credentials } from "../api/client";
import type { Me } from "../api/types";

interface AuthState {
  me: Me | null;
  ready: boolean;
  canOperate: boolean;
  signIn: (user: string, password: string) => Promise<void>;
  signOut: () => void;
}

const Ctx = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<Me | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    if (!credentials.get()) { setReady(true); return; }
    api.me().then(setMe).catch(() => credentials.clear()).finally(() => setReady(true));
  }, []);

  useEffect(() => {
    const onUnauthorized = () => { credentials.clear(); setMe(null); };
    window.addEventListener("rcc:unauthorized", onUnauthorized);
    return () => window.removeEventListener("rcc:unauthorized", onUnauthorized);
  }, []);

  const signIn = useCallback(async (user: string, password: string) => {
    credentials.set(user, password);
    try {
      setMe(await api.me());
    } catch (e) {
      credentials.clear();
      throw e;
    }
  }, []);

  const signOut = useCallback(() => { credentials.clear(); setMe(null); }, []);

  return (
    <Ctx.Provider value={{ me, ready, canOperate: !!me?.roles.includes("OPERATOR"), signIn, signOut }}>
      {children}
    </Ctx.Provider>
  );
}

export function useAuth(): AuthState {
  const v = useContext(Ctx);
  if (!v) throw new Error("useAuth outside AuthProvider");
  return v;
}
