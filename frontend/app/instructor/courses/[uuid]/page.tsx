"use client";

import { useEffect, useState, use as usePromise } from "react";
import { useRouter } from "next/navigation";
import toast from "react-hot-toast";
import { UploadCloud, Loader2, Film, Rocket } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { categoriesApi } from "@/lib/api/categories";
import { videosApi } from "@/lib/api/videos";
import { apiErrorMessage } from "@/lib/axiosClient";
import { getVideoDuration } from "@/lib/getVideoDuration";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Select } from "@/components/ui/select";
import { RadioGroup } from "@/components/ui/radio-group";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import { CourseStatusBadge, UploadStatusBadge } from "@/components/StatusBadge";
import { Skeleton } from "@/components/ui/skeleton";
import { formatDuration } from "@/lib/utils";
import type { CategoryResponse, CourseDetailResponse } from "@/lib/types";

export default function ManageCoursePage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  const { ready } = useRequireRole(["INSTRUCTOR"]);
  const router = useRouter();

  const [course, setCourse] = useState<CourseDetailResponse | null>(null);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [form, setForm] = useState({ title: "", description: "", thumbnailUrl: "", categoryId: "", price: "0" });
  const [pricingType, setPricingType] = useState<"free" | "paid">("free");
  const [isSaving, setIsSaving] = useState(false);
  const [isPublishing, setIsPublishing] = useState(false);

  const [newVideoTitle, setNewVideoTitle] = useState("");
  const [newVideoFile, setNewVideoFile] = useState<File | null>(null);
  const [uploadStage, setUploadStage] = useState<"idle" | "presigning" | "uploading" | "finalizing">("idle");

  useEffect(() => {
    if (!ready) return;
    Promise.all([coursesApi.detail(uuid), categoriesApi.list()])
      .then(([c, cats]) => {
        setCourse(c);
        setCategories(cats);
        setForm({
          title: c.title,
          description: c.description ?? "",
          thumbnailUrl: c.thumbnailUrl ?? "",
          categoryId: "",
          price: String(c.price),
        });
        setPricingType(c.isFree ? "free" : "paid");
      })
      .catch((err) => toast.error(apiErrorMessage(err, "Không tải được khoá học")))
      .finally(() => setIsLoading(false));
  }, [ready, uuid]);

  function update<K extends keyof typeof form>(key: K, value: string) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    setIsSaving(true);
    try {
      await coursesApi.update(uuid, {
        title: form.title,
        description: form.description || undefined,
        thumbnailUrl: form.thumbnailUrl || undefined,
        categoryId: form.categoryId ? Number(form.categoryId) : null,
        price: pricingType === "free" ? 0 : Number(form.price) || 0,
        currency: "USD",
      });
      toast.success("Đã lưu thay đổi");
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Không lưu được thay đổi"));
    } finally {
      setIsSaving(false);
    }
  }

  async function handlePublish() {
    setIsPublishing(true);
    try {
      await coursesApi.publish(uuid);
      toast.success("Đã xuất bản khoá học!");
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Không xuất bản được"));
    } finally {
      setIsPublishing(false);
    }
  }

  async function handleUploadVideo(e: React.FormEvent) {
    e.preventDefault();
    if (!newVideoFile) {
      toast.error("Chọn 1 file video trước");
      return;
    }
    try {
      setUploadStage("presigning");
      const presign = await videosApi.presign(uuid, newVideoTitle);

      setUploadStage("uploading");
      await videosApi.uploadToPresignedUrl(presign.s3PresignedPutUrl, newVideoFile);

      setUploadStage("finalizing");
      const duration = (await getVideoDuration(newVideoFile)) ?? 0;
      await videosApi.complete(uuid, presign.videoId, duration);

      toast.success("Tải video lên thành công");
      setNewVideoTitle("");
      setNewVideoFile(null);
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Tải video thất bại"));
    } finally {
      setUploadStage("idle");
    }
  }

  if (!ready || isLoading) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (!course) {
    return <div className="mx-auto max-w-3xl px-4 py-16 text-center sm:px-6">Không tìm thấy khoá học.</div>;
  }

  const isUploading = uploadStage !== "idle";
  const uploadStageLabel: Record<typeof uploadStage, string> = {
    idle: "",
    presigning: "Đang khởi tạo...",
    uploading: "Đang tải video lên...",
    finalizing: "Đang hoàn tất...",
  };

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-8 px-4 py-10 sm:px-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold">{course.title}</h1>
          <div className="mt-1 flex items-center gap-2">
            <CourseStatusBadge status={course.status} />
            <span className="text-sm text-muted-foreground">{course.videos.length} bài giảng</span>
          </div>
        </div>
        {course.status === "DRAFT" && (
          <Button onClick={handlePublish} disabled={isPublishing}>
            {isPublishing ? <Loader2 className="size-4 animate-spin" /> : <Rocket className="size-4" />}
            Xuất bản
          </Button>
        )}
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Thông tin khoá học</CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSave} className="flex flex-col gap-4">
            <div>
              <Label htmlFor="title">Tên khoá học</Label>
              <Input id="title" required value={form.title} onChange={(e) => update("title", e.target.value)} />
            </div>
            <div>
              <Label htmlFor="description">Mô tả</Label>
              <Textarea id="description" value={form.description} onChange={(e) => update("description", e.target.value)} />
            </div>
            <div>
              <Label htmlFor="thumbnailUrl">Ảnh bìa (URL)</Label>
              <Input id="thumbnailUrl" type="url" value={form.thumbnailUrl} onChange={(e) => update("thumbnailUrl", e.target.value)} />
            </div>
            <div>
              <Label htmlFor="categoryId">Danh mục</Label>
              <Select id="categoryId" value={form.categoryId} onChange={(e) => update("categoryId", e.target.value)}>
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
                  { value: "free", label: "Miễn phí" },
                  { value: "paid", label: "Có phí" },
                ]}
              />
            </div>
            {pricingType === "paid" && (
              <div>
                <Label htmlFor="price">Giá (USD)</Label>
                <Input id="price" type="number" min={0.01} step="0.01" required value={form.price} onChange={(e) => update("price", e.target.value)} />
              </div>
            )}
            <Button type="submit" disabled={isSaving} className="self-start">
              {isSaving ? "Đang lưu..." : "Lưu thay đổi"}
            </Button>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Bài giảng video</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {course.videos.length > 0 && (
            <ul className="divide-y divide-border rounded-lg border border-border">
              {course.videos.map((v, idx) => (
                <li key={v.id} className="flex items-center gap-3 px-4 py-3 text-sm">
                  <Film className="size-4 text-muted-foreground" />
                  <span className="flex-1">
                    {idx + 1}. {v.title}
                  </span>
                  <span className="font-mono text-xs text-muted-foreground">{formatDuration(v.durationSeconds)}</span>
                  <UploadStatusBadge status={v.uploadStatus} />
                </li>
              ))}
            </ul>
          )}

          <Separator />

          <form onSubmit={handleUploadVideo} className="flex flex-col gap-3">
            <Label>Thêm bài giảng mới</Label>
            <Input
              placeholder="Tên bài giảng"
              value={newVideoTitle}
              onChange={(e) => setNewVideoTitle(e.target.value)}
              required
              disabled={isUploading}
            />
            <input
              type="file"
              accept="video/*"
              disabled={isUploading}
              onChange={(e) => setNewVideoFile(e.target.files?.[0] ?? null)}
              className="text-sm text-muted-foreground file:mr-3 file:rounded-lg file:border-0 file:bg-secondary file:px-3 file:py-2 file:text-sm file:font-medium file:text-secondary-foreground"
            />
            <Button type="submit" disabled={isUploading} className="self-start">
              {isUploading ? (
                <>
                  <Loader2 className="size-4 animate-spin" /> {uploadStageLabel[uploadStage]}
                </>
              ) : (
                <>
                  <UploadCloud className="size-4" /> Tải video lên
                </>
              )}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
