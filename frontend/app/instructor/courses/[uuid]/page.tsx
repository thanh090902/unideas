"use client";

import { useEffect, useState, use as usePromise } from "react";
import toast from "react-hot-toast";
import Link from "next/link";
import { UploadCloud, Loader2, Film, Rocket, HelpCircle, Pencil, Trash2, Check, X, ImageIcon, GraduationCap, BarChart3, MessagesSquare, PartyPopper } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { categoriesApi } from "@/lib/api/categories";
import { videosApi } from "@/lib/api/videos";
import { examApi } from "@/lib/api/exam";
import { apiErrorMessage } from "@/lib/axiosClient";
import { getVideoDuration } from "@/lib/getVideoDuration";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { Select } from "@/components/ui/select";
import { RadioGroup } from "@/components/ui/radio-group";
import { Checkbox } from "@/components/ui/checkbox";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import { QuizBuilder } from "@/components/QuizBuilder";
import { ExamBuilder } from "@/components/ExamBuilder";
import { ExamAttemptsDashboard } from "@/components/ExamAttemptsDashboard";
import { CourseStatusBadge, UploadStatusBadge } from "@/components/StatusBadge";
import { Skeleton } from "@/components/ui/skeleton";
import { cn, formatDuration } from "@/lib/utils";
import type { CategoryResponse, CourseDetailResponse, ExamListItemResponse, ExamType } from "@/lib/types";

