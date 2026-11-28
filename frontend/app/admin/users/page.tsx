"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Plus, Users as UsersIcon, Pencil, Ban, RotateCcw } from "lucide-react";
import { usersApi } from "@/lib/api/users";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { useAuth } from "@/components/AuthProvider";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { RadioGroup } from "@/components/ui/radio-group";
import { Select } from "@/components/ui/select";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { AdminNav } from "@/components/AdminNav";
import { Avatar } from "@/components/ui/avatar";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
  DialogFooter,
} from "@/components/ui/dialog";
import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogCancel,
  AlertDialogAction,
} from "@/components/ui/alert-dialog";
import { formatDate } from "@/lib/utils";
import type { UserResponse, UserRole } from "@/lib/types";

const roleBadgeVariant: Record<UserRole, "default" | "success" | "secondary"> = {
  ADMIN: "success",
  INSTRUCTOR: "default",
  STUDENT: "secondary",
};

export default function AdminUsersPage() {
  const { ready } = useRequireRole(["ADMIN"]);
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [roleFilter, setRoleFilter] = useState<UserRole | "">("");
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const [form, setForm] = useState({ fullName: "", email: "", username: "", password: "" });
  const [role, setRole] = useState<"INSTRUCTOR" | "ADMIN">("INSTRUCTOR");

  const [editing, setEditing] = useState<UserResponse | null>(null);
  const [editForm, setEditForm] = useState({ fullName: "", email: "" });
  const [editRole, setEditRole] = useState<"INSTRUCTOR" | "ADMIN">("INSTRUCTOR");
  const [isSavingEdit, setIsSavingEdit] = useState(false);

  const [suspendTarget, setSuspendTarget] = useState<UserResponse | null>(null);
  const [isSuspending, setIsSuspending] = useState(false);

  function loadUsers() {
    setIsLoading(true);
    usersApi
      .list(roleFilter || undefined, 0, 50)
      .then((res) => setUsers(res.content))
      .finally(() => setIsLoading(false));
  }

  useEffect(() => {
    if (!ready) return;
    loadUsers();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, roleFilter]);

  function update<K extends keyof typeof form>(key: K, value: string) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    setIsSubmitting(true);
    try {
      await usersApi.create({ ...form, role });
      toast.success(`${role === "ADMIN" ? "Admin" : "Instructor"} account created`);
      setForm({ fullName: "", email: "", username: "", password: "" });
      loadUsers();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not create account"));
    } finally {
      setIsSubmitting(false);
    }
  }

  function openEdit(u: UserResponse) {
    setEditing(u);
    setEditForm({ fullName: u.fullName, email: u.email });
    setEditRole(u.role === "ADMIN" ? "ADMIN" : "INSTRUCTOR");
  }

  async function handleSaveEdit(e: React.FormEvent) {
    e.preventDefault();
    if (!editing) return;
    setIsSavingEdit(true);
    try {
      await usersApi.update(editing.uuid, { ...editForm, role: editRole });
      toast.success("User updated");
      setEditing(null);
      loadUsers();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not update user"));
    } finally {
      setIsSavingEdit(false);
    }
  }

  async function handleConfirmSuspend() {
    if (!suspendTarget) return;
    setIsSuspending(true);
    try {
      await usersApi.suspend(suspendTarget.uuid);
      toast.success(`${suspendTarget.fullName} suspended`);
      setSuspendTarget(null);
      loadUsers();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not suspend user"));
    } finally {
      setIsSuspending(false);
    }
  }

  async function handleUnsuspend(u: UserResponse) {
    try {
      await usersApi.unsuspend(u.uuid);
      toast.success(`${u.fullName} unsuspended`);
      loadUsers();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not unsuspend user"));
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
      <AdminNav />
      <h1 className="font-display text-2xl font-bold">Manage users</h1>

      <Card className="mt-6">
        <CardHeader>
          <CardTitle>Create Instructor / Admin account</CardTitle>
          <CardDescription>Student accounts are self-service via the public sign-up page.</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleCreate} className="flex flex-col gap-4">
            <div>
              <Label htmlFor="fullName">Full name</Label>
              <Input id="fullName" required value={form.fullName} onChange={(e) => update("fullName", e.target.value)} />
            </div>
            <div className="grid grid-cols-2 gap-4">
              <div>
                <Label htmlFor="email">Email</Label>
                <Input id="email" type="email" required value={form.email} onChange={(e) => update("email", e.target.value)} />
              </div>
              <div>
                <Label htmlFor="username">Username</Label>
                <Input id="username" required minLength={4} value={form.username} onChange={(e) => update("username", e.target.value)} />
              </div>
            </div>
            <div>
              <Label htmlFor="password">Temporary password</Label>
              <Input id="password" type="password" required minLength={8} value={form.password} onChange={(e) => update("password", e.target.value)} />
            </div>
            <div>
              <Label>Role</Label>
              <RadioGroup
                name="role"
                value={role}
                onChange={(v) => setRole(v as "INSTRUCTOR" | "ADMIN")}
                options={[
                  { value: "INSTRUCTOR", label: "Instructor", description: "Can create and manage courses" },
                  { value: "ADMIN", label: "Admin", description: "Full access to manage the platform" },
                ]}
              />
            </div>
            <Button type="submit" disabled={isSubmitting} className="self-start">
              <Plus className="size-4" /> {isSubmitting ? "Creating..." : "Create account"}
            </Button>
          </form>
        </CardContent>
      </Card>

      <div className="mt-8 flex items-center justify-between">
        <h2 className="font-display text-lg font-bold">All users</h2>
        <Select value={roleFilter} onChange={(e) => setRoleFilter(e.target.value as UserRole | "")} className="w-44">
          <option value="">All roles</option>
          <option value="STUDENT">Student</option>
          <option value="INSTRUCTOR">Instructor</option>
          <option value="ADMIN">Admin</option>
        </Select>
      </div>

      <div className="mt-4">
        {isLoading ? (
          <Skeleton className="h-40 w-full" />
        ) : users.length === 0 ? (
          <EmptyState icon={UsersIcon} title="No users found" />
        ) : (
          <Card>
            <CardContent className="divide-y divide-border p-0">
              {users.map((u) => {
                const isSelf = u.uuid === currentUser?.uuid;
                const canManage = u.role !== "STUDENT";
                return (
                  <div key={u.uuid} className={`flex items-center gap-3 px-5 py-3 ${u.suspended ? "opacity-60" : ""}`}>
                    <Avatar name={u.fullName} className="size-8 text-xs" />
                    <div className="flex-1">
                      <p className="text-sm font-medium">{u.fullName}</p>
                      <p className="text-xs text-muted-foreground">
                        {u.email} · @{u.username}
                      </p>
                    </div>
                    {u.suspended && <Badge variant="destructive">Suspended</Badge>}
                    <Badge variant={roleBadgeVariant[u.role]}>{u.role}</Badge>
                    <span className="w-24 text-right text-xs text-muted-foreground">{formatDate(u.createdAt)}</span>
                    {canManage && (
                      <div className="flex items-center gap-1">
                        <Button variant="ghost" size="icon" title="Edit" onClick={() => openEdit(u)}>
                          <Pencil className="size-4" />
                        </Button>
                        {u.suspended ? (
                          <Button variant="ghost" size="icon" title="Unsuspend" onClick={() => handleUnsuspend(u)}>
                            <RotateCcw className="size-4" />
                          </Button>
                        ) : (
                          <Button
                            variant="ghost"
                            size="icon"
                            title={isSelf ? "You cannot suspend your own account" : "Suspend"}
                            disabled={isSelf}
                            onClick={() => setSuspendTarget(u)}
                          >
                            <Ban className="size-4" />
                          </Button>
                        )}
                      </div>
                    )}
                  </div>
                );
              })}
            </CardContent>
          </Card>
        )}
      </div>

      <Dialog open={!!editing} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Edit user</DialogTitle>
            <DialogDescription>Update this account&apos;s name, email or role.</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSaveEdit} className="flex flex-col gap-4">
            <div>
              <Label htmlFor="editFullName">Full name</Label>
              <Input
                id="editFullName"
                required
                value={editForm.fullName}
                onChange={(e) => setEditForm((f) => ({ ...f, fullName: e.target.value }))}
              />
            </div>
            <div>
              <Label htmlFor="editEmail">Email</Label>
              <Input
                id="editEmail"
                type="email"
                required
                value={editForm.email}
                onChange={(e) => setEditForm((f) => ({ ...f, email: e.target.value }))}
              />
            </div>
            <div>
              <Label>Role</Label>
              <RadioGroup
                name="editRole"
                value={editRole}
                onChange={(v) => setEditRole(v as "INSTRUCTOR" | "ADMIN")}
                options={[
                  { value: "INSTRUCTOR", label: "Instructor", description: "Can create and manage courses" },
                  { value: "ADMIN", label: "Admin", description: "Full access to manage the platform" },
                ]}
              />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setEditing(null)}>
                Cancel
              </Button>
              <Button type="submit" disabled={isSavingEdit}>
                {isSavingEdit ? "Saving..." : "Save changes"}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <AlertDialog open={!!suspendTarget} onOpenChange={(open) => !open && setSuspendTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Suspend {suspendTarget?.fullName}?</AlertDialogTitle>
            <AlertDialogDescription>
              They will not be able to log in until you unsuspend this account. This does not delete any of their
              data.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction disabled={isSuspending} onClick={handleConfirmSuspend}>
              {isSuspending ? "Suspending..." : "Suspend"}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
