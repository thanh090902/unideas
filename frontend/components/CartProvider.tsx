"use client";

import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { cartApi } from "@/lib/api/cart";
import { useAuth } from "@/components/AuthProvider";
import type { CartResponse } from "@/lib/types";

type CartContextType = {
  cart: CartResponse | null;
  isLoading: boolean;
  refresh: () => Promise<void>;
};

const CartContext = createContext<CartContextType | undefined>(undefined);

export function useCart() {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error("useCart phải được dùng bên trong CartProvider");
  return ctx;
}

export default function CartProvider({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const [cart, setCart] = useState<CartResponse | null>(null);
  const [isLoading, setIsLoading] = useState(false);

  const refresh = useCallback(async () => {
    if (!user || user.role !== "STUDENT") {
      setCart(null);
      return;
    }
    setIsLoading(true);
    try {
      const data = await cartApi.get();
      setCart(data);
    } catch {
      setCart(null);
    } finally {
      setIsLoading(false);
    }
  }, [user]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  return <CartContext.Provider value={{ cart, isLoading, refresh }}>{children}</CartContext.Provider>;
}