export default function ManageCoursePage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  const { ready } = useRequireRole(["INSTRUCTOR"]);

  const [course, setCourse] = useState<CourseDetailResponse | null>(null);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [form, setForm] = useState({ title: "", description: "", categoryId: "", price: "0" });
  const [pricingType, setPricingType] = useState<"free" | "paid">("free");
  const [strictProgressEnabled, setStrictProgressEnabled] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isPublishing, setIsPublishing] = useState(false);
  const [isCheering, setIsCheering] = useState(false);
  const [isUploadingThumbnail, setIsUploadingThumbnail] = useState(false);

  const [newVideoTitle, setNewVideoTitle] = useState("");
  const [newVideoFile, setNewVideoFile] = useState<File | null>(null);
  const [uploadStage, setUploadStage] = useState<"idle" | "presigning" | "uploading" | "finalizing">("idle");
  const [quizEditorVideoId, setQuizEditorVideoId] = useState<number | null>(null);
  const [editingVideoId, setEditingVideoId] = useState<number | null>(null);
  const [editingTitle, setEditingTitle] = useState("");
  const [deletingVideoId, setDeletingVideoId] = useState<number | null>(null);

  const [exams, setExams] = useState<ExamListItemResponse[]>([]);
  const [examEditorType, setExamEditorType] = useState<ExamType | null>(null);
  const [examDashboardUuid, setExamDashboardUuid] = useState<string | null>(null);

  useEffect(() => {
    if (!ready) return;
    Promise.all([coursesApi.detail(uuid), categoriesApi.list()])
      .then(([c, cats]) => {
        setCourse(c);
        setCategories(cats);
        setForm({
          title: c.title,
          description: c.description ?? "",
          categoryId: cats.find((cat) => cat.name === c.categoryName)?.id.toString() ?? "",
          price: String(c.price),
        });
        setPricingType(c.isFree ? "free" : "paid");
        setStrictProgressEnabled(c.strictProgressEnabled);
      })
      .catch((err) => toast.error(apiErrorMessage(err, "Could not load course")))
      .finally(() => setIsLoading(false));
    loadExams();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, uuid]);

  function loadExams() {
    examApi.list(uuid).then(setExams).catch(() => {
      // Not having any exam yet is normal - don't report an error.
    });
  }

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
        categoryId: form.categoryId ? Number(form.categoryId) : null,
        price: pricingType === "free" ? 0 : Number(form.price) || 0,
        currency: "USD",
        strictProgressEnabled,
      });
      toast.success("Changes saved");
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not save changes"));
    } finally {
      setIsSaving(false);
    }
  }

  async function handlePublish() {
    setIsPublishing(true);
    try {
      await coursesApi.publish(uuid);
      toast.success("Course published!");
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not publish course"));
    } finally {
      setIsPublishing(false);
    }
  }

  async function handleCheer() {
    setIsCheering(true);
    try {
      await coursesApi.cheer(uuid);
      toast.success("Cheer sent to every enrolled student!");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not send cheer"));
    } finally {
      setIsCheering(false);
    }
  }

  async function handleUploadThumbnail(file: File) {
    setIsUploadingThumbnail(true);
    try {
      const presign = await coursesApi.presignThumbnail(uuid);
      await videosApi.uploadToPresignedUrl(presign.s3PresignedPutUrl, file);
      const updated = await coursesApi.completeThumbnail(uuid);
      setCourse((prev) => (prev ? { ...prev, thumbnailUrl: updated.thumbnailUrl } : prev));
      toast.success("Cover image updated");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not upload cover image"));
    } finally {
      setIsUploadingThumbnail(false);
    }
  }

  async function handleUploadVideo(e: React.FormEvent) {
    e.preventDefault();
    if (!newVideoFile) {
      toast.error("Choose a video file first");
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

      toast.success("Video uploaded successfully");
      setNewVideoTitle("");
      setNewVideoFile(null);
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Video upload failed"));
    } finally {
      setUploadStage("idle");
    }
  }

  function startEditVideo(videoId: number, currentTitle: string) {
    setEditingVideoId(videoId);
    setEditingTitle(currentTitle);
  }

  async function handleSaveVideoTitle(videoId: number) {
    if (!editingTitle.trim()) return;
    try {
      await videosApi.update(uuid, videoId, editingTitle.trim());
      toast.success("Lecture title updated");
      setEditingVideoId(null);
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not update lecture title"));
    }
  }

  async function handleDeleteVideo(videoId: number, title: string) {
    if (!window.confirm(`Delete "${title}"? This also removes its quiz and every student's progress on it. This cannot be undone.`)) {
      return;
    }
    setDeletingVideoId(videoId);
    try {
      await videosApi.remove(uuid, videoId);
      toast.success("Lecture deleted");
      const updated = await coursesApi.detail(uuid);
      setCourse(updated);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not delete lecture"));
    } finally {
      setDeletingVideoId(null);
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
    return <div className="mx-auto max-w-3xl px-4 py-16 text-center sm:px-6">Course not found.</div>;
  }

  const isUploading = uploadStage !== "idle";
  const uploadStageLabel: Record<typeof uploadStage, string> = {
    idle: "",
    presigning: "Preparing upload...",
    uploading: "Uploading video...",
    finalizing: "Finalizing...",
  };

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-8 px-4 py-10 sm:px-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold">{course.title}</h1>
          <div className="mt-1 flex items-center gap-2">
            <CourseStatusBadge status={course.status} />
            <span className="text-sm text-muted-foreground">{course.videos.length} lecture{course.videos.length === 1 ? "" : "s"}</span>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <Button type="button" variant="outline" onClick={handleCheer} disabled={isCheering}>
            {isCheering ? <Loader2 className="size-4 animate-spin" /> : <PartyPopper className="size-4" />}
            Cheer students
          </Button>
          <Link href={`/courses/${uuid}/discussion`}>
            <Button type="button" variant="outline">
              <MessagesSquare className="size-4" /> Discussion
            </Button>
          </Link>
          {course.status === "DRAFT" && (
            <Button onClick={handlePublish} disabled={isPublishing}>
              {isPublishing ? <Loader2 className="size-4 animate-spin" /> : <Rocket className="size-4" />}
              Publish
            </Button>
          )}
        </div>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Course information</CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSave} className="flex flex-col gap-4">
            <div>
              <Label htmlFor="title">Course title</Label>
              <Input id="title" required value={form.title} onChange={(e) => update("title", e.target.value)} />
            </div>
            <div>
              <Label htmlFor="description">Description</Label>
              <Textarea id="description" value={form.description} onChange={(e) => update("description", e.target.value)} />
            </div>
            <div>
              <Label>Cover image</Label>
              <div className="mt-1 flex items-center gap-4">
                <div className="flex size-20 shrink-0 items-center justify-center overflow-hidden rounded-lg border border-border bg-muted">
                  {course.thumbnailUrl ? (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img src={course.thumbnailUrl} alt="Course cover" className="size-full object-cover" />
                  ) : (
                    <ImageIcon className="size-6 text-muted-foreground" />
                  )}
                </div>
                <label className="cursor-pointer">
                  <span
                    className={cn(
                      "inline-flex items-center gap-2 rounded-lg bg-secondary px-3 py-2 text-sm font-medium text-secondary-foreground hover:opacity-90",
                      isUploadingThumbnail && "pointer-events-none opacity-50"
                    )}
                  >
                    {isUploadingThumbnail ? <Loader2 className="size-4 animate-spin" /> : <UploadCloud className="size-4" />}
                    {isUploadingThumbnail ? "Uploading..." : course.thumbnailUrl ? "Change image" : "Upload image"}
                  </span>
                  <input
                    type="file"
                    accept="image/*"
                    disabled={isUploadingThumbnail}
                    onChange={(e) => {
                      const file = e.target.files?.[0];
                      e.target.value = "";
                      if (file) handleUploadThumbnail(file);
                    }}
                    className="hidden"
                  />
                </label>
              </div>
            </div>
            <div>
              <Label htmlFor="categoryId">Category</Label>
              <Select id="categoryId" value={form.categoryId} onChange={(e) => update("categoryId", e.target.value)}>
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
                  { value: "free", label: "Free" },
                  { value: "paid", label: "Paid" },
                ]}
              />
            </div>
            {pricingType === "paid" && (
              <div>
                <Label htmlFor="price">Price (USD)</Label>
                <Input id="price" type="number" min={0.01} step="0.01" required value={form.price} onChange={(e) => update("price", e.target.value)} />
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
                  When on, students can&apos;t skip ahead in a video, and a lecture&apos;s quiz (if any) must be
                  submitted before the next lecture unlocks. Turn off for a more relaxed, self-paced course.
                </span>
              </span>
            </label>
            <Button type="submit" disabled={isSaving} className="self-start">
              {isSaving ? "Saving..." : "Save changes"}
            </Button>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Video lectures</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {course.videos.length > 0 && (
            <ul className="flex flex-col gap-2">
              {course.videos.map((v, idx) => (
                <li key={v.id} className="rounded-lg border border-border">
                  <div className="flex items-center gap-3 px-4 py-3 text-sm">
                    <Film className="size-4 shrink-0 text-muted-foreground" />
                    {editingVideoId === v.id ? (
                      <>
                        <Input
                          autoFocus
                          value={editingTitle}
                          onChange={(e) => setEditingTitle(e.target.value)}
                          onKeyDown={(e) => e.key === "Enter" && handleSaveVideoTitle(v.id)}
                          className="h-8 flex-1"
                        />
                        <Button type="button" variant="ghost" size="sm" onClick={() => handleSaveVideoTitle(v.id)}>
                          <Check className="size-3.5" />
                        </Button>
                        <Button type="button" variant="ghost" size="sm" onClick={() => setEditingVideoId(null)}>
                          <X className="size-3.5" />
                        </Button>
                      </>
                    ) : (
                      <>
                        <span className="flex-1">
                          {idx + 1}. {v.title}
                        </span>
                        <span className="font-mono text-xs text-muted-foreground">{formatDuration(v.durationSeconds)}</span>
                        <UploadStatusBadge status={v.uploadStatus} />
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          onClick={() => setQuizEditorVideoId(quizEditorVideoId === v.id ? null : v.id)}
                        >
                          <HelpCircle className="size-3.5" /> Quiz
                        </Button>
                        <Button type="button" variant="ghost" size="sm" onClick={() => startEditVideo(v.id, v.title)} aria-label="Rename lecture">
                          <Pencil className="size-3.5" />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          disabled={deletingVideoId === v.id}
                          onClick={() => handleDeleteVideo(v.id, v.title)}
                          aria-label="Delete lecture"
                          className="text-destructive hover:text-destructive"
                        >
                          {deletingVideoId === v.id ? <Loader2 className="size-3.5 animate-spin" /> : <Trash2 className="size-3.5" />}
                        </Button>
                      </>
                    )}
                  </div>
                  {quizEditorVideoId === v.id && (
                    <div className="border-t border-border p-3.5">
                      <QuizBuilder courseUuid={uuid} videoId={v.id} onClose={() => setQuizEditorVideoId(null)} />
                    </div>
                  )}
                </li>
              ))}
            </ul>
          )}

          <Separator />

          <form onSubmit={handleUploadVideo} className="flex flex-col gap-3">
            <Label>Add a new lecture</Label>
            <Input
              placeholder="Lecture title"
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
                  <UploadCloud className="size-4" /> Upload video
                </>
              )}
            </Button>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <GraduationCap className="size-4.5" /> Exams
          </CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {(["MIDTERM", "FINAL"] as const).map((type) => {
            const item = exams.find((e) => e.exam.type === type);
            return (
              <div key={type} className="rounded-lg border border-border">
                <div className="flex flex-wrap items-center justify-between gap-2 p-3.5">
                  <div>
                    <p className="text-sm font-medium">{type === "MIDTERM" ? "Midterm exam" : "Final exam"}</p>
                    {item ? (
                      <p className="text-xs text-muted-foreground">
                        {item.exam.title} · {item.exam.timeLimitMinutes} min · pass at {item.exam.passingScorePercent}% ·{" "}
                        {item.exam.questionBankSize} question{item.exam.questionBankSize === 1 ? "" : "s"} in bank
                      </p>
                    ) : (
                      <p className="text-xs text-muted-foreground">Not created yet</p>
                    )}
                  </div>
                  <div className="flex items-center gap-2">
                    {item && (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => setExamDashboardUuid(examDashboardUuid === item.exam.uuid ? null : item.exam.uuid)}
                      >
                        <BarChart3 className="size-3.5" /> Attempts
                      </Button>
                    )}
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => setExamEditorType(examEditorType === type ? null : type)}
                    >
                      <Pencil className="size-3.5" /> {item ? "Edit" : "Create"}
                    </Button>
                  </div>
                </div>
                {examEditorType === type && (
                  <div className="border-t border-border p-3.5">
                    <ExamBuilder
                      courseUuid={uuid}
                      type={type}
                      examUuid={item?.exam.uuid ?? null}
                      onSaved={() => {
                        setExamEditorType(null);
                        loadExams();
                      }}
                      onClose={() => setExamEditorType(null)}
                    />
                  </div>
                )}
                {item && examDashboardUuid === item.exam.uuid && (
                  <div className="border-t border-border p-3.5">
                    <ExamAttemptsDashboard examUuid={item.exam.uuid} onClose={() => setExamDashboardUuid(null)} />
                  </div>
                )}
              </div>
            );
          })}
        </CardContent>
      </Card>
    </div>
  );
}
