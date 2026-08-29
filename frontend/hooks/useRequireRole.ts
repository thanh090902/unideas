"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/AuthProvider";
import type { UserRole } from "@/lib/types";

/**
 * Bao ve 1 trang client-side: chua dang nhap -> /login, sai role -> /.
 * Tra ve true khi da san sang render (đa check xong va hop le).
 */
export function useRequireRole(allowedRoles?: UserRole[]) {
  const { user, isLoading } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (isLoading) return;
    if (!user) {
      router.replace("/login");
      return;
    }
    if (allowedRoles && !allowedRoles.includes(user.role)) {
      router.replace("/");
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user, isLoading]);

  const ready = !isLoading && !!user && (!allowedRoles || allowedRoles.includes(user.role));
  return { ready, user, isLoading };
}
