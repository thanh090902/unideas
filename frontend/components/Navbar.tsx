"use client";

import { useRef, useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { ShoppingCart, LayoutDashboard, GraduationCap, ClipboardList, ShieldCheck, LogOut, ChevronDown, UserCircle, Award, BellRing } from "lucide-react";
import { Logo } from "@/components/Logo";
import { ThemeToggle } from "@/components/ThemeToggle";
import { NotificationBell } from "@/components/notifications/NotificationBell";
import { Button } from "@/components/ui/button";
import { Avatar } from "@/components/ui/avatar";
import { useAuth } from "@/components/AuthProvider";
import { useCart } from "@/components/CartProvider";
import { useClickOutside } from "@/hooks/useClickOutside";
import { cn } from "@/lib/utils";

function NavLink({ href, children }: { href: string; children: React.ReactNode }) {
  const pathname = usePathname();
  const active = pathname === href || (href !== "/" && pathname.startsWith(href));
  return (
    <Link
      href={href}
      className={cn(
        "rounded-md px-3 py-2 text-sm font-medium transition-colors",
        active ? "bg-accent text-accent-foreground" : "text-muted-foreground hover:text-foreground"
      )}
    >
      {children}
    </Link>
  );
}

export function Navbar() {
  const { user, isLoading, logout } = useAuth();
  const { cart } = useCart();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);
  useClickOutside(menuRef, () => setMenuOpen(false));

  const cartCount = cart?.items.length ?? 0;

  return (
    <header className="sticky top-0 z-40 border-b border-border bg-background/85 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
        <div className="flex items-center gap-6">
          <Logo />
          <nav className="hidden items-center gap-1 md:flex">
            <NavLink href="/">Courses</NavLink>
            {user?.role === "STUDENT" && <NavLink href="/my-learning">My Learning</NavLink>}
            {user?.role === "INSTRUCTOR" && <NavLink href="/instructor">Teaching</NavLink>}
            {(user?.role === "INSTRUCTOR" || user?.role === "ADMIN") && <NavLink href="/instructor/urgency">Alerts</NavLink>}
            {user?.role === "ADMIN" && <NavLink href="/admin/categories">Admin</NavLink>}
          </nav>
        </div>

        <div className="flex items-center gap-2">
          <ThemeToggle />

          {user?.role === "STUDENT" && (
            <Link href="/cart">
              <Button variant="ghost" size="icon" className="relative" aria-label="Cart">
                <ShoppingCart className="size-4.5" />
                {cartCount > 0 && (
                  <span className="absolute -right-1 -top-1 flex size-4.5 items-center justify-center rounded-full bg-primary text-[10px] font-bold text-primary-foreground">
                    {cartCount}
                  </span>
                )}
              </Button>
            </Link>
          )}

          {user && <NotificationBell />}

          {isLoading ? null : user ? (
            <div className="relative" ref={menuRef}>
              <button
                onClick={() => setMenuOpen((v) => !v)}
                className="flex items-center gap-1.5 rounded-full py-1 pl-1 pr-2 hover:bg-muted"
              >
                <Avatar name={user.fullName} />
                <ChevronDown className="size-3.5 text-muted-foreground" />
              </button>
              {menuOpen && (
                <div className="absolute right-0 top-12 w-56 rounded-xl border border-border bg-card p-1.5 shadow-lg">
                  <div className="px-3 py-2">
                    <p className="truncate text-sm font-semibold">{user.fullName}</p>
                    <p className="truncate text-xs text-muted-foreground">{user.email}</p>
                  </div>
                  <div className="my-1 h-px bg-border" />
                  <MenuItem href="/profile" icon={<UserCircle className="size-4" />} onClick={() => setMenuOpen(false)}>
                    Profile
                  </MenuItem>
                  {user.role === "STUDENT" && (
                    <>
                      <MenuItem href="/my-learning" icon={<GraduationCap className="size-4" />} onClick={() => setMenuOpen(false)}>
                        My Learning
                      </MenuItem>
                      <MenuItem href="/orders" icon={<ClipboardList className="size-4" />} onClick={() => setMenuOpen(false)}>
                        My Orders
                      </MenuItem>
                      <MenuItem href="/certificates/mine" icon={<Award className="size-4" />} onClick={() => setMenuOpen(false)}>
                        My Certificates
                      </MenuItem>
                    </>
                  )}
                  {user.role === "INSTRUCTOR" && (
                    <MenuItem href="/instructor" icon={<LayoutDashboard className="size-4" />} onClick={() => setMenuOpen(false)}>
                      Dashboard
                    </MenuItem>
                  )}
                  {(user.role === "INSTRUCTOR" || user.role === "ADMIN") && (
                    <MenuItem href="/instructor/urgency" icon={<BellRing className="size-4" />} onClick={() => setMenuOpen(false)}>
                      Urgent Alerts
                    </MenuItem>
                  )}
                  {user.role === "ADMIN" && (
                    <MenuItem href="/admin/categories" icon={<ShieldCheck className="size-4" />} onClick={() => setMenuOpen(false)}>
                      Admin
                    </MenuItem>
                  )}
                  <button
                    onClick={() => {
                      setMenuOpen(false);
                      logout();
                    }}
                    className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-destructive hover:bg-destructive/10"
                  >
                    <LogOut className="size-4" />
                    Log out
                  </button>
                </div>
              )}
            </div>
          ) : (
            <div className="flex items-center gap-2">
              <Link href="/login">
                <Button variant="ghost">Log in</Button>
              </Link>
              <Link href="/register">
                <Button>Sign up</Button>
              </Link>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}

function MenuItem({
  href,
  icon,
  children,
  onClick,
}: {
  href: string;
  icon: React.ReactNode;
  children: React.ReactNode;
  onClick: () => void;
}) {
  return (
    <Link
      href={href}
      onClick={onClick}
      className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm hover:bg-muted"
    >
      {icon}
      {children}
    </Link>
  );
}
