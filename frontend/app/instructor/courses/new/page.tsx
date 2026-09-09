"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import toast from "react-hot-toast";
import { categoriesApi } from "@/lib/api/categories";
import { coursesApi } from "@/lib/api/courses";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Select } from "@/components/ui/select";
import { RadioGroup } from "@/components/ui/radio-group";
import { Checkbox } from "@/components/ui/checkbox";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import type { CategoryResponse } from "@/lib/types";

export default function NewCoursePage() {
  const { ready } = useRequireRole(["INSTRUCTOR"]);
  const router = useRouter();
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [pricingType, setPricingType] = useState<"free" | "paid">("free");
  const [strictProgressEnabled, setStrictProgressEnabled] = useState(true);
  const [form, setForm] = useState({
    title: "",
    description: "",
    categoryId: "",
    price: "0",
  });
  const [isSubmitting, setIsSubmitting] = useState(false);

  useEffect(() => {
    categoriesApi.list().then(setCategories).catch(() => {});
  }, []);

  function update<K extends keyof typeof form>(key: K, value: string) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setIsSubmitting(true);
    try {
      const course = await coursesApi.create({
        title: form.title,
        description: form.description || undefined,
        categoryId: form.categoryId ? Number(form.categoryId) : null,
        price: pricingType === "free" ? 0 : Number(form.price) || 0,
        currency: "USD",
        strictProgressEnabled,
      });
      toast.success("Course created (draft)");
      router.push(`/instructor/courses/${course.uuid}`);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not create course"));
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <Card>
        <CardHeader>
          <CardTitle>Create a new course</CardTitle>
          <CardDescription>
            The course will stay in draft until you publish it. You can upload a cover image after creating it.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="flex flex-col gap-4">
            <div>
              <Label htmlFor="title">Course title</Label>
              <Input
                id="title"
                required
                maxLength={200}
                value={form.title}
                onChange={(e) => update("title", e.target.value)}
                placeholder="e.g. Java Basics for Beginners"
              />
            </div>
            <div>
              <Label htmlFor="description">Description</Label>
              <Textarea
                id="description"
                value={form.description}
                onChange={(e) => update("description", e.target.value)}
                placeholder="What will students learn in this course?"
              />
            </div>
            <div>
              <Label htmlFor="categoryId">Category</Label>
              <Select
                id="categoryId"
                value={form.categoryId}
                onChange={(e) => update("categoryId", e.target.value)}
              >
                <option value="">Uncategorized</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </Select>
            </div>
            <div>
              <Label>Course type</Label>
              <RadioGroup
                name="pricingType"
                value={pricingType}
                onChange={(v) => setPricingType(v as "free" | "paid")}
                options={[
                  { value: "free", label: "Free", description: "Students enroll instantly, no payment required" },
                  { value: "paid", label: "Paid", description: "Students buy via cart + Stripe" },
                ]}
              />
            </div>
            {pricingType === "paid" && (
              <div>
                <Label htmlFor="price">Price (USD)</Label>
                <Input
                  id="price"
                  type="number"
                  min={0.01}
                  step="0.01"
                  required
                  value={form.price}
                  onChange={(e) => update("price", e.target.value)}
                />
              </div>
            )}
            <label className="flex cursor-pointer items-start gap-2.5 rounded-lg border border-input px-3.5 py-2.5">
              <Checkbox
                checked={strictProgressEnabled}
                onChange={(e) => setStrictProgressEnabled(e.target.checked)}
                className="mt-0.5"
              />
              <span>
                <span className="block text-sm font-medium">Require students to watch lectures in order</span>
                <span className="block text-xs text-muted-foreground">
                  Recommended. You can change this later from the course settings.
                </span>
              </span>
            </label>
            <Button type="submit" size="lg" disabled={isSubmitting} className="mt-2">
              {isSubmitting ? "Creating..." : "Create course"}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
