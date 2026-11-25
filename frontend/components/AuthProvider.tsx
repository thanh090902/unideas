"use client";

import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import axios from "axios";
import toast from "react-hot-toast";
import { authApi, type LoginPayload, type RegisterPayload } from "@/lib/api/auth";
import { clearTokens, getAccessToken, setTokens } from "@/lib/axiosClient";
import type { UserResponse } from "@/lib/types";

type AuthContextType = {
  user: UserResponse | null;
  isLoading: boolean;
  login: (payload: LoginPayload) => Promise<void>;
  register: (payload: RegisterPayload) => Promise<void>;
  completeOAuthLogin: (code: string) => Promise<void>;
  logout: () => void;
  refreshUser: () => Promise<void>;
};

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within an AuthProvider");
  return ctx;
}

export default function AuthProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const loadUser = useCallback(async () => {
    if (!getAccessToken()) {
      setUser(null);
      setIsLoading(false);
      return;
    }
    try {
      const me = await authApi.me();
      setUser(me);
    } catch (err) {
      // Chi xoa token khi chac chan la 401 (token het han/sai) - loi mang/500 thoang qua
      // khong duoc phep tu dang xuat nguoi dung, chi la khong load duoc profile lan nay.
      if (axios.isAxiosError(err) && err.response?.status === 401) {
        clearTokens();
      }
      setUser(null);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadUser();
  }, [loadUser]);

  const login = useCallback(
    async (payload: LoginPayload) => {
      const auth = await authApi.login(payload);
      setTokens(auth.accessToken, auth.refreshToken);
      const me = await authApi.me();
      setUser(me);
    },
    []
  );

  const register = useCallback(async (payload: RegisterPayload) => {
    await authApi.register(payload);
  }, []);

  const completeOAuthLogin = useCallback(async (code: string) => {
    const auth = await authApi.exchangeOAuthCode(code);
    setTokens(auth.accessToken, auth.refreshToken);
    const me = await authApi.me();
    setUser(me);
  }, []);

  const logout = useCallback(() => {
    clearTokens();
    setUser(null);
    router.push("/");
    toast.success("Logged out");
  }, [router]);

  return (
    <AuthContext.Provider value={{ user, isLoading, login, register, completeOAuthLogin, logout, refreshUser: loadUser }}>
      {children}
    </AuthContext.Provider>
  );
}
