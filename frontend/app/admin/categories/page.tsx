"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Plus, Tag, Pencil, Trash2, Check, X as XIcon } from "lucide-react";
import { categoriesApi } from "@/lib/api/categories";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { AdminNav } from "@/components/AdminNav";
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
import type { CategoryResponse } from "@/lib/types";

export default function AdminCategoriesPage() {
  const { ready } = useRequireRole(["ADMIN"]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [newName, setNewName] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [editingName, setEditingName] = useState("");
  const [isSavingEdit, setIsSavingEdit] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<CategoryResponse | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  function loadCategories() {
    setIsLoading(true);
    categoriesApi.list().then(setCategories).finally(() => setIsLoading(false));
  }

  useEffect(() => {
    if (!ready) return;
    loadCategories();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready]);

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    setIsSubmitting(true);
    try {
      const created = await categoriesApi.create(newName.trim());
      setCategories((prev) => [...prev, created]);
      setNewName("");
      toast.success("Category created");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not create category"));
    } finally {
      setIsSubmitting(false);
    }
  }

  function startEdit(c: CategoryResponse) {
    setEditingId(c.id);
    setEditingName(c.name);
  }

  async function handleSaveEdit(id: number) {
    const trimmed = editingName.trim();
    if (!trimmed) return;
    setIsSavingEdit(true);
    try {
      const updated = await categoriesApi.update(id, trimmed);
      setCategories((prev) => prev.map((c) => (c.id === id ? updated : c)));
      setEditingId(null);
      toast.success("Category renamed");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not rename category"));
    } finally {
      setIsSavingEdit(false);
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget) return;
    setIsDeleting(true);
    try {
      await categoriesApi.remove(deleteTarget.id);
      setCategories((prev) => prev.filter((c) => c.id !== deleteTarget.id));
      toast.success("Category deleted");
      setDeleteTarget(null);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not delete category"));
    } finally {
      setIsDeleting(false);
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <AdminNav />
      <h1 className="font-display text-2xl font-bold">Manage categories</h1>

      <form onSubmit={handleCreate} className="mt-6 flex gap-2">
        <Input
          required
          maxLength={100}
          value={newName}
          onChange={(e) => setNewName(e.target.value)}
          placeholder="New category name"
        />
        <Button type="submit" disabled={isSubmitting}>
          <Plus className="size-4" /> Add
        </Button>
      </form>

      <div className="mt-6">
        {isLoading ? (
          <Skeleton className="h-40 w-full" />
        ) : categories.length === 0 ? (
          <EmptyState icon={Tag} title="No categories yet" />
        ) : (
          <Card>
            <CardContent className="divide-y divide-border p-0">
              {categories.map((c) => (
                <div key={c.id} className="flex items-center gap-3 px-5 py-3">
                  <Tag className="size-4 text-muted-foreground" />
                  {editingId === c.id ? (
                    <>
                      <Input
                        autoFocus
                        maxLength={100}
                        value={editingName}
                        onChange={(e) => setEditingName(e.target.value)}
                        onKeyDown={(e) => {
                          if (e.key === "Enter") handleSaveEdit(c.id);
                          if (e.key === "Escape") setEditingId(null);
                        }}
                        className="h-8 flex-1"
                      />
                      <Button variant="ghost" size="icon" disabled={isSavingEdit} onClick={() => handleSaveEdit(c.id)}>
                        <Check className="size-4" />
                      </Button>
                      <Button variant="ghost" size="icon" onClick={() => setEditingId(null)}>
                        <XIcon className="size-4" />
                      </Button>
                    </>
                  ) : (
                    <>
                      <span className="flex-1 text-sm font-medium">{c.name}</span>
                      <Button variant="ghost" size="icon" title="Rename" onClick={() => startEdit(c)}>
                        <Pencil className="size-4" />
                      </Button>
                      <Button variant="ghost" size="icon" title="Delete" onClick={() => setDeleteTarget(c)}>
                        <Trash2 className="size-4" />
                      </Button>
                    </>
                  )}
                </div>
              ))}
            </CardContent>
          </Card>
        )}
      </div>

      <AlertDialog open={!!deleteTarget} onOpenChange={(open) => !open && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete &quot;{deleteTarget?.name}&quot;?</AlertDialogTitle>
            <AlertDialogDescription>
              This cannot be undone. Categories currently used by a course cannot be deleted — move those courses to
              another category first.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction disabled={isDeleting} onClick={handleConfirmDelete}>
              {isDeleting ? "Deleting..." : "Delete"}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
