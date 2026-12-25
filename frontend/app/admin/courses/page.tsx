"use client";

import { useEffect, useState } from "react";
import toast from "react-hot-toast";
import { BookOpen, Pencil, Archive, ArchiveRestore, Upload, Undo2 } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { categoriesApi } from "@/lib/api/categories";
import { usersApi } from "@/lib/api/users";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useRequireRole } from "@/hooks/useRequireRole";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select } from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { Checkbox } from "@/components/ui/checkbox";
import { RadioGroup } from "@/components/ui/radio-group";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { AdminNav } from "@/components/AdminNav";
import { CourseStatusBadge } from "@/components/StatusBadge";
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
import { formatMoney } from "@/lib/utils";
import type { CategoryResponse, CourseStatus, CourseSummaryResponse, UserResponse } from "@/lib/types";

export default function AdminCoursesPage() {
  const { ready } = useRequireRole(["ADMIN"]);
  const [courses, setCourses] = useState<CourseSummaryResponse[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [instructors, setInstructors] = useState<UserResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const [statusFilter, setStatusFilter] = useState<CourseStatus | "">("");
  const [categoryFilter, setCategoryFilter] = useState("");
  const [instructorFilter, setInstructorFilter] = useState("");
  const [keyword, setKeyword] = useState("");

  const [editing, setEditing] = useState<CourseSummaryResponse | null>(null);
  const [editForm, setEditForm] = useState({ title: "", description: "", categoryId: "", price: "0", currency: "USD" });
  const [editIsFree, setEditIsFree] = useState(true);
  const [editStrictProgress, setEditStrictProgress] = useState(true);
  const [isSavingEdit, setIsSavingEdit] = useState(false);

  const [archiveTarget, setArchiveTarget] = useState<CourseSummaryResponse | null>(null);
  const [isArchiving, setIsArchiving] = useState(false);
  const [busyUuid, setBusyUuid] = useState<string | null>(null);

  function loadCourses(targetPage = page) {
    setIsLoading(true);
    coursesApi
      .adminSearch({
        status: statusFilter || undefined,
        keyword: keyword || undefined,
        category: categoryFilter ? Number(categoryFilter) : undefined,
        instructor: instructorFilter || undefined,
        page: targetPage,
        size: 20,
      })
      .then((res) => {
        setCourses(res.content);
        setTotalPages(res.totalPages);
        setPage(res.page);
      })
      .finally(() => setIsLoading(false));
  }

  useEffect(() => {
    if (!ready) return;
    categoriesApi.list().then(setCategories);
    usersApi.instructors().then(setInstructors);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready]);

  useEffect(() => {
    if (!ready) return;
    loadCourses(0);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, statusFilter, categoryFilter, instructorFilter]);

  function handleSearchSubmit(e: React.FormEvent) {
    e.preventDefault();
    loadCourses(0);
  }

  // Reload from /courses/{uuid} (CourseDetailResponse) instead of using the CourseSummaryResponse row directly -
  // the summary doesn't have the real description/strictProgressEnabled, using the summary as-is would silently wipe the description
  // and re-enable "strict progress" every time the admin clicks Save (this actually happened during manual testing of this feature).
  async function openEdit(c: CourseSummaryResponse) {
    setEditing(c);
    setEditForm({
      title: c.title,
      description: "",
      categoryId: categories.find((cat) => cat.name === c.categoryName)?.id.toString() ?? "",
      price: c.price.toString(),
      currency: c.currency,
    });
    setEditIsFree(c.isFree);
    setEditStrictProgress(true);
    try {
      const detail = await coursesApi.detail(c.uuid);
      setEditForm((f) => ({ ...f, description: detail.description ?? "" }));
      setEditStrictProgress(detail.strictProgressEnabled);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not load full course details"));
    }
  }

  async function handleSaveEdit(e: React.FormEvent) {
    e.preventDefault();
    if (!editing) return;
    setIsSavingEdit(true);
    try {
      await coursesApi.update(editing.uuid, {
        title: editForm.title,
        description: editForm.description || undefined,
        categoryId: editForm.categoryId ? Number(editForm.categoryId) : null,
        price: editIsFree ? 0 : Number(editForm.price),
        currency: editForm.currency,
        strictProgressEnabled: editStrictProgress,
      });
      toast.success("Course updated");
      setEditing(null);
      loadCourses();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not update course"));
    } finally {
      setIsSavingEdit(false);
    }
  }

  async function handlePublishToggle(c: CourseSummaryResponse) {
    setBusyUuid(c.uuid);
    try {
      if (c.status === "PUBLISHED") {
        await coursesApi.unpublish(c.uuid);
        toast.success("Course unpublished");
      } else {
        await coursesApi.publish(c.uuid);
        toast.success("Course published");
      }
      loadCourses();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not change publish status"));
    } finally {
      setBusyUuid(null);
    }
  }

  async function handleUnarchive(c: CourseSummaryResponse) {
    setBusyUuid(c.uuid);
    try {
      await coursesApi.unarchive(c.uuid);
      toast.success("Course restored to draft");
      loadCourses();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not unarchive course"));
    } finally {
      setBusyUuid(null);
    }
  }

  async function handleConfirmArchive() {
    if (!archiveTarget) return;
    setIsArchiving(true);
    try {
      await coursesApi.archive(archiveTarget.uuid);
      toast.success("Course archived");
      setArchiveTarget(null);
      loadCourses();
    } catch (err) {
      toast.error(apiErrorMessage(err, "Could not archive course"));
    } finally {
      setIsArchiving(false);
    }
  }

  if (!ready) return null;

  return (
    <div className="mx-auto max-w-4xl px-4 py-10 sm:px-6">
      <AdminNav />
      <h1 className="font-display text-2xl font-bold">Manage courses</h1>

      <form onSubmit={handleSearchSubmit} className="mt-6 flex flex-wrap gap-2">
        <Input
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          placeholder="Search by title..."
          className="min-w-48 flex-1"
        />
        <Select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value as CourseStatus | "")} className="w-36">
          <option value="">All statuses</option>
          <option value="DRAFT">Draft</option>
          <option value="PUBLISHED">Published</option>
          <option value="ARCHIVED">Archived</option>
        </Select>
        <Select value={categoryFilter} onChange={(e) => setCategoryFilter(e.target.value)} className="w-40">
          <option value="">All categories</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </Select>
        <Select value={instructorFilter} onChange={(e) => setInstructorFilter(e.target.value)} className="w-40">
          <option value="">All instructors</option>
          {instructors.map((i) => (
            <option key={i.uuid} value={i.uuid}>
              {i.fullName}
            </option>
          ))}
        </Select>
        <Button type="submit" variant="outline">
          Search
        </Button>
      </form>

      <div className="mt-6">
        {isLoading ? (
          <div className="flex flex-col gap-3">
            <Skeleton className="h-16 w-full" />
            <Skeleton className="h-16 w-full" />
          </div>
        ) : courses.length === 0 ? (
          <EmptyState icon={BookOpen} title="No courses found" />
        ) : (
          <div className="flex flex-col gap-3">
            {courses.map((c) => (
              <Card key={c.uuid}>
                <CardContent className="flex flex-wrap items-center justify-between gap-3 p-5">
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      <p className="truncate text-sm font-medium">{c.title}</p>
                      <CourseStatusBadge status={c.status} />
                    </div>
                    <p className="mt-1 text-xs text-muted-foreground">
                      {c.instructorName} · {c.categoryName ?? "Uncategorized"} · {formatMoney(c.price, c.currency)}
                    </p>
                  </div>
                  <div className="flex items-center gap-1">
                    <Button variant="ghost" size="icon" title="Edit" onClick={() => openEdit(c)}>
                      <Pencil className="size-4" />
                    </Button>
                    {c.status !== "ARCHIVED" && (
                      <Button
                        variant="ghost"
                        size="icon"
                        title={c.status === "PUBLISHED" ? "Unpublish" : "Publish"}
                        disabled={busyUuid === c.uuid}
                        onClick={() => handlePublishToggle(c)}
                      >
                        {c.status === "PUBLISHED" ? <Undo2 className="size-4" /> : <Upload className="size-4" />}
                      </Button>
                    )}
                    {c.status === "ARCHIVED" ? (
                      <Button
                        variant="ghost"
                        size="icon"
                        title="Unarchive"
                        disabled={busyUuid === c.uuid}
                        onClick={() => handleUnarchive(c)}
                      >
                        <ArchiveRestore className="size-4" />
                      </Button>
                    ) : (
                      <Button variant="ghost" size="icon" title="Archive" onClick={() => setArchiveTarget(c)}>
                        <Archive className="size-4" />
                      </Button>
                    )}
                  </div>
                </CardContent>
              </Card>
            ))}
          </div>
        )}

        {totalPages > 1 && (
          <div className="mt-4 flex items-center justify-center gap-3">
            <Button variant="outline" size="sm" disabled={page === 0} onClick={() => loadCourses(page - 1)}>
              Previous
            </Button>
            <span className="text-sm text-muted-foreground">
              Page {page + 1} of {totalPages}
            </span>
            <Button variant="outline" size="sm" disabled={page >= totalPages - 1} onClick={() => loadCourses(page + 1)}>
              Next
            </Button>
          </div>
        )}
      </div>

      <Dialog open={!!editing} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Edit course</DialogTitle>
            <DialogDescription>
              Admin edit covers listing details only — video lectures and exams stay with the course&apos;s
              instructor.
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleSaveEdit} className="flex max-h-[60vh] flex-col gap-4 overflow-y-auto">
            <div>
              <Label htmlFor="courseTitle">Title</Label>
              <Input
                id="courseTitle"
                required
                value={editForm.title}
                onChange={(e) => setEditForm((f) => ({ ...f, title: e.target.value }))}
              />
            </div>
            <div>
              <Label htmlFor="courseDescription">Description</Label>
              <Textarea
                id="courseDescription"
                value={editForm.description}
                onChange={(e) => setEditForm((f) => ({ ...f, description: e.target.value }))}
              />
            </div>
            <div>
              <Label htmlFor="courseCategory">Category</Label>
              <Select
                id="courseCategory"
                value={editForm.categoryId}
                onChange={(e) => setEditForm((f) => ({ ...f, categoryId: e.target.value }))}
              >
                <option value="">Uncategorized</option>
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.id}>
                    {cat.name}
                  </option>
                ))}
              </Select>
            </div>
            <div>
              <Label>Course type</Label>
              <RadioGroup
                name="courseType"
                value={editIsFree ? "FREE" : "PAID"}
                onChange={(v) => setEditIsFree(v === "FREE")}
                options={[
                  { value: "FREE", label: "Free" },
                  { value: "PAID", label: "Paid" },
                ]}
              />
            </div>
            {!editIsFree && (
              <div>
                <Label htmlFor="coursePrice">Price (USD)</Label>
                <Input
                  id="coursePrice"
                  type="number"
                  min={0}
                  step="0.01"
                  value={editForm.price}
                  onChange={(e) => setEditForm((f) => ({ ...f, price: e.target.value }))}
                />
              </div>
            )}
            <label className="flex cursor-pointer items-start gap-2.5 rounded-lg border border-input px-3.5 py-2.5">
              <Checkbox
                checked={editStrictProgress}
                onChange={(e) => setEditStrictProgress(e.target.checked)}
                className="mt-0.5"
              />
              <span className="text-sm">Require students to watch lectures in order</span>
            </label>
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

      <AlertDialog open={!!archiveTarget} onOpenChange={(open) => !open && setArchiveTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Archive &quot;{archiveTarget?.title}&quot;?</AlertDialogTitle>
            <AlertDialogDescription>
              Archived courses are hidden from the public catalogue and from new enrollment. Existing students,
              orders, ratings and discussion history are kept, and you can unarchive it later.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction disabled={isArchiving} onClick={handleConfirmArchive}>
              {isArchiving ? "Archiving..." : "Archive"}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
