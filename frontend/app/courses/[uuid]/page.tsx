"use client";

import { useEffect, useState, use as usePromise } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import toast from "react-hot-toast";
import { PlayCircle, Lock, ShoppingCart, BookOpen, Pencil, Loader2 } from "lucide-react";
import { coursesApi } from "@/lib/api/courses";
import { enrollmentsApi } from "@/lib/api/enrollments";
import { cartApi } from "@/lib/api/cart";
import { apiErrorMessage } from "@/lib/axiosClient";
import { useAuth } from "@/components/AuthProvider";
import { useCart } from "@/components/CartProvider";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState } from "@/components/EmptyState";
import { formatMoney, formatDuration } from "@/lib/utils";
import type { CourseDetailResponse, EnrollmentResponse } from "@/lib/types";

export default function CourseDetailPage({ params }: { params: Promise<{ uuid: string }> }) {
  const { uuid } = usePromise(params);
  const router = useRouter();
  const { user } = useAuth();
  const { refresh: refreshCart } = useCart();

  const [course, setCourse] = useState<CourseDetailResponse | null>(null);
  const [notFound, setNotFound] = useState(false);
  const [enrollment, setEnrollment] = useState<EnrollmentResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isActing, setIsActing] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    coursesApi
      .detail(uuid)
      .then((data) => {
        if (cancelled) return;
        setCourse(data);
      })
      .catch(() => !cancelled && setNotFound(true))
      .finally(() => !cancelled && setIsLoading(false));
    return () => {
      cancelled = true;
    };
  }, [uuid]);

  useEffect(() => {
    if (!user || user.role !== "STUDENT") return;
    enrollmentsApi
      .mine()
      .then((list) => setEnrollment(list.find((e) => e.courseUuid === uuid) ?? null))
      .catch(() => {});
  }, [user, uuid]);

  async function handleEnrollFree() {
    setIsActing(true);
    try {
      await enrollmentsApi.enrollFree(uuid);
      toast.success("Ghi danh thành công!");
      router.push(`/learn/${uuid}`);
    } catch (err) {
      toast.error(apiErrorMessage(err, "Ghi danh thất bại"));
    } finally {
      setIsActing(false);
    }
  }

  async function handleAddToCart() {
    if (!user) {
      router.push(`/login?next=/courses/${uuid}`);
      return;
    }
    setIsActing(true);
    try {
      await cartApi.addItem(uuid);
      await refreshCart();
      toast.success("Đã thêm vào giỏ hàng");
    } catch (err) {
      toast.error(apiErrorMessage(err, "Không thêm được vào giỏ hàng"));
    } finally {
      setIsActing(false);
    }
  }

  if (isLoading) {
    return (
      <div className="mx-auto max-w-5xl px-4 py-10 sm:px-6">
        <Skeleton className="mb-6 h-8 w-2/3" />
        <Skeleton className="mb-4 aspect-video w-full" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  if (notFound || !course) {
    return (
      <div className="mx-auto max-w-5xl px-4 py-16 sm:px-6">
        <EmptyState icon={BookOpen} title="Không tìm thấy khoá học" description="Khoá học không tồn tại hoặc chưa được xuất bản." />
      </div>
    );
  }

  const isOwner = user?.uuid === course.instructorUuid;
  const totalDuration = course.videos.reduce((sum, v) => sum + (v.durationSeconds ?? 0), 0);

  return (
    <div className="mx-auto grid max-w-5xl gap-10 px-4 py-10 sm:px-6 lg:grid-cols-[1fr_320px]">
      <div>
        {course.categoryName && (
          <span className="text-xs font-semibold uppercase tracking-widest text-primary">
            {course.categoryName}
          </span>
        )}
        <h1 className="mt-2 text-balance font-display text-3xl font-extrabold leading-tight sm:text-4xl">
          {course.title}
        </h1>
        <p className="mt-3 text-muted-foreground">Giảng viên: {course.instructorName}</p>

        <div
          className="mt-6 aspect-video overflow-hidden rounded-xl bg-gradient-to-br from-primary/40 to-accent"
          style={course.thumbnailUrl ? { backgroundImage: `url(${course.thumbnailUrl})`, backgroundSize: "cover", backgroundPosition: "center" } : undefined}
        >
          {!course.thumbnailUrl && (
            <div className="flex h-full items-center justify-center">
              <BookOpen className="size-14 text-foreground/25" />
            </div>
          )}
        </div>

        {course.description && (
          <div className="mt-8">
            <h2 className="mb-2 font-display text-xl font-bold">Giới thiệu khoá học</h2>
            <p className="whitespace-pre-line leading-relaxed text-foreground/90">{course.description}</p>
          </div>
        )}

        <div className="mt-8">
          <h2 className="mb-3 font-display text-xl font-bold">
            Nội dung khoá học · {course.videos.length} bài giảng
            {totalDuration > 0 && ` · ${Math.round(totalDuration / 60)} phút`}
          </h2>
          {course.videos.length === 0 ? (
            <p className="text-sm text-muted-foreground">Giảng viên chưa thêm bài giảng nào.</p>
          ) : (
            <ul className="divide-y divide-border rounded-xl border border-border">
              {course.videos.map((video, idx) => (
                <li key={video.id} className="flex items-center gap-3 px-4 py-3">
                  {enrollment || isOwner ? (
                    <PlayCircle className="size-4.5 shrink-0 text-primary" />
                  ) : (
                    <Lock className="size-4 shrink-0 text-muted-foreground" />
                  )}
                  <span className="flex-1 text-sm">
                    {idx + 1}. {video.title}
                  </span>
                  <span className="font-mono text-xs text-muted-foreground">
                    {formatDuration(video.durationSeconds)}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>

      <aside className="h-fit rounded-xl border border-border bg-card p-5 shadow-sm lg:sticky lg:top-24">
        <p className="font-display text-3xl font-extrabold">
          {course.isFree ? "Miễn phí" : formatMoney(course.price, course.currency)}
        </p>

        <div className="mt-5 flex flex-col gap-2.5">
          {isOwner ? (
            <Link href={`/instructor/courses/${course.uuid}`}>
              <Button size="lg" className="w-full">
                <Pencil className="size-4" /> Chỉnh sửa khoá học
              </Button>
            </Link>
          ) : enrollment ? (
            <Link href={`/learn/${course.uuid}`}>
              <Button size="lg" className="w-full">
                <PlayCircle className="size-4" /> Vào học tiếp
              </Button>
            </Link>
          ) : user?.role === "STUDENT" || !user ? (
            course.isFree ? (
              <Button size="lg" className="w-full" disabled={isActing} onClick={handleEnrollFree}>
                {isActing && <Loader2 className="size-4 animate-spin" />} Ghi danh ngay
              </Button>
            ) : (
              <Button size="lg" className="w-full" disabled={isActing} onClick={handleAddToCart}>
                {isActing ? <Loader2 className="size-4 animate-spin" /> : <ShoppingCart className="size-4" />}
                Thêm vào giỏ hàng
              </Button>
            )
          ) : null}

          {enrollment && (
            <Badge variant="success" className="justify-center py-1.5">
              Tiến độ: {enrollment.progressPercent}%
            </Badge>
          )}
        </div>

        <ul className="mt-6 flex flex-col gap-2 text-sm text-muted-foreground">
          <li>✓ Truy cập trọn đời</li>
          <li>✓ Theo dõi tiến độ từng bài giảng</li>
          <li>✓ Chứng chỉ hoàn thành khi đạt {course.completionThresholdPercent}%</li>
        </ul>
      </aside>
    </div>
  );
}
