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
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card";
import type { CategoryResponse } from "@/lib/types";

export default function NewCoursePage() {
  const { ready } = useRequireRole(["INSTRUCTOR"]);
  const router = useRouter();
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [pricingType, setPricingType] = useState<"free" | "paid">("free");
  const [form, setForm] = useState({
    title: "",
    description: "",
    thumbnailUrl: "",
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
        thumbnailUrl: form.thumbnailUrl || undefined,
        categoryId: form.categoryId ? Number(form.categoryId) : null,
        price: pricingType === "free" ? 0 : Number(form.price) || 0,
        currency: "USD",
      });
      toast.success("Đã tạo khoá học (bản nháp)");
      router.push(`/instructor/courses/${course.uuid}`);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Không tạo được khoá học"));
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-2xl px-4 py-10 sm:px-6">
      <Card>
        <CardHeader>
          <CardTitle>Tạo khoá học mới</CardTitle>
          <CardDescription>Khoá học sẽ ở trạng thái bản nháp cho tới khi bạn xuất bản.</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="flex flex-col gap-4">
            <div>
              <Label htmlFor="title">Tên khoá học</Label>
              <Input
                id="title"
                required
                maxLength={200}
                value={form.title}
                onChange={(e) => update("title", e.target.value)}
                placeholder="Ví dụ: Java cơ bản cho người mới bắt đầu"
              />
            </div>
            <div>
              <Label htmlFor="description">Mô tả</Label>
              <Textarea
                id="description"
                value={form.description}
                onChange={(e) => update("description", e.target.value)}
                placeholder="Học viên sẽ học được gì trong khoá học này?"
              />
            </div>
            <div>
              <Label htmlFor="thumbnailUrl">Ảnh bìa (URL)</Label>
              <Input
                id="thumbnailUrl"
                type="url"
                value={form.thumbnailUrl}
                onChange={(e) => update("thumbnailUrl", e.target.value)}
                placeholder="https://..."
              />
            </div>
            <div>
              <Label htmlFor="categoryId">Danh mục</Label>
              <Select
                id="categoryId"
                value={form.categoryId}
                onChange={(e) => update("categoryId", e.target.value)}
              >
                <option value="">Chưa phân loại</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </Select>
            </div>
            <div>
              <Label>Hình thức khoá học</Label>
              <RadioGroup
                name="pricingType"
                value={pricingType}
                onChange={(v) => setPricingType(v as "free" | "paid")}
                options={[
                  { value: "free", label: "Miễn phí", description: "Học viên ghi danh ngay, không cần thanh toán" },
                  { value: "paid", label: "Có phí", description: "Học viên mua qua giỏ hàng + Stripe" },
                ]}
              />
            </div>
            {pricingType === "paid" && (
              <div>
                <Label htmlFor="price">Giá (USD)</Label>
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
            <Button type="submit" size="lg" disabled={isSubmitting} className="mt-2">
              {isSubmitting ? "Đang tạo..." : "Tạo khoá học"}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
