"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { Plus, Tag } from "lucide-react";
import { categoriesApi } from "@/lib/api/categories";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { AdminNav } from "@/components/AdminNav";
import type { CategoryResponse } from "@/lib/types";

export default function AdminCategoriesPage() {
  const { ready } = useRequireRole(["ADMIN"]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [newName, setNewName] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    if (!ready) return;
    categoriesApi.list().then(setCategories).finally(() => setIsLoading(false));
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
                  <span className="text-sm font-medium">{c.name}</span>
                </div>
              ))}
            </CardContent>
          </Card>
        )}
      </div>
    </div>
  );
}
